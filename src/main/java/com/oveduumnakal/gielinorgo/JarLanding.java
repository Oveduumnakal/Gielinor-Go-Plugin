/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import java.util.Random;

/**
 * What a thrown jar does once it lands, counted in client ticks (20 ms each) from the landing: it stands upright on
 * the ground at the creature's feet and rocks side to side the way the first-run intro's jar does. On a catch it rocks
 * while the creature shrinks into it, settles, and a burst themed to the jar ({@link JarBurst}) pops out of it while it
 * fades. When the creature breaks free the jar shakes harder and harder while cracks spread over the glass, then it
 * shatters ({@link JarShatter}) as the creature attacks. When the creature runs away the jar rocks once and fades. The
 * timing follows {@link TargetScript}, so the rock ends when the creature is gone or stands again. Holds no RuneLite
 * types.
 */
final class JarLanding
{
	/** Client ticks a jar rocks on a catch: until the creature has shrunk to nothing. */
	static final int ROCK_CAUGHT = TargetScript.ACT_DELAY + TargetScript.SHRINK_TICKS;

	/** Client ticks a jar rocks when the creature comes out: until it breaks free or turns to run. */
	static final int ROCK_FREED = TargetScript.ACT_DELAY;

	/** Client ticks the burst of a catch lasts. */
	static final int BURST_TICKS = 50;

	/** Client ticks a caught jar takes to fade, at the end of its burst. */
	static final int FADE_CAUGHT = 20;

	/** Client ticks an empty jar takes to fade once the creature has run. */
	static final int FADE_FREED = 10;

	/** Client ticks after the landing at which the first crack shows on a jar the creature breaks out of. */
	static final int CRACK_FROM = 2;

	/** The latest the first crack shows on a jar, in client ticks after the landing. */
	static final int CRACK_LATEST = 8;

	/** The fewest full shakes of a jar the creature breaks out of. */
	static final int SHAKES = 2;

	/** The most full shakes of a jar the creature breaks out of, when each break plays its own way. */
	static final int SHAKES_MOST = 4;

	/** Client ticks the shards of a broken jar fly, land and fade. */
	static final int SHATTER_TICKS = 70;

	/** The greatest lean of a rocking jar, in radians: about 14 degrees, as in the intro. */
	static final double TILT = 0.25;

	/** Full rocks, one way and back, while a caught creature shrinks in. */
	private static final int ROCKS_CAUGHT = 2;

	/** How much of the lean a caught jar has lost by its last rock, so it settles rather than stops. */
	private static final double SETTLE = 0.4;

	private JarLanding()
	{
	}

	/**
	 * Gives how long a jar stays on the ground.
	 *
	 * @param outcome what the throw led to
	 * @return client ticks from the landing until the jar is gone, or 0 for a result that throws no jar
	 */
	static int ticks(CatchOutcome outcome)
	{
		switch (outcome)
		{
			case CAUGHT:
				return ROCK_CAUGHT + BURST_TICKS;
			case BROKE_FREE:
				return ROCK_FREED + SHATTER_TICKS;
			case FLED:
				return ROCK_FREED + FADE_FREED;
			default:
				return 0;
		}
	}

	/**
	 * Gives how far the jar leans.
	 *
	 * @param outcome what the throw led to
	 * @param since client ticks since the landing
	 * @return the lean in radians, positive to the camera's right; 0 once the rock is over
	 */
	static double tilt(CatchOutcome outcome, int since)
	{
		return tilt(outcome, since, SHAKES);
	}

	/**
	 * Gives how far the jar leans, with a jar the creature breaks out of shaking its own number of times.
	 *
	 * @param outcome what the throw led to
	 * @param since client ticks since the landing
	 * @param seed picks how this break plays; the same seed plays it the same way
	 * @return the lean in radians, positive to the camera's right; 0 once the rock is over
	 */
	static double tilt(CatchOutcome outcome, int since, long seed)
	{
		return tilt(outcome, since, shakes(seed));
	}

	private static double tilt(CatchOutcome outcome, int since, int shakes)
	{
		if (since < 0)
			return 0.0;

		if (outcome == CatchOutcome.CAUGHT)
		{
			if (since >= ROCK_CAUGHT)
				return 0.0;

			double done = since / (double) ROCK_CAUGHT;
			return Math.sin(done * ROCKS_CAUGHT * 2 * Math.PI) * TILT * (1.0 - SETTLE * done);
		}

		if (ticks(outcome) == 0 || since >= ROCK_FREED)
			return 0.0;

		double done = since / (double) ROCK_FREED;
		if (outcome == CatchOutcome.BROKE_FREE)
			return Math.sin(done * shakes * 2 * Math.PI) * TILT * (0.4 + 0.6 * done);

		return Math.sin(done * 2 * Math.PI) * TILT;
	}

	/**
	 * Gives how many full shakes a jar the creature breaks out of makes.
	 *
	 * @param seed picks how this break plays
	 * @return from {@link #SHAKES} to {@link #SHAKES_MOST}
	 */
	static int shakes(long seed)
	{
		return SHAKES + draw(seed).nextInt(SHAKES_MOST - SHAKES + 1);
	}

	/**
	 * Gives when the first crack shows on a jar the creature breaks out of: some jars hold out longer than others.
	 *
	 * @param seed picks how this break plays
	 * @return client ticks after the landing, from 0 to {@link #CRACK_LATEST}
	 */
	static int crackFrom(long seed)
	{
		Random random = draw(seed);
		random.nextInt(SHAKES_MOST - SHAKES + 1);
		return random.nextInt(CRACK_LATEST + 1);
	}

	private static Random draw(long seed)
	{
		return new Random(seed * 31 + 7);
	}

	/**
	 * Gives how solid the jar is.
	 *
	 * @param outcome what the throw led to
	 * @param since client ticks since the landing
	 * @return 1 for solid down to 0 for gone
	 */
	static double opacity(CatchOutcome outcome, int since)
	{
		int end = ticks(outcome);
		int fade = outcome == CatchOutcome.CAUGHT ? FADE_CAUGHT : FADE_FREED;
		if (end == 0 || since >= end)
			return 0.0;

		if (outcome == CatchOutcome.BROKE_FREE)
			return since < ROCK_FREED ? 1.0 : 0.0;

		return Math.min(1.0, (end - since) / (double) fade);
	}

	/**
	 * Tells how far the cracks have spread over a jar the creature is breaking out of.
	 *
	 * @param outcome what the throw led to
	 * @param since client ticks since the landing
	 * @return from 0 when the first crack shows to near 1 just before the jar breaks, or -1 when no crack shows
	 */
	static double crack(CatchOutcome outcome, int since)
	{
		return crack(outcome, since, CRACK_FROM);
	}

	/**
	 * Tells how far the cracks have spread over a jar the creature is breaking out of, the first crack showing when
	 * this break picks; the jar still breaks as the creature attacks.
	 *
	 * @param outcome what the throw led to
	 * @param since client ticks since the landing
	 * @param seed picks how this break plays; the same seed plays it the same way
	 * @return from 0 when the first crack shows to near 1 just before the jar breaks, or -1 when no crack shows
	 */
	static double crack(CatchOutcome outcome, int since, long seed)
	{
		return crack(outcome, since, crackFrom(seed));
	}

	private static double crack(CatchOutcome outcome, int since, int from)
	{
		if (outcome != CatchOutcome.BROKE_FREE || since < from || since >= ROCK_FREED)
			return -1.0;

		return (since - from) / (double) (ROCK_FREED - from);
	}

	/**
	 * Tells how far along the shattering of a jar the creature broke out of is.
	 *
	 * @param outcome what the throw led to
	 * @param since client ticks since the landing
	 * @return from 0 as the jar breaks to 1 when the last shard is gone, or -1 when no shards show
	 */
	static double shatter(CatchOutcome outcome, int since)
	{
		if (outcome != CatchOutcome.BROKE_FREE || since < ROCK_FREED || since >= ROCK_FREED + SHATTER_TICKS)
			return -1.0;

		return (since - ROCK_FREED) / (double) SHATTER_TICKS;
	}

	/**
	 * Tells how far along the burst is.
	 *
	 * @param outcome what the throw led to
	 * @param since client ticks since the landing
	 * @return from 0 when the burst starts to 1 when it is over, or -1 when no burst plays at that moment
	 */
	static double burst(CatchOutcome outcome, int since)
	{
		if (outcome != CatchOutcome.CAUGHT || since < ROCK_CAUGHT || since >= ROCK_CAUGHT + BURST_TICKS)
			return -1.0;

		return (since - ROCK_CAUGHT) / (double) BURST_TICKS;
	}
}
