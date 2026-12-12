/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/**
 * What plays about a creature that pops back out of a jar and runs: a "!" that pops up over its head, a burst of dust
 * at its feet as it jumps out, a trail of dust it kicks up as it dashes off, and speed lines behind it while it runs
 * fast. Moments are counted in client ticks since the jar landed. Dust is placed in jar heights from where the
 * creature's feet were when each puff was kicked up, x to the right and y up on the screen, so the painter
 * ({@link JarFleePainter}) fits it to the screen. Holds no RuneLite types.
 */
final class JarFlee
{
	/** Client ticks after the landing at which the creature gets out of the jar. */
	static final int OUT = TargetScript.OUT_TICK - TargetScript.LAND;

	/** Client ticks after the landing at which the creature starts to run. */
	static final int DASH = TargetScript.DASH_TICK - TargetScript.LAND;

	/** Client ticks after the landing at which the creature is gone. */
	static final int END = TargetScript.FLED_END - TargetScript.LAND;

	/** Client ticks the "!" shows over the creature's head. */
	static final int EXCLAIM_TICKS = 32;

	/** Client ticks a puff of dust lasts. */
	static final int PUFF_TICKS = 16;

	/** The colour of the dust, as 0xRRGGBB. */
	static final int DUST = 0xC9B48A;

	/** Client ticks the "!" takes to pop up to full size. */
	private static final int POP_IN = 5;

	/** Client ticks at the end of the "!" over which it fades. */
	private static final int FADE_OUT = 8;

	/** How much bigger than its rest size the "!" swells as it pops up. */
	private static final double SWELL = 1.3;

	/** The fewest puffs of dust when the creature jumps out of the jar. */
	private static final int JUMP_PUFFS = 4;

	/** How many more puffs of dust there may be when the creature jumps out. */
	private static final int JUMP_MORE = 4;

	/** Client ticks between the puffs of dust the creature kicks up as it runs. */
	private static final int TRAIL_EVERY = 2;

	/** How solid a puff of dust is when it is kicked up, from 0 to 1. */
	private static final double DUST_ALPHA = 0.75;

	/** Client ticks after the start of the run until the speed lines are at full strength. */
	private static final int STREAKS_GROW = 14;

	/** Client ticks after the start of the run before the speed lines show. */
	private static final int STREAKS_FROM = 4;

	/** One puff of dust at one moment. */
	static final class Puff
	{
		private final int born;
		private final double x;
		private final double y;
		private final double size;
		private final double alpha;

		private Puff(int born, double x, double y, double size, double alpha)
		{
			this.born = born;
			this.x = x;
			this.y = y;
			this.size = size;
			this.alpha = alpha;
		}

		/** @return the client tick since the landing at which it was kicked up, where the creature's feet were then */
		int born()
		{
			return born;
		}

		/** @return how far to the right of those feet it is, in jar heights */
		double x()
		{
			return x;
		}

		/** @return how far above those feet it is, in jar heights */
		double y()
		{
			return y;
		}

		/** @return its radius, in jar heights */
		double size()
		{
			return size;
		}

		/** @return how solid it is, from 0 to 1 */
		double alpha()
		{
			return alpha;
		}
	}

	private JarFlee()
	{
	}

	/**
	 * Gives the "!" over the creature's head at one moment: it pops up as the creature gets out, swelling and
	 * settling, drifts up a little and fades.
	 *
	 * @param outcome what the throw led to
	 * @param since client ticks since the landing
	 * @return its size against its rest size, how solid it is from 0 to 1 and how far it has drifted up in jar
	 *     heights; or null when it does not show
	 */
	static double[] exclaim(CatchOutcome outcome, int since)
	{
		int shown = since - OUT;
		if (outcome != CatchOutcome.FLED || shown < 0 || shown >= EXCLAIM_TICKS)
			return null;

		double scale = shown < POP_IN
			? SWELL * shown / POP_IN
			: SWELL - (SWELL - 1) * Math.min(1.0, (shown - POP_IN) / 3.0);
		double alpha = Math.min(1.0, (EXCLAIM_TICKS - shown) / (double) FADE_OUT);
		double rise = 0.3 * shown / EXCLAIM_TICKS;
		return new double[] {Math.max(0.05, scale), alpha, rise};
	}

	/**
	 * Gives the dust at one moment: a burst at the creature's feet as it jumps out of the jar, then a puff every few
	 * ticks where its feet are as it runs, each growing, drifting up and fading.
	 *
	 * @param outcome what the throw led to
	 * @param since client ticks since the landing
	 * @param seed picks the puffs; the same seed kicks up the same dust
	 * @return the puffs that show, nothing for any other result
	 */
	static List<Puff> dust(CatchOutcome outcome, int since, long seed)
	{
		if (outcome != CatchOutcome.FLED || since < OUT)
			return Collections.emptyList();

		Random random = new Random(seed * 23 + 11);
		List<Puff> out = new ArrayList<>();
		int jump = JUMP_PUFFS + random.nextInt(JUMP_MORE + 1);
		for (int i = 0; i < jump; i++)
		{
			double way = Math.PI * (i + 0.5) / jump + (random.nextDouble() - 0.5) * 0.4;
			double reach = 0.5 + 0.3 * random.nextDouble();
			double size = 0.3 + 0.15 * random.nextDouble();
			add(out, OUT, since, Math.cos(way) * reach, Math.sin(way) * reach * 0.3, size, random.nextDouble());
		}

		for (int born = DASH; born < END - PUFF_TICKS / 2; born += TRAIL_EVERY)
		{
			double drift = (random.nextDouble() - 0.5) * 0.4;
			double size = 0.28 + 0.12 * random.nextDouble();
			double fade = TargetScript.opacity(CatchOutcome.FLED, born + TargetScript.LAND);
			add(out, born, since, drift, 0.15 * fade, size, random.nextDouble() * fade);
		}

		return out;
	}

	private static void add(List<Puff> out, int born, int since, double reachX, double reachY, double size,
		double spread)
	{
		double age = (since - born) / (double) PUFF_TICKS;
		if (age < 0 || age >= 1 || spread < 0)
			return;

		double grown = size * (1 + 1.5 * age);
		double x = reachX * (0.4 + 0.6 * age);
		double y = reachY + 0.35 * age + 0.05 * spread;
		out.add(new Puff(born, x, y, grown, DUST_ALPHA * (1 - age) * (0.6 + 0.4 * spread)));
	}

	/**
	 * Gives how strong the speed lines behind the running creature are: they grow as it speeds up and go as it fades.
	 *
	 * @param outcome what the throw led to
	 * @param since client ticks since the landing
	 * @return from 0 for none to 1
	 */
	static double streaks(CatchOutcome outcome, int since)
	{
		int run = since - DASH - STREAKS_FROM;
		if (outcome != CatchOutcome.FLED || run < 0 || since >= END)
			return 0.0;

		double grown = Math.min(1.0, run / (double) (STREAKS_GROW - STREAKS_FROM));
		return grown * TargetScript.opacity(CatchOutcome.FLED, since + TargetScript.LAND);
	}
}
