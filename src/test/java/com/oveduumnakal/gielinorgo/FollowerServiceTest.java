/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Set;

import com.google.gson.Gson;
import org.junit.Before;
import org.junit.Test;

import net.runelite.api.Client;
import net.runelite.api.CollisionData;
import net.runelite.api.GameState;
import net.runelite.api.Model;
import net.runelite.api.ModelData;
import net.runelite.api.NPCComposition;
import net.runelite.api.Player;
import net.runelite.api.RuneLiteObjectController;
import net.runelite.api.WorldView;
import net.runelite.api.coords.LocalPoint;
import net.runelite.api.coords.WorldPoint;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Covers what the follower does while a battle scene has it on an errand and the lead changes underneath it.
 */
public class FollowerServiceTest
{
	private static final int BASE = 3200;
	private static final int TILE = 128;
	private static final String FIRST = "Imp";
	private static final String NEXT = "Goblin";

	private final Set<Object> inScene = Collections.newSetFromMap(new IdentityHashMap<>());
	private final Client client = mock(Client.class);
	private FollowerService follower;
	private String first;
	private String next;
	private int nextNpc;

	/** Puts the first creature on screen beside a player standing on open ground. */
	@Before
	public void setUp() throws Exception
	{
		SpeciesTable species;
		try (Reader reader = new InputStreamReader(SpeciesTable.class.getResourceAsStream(SpeciesTable.RESOURCE),
			StandardCharsets.UTF_8))
		{
			species = SpeciesTable.load(new Gson(), reader);
		}

		first = species.find(FIRST).key();
		next = species.find(NEXT).key();
		nextNpc = species.find(NEXT).npcIdFor(0);
		WorldView view = mock(WorldView.class);
		Player player = mock(Player.class);
		CollisionData ground = mock(CollisionData.class);
		when(ground.getFlags()).thenReturn(new int[104][104]);
		when(view.isTopLevel()).thenReturn(true);
		when(view.getBaseX()).thenReturn(BASE);
		when(view.getBaseY()).thenReturn(BASE);
		when(view.getSizeX()).thenReturn(104);
		when(view.getSizeY()).thenReturn(104);
		when(view.getCollisionMaps()).thenReturn(new CollisionData[]{ground, ground, ground, ground});
		when(client.getGameState()).thenReturn(GameState.LOGGED_IN);
		when(client.getTopLevelWorldView()).thenReturn(view);
		when(client.getLocalPlayer()).thenReturn(player);
		when(player.getWorldView()).thenReturn(view);
		when(player.getWorldLocation()).thenReturn(new WorldPoint(BASE + 50, BASE + 50, 0));
		LocalPoint feet = new LocalPoint(50 * TILE + 64, 50 * TILE + 64, view);
		when(player.getLocalLocation()).thenReturn(feet);
		ModelData data = modelData();
		when(client.loadModelData(anyInt())).thenReturn(data);
		doAnswer(call -> npc(call.getArgument(0))).when(client).getNpcDefinition(anyInt());
		doAnswer(call -> inScene.add(call.getArgument(0))).when(client)
			.registerRuneLiteObject(any(RuneLiteObjectController.class));
		doAnswer(call -> inScene.remove(call.getArgument(0))).when(client)
			.removeRuneLiteObject(any(RuneLiteObjectController.class));
		doAnswer(call -> inScene.contains(call.getArgument(0))).when(client)
			.isRuneLiteObjectRegistered(any(RuneLiteObjectController.class));

		follower = new FollowerService(client, AnimationTable.empty(), species::find);
		follower.setLook(CreatureLook.of(WindowTheme.RUNELITE_DARK, WindowAnimation.SMOOTH));
		settle(first);
		assertTrue(follower.shown());
		assertTrue(follower.beginErrand(BASE + 54, BASE + 50, BASE + 56, BASE + 50));
		clearInvocations(client);
	}

	@Test
	public void anErrandKeepsItsLookWhenTheLeadChanges()
	{
		settle(next);

		assertTrue(follower.onErrand());
		assertTrue(follower.shown());
		assertTrue("the lead's tag is not the body on screen", follower.showingAs());
		verify(client, never()).getNpcDefinition(nextNpc);

		follower.endErrand();
		settle(next);

		verify(client).getNpcDefinition(nextNpc);
		assertFalse(follower.showingAs());
	}

	@Test
	public void anErrandKeepsTheFollowerWhenNoCreatureIsLeftToWalk()
	{
		settle(null);

		assertTrue(follower.onErrand());
		assertTrue(follower.shown());

		follower.endErrand();
		settle(null);

		assertFalse(follower.shown());
	}

	@Test
	public void aModelThatIsStillLoadingIsAskedForAgain()
	{
		follower.remove();
		ModelData data = modelData();
		when(client.loadModelData(anyInt())).thenReturn(null);
		follower.gameTick(next, false);
		follower.clientTick();
		assertFalse(follower.shown());

		when(client.loadModelData(anyInt())).thenReturn(data);
		follower.gameTick(next, false);
		follower.clientTick();

		assertTrue(follower.shown());
	}

	@Test
	public void aMapLoadFromBeforeThereWasAFollowerDoesNotReplaceIt()
	{
		follower.remove();
		follower.sceneLoading();
		follower.clientTick();

		follower.gameTick(first, false);
		follower.clientTick();

		assertTrue("it is on screen at once, not dropped and built again", follower.shown());
	}

	@Test
	public void hidingTakesTheFollowerOffInTheMiddleOfAnErrand()
	{
		follower.hide();

		assertFalse(follower.onErrand());
		assertFalse(follower.shown());
	}

	private void settle(String key)
	{
		for (int tick = 0; tick < 3; tick++)
		{
			follower.gameTick(key, false);
			for (int i = 0; i < 30; i++)
				follower.clientTick();
		}
	}

	private static NPCComposition npc(int id)
	{
		NPCComposition npc = mock(NPCComposition.class);
		when(npc.getId()).thenReturn(id);
		when(npc.getModels()).thenReturn(new int[]{1});
		when(npc.getSize()).thenReturn(1);
		when(npc.getWidthScale()).thenReturn(128);
		when(npc.getHeightScale()).thenReturn(128);
		return npc;
	}

	private static ModelData modelData()
	{
		ModelData data = mock(ModelData.class);
		Model lit = mock(Model.class);
		float[] up = {0f, -100f, -50f};
		when(data.shallowCopy()).thenReturn(data);
		when(data.cloneVertices()).thenReturn(data);
		when(data.cloneColors()).thenReturn(data);
		when(data.cloneTransparencies(true)).thenReturn(data);
		when(data.scale(anyInt(), anyInt(), anyInt())).thenReturn(data);
		when(data.translate(anyInt(), anyInt(), anyInt())).thenReturn(data);
		when(data.light()).thenReturn(lit);
		when(data.getVerticesCount()).thenReturn(3);
		when(data.getVerticesX()).thenReturn(new float[]{0f, 10f, -10f});
		when(data.getVerticesY()).thenReturn(up);
		when(data.getVerticesZ()).thenReturn(new float[]{0f, 5f, -5f});
		when(data.getFaceCount()).thenReturn(1);
		when(data.getFaceIndices1()).thenReturn(new int[]{0});
		when(data.getFaceIndices2()).thenReturn(new int[]{1});
		when(data.getFaceIndices3()).thenReturn(new int[]{2});
		when(data.getFaceTransparencies()).thenReturn(new byte[1]);
		when(data.getFaceColors()).thenReturn(new short[]{100});
		when(lit.getVerticesX()).thenReturn(new float[3]);
		when(lit.getVerticesY()).thenReturn(up);
		when(lit.getVerticesZ()).thenReturn(new float[3]);
		return data;
	}
}
