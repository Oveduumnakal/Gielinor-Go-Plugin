/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import java.nio.channels.OverlappingFileLockException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.Future;

import com.google.gson.Gson;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

/** Checks that a save lands in the account the game was loaded from, even when the current account has moved on. */
public class SaveFlushTest
{
	private static final Species IMP = new Species("Imp", 7, CombatType.STAB);

	private final Gson gson = new Gson();

	/** A store with two accounts, like the config manager, of which one is current. */
	private static final class ProfileStore implements GoPersistence.Store
	{
		private final Map<String, String> values = new HashMap<>();
		private String current = "old";

		@Override
		public String get(String key)
		{
			return values.get(current + "/" + key);
		}

		@Override
		public void set(String key, String value)
		{
			values.put(current + "/" + key, value);
		}

		@Override
		public void setIn(String profileKey, String key, String value)
		{
			values.put(profileKey + "/" + key, value);
		}
	}

	private GoGame dirtyGame()
	{
		GoGame game = new GoGame(new SpeciesTable(Arrays.asList(IMP)), new Random(5), () -> 0L, notice ->
		{
		});
		Egg egg = new Egg(Rarity.COMMON);
		game.data().eggs.add(egg);
		game.giveAway(egg);
		game.data().trainerXp = 777;
		return game;
	}

	@Test
	public void aSaveMadeAfterTheProfileChangedStillGoesToTheOldProfile()
	{
		ProfileStore store = new ProfileStore();
		GoPersistence persistence = new GoPersistence(store, gson);
		GoGame game = dirtyGame();
		store.current = "new";

		assertTrue(SaveFlush.write(game, persistence, "old", false));

		assertNull(store.values.get("new/" + GoPersistence.KEY_SAVE));
		assertTrue(SaveCodec.unpack(store.values.get("old/" + GoPersistence.KEY_SAVE)).contains("777"));
	}

	@Test
	public void nothingIsWrittenWhenNothingChanged()
	{
		ProfileStore store = new ProfileStore();
		GoPersistence persistence = new GoPersistence(store, gson);
		GoGame game = dirtyGame();
		game.takeDirty();

		assertFalse(SaveFlush.write(game, persistence, "old", false));
		assertTrue(store.values.isEmpty());
	}

	@Test
	public void theGameGivenIsTheOneWritten()
	{
		ProfileStore store = new ProfileStore();
		GoPersistence persistence = new GoPersistence(store, gson);
		GoGame running = dirtyGame();
		GoGame replacement = new GoGame(new SpeciesTable(Arrays.asList(IMP)), new Random(5), () -> 0L, notice ->
		{
		});

		assertTrue(SaveFlush.write(running, persistence, "old", true));

		String written = SaveCodec.unpack(store.values.get("old/" + GoPersistence.KEY_SAVE));
		assertEquals(777, gson.fromJson(written, SaveData.class).trainerXp);
		assertEquals(0, replacement.data().trainerXp);
	}

	@Test
	public void aMissingProfileKeyWritesToTheCurrentProfile()
	{
		ProfileStore store = new ProfileStore();
		store.current = "other";

		assertTrue(SaveFlush.write(dirtyGame(), new GoPersistence(store, gson), null, false));

		assertTrue(store.values.containsKey("other/" + GoPersistence.KEY_SAVE));
	}

	@Test
	public void handedWorkIsDoneOnlyOnceTheOwningThreadRanIt()
	{
		List<Runnable> queued = new ArrayList<>();
		List<String> ran = new ArrayList<>();

		Future<Void> done = SaveFlush.handOver(queued::add, () -> ran.add("saved"));

		assertFalse(done.isDone());
		assertTrue(ran.isEmpty());
		queued.get(0).run();
		assertTrue(done.isDone());
		assertEquals(1, ran.size());
	}

	@Test
	public void aFlushThatGoesThroughFirstTimeDoesNotWait()
	{
		List<Long> waits = new ArrayList<>();
		int[] sends = {0};

		assertTrue(SaveFlush.flush(() -> sends[0]++, waits::add));

		assertEquals(1, sends[0]);
		assertTrue(waits.isEmpty());
	}

	@Test
	public void aFlushTriesAgainWhileTheFileIsLocked()
	{
		List<Long> waits = new ArrayList<>();
		int[] sends = {0};

		boolean flushed = SaveFlush.flush(() ->
		{
			sends[0]++;
			if (sends[0] < 3)
				throw new OverlappingFileLockException();
		}, waits::add);

		assertTrue(flushed);
		assertEquals(3, sends[0]);
		assertEquals(Arrays.asList(SaveFlush.FLUSH_WAIT_MS, SaveFlush.FLUSH_WAIT_MS), waits);
	}

	@Test
	public void aFlushGivesUpAfterTheLastTry()
	{
		List<Long> waits = new ArrayList<>();
		int[] sends = {0};

		boolean flushed = SaveFlush.flush(() ->
		{
			sends[0]++;
			throw new OverlappingFileLockException();
		}, waits::add);

		assertFalse(flushed);
		assertEquals(SaveFlush.FLUSH_TRIES, sends[0]);
		assertEquals(SaveFlush.FLUSH_TRIES - 1, waits.size());
	}

	@Test
	public void anInterruptedFlushStopsAndKeepsTheInterrupt()
	{
		int[] sends = {0};

		boolean flushed = SaveFlush.flush(() ->
		{
			sends[0]++;
			throw new OverlappingFileLockException();
		}, ms ->
		{
			throw new InterruptedException();
		});

		assertFalse(flushed);
		assertEquals(1, sends[0]);
		assertTrue(Thread.interrupted());
	}

	@Test(expected = IllegalStateException.class)
	public void aFlushDoesNotHideOtherErrors()
	{
		SaveFlush.flush(() ->
		{
			throw new IllegalStateException("disk full");
		}, ms ->
		{
		});
	}

	@Test
	public void handedWorkThatThrowsStillEndsTheWait()
	{
		Future<Void> done = SaveFlush.handOver(Runnable::run, () ->
		{
			throw new IllegalStateException("boom");
		});

		assertTrue(done.isDone());
	}
}
