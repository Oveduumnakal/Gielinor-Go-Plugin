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
import java.util.Random;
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

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Covers a wild battle on stage while a jar plays on the wild creature.
 */
public class BattleStageTest
{
	private static final int BASE = 3200;
	private static final int TILE = 128;

	private final Set<Object> inScene = Collections.newSetFromMap(new IdentityHashMap<>());
	private final Client client = mock(Client.class);
	private final WorldView view = mock(WorldView.class);
	private long now = 1_000_000L;
	private FollowerService follower;
	private WildBody wild;
	private BattleStage stage;

	/** Stages a steered battle between the follower and a wild goblin, and plays it until it waits for a choice. */
	@Before
	public void setUp() throws Exception
	{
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

		SpeciesTable species;
		try (Reader reader = new InputStreamReader(SpeciesTable.class.getResourceAsStream(SpeciesTable.RESOURCE),
			StandardCharsets.UTF_8))
		{
			species = SpeciesTable.load(new Gson(), reader);
		}

		follower = new FollowerService(client, AnimationTable.empty(), species::find);
		follower.setBuildUp(false);
		for (int tick = 0; tick < 3; tick++)
		{
			follower.gameTick(species.find("Imp").key(), false);
			for (int i = 0; i < 30; i++)
				follower.clientTick();
		}

		Species goblin = species.find("Goblin");
		WildEntry entry = new WildEntry(1, goblin, 3, 3, false, false, false).withNpcId(goblin.npcIdFor(0));
		wild = new WildBody(client, AnimationTable.empty(), entry, new WildLife(now, new Random(1)), BASE + 54,
			BASE + 50, 0, -1, -1, 0);
		assertTrue(wild.build());
		wild.clientTick(view, now, false);
		now += 2_000;
		wild.life().update(now, 4, true);
		wild.clientTick(view, now, false);
		stage = new BattleStage(client, follower, () -> now);
		assertTrue(stage.startOpen(wild, Collections.singletonList(new BattleLine("Go!", Tone.INFO, true))));
		for (int tick = 0; tick < 40 && !stage.waiting(); tick++)
			play();

		assertTrue(stage.waiting());
	}

	@Test
	public void theSceneWaitsForAJarThatDoesNotHoldAndThenGoesOn()
	{
		assertTrue(wild.beginCatch(CatchOutcome.BROKE_FREE, 0));
		stage.finishWith(true);

		stage.gameTick();

		assertTrue(stage.active());
		assertFalse("nothing is due while the jar plays", stage.waiting());

		for (int tick = 0; tick < 40 && wild.catching(); tick++)
			play();

		assertFalse(wild.catching());
		play();
		assertTrue("what was left still has to play", stage.active());
		assertEquals("the creature is back in the battle", WildLife.State.KNOCKED_OUT, wild.life().state());

		for (int tick = 0; tick < 40 && stage.active(); tick++)
			play();

		assertFalse(stage.active());
	}

	private void play()
	{
		now += 600;
		stage.gameTick();
		for (int i = 0; i < 30; i++)
		{
			wild.clientTick(view, now, false);
			follower.clientTick();
			stage.clientTick();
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
