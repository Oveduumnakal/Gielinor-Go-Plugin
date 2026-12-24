/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import java.util.Random;

import org.junit.Test;

import net.runelite.api.Client;
import net.runelite.api.Model;
import net.runelite.api.ModelData;
import net.runelite.api.NPCComposition;
import net.runelite.api.WorldView;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** Checks a wild creature's body: the size it is drawn at, and how it comes out of a jar. */
public class WildBodyTest
{
	private static final long START_MS = 1_000_000L;

	@Test
	public void theBodyIsThreeQuartersOfTheRealSize()
	{
		assertEquals(96, WildBody.shrunk(128));
		assertEquals(192, WildBody.shrunk(256));
		assertEquals(1, WildBody.shrunk(0));
	}

	@Test
	public void aBeatenCreatureThatBreaksFreeBeforeItFellGoesDown()
	{
		Client client = mock(Client.class);
		ModelData data = modelData();
		NPCComposition npc = npc();
		when(client.loadModelData(anyInt())).thenReturn(data);
		when(client.getNpcDefinition(anyInt())).thenReturn(npc);
		WildEntry entry = new WildEntry(1, new Species("Goblin", 13, CombatType.STAB), 3, 3);
		WildLife life = new WildLife(START_MS, new Random(1));
		WildBody wild = new WildBody(client, AnimationTable.empty(), entry, life, 3200, 3200, 0, -1, -1, 0);
		assertTrue(wild.build());
		entry.markBattled(true);
		assertFalse(wild.body().felled());

		assertTrue(wild.beginCatch(CatchOutcome.BROKE_FREE, 0));
		WorldView view = mock(WorldView.class);
		for (int i = 0; i < 1_000 && wild.catching(); i++)
			wild.clientTick(view, START_MS, false);

		assertFalse(wild.catching());
		assertEquals(WildLife.State.KNOCKED_OUT, life.state());
		assertTrue(wild.body().felled());
	}

	@Test
	public void inSketchABodyIsDrawnIntoTheJarAndBackOut()
	{
		for (boolean beaten : new boolean[] {false, true})
		{
			Client client = mock(Client.class);
			ModelData data = modelData();
			NPCComposition npc = npc();
			when(client.loadModelData(anyInt())).thenReturn(data);
			when(client.getNpcDefinition(anyInt())).thenReturn(npc);
			WildEntry entry = new WildEntry(1, new Species("Goblin", 13, CombatType.STAB), 3, 3);
			WildBody wild = new WildBody(client, AnimationTable.empty(), entry, new WildLife(START_MS, new Random(1)),
				3200, 3200, 0, -1, -1, 0);
			assertTrue(wild.build());
			CreatureLook look = CreatureLook.of(WindowTheme.FIELD_JOURNAL, WindowAnimation.SKETCH);
			wild.assemble(look);
			assertTrue("drawn as it appears", wild.body().sketching());
			if (beaten)
			{
				entry.markBattled(true);
				wild.layDefeated();
			}

			assertTrue(wild.beginCatch(CatchOutcome.BROKE_FREE, 0, look));
			WorldView view = mock(WorldView.class);
			int drawing = 0;
			int gone = 0;
			for (int age = 1; age <= TargetScript.OUT_TICK + TargetScript.REBUILD_TICKS; age++)
			{
				wild.clientTick(view, START_MS, false);
				drawing += age >= TargetScript.STREAM_TICK && wild.body().sketching() ? 1 : 0;
				gone += age < TargetScript.OUT_TICK && !wild.body().visible() ? 1 : 0;
			}

			assertEquals(TargetScript.STREAM_TICKS + TargetScript.REBUILD_TICKS, drawing, 3);
			assertEquals("in the jar", TargetScript.OUT_TICK - TargetScript.CAUGHT_END, gone, 2);
			assertTrue("out again", wild.body().visible());
			assertEquals(beaten, wild.body().felled());
		}
	}

	@Test
	public void aBodyHiddenForCombatPausesItsStay()
	{
		Client client = mock(Client.class);
		ModelData data = modelData();
		NPCComposition npc = npc();
		when(client.loadModelData(anyInt())).thenReturn(data);
		when(client.getNpcDefinition(anyInt())).thenReturn(npc);
		WildLife life = new WildLife(START_MS, new Random(1));
		WildBody wild = new WildBody(client, AnimationTable.empty(),
			new WildEntry(1, new Species("Goblin", 13, CombatType.STAB), 3, 3), life, 3200, 3200, 0, -1, -1, 0);
		assertTrue(wild.build());

		wild.clientTick(mock(WorldView.class), START_MS, true);
		life.update(START_MS + 60_000L, 0, true);

		assertTrue(wild.hidden());
		assertEquals(WildLife.STAY_MS, life.stayLeftMs());
	}

	@Test
	public void aModelThatCannotBeHadOnARebuildLeavesTheOldOne()
	{
		Client client = mock(Client.class);
		ModelData data = modelData();
		NPCComposition npc = npc();
		when(client.loadModelData(anyInt())).thenReturn(data);
		when(client.getNpcDefinition(anyInt())).thenReturn(npc);
		WildBody wild = new WildBody(client, AnimationTable.empty(),
			new WildEntry(1, new Species("Goblin", 13, CombatType.STAB), 3, 3), new WildLife(START_MS, new Random(1)),
			3200, 3200, 0, -1, -1, 0);
		assertTrue(wild.build());
		CreatureBody first = wild.body();
		when(client.loadModelData(anyInt())).thenReturn(null);

		assertFalse(wild.build());

		assertSame(first, wild.body());
	}

	private static NPCComposition npc()
	{
		NPCComposition npc = mock(NPCComposition.class);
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
