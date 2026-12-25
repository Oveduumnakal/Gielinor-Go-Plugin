/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

/**
 * What the creature that a jar was thrown at does on the player's screen, counted in client ticks (20 ms each)
 * from the throw. When the jar lands the creature flinches; after that it shrinks into the jar, as if caught. A caught
 * creature stays in. One that gets away stays in a moment, then pops back out: one that breaks free turns to the
 * player and attacks, and one that flees turns away, stands a moment as if startled, then dashes four tiles, speeding
 * up, and fades out at the end of its run. In a Tessellation look the creature's own triangles carry the scene instead:
 * it breaks into shards that stream into the jar, one that gets away rebuilds from the jar outward, and one that flees
 * unbuilds from the head down at the end of its run ({@link #shardSize}). Holds no RuneLite types, so the whole timing
 * can be tested without a client.
 */
final class TargetScript
{
	/** The client tick at which the creature flinches: the moment the jar lands. */
	static final int LAND = CatchScene.LAND_TICK;

	/** Client ticks between the landing and the second act: the shrink, the turn to the player or the run. */
	static final int ACT_DELAY = 20;

	/** The client tick at which the second act starts. */
	static final int ACT_TICK = LAND + ACT_DELAY;

	/** Client ticks a caught creature takes to shrink from full size to nothing. */
	static final int SHRINK_TICKS = 25;

	/** The client tick at which a caught creature has shrunk to nothing and the plain vanish takes over. */
	static final int CAUGHT_END = ACT_TICK + SHRINK_TICKS;

	/** How far a fleeing creature runs, in tiles. */
	static final double RUN_TILES = 4.0;

	/** Client ticks a creature that gets away stays in the jar, shrunk to nothing, before it pops back out. */
	static final int HELD_TICKS = 25;

	/** The client tick at which a creature that gets away pops back out of the jar. */
	static final int OUT_TICK = CAUGHT_END + HELD_TICKS;

	/** Client ticks a creature that gets away takes to grow back to full size as it pops out. */
	static final int POP_OUT_TICKS = 6;

	/** The client tick at which a creature that broke free, grown back, attacks. */
	static final int ATTACK_TICK = OUT_TICK + POP_OUT_TICKS;

	/** Client ticks from the attack of a creature that broke free until it is the real monster again. */
	static final int ATTACK_TICKS = 40;

	/** The client tick at which a creature that broke free is the real monster again. */
	static final int BROKE_FREE_END = ATTACK_TICK + ATTACK_TICKS;

	/** Client ticks a fleeing creature stands startled, turned away, once it is out, before it dashes off. */
	static final int STARTLE_TICKS = 6;

	/** The client tick at which a fleeing creature starts to run. */
	static final int DASH_TICK = OUT_TICK + POP_OUT_TICKS + STARTLE_TICKS;

	/** Client ticks a fleeing creature runs before it is gone. */
	static final int RUN_TICKS = 50;

	/** The client tick at which a fleeing creature has faded out and the real monster starts to fade in. */
	static final int FLED_END = DASH_TICK + RUN_TICKS;

	/** How far along its run a fleeing creature starts to fade, from 0 to 1: it is seen running before it goes. */
	static final double FADE_FROM = 0.6;

	/**
	 * In a Tessellation look, client ticks the shards take to stream into the jar: half as long again as the shrink, so
	 * the shards can be seen.
	 */
	static final int STREAM_TICKS = (int) Math.round(SHRINK_TICKS * 1.5);

	/**
	 * In a Tessellation look, the client tick at which the creature breaks into shards that stream into the jar, in
	 * place of the shrink: early enough that the last shard is in when the shrink would have ended
	 * ({@link #CAUGHT_END}).
	 */
	static final int STREAM_TICK = CAUGHT_END - STREAM_TICKS;

	/**
	 * In a Tessellation look, client ticks a creature that gets away takes to rebuild itself from the jar outward, in
	 * place of the pop: it overlaps the start of the attack or the run.
	 */
	static final int REBUILD_TICKS = 30;

	/**
	 * In a Tessellation look, client ticks a fleeing creature takes to unbuild: half as long again as the fade, so the
	 * shards can be seen.
	 */
	static final int UNBUILD_TICKS = (int) Math.round(RUN_TICKS * (1.0 - FADE_FROM) * 1.5);

	/**
	 * In a Tessellation look, the client tick at which a fleeing creature starts to unbuild from the head down, in
	 * place of the fade: early enough that it is gone at the end of its run ({@link #FLED_END}).
	 */
	static final int UNBUILD_TICK = FLED_END - UNBUILD_TICKS;

	/** How much of a fleeing creature's run is at a steady pace; the rest is the speeding up. */
	private static final double STEADY = 0.35;

	/** The act that starts on a tick. */
	enum Step
	{
		/** Nothing new starts. */
		NONE,
		/** The creature flinches. */
		HIT,
		/** The creature plays its attack. */
		ATTACK
	}

	/** The way a creature turns when its second act starts. */
	enum Turn
	{
		/** It keeps its facing. */
		NONE,
		/** It faces the player. */
		TO_PLAYER,
		/** It faces away from the player. */
		AWAY
	}

	private TargetScript()
	{
	}

	/**
	 * Gives the tick at which the script is over.
	 *
	 * @param outcome what the throw led to
	 * @return the client tick, or 0 for a result that never touches the creature
	 */
	static int end(CatchOutcome outcome)
	{
		switch (outcome)
		{
			case CAUGHT:
				return CAUGHT_END;
			case BROKE_FREE:
				return BROKE_FREE_END;
			case FLED:
				return FLED_END;
			default:
				return 0;
		}
	}

	/**
	 * Tells whether the real monster is out of sight because the script is acting in its place.
	 *
	 * @param outcome what the throw led to
	 * @param age client ticks since the throw
	 * @return true from the landing until the script is over
	 */
	static boolean hidden(CatchOutcome outcome, int age)
	{
		return age >= LAND && age < end(outcome);
	}

	/**
	 * Tells whether the script is over.
	 *
	 * @param outcome what the throw led to
	 * @param age client ticks since the throw
	 * @return whether the copy is gone and the plain vanish or the real monster takes over
	 */
	static boolean done(CatchOutcome outcome, int age)
	{
		return age >= end(outcome);
	}

	/**
	 * Tells whether the copy of the creature is drawn.
	 *
	 * @param outcome what the throw led to
	 * @param age client ticks since the throw
	 * @return whether the script is running and the copy has any size and opacity left
	 */
	static boolean copyShown(CatchOutcome outcome, int age)
	{
		return hidden(outcome, age) && size(outcome, age) > 0 && opacity(outcome, age) > 0;
	}

	/**
	 * Tells which act starts on a tick.
	 *
	 * @param outcome what the throw led to
	 * @param age client ticks since the throw
	 * @return the flinch at the landing, the attack of a creature that breaks free when its turn comes, else none
	 */
	static Step stepAt(CatchOutcome outcome, int age)
	{
		if (end(outcome) == 0)
			return Step.NONE;

		if (age == LAND)
			return Step.HIT;

		return age == ATTACK_TICK && outcome == CatchOutcome.BROKE_FREE ? Step.ATTACK : Step.NONE;
	}

	/**
	 * Gives the tick at which the creature turns, and a lying one gets up: as it pops back out of the jar.
	 *
	 * @param outcome what the throw led to
	 * @return the client tick
	 */
	static int turnTick(CatchOutcome outcome)
	{
		return OUT_TICK;
	}

	/**
	 * Tells how the creature turns when its second act starts.
	 *
	 * @param outcome what the throw led to
	 * @return the turn
	 */
	static Turn turnOf(CatchOutcome outcome)
	{
		switch (outcome)
		{
			case BROKE_FREE:
				return Turn.TO_PLAYER;
			case FLED:
				return Turn.AWAY;
			default:
				return Turn.NONE;
		}
	}

	/**
	 * Gives how big the copy is.
	 *
	 * @param outcome what the throw led to
	 * @param age client ticks since the throw
	 * @return 1 for full size down to 0 for nothing: every creature shrinks into the jar, and one that gets away grows
	 *     back as it pops out
	 */
	static double size(CatchOutcome outcome, int age)
	{
		boolean away = outcome == CatchOutcome.FLED || outcome == CatchOutcome.BROKE_FREE;
		if (away && age >= OUT_TICK)
		{
			double grown = progress(age, OUT_TICK, OUT_TICK + POP_OUT_TICKS);
			return 1.0 - (1.0 - grown) * (1.0 - grown);
		}

		if (outcome != CatchOutcome.CAUGHT && !away)
			return 1.0;

		return 1.0 - progress(age, ACT_TICK, CAUGHT_END);
	}

	/**
	 * Gives how solid the copy is.
	 *
	 * @param outcome what the throw led to
	 * @param age client ticks since the throw
	 * @return 1 for solid down to 0 for unseen; only a fleeing creature fades, over the end of its run
	 */
	static double opacity(CatchOutcome outcome, int age)
	{
		if (outcome != CatchOutcome.FLED)
			return 1.0;

		double run = progress(age, DASH_TICK, FLED_END);
		return 1.0 - Math.max(0.0, (run - FADE_FROM) / (1.0 - FADE_FROM));
	}

	/**
	 * Gives how far the copy has run.
	 *
	 * @param outcome what the throw led to
	 * @param age client ticks since the throw
	 * @return the distance in tiles, from 0 up to {@link #RUN_TILES}: none while it stands startled, then faster and
	 *     faster; only a fleeing creature runs
	 */
	static double runTiles(CatchOutcome outcome, int age)
	{
		if (outcome != CatchOutcome.FLED)
			return 0.0;

		double run = progress(age, DASH_TICK, FLED_END);
		return RUN_TILES * (STEADY * run + (1.0 - STEADY) * run * run);
	}

	/**
	 * Gives how big the copy is in a Tessellation look, where the shards carry the scene. It keeps its size; it is out
	 * of sight while its shards stream into the jar and while it is in it, and one that gets away is whole again as it
	 * starts to rebuild ({@link #REBUILD_TICKS}).
	 *
	 * @param outcome what the throw led to
	 * @param age client ticks since the throw
	 * @return 1 while the body is shown, 0 while it is not
	 */
	static double shardSize(CatchOutcome outcome, int age)
	{
		if (end(outcome) == 0 || age < STREAM_TICK)
			return 1.0;

		boolean away = outcome == CatchOutcome.FLED || outcome == CatchOutcome.BROKE_FREE;
		return away && age >= OUT_TICK ? 1.0 : 0.0;
	}

	/**
	 * Tells how far the shards have streamed into the jar in a Tessellation look.
	 *
	 * @param outcome what the throw led to
	 * @param age client ticks since the throw
	 * @return from 0 as they set off to 1 once all are in, or -1 when no stream plays at that moment
	 */
	static double stream(CatchOutcome outcome, int age)
	{
		if (end(outcome) == 0 || age < STREAM_TICK || age >= STREAM_TICK + STREAM_TICKS)
			return -1.0;

		return progress(age, STREAM_TICK, STREAM_TICK + STREAM_TICKS);
	}

	/**
	 * Tells whether a creature that gets away starts to rebuild from the jar on a tick, in a Tessellation look.
	 *
	 * @param outcome what the throw led to
	 * @param age client ticks since the throw
	 * @return true as it comes back out of the jar
	 */
	static boolean rebuildsAt(CatchOutcome outcome, int age)
	{
		return (outcome == CatchOutcome.FLED || outcome == CatchOutcome.BROKE_FREE) && age == OUT_TICK;
	}

	/**
	 * Tells whether a fleeing creature starts to unbuild from the head down on a tick, in a Tessellation look.
	 *
	 * @param outcome what the throw led to
	 * @param age client ticks since the throw
	 * @return true where its fade would start
	 */
	static boolean unbuildsAt(CatchOutcome outcome, int age)
	{
		return outcome == CatchOutcome.FLED && age == UNBUILD_TICK;
	}

	private static double progress(int age, int from, int to)
	{
		return Math.max(0.0, Math.min(1.0, (age - from) / (double) (to - from)));
	}
}
