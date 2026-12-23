/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

/**
 * Remembers when the player was last seen fighting, so "in combat" lasts a few seconds past the last blow. The
 * caller passes the time in, so the rule needs no clock. Holds no RuneLite types.
 */
final class CombatWatch
{
	/** How long after the last fighting tick the player still counts as in combat, in milliseconds. */
	static final long LINGER_MS = 5_000;

	/** The menu action that marks an NPC as one that can be fought. */
	private static final String ATTACK = "Attack";

	private boolean seen;
	private long lastFightMs;
	private boolean reported;

	/**
	 * Tells whether interacting with an NPC, or being interacted with by it, is a fight. Fishing spots, bankers,
	 * shopkeepers and other NPCs with no Attack action are not one, nor is a follower such as a pet, nor a random
	 * event.
	 *
	 * @param name the NPC's name, possibly null
	 * @param actions the menu actions of the form the NPC has now, possibly null or with gaps
	 * @param follower whether the game treats it as a follower
	 * @return whether it counts as combat
	 */
	static boolean counts(String name, String[] actions, boolean follower)
	{
		if (follower || actions == null || RandomEvents.isRandomEvent(name))
			return false;

		for (String action : actions)
		{
			if (ATTACK.equals(action))
				return true;
		}

		return false;
	}

	/**
	 * Records that the player is fighting right now.
	 *
	 * @param nowMs the time in milliseconds
	 */
	void noteFighting(long nowMs)
	{
		seen = true;
		lastFightMs = nowMs;
	}

	/**
	 * @param nowMs the time in milliseconds
	 * @return whether the player fought within {@link #LINGER_MS} of now
	 */
	boolean inCombat(long nowMs)
	{
		return seen && nowMs - lastFightMs <= LINGER_MS;
	}

	/**
	 * Tells whether a fight has started since this was last asked, so something can be done once for each fight.
	 *
	 * @param nowMs the time in milliseconds
	 * @return true the first time it is asked during a fight; false for the rest of that fight and out of combat
	 */
	boolean started(long nowMs)
	{
		boolean fighting = inCombat(nowMs);
		boolean fresh = fighting && !reported;
		reported = fighting;
		return fresh;
	}

	/** Forgets any fight, for when the player logs out. */
	void reset()
	{
		seen = false;
		reported = false;
	}
}
