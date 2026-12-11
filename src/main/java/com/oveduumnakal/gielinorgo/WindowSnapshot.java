/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import java.util.ArrayList;
import java.util.List;

/**
 * Everything the painted window draws from the game, copied at one moment on the game thread. Paint reads one of these
 * from a volatile field and never touches the live game; the version goes up with every new one, so a cached still
 * layer knows when it is out of date. Immutable. The facts the shell itself needs (can Storage be chosen, is something
 * waiting) are worked out when it is built, so painting does no rule work. Holds no RuneLite types.
 */
final class WindowSnapshot
{
	/** The snapshot before the save is read: nothing loaded, nothing waiting. */
	static final WindowSnapshot EMPTY = new WindowSnapshot(0, null, false, false, false, 0);

	private final long version;
	private final PanelState state;
	private final boolean loaded;
	private final boolean storageEnabled;
	private final boolean firstRun;
	private final int doneTasks;
	private FriendsState friends = FriendsState.none();

	private WindowSnapshot(long version, PanelState state, boolean loaded, boolean storageEnabled, boolean firstRun,
		int doneTasks)
	{
		this.version = version;
		this.state = state;
		this.loaded = loaded;
		this.storageEnabled = storageEnabled;
		this.firstRun = firstRun;
		this.doneTasks = doneTasks;
	}

	/**
	 * Builds a snapshot of a loaded save.
	 *
	 * @param version the version, one more than the snapshot it replaces
	 * @param state what the panel shows
	 * @param storageEnabled whether the team may be changed here, which is what lets the Storage tab be chosen
	 * @return the snapshot
	 */
	static WindowSnapshot of(long version, PanelState state, boolean storageEnabled)
	{
		int done = 0;
		if (state.tasks() != null)
			for (TaskView.Row row : state.tasks().rows())
				done += row.done() ? 1 : 0;

		return new WindowSnapshot(version, state, true, storageEnabled, !state.starters().isEmpty(), done);
	}

	/**
	 * Adds the friends in the party. Call it once while the snapshot is being built, before it is published.
	 *
	 * @param party the friends the Battle page lists
	 * @return this snapshot
	 */
	WindowSnapshot withFriends(FriendsState party)
	{
		friends = party;
		return this;
	}

	/** @return the friends in the party, none outside a party */
	FriendsState friends()
	{
		return friends;
	}

	/** @return the version; a still layer painted for another version is painted again */
	long version()
	{
		return version;
	}

	/** @return what the panel shows, or null before the save is read */
	PanelState state()
	{
		return state;
	}

	/** @return whether the save has been read */
	boolean loaded()
	{
		return loaded;
	}

	/** @return whether the Storage tab can be chosen */
	boolean storageEnabled()
	{
		return storageEnabled;
	}

	/** @return whether a new player has no creature yet and is offered starters */
	boolean firstRun()
	{
		return firstRun;
	}

	/** @return whether the new player's invitation to the intro stands */
	boolean introOffered()
	{
		return firstRun && state.introOffered();
	}

	/** @return how many creatures are on the team, 0 before the save is read */
	int teamSize()
	{
		return state == null ? 0 : state.team().size();
	}

	/** @return how many creatures are in storage, 0 before the save is read */
	int storedCount()
	{
		return state == null ? 0 : state.storage().size();
	}

	/** @return how many of today's tasks are done */
	int doneTasks()
	{
		return doneTasks;
	}

	/**
	 * Lists what waits for the player, which the toggle shows as a pulsing dot: a creature with a move to decide on, a
	 * task completed since the player last looked, an egg that is ready, or starters for a new player to choose from.
	 *
	 * @param seenDoneTasks how many done tasks the player had seen when the window was last open
	 * @return what is waiting, in that order; empty when nothing is
	 */
	List<JarNews> news(int seenDoneTasks)
	{
		List<JarNews> news = new ArrayList<>();
		if (state == null)
			return news;

		addMoves(news);
		int tasks = doneTasks - seenDoneTasks;
		if (tasks > 0)
			news.add(new JarNews(WindowTab.TASKS, tasks == 1 ? "You finished a task" : "You finished " + tasks
				+ " tasks"));

		int eggs = 0;
		for (EggView egg : state.eggs())
			eggs += egg.tilesLeft() <= 0 ? 1 : 0;

		if (eggs > 0)
			news.add(new JarNews(WindowTab.BAG, eggs == 1 ? "An egg is ready, waiting for room" : eggs
				+ " eggs are ready, waiting for room"));

		if (firstRun)
			news.add(new JarNews(WindowTab.PARTY, "Choose your first creature"));

		return news;
	}

	private void addMoves(List<JarNews> news)
	{
		List<CreatureView> learners = new ArrayList<>();
		for (CreatureView creature : state.team())
		{
			if (!creature.pending().isEmpty())
				learners.add(creature);
		}

		if (learners.isEmpty())
			return;

		CreatureView first = learners.get(0);
		String who = first.nickname() == null ? first.name() : first.nickname();
		news.add(new JarNews(WindowTab.PARTY, learners.size() == 1 ? who + " wants to learn a new move"
			: learners.size() + " creatures want to learn new moves"));
	}
}
