/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import java.util.Random;

/**
 * What a thrown jar does once it lands, counted in client ticks (20 ms each) from the landing: it stands upright on
 * the ground at the creature's feet and rocks side to side the way the first-run intro's jar does while the creature
 * shrinks into it. On a catch it settles, and a burst themed to the jar ({@link JarBurst}) pops out of it while it
 * fades. When the creature gets away the jar shakes with it inside, then lets it back out: one that breaks free shakes
 * it hard while cracks spread over the glass and shatters it ({@link JarShatter}); one that flees struggles, pops the
 * cork, and leaves the jar empty to tip over, roll and fade. The timing follows {@link TargetScript}, so the jar lets
 * the creature out as it pops back out. Holds no RuneLite types.
 */
final class JarLanding
{
	/** Client ticks a jar rocks on a catch: until the creature has shrunk to nothing. */
	static final int ROCK_CAUGHT = TargetScript.ACT_DELAY + TargetScript.SHRINK_TICKS;

	/** Client ticks the burst of a catch lasts. */
	static final int BURST_TICKS = 50;

	/** Client ticks a caught jar takes to fade, at the end of its burst. */
	static final int FADE_CAUGHT = 20;

	/** Client ticks an empty jar takes to fade once the creature has run. */
	static final int FADE_FREED = 15;

	/**
	 * Client ticks after the landing at which a creature that gets away pops back out of the jar: one that breaks
	 * free shatters it, one that flees pops its cork.
	 */
	static final int OUT = TargetScript.OUT_TICK - TargetScript.LAND;

	/** Client ticks an empty jar takes to tip over onto its side once the creature has got out. */
	static final int TOPPLE_TICKS = 8;

	/** Client ticks a jar that has tipped over takes to roll to a stop. */
	static final int ROLL_TICKS = 24;

	/** How far a jar that has tipped over rolls on an average throw, in radians about its own axis. */
	static final double ROLL = 2.2;

	/** The shortest roll, against {@link #ROLL}. */
	static final double ROLL_LEAST = 0.5;

	/** The longest roll, against {@link #ROLL}. */
	static final double ROLL_MOST = 1.4;

	/** Client ticks the cork of a jar the creature got out of takes to pop off, fall and settle. */
	static final int POP_TICKS = 50;

	/** How far a jar that has just come down on its side bounces back up, in radians. */
	private static final double BOUNCE = 0.18;

	/** Client ticks the bounce of a jar coming down on its side lasts. */
	private static final int BOUNCE_TICKS = 6;

	/** Client ticks after the creature is all the way in the jar at which the first crack shows, if it breaks free. */
	static final int CRACK_FROM = 2;

	/** The latest the first crack shows, in client ticks after the creature is all the way in the jar. */
	static final int CRACK_LATEST = 8;

	/** The fewest full shakes of a jar while a creature that gets away is in it. */
	static final int SHAKES = 2;

	/** The most full shakes of a jar while a creature that gets away is in it, when each throw plays its own way. */
	static final int SHAKES_MOST = 4;

	/** How many more shakes a jar makes when the creature in it breaks it, against one it slips out of. */
	static final int VIOLENT_SHAKES = 2;

	/** How much harder a jar shakes when the creature in it breaks it, against its rock on a catch. */
	private static final double VIOLENCE = 1.3;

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
				return OUT + SHATTER_TICKS;
			case FLED:
				return TargetScript.FLED_END - TargetScript.LAND;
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
		return tilt(outcome, since, SHAKES, 1);
	}

	/**
	 * Gives how far the jar leans, each throw playing its own way: a jar the creature breaks out of, or one it is about
	 * to pop back out of, shakes its own number of times, and an emptied jar tips to its own side.
	 *
	 * @param outcome what the throw led to
	 * @param since client ticks since the landing
	 * @param seed picks how this break plays; the same seed plays it the same way
	 * @return the lean in radians, positive to the camera's right; 0 once the rock is over
	 */
	static double tilt(CatchOutcome outcome, int since, long seed)
	{
		return tilt(outcome, since, shakes(seed), side(seed));
	}

	private static double tilt(CatchOutcome outcome, int since, int shakes, int side)
	{
		if (since < 0)
			return 0.0;

		if (outcome == CatchOutcome.FLED && since >= OUT)
			return side * topple(since - OUT);

		boolean away = outcome == CatchOutcome.FLED || outcome == CatchOutcome.BROKE_FREE;
		if (away && since >= OUT)
			return 0.0;

		if (away && since >= ROCK_CAUGHT)
		{
			double held = (since - ROCK_CAUGHT) / (double) (OUT - ROCK_CAUGHT);
			if (outcome == CatchOutcome.BROKE_FREE)
				return Math.sin(held * (shakes + VIOLENT_SHAKES) * 2 * Math.PI) * TILT * VIOLENCE * (0.5 + 0.5 * held);

			return Math.sin(held * shakes * 2 * Math.PI) * TILT * (0.3 + 0.7 * held);
		}

		if (outcome != CatchOutcome.CAUGHT && !away || since >= ROCK_CAUGHT)
			return 0.0;

		double done = since / (double) ROCK_CAUGHT;
		return Math.sin(done * ROCKS_CAUGHT * 2 * Math.PI) * TILT * (1.0 - SETTLE * done);
	}

	/** @return how far an emptied jar has tipped some ticks after the creature got out, then its bounce */
	private static double topple(int after)
	{
		if (after < TOPPLE_TICKS)
		{
			double done = after / (double) TOPPLE_TICKS;
			return Math.PI / 2 * done * done;
		}

		double bounce = (after - TOPPLE_TICKS) / (double) BOUNCE_TICKS;
		if (bounce >= 1)
			return Math.PI / 2;

		return Math.PI / 2 - BOUNCE * Math.sin(Math.PI * bounce) * (1 - bounce);
	}

	/**
	 * Gives how far a jar the creature got out of has rolled on its side: it starts once the jar is down and slows to
	 * a stop.
	 *
	 * @param outcome what the throw led to
	 * @param since client ticks since the landing
	 * @param seed picks which way this jar rolls
	 * @return the roll in radians about the jar's own axis, positive toward the camera; 0 for any other result
	 */
	static double roll(CatchOutcome outcome, int since, long seed)
	{
		int after = since - OUT - TOPPLE_TICKS;
		if (outcome != CatchOutcome.FLED || after <= 0)
			return 0.0;

		double done = Math.min(1.0, after / (double) ROLL_TICKS);
		return rollWay(seed) * rollReach(seed) * ROLL * (1 - (1 - done) * (1 - done));
	}

	/**
	 * Tells whether the jar is drawn opened, with no cork and nothing in it: once the creature has got out and run.
	 *
	 * @param outcome what the throw led to
	 * @param since client ticks since the landing
	 * @return whether the jar is empty
	 */
	static boolean opened(CatchOutcome outcome, int since)
	{
		return outcome == CatchOutcome.FLED && since >= OUT;
	}

	/**
	 * Tells how far along the pop of the cork is, as the creature gets out of the jar and runs.
	 *
	 * @param outcome what the throw led to
	 * @param since client ticks since the landing
	 * @return from 0 as the cork pops to 1 once it has settled, or -1 when no cork is popping
	 */
	static double pop(CatchOutcome outcome, int since)
	{
		if (outcome != CatchOutcome.FLED || since < OUT || since >= OUT + POP_TICKS)
			return -1.0;

		return (since - OUT) / (double) POP_TICKS;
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
	 * @return client ticks after the creature is all the way in the jar, from 0 to {@link #CRACK_LATEST}
	 */
	static int crackFrom(long seed)
	{
		Random random = draw(seed);
		random.nextInt(SHAKES_MOST - SHAKES + 1);
		return random.nextInt(CRACK_LATEST + 1);
	}

	/** @return which way an emptied jar tips, 1 to the camera's right or -1 to its left */
	static int side(long seed)
	{
		Random random = draw(seed);
		random.nextInt(SHAKES_MOST - SHAKES + 1);
		random.nextInt(CRACK_LATEST + 1);
		return random.nextBoolean() ? 1 : -1;
	}

	/** @return which way an emptied jar rolls, 1 toward the camera or -1 away from it */
	private static int rollWay(long seed)
	{
		Random random = draw(seed);
		random.nextInt(SHAKES_MOST - SHAKES + 1);
		random.nextInt(CRACK_LATEST + 1);
		random.nextBoolean();
		return random.nextBoolean() ? 1 : -1;
	}

	/** @return how far this emptied jar rolls, against {@link #ROLL}: from a short roll to a long one */
	static double rollReach(long seed)
	{
		Random random = draw(seed);
		random.nextInt(SHAKES_MOST - SHAKES + 1);
		random.nextInt(CRACK_LATEST + 1);
		random.nextBoolean();
		random.nextBoolean();
		return ROLL_LEAST + (ROLL_MOST - ROLL_LEAST) * random.nextDouble();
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
			return since < OUT ? 1.0 : 0.0;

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
	 * this break picks once the creature is in; the jar still breaks as the creature pops back out.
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
		int first = ROCK_CAUGHT + from;
		if (outcome != CatchOutcome.BROKE_FREE || since < first || since >= OUT)
			return -1.0;

		return (since - first) / (double) (OUT - first);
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
		if (outcome != CatchOutcome.BROKE_FREE || since < OUT || since >= OUT + SHATTER_TICKS)
			return -1.0;

		return (since - OUT) / (double) SHATTER_TICKS;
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
