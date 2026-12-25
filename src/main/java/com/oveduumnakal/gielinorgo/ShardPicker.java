/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import java.util.Random;

/**
 * Picks the pattern for each thing that opens in the Tessellation animation: any but the one it gave last, so two in a
 * row always differ. Parts that show one after another in the same place share one. Holds no RuneLite types.
 */
final class ShardPicker
{
	private final Random random;
	private ShardPattern last;
	private ShardPattern only;

	/** Creates a picker that picks differently every time. */
	ShardPicker()
	{
		this(new Random());
	}

	/** @param random where the chance comes from */
	ShardPicker(Random random)
	{
		this.random = random;
	}

	/**
	 * Gives the same pattern every time from now on, so pictures can be compared.
	 *
	 * @param pattern the pattern, or null to pick again
	 */
	synchronized void only(ShardPattern pattern)
	{
		only = pattern;
	}

	/** @return a pattern, never the one given before it */
	synchronized ShardPattern next()
	{
		if (only != null)
			return only;

		ShardPattern[] all = ShardPattern.values();
		int at = random.nextInt(last == null ? all.length : all.length - 1);
		if (last != null && at >= last.ordinal())
			at++;

		last = all[at];
		return last;
	}
}
