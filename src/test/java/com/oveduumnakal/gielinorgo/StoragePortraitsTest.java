/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

import org.junit.Assert;
import org.junit.Test;

import net.runelite.api.Client;
import net.runelite.api.GameState;
import net.runelite.api.NPCComposition;
import net.runelite.client.callback.ClientThread;

import static org.junit.Assert.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** Checks that stored creatures' pictures are drawn ahead of time, behind whatever is on screen (issue 545). */
public class StoragePortraitsTest
{
	/** A source that notes how each picture was asked for, and answers only when told to. */
	private static final class Holding implements PortraitSource
	{
		private final List<String> now = new ArrayList<>();
		private final List<String> ahead = new ArrayList<>();
		private final List<Consumer<BufferedImage>> waiting = new ArrayList<>();

		@Override
		public void request(String speciesName, Consumer<BufferedImage> onReady)
		{
			request(speciesName, 0, onReady);
		}

		@Override
		public void request(String speciesName, int npcId, Consumer<BufferedImage> onReady)
		{
			now.add(PortraitSource.cacheKey(speciesName, npcId));
			waiting.add(onReady);
		}

		@Override
		public void requestAhead(String speciesName, int npcId, Consumer<BufferedImage> onReady)
		{
			ahead.add(PortraitSource.cacheKey(speciesName, npcId));
			waiting.add(onReady);
		}
	}

	@Test
	public void aStoredPictureIsAskedForAheadOnceAndMovesUpWhenShown()
	{
		Holding source = new Holding();
		PortraitCache pictures = new PortraitCache(source, () -> 0L);
		List<CreatureView> stored = PartyRig.team(3);

		pictures.prepareLater(stored);
		pictures.prepareLater(stored);

		assertEquals(3, source.ahead.size());
		assertEquals(0, source.now.size());

		CreatureView shown = stored.get(2);
		pictures.image(shown.name(), shown.npcId());
		pictures.image(shown.name(), shown.npcId());

		assertEquals(1, source.now.size());
	}

	@Test
	public void aPictureAnsweredTwiceDoesNotFadeInAgain()
	{
		Holding source = new Holding();
		long[] time = {1000L};
		PortraitCache pictures = new PortraitCache(source, () -> time[0]);
		CreatureView creature = PartyRig.team(1).get(0);
		pictures.prepareLater(PartyRig.team(1));
		pictures.image(creature.name(), creature.npcId());
		BufferedImage picture = new BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB);

		source.waiting.get(0).accept(picture);
		time[0] = 100000L;
		source.waiting.get(1).accept(picture);

		assertEquals(1.0, pictures.alpha(creature.name(), creature.npcId(), time[0], MotionMode.values()[0]), 0.0);
	}

	@Test
	public void whatIsOnScreenIsDrawnBeforeWhatWasAskedForAhead()
	{
		Client client = mock(Client.class);
		when(client.getGameState()).thenReturn(GameState.LOGGED_IN);
		ClientThread thread = mock(ClientThread.class);
		doAnswer(call ->
		{
			call.<BooleanSupplier>getArgument(0).getAsBoolean();
			return null;
		})
			.when(thread)
			.invokeLater(any(BooleanSupplier.class));
		List<String> drawn = new ArrayList<>();
		PortraitService service = new PortraitService(client, thread, key ->
		{
			drawn.add(key);
			return null;
		}, null);

		service.requestAhead("first", 0, picture -> drawn.clear());
		service.requestAhead("second", 0, picture -> drawn.clear());
		service.request("shown", 0, picture -> drawn.clear());
		service.tick();
		service.tick();
		service.tick();

		assertEquals(Arrays.asList("shown", "first", "second"), drawn);
	}

	@Test
	public void aPictureWhoseModelIsStillLoadingIsTriedAgainForAWhile()
	{
		Client client = mock(Client.class);
		when(client.getGameState()).thenReturn(GameState.LOGGED_IN);
		ClientThread thread = mock(ClientThread.class);
		doAnswer(call ->
		{
			call.<BooleanSupplier>getArgument(0).getAsBoolean();
			return null;
		})
			.when(thread)
			.invokeLater(any(BooleanSupplier.class));
		int[] asked = {0};
		int[] ids = {101};
		Species species = mock(Species.class);
		when(species.ids()).thenReturn(ids);
		when(species.npcIdFor(anyInt())).thenReturn(101);
		NPCComposition npc = mock(NPCComposition.class);
		when(npc.getModels()).thenReturn(new int[]{1});
		when(client.getNpcDefinition(101)).thenReturn(npc);
		doAnswer(call ->
		{
			asked[0]++;
			return null;
		})
			.when(client)
			.loadModelData(anyInt());
		int[] tick = {0};
		doAnswer(call -> tick[0]).when(client).getTickCount();
		PortraitService service = new PortraitService(client, thread, key -> species, null);
		service.request("Imp", 0, picture -> Assert.fail("there is no model to draw"));

		for (; tick[0] < ModelPatience.TICKS * 3; tick[0]++)
			service.tick();

		assertEquals(ModelPatience.TICKS + 1, asked[0]);
	}
}
