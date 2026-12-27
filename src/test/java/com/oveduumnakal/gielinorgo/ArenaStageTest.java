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
import java.util.List;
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
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** Covers how long the rival stays in the scene of a battle against them, and where their lines float. */
public class ArenaStageTest
{
	private static final int BASE = 3200;
	private static final int TILE = 128;

	private final Set<Object> inScene = Collections.newSetFromMap(new IdentityHashMap<>());
	private final Client client = mock(Client.class);
	private final WorldView view = mock(WorldView.class);
	private FollowerService follower;
	private SpeciesTable species;
	private ArenaStage arena;

	/** Puts the player and the lead creature on open ground, with no battle on. */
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

		try (Reader reader = new InputStreamReader(SpeciesTable.class.getResourceAsStream(SpeciesTable.RESOURCE),
			StandardCharsets.UTF_8))
		{
			species = SpeciesTable.load(new Gson(), reader);
		}

		follower = new FollowerService(client, AnimationTable.empty(), species::find);
		follower.setLook(CreatureLook.of(WindowTheme.RUNELITE_DARK, WindowAnimation.SMOOTH));
		for (int tick = 0; tick < 3; tick++)
		{
			follower.gameTick(species.find("Imp").key(), false);
			for (int i = 0; i < 30; i++)
				follower.clientTick();
		}

		arena = new ArenaStage(client, follower, AnimationTable.empty(), species::find);
	}

	@Test
	public void theRivalHasAPlaceForTheirLineFromTheStart()
	{
		assertTrue(arena.start(oneDuel(), true, true));

		StageAnchors.Spot rival = arena.spotOf(Notice.Anchor.STAGE_RIVAL);
		assertNotNull(rival);
		assertTrue("the text floats above a body with a height", rival.height() > 0);
		assertFalse(arena.rivalStays());
	}

	@Test
	public void theRivalStaysInTheirPlaceWhenTheBattleHasPlayedOut()
	{
		assertTrue(arena.start(oneDuel(), true, true));
		LocalPoint stood = arena.spotOf(Notice.Anchor.STAGE_RIVAL).point();
		playOut();

		assertFalse(arena.active());
		assertTrue(arena.rivalStays());
		play();
		assertEquals(stood, arena.spotOf(Notice.Anchor.STAGE_RIVAL).point());
		assertNull("the creatures are gone", arena.spotOf(Notice.Anchor.STAGE_FOE));

		int drawn = inScene.size();
		arena.clear();
		assertFalse(arena.rivalStays());
		assertNull(arena.spotOf(Notice.Anchor.STAGE_RIVAL));
		assertEquals("only the rival left", drawn - 1, inScene.size());
	}

	@Test
	public void theRivalDoesNotStayOnAnotherFloorOrAfterALogout()
	{
		assertTrue(arena.start(oneDuel(), true, true));
		playOut();
		when(view.getPlane()).thenReturn(1);
		play();
		assertFalse(arena.rivalStays());

		when(view.getPlane()).thenReturn(0);
		settle();
		assertTrue(arena.start(oneDuel(), true, true));
		playOut();
		assertTrue(arena.rivalStays());
		when(client.getGameState()).thenReturn(GameState.LOGIN_SCREEN);
		play();
		assertFalse(arena.rivalStays());
	}

	@Test
	public void theNextBattleTakesTheRivalAway()
	{
		assertTrue(arena.start(oneDuel(), true, true));
		playOut();
		settle();

		assertTrue(arena.start(oneDuel(), true, false));

		assertNull(arena.spotOf(Notice.Anchor.STAGE_RIVAL));
	}

	@Test
	public void aBattleClearedHalfwayLeavesNoRival()
	{
		assertTrue(arena.start(oneDuel(), true, true));
		play();

		arena.clear();

		assertFalse(arena.rivalStays());
		assertNull(arena.spotOf(Notice.Anchor.STAGE_RIVAL));
	}

	@Test
	public void nobodyStaysAfterABattleWithoutTheRival()
	{
		assertTrue(arena.start(oneDuel(), true, false));
		assertNull(arena.spotOf(Notice.Anchor.STAGE_RIVAL));
		playOut();

		assertFalse(arena.rivalStays());
	}

	private List<Duel> oneDuel()
	{
		Combatant mine = new Combatant(species.find("Imp"), 9, 1.0);
		Combatant theirs = new Combatant(species.find("Goblin"), 5, 1.0);
		BattleLine hit = new BattleLine("-9", Tone.GOOD, false, BattleLine.Kind.LEAD_HIT);
		return Collections.singletonList(new Duel(mine, 0, theirs, 0, Collections.singletonList(hit),
			new BattleLine("Goblin is down", Tone.GOOD, true), true));
	}

	private void playOut()
	{
		for (int tick = 0; tick < 60 && arena.active(); tick++)
			play();

		assertFalse(arena.active());
	}

	/** Gives the lead creature time to walk back to the player. */
	private void settle()
	{
		for (int tick = 0; tick < 12; tick++)
		{
			follower.gameTick(species.find("Imp").key(), false);
			for (int i = 0; i < 30; i++)
				follower.clientTick();
		}
	}

	private void play()
	{
		arena.gameTick();
		for (int i = 0; i < 30; i++)
		{
			follower.clientTick();
			arena.clientTick();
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
