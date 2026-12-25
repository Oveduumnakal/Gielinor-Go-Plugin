/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import java.util.Random;

/**
 * Picks the pattern for each thing that opens in the Tessellation animation, and how each is drawn in the Sketch one:
 * anything but what it gave last, so two in a row always differ. Parts that show one after another in the same place
 * share one. Holds no RuneLite types.
 */
final class ShardPicker
{
	/** How many different sets of blots, strokes and patches there are. */
	private static final int SEEDS = 1_000;

	private final Random random;
	private ShardPattern last;
	private ShardPattern only;
	private SketchMix lastMix;
	private SketchMix onlyMix;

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

	/**
	 * Gives the same way of drawing every time from now on, so pictures can be compared.
	 *
	 * @param mix the way, or null to pick again
	 */
	synchronized void only(SketchMix mix)
	{
		onlyMix = mix;
	}

	/** @return a pattern, never the one given before it */
	synchronized ShardPattern next()
	{
		if (only != null)
			return only;

		ShardPattern[] all = ShardPattern.values();
		last = all[other(all.length, last)];
		return last;
	}

	/** @return a way of drawing whose order and colours both differ from the one given before it */
	synchronized SketchMix nextMix()
	{
		if (onlyMix != null)
			return onlyMix;

		SketchOrder[] orders = SketchOrder.values();
		SketchFill[] fills = SketchFill.values();
		SketchOrder order = orders[other(orders.length, lastMix == null ? null : lastMix.order)];
		SketchFill fill = fills[other(fills.length, lastMix == null ? null : lastMix.fill)];
		lastMix = new SketchMix(order, fill, random.nextInt(SEEDS));
		return lastMix;
	}

	/** Picks one of so many by chance, but not the last one. */
	private int other(int count, Enum<?> not)
	{
		int at = random.nextInt(not == null ? count : count - 1);
		return not != null && at >= not.ordinal() ? at + 1 : at;
	}
}
