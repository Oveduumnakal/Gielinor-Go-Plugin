/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Says how long a model that will not load is asked for before it is given up on. The client gives no model while it
 * is still downloading one, as on a new install or after a game update, and that looks the same as a model that does
 * not exist.
 */
final class ModelPatience
{
	/** Game ticks a model is asked for before it counts as missing. */
	static final int TICKS = 50;

	private final Map<String, Integer> missedAt = new ConcurrentHashMap<>();

	/**
	 * Notes that a model could not be had just now.
	 *
	 * @param key what was asked for
	 * @param tick the game tick now
	 * @return true when it has been missing for {@link #TICKS} ticks, so it is not worth asking again
	 */
	boolean over(String key, int tick)
	{
		Integer since = missedAt.putIfAbsent(key, tick);
		if (since == null || tick - since < TICKS)
			return false;

		missedAt.remove(key);
		return true;
	}

	/**
	 * Notes that a model arrived, so a later miss starts its wait afresh.
	 *
	 * @param key what was asked for
	 */
	void found(String key)
	{
		missedAt.remove(key);
	}

	/** Forgets every miss. */
	void clear()
	{
		missedAt.clear();
	}
}
