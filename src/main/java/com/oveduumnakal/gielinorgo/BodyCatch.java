/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

/**
 * What the body of a wild creature does when a jar is thrown at it, counted in client ticks (20 ms each) from the
 * throw. It reuses the timing of {@link TargetScript}, with two differences that come from the body possibly lying
 * knocked out: a lying creature does not get up to flinch (it stays down until its second act), and one that breaks
 * free or flees gets up first. A caught creature shrinks to nothing and its body is removed; one that flees fades out
 * and its body is removed; one that breaks free attacks and then stands again. A jar thrown far lands later, and the
 * whole scene waits for it. In a Shard look the creature breaks into shards that stream into the jar instead of
 * shrinking, rebuilds from the jar instead of popping out, and unbuilds instead of fading ({@link TargetScript}).
 * Holds no RuneLite types, so it can be tested tick by tick.
 */
final class BodyCatch
{
	private final CatchOutcome outcome;
	private final boolean lying;
	private final boolean staysDown;
	private final int delay;
	private final boolean shard;
	private int age;

	/**
	 * Starts the scene at the throw.
	 *
	 * @param outcome what the throw led to
	 * @param lying whether the body lies knocked out at the throw
	 */
	BodyCatch(CatchOutcome outcome, boolean lying)
	{
		this(outcome, lying, false);
	}

	/**
	 * @param outcome what the throw led to
	 * @param lying whether the body lay when the jar landed
	 * @param beaten whether the creature was beaten in battle, so it does not get up when it breaks free
	 */
	BodyCatch(CatchOutcome outcome, boolean lying, boolean beaten)
	{
		this(outcome, lying, beaten, 0);
	}

	/**
	 * @param outcome what the throw led to
	 * @param lying whether the body lay when the jar was thrown
	 * @param beaten whether the creature was beaten in battle, so it does not get up when it breaks free
	 * @param delay client ticks this jar lands later than a short throw
	 */
	BodyCatch(CatchOutcome outcome, boolean lying, boolean beaten, int delay)
	{
		this(outcome, lying, beaten, delay, false);
	}

	/**
	 * @param outcome what the throw led to
	 * @param lying whether the body lay when the jar was thrown
	 * @param beaten whether the creature was beaten in battle, so it does not get up when it breaks free
	 * @param delay client ticks this jar lands later than a short throw
	 * @param shard whether a Shard look is chosen, so the creature's own triangles carry the scene
	 */
	BodyCatch(CatchOutcome outcome, boolean lying, boolean beaten, int delay, boolean shard)
	{
		this.delay = delay;
		this.outcome = outcome;
		this.lying = lying;
		this.staysDown = beaten && outcome == CatchOutcome.BROKE_FREE;
		this.shard = shard;
	}

	/**
	 * Tells whether a result is played on the body at all.
	 *
	 * @param outcome what the throw led to
	 * @return false for a result that throws nothing
	 */
	static boolean plays(CatchOutcome outcome)
	{
		return TargetScript.end(outcome) != 0;
	}

	/**
	 * Tells whether the creature is gone for good when the scene ends: a caught creature has shrunk away and one
	 * that fled has run off. One that broke free is still there.
	 *
	 * @param outcome what the throw led to
	 * @return whether the body is removed at the end of the scene
	 */
	static boolean leavesHidden(CatchOutcome outcome)
	{
		return outcome == CatchOutcome.CAUGHT || outcome == CatchOutcome.FLED;
	}

	/** Moves the scene on by one client tick. */
	void tick()
	{
		age++;
	}

	/** @return client ticks since the throw */
	int age()
	{
		return age;
	}

	/** @return what the throw led to */
	CatchOutcome outcome()
	{
		return outcome;
	}

	/** @return whether the body lay knocked out at the throw */
	boolean startedLying()
	{
		return lying;
	}

	/**
	 * Tells which act starts on this tick. A lying creature does not flinch.
	 *
	 * @return the flinch at the landing for a standing creature, the attack of one that breaks free, else none
	 */
	TargetScript.Step step()
	{
		TargetScript.Step step = TargetScript.stepAt(outcome, scriptAge());
		if (staysDown)
			return TargetScript.Step.NONE;

		return step == TargetScript.Step.HIT && lying ? TargetScript.Step.NONE : step;
	}

	/**
	 * Tells whether a lying body gets up on this tick.
	 *
	 * @return true when it turns, it was lying and it breaks free or flees: as its second act starts when it breaks
	 *     free, as it pops back out of the jar when it flees
	 */
	boolean getsUp()
	{
		return lying && !staysDown && scriptAge() == TargetScript.turnTick(outcome)
			&& TargetScript.turnOf(outcome) != TargetScript.Turn.NONE;
	}

	/** @return how the body turns on this tick, or none: see {@link TargetScript#turnTick} */
	TargetScript.Turn turn()
	{
		return scriptAge() == TargetScript.turnTick(outcome) && !staysDown
			? TargetScript.turnOf(outcome)
			: TargetScript.Turn.NONE;
	}

	/** @return whether the creature's own triangles carry the scene, as a Shard look has them do */
	boolean shard()
	{
		return shard;
	}

	/**
	 * @return how big the body is drawn, from 1 down to 0: a caught or fleeing creature shrinks into the jar. In a
	 *     Shard look the body keeps its size and is out of sight while its shards stream in and while it is in the
	 *     jar; a beaten creature that stays down still pops back out, as it cannot rebuild lying
	 */
	double size()
	{
		if (!shard)
			return TargetScript.size(outcome, scriptAge());

		if (staysDown && scriptAge() >= TargetScript.OUT_TICK)
			return TargetScript.size(outcome, scriptAge());

		return TargetScript.shardSize(outcome, scriptAge());
	}

	/** @return how solid the body is, from 1 down to 0; only a fleeing creature fades, and not in a Shard look */
	double opacity()
	{
		return shard ? 1.0 : TargetScript.opacity(outcome, scriptAge());
	}

	/**
	 * @return in a Shard look, how far the shards have streamed into the jar, from 0 as they set off to 1 once all are
	 *     in; -1 when no stream plays now
	 */
	double stream()
	{
		return shard ? TargetScript.stream(outcome, scriptAge()) : -1.0;
	}

	/** @return true on the tick the shards set off for the jar, in a Shard look: the body is copied for them then */
	boolean streams()
	{
		return shard && scriptAge() == TargetScript.STREAM_TICK;
	}

	/**
	 * @return true on the tick a creature that gets away starts to rebuild from the jar, in a Shard look; never for a
	 *     beaten one that stays down
	 */
	boolean rebuilds()
	{
		return shard && !staysDown && TargetScript.rebuildsAt(outcome, scriptAge());
	}

	/** @return true on the tick a fleeing creature starts to unbuild from the head down, in a Shard look */
	boolean unbuilds()
	{
		return shard && TargetScript.unbuildsAt(outcome, scriptAge());
	}

	/** @return how far the body has run, in tiles; only a fleeing creature runs */
	double runTiles()
	{
		return TargetScript.runTiles(outcome, scriptAge());
	}

	/**
	 * Tells whether the body must be removed now, because it is already gone: a caught creature has shrunk to
	 * nothing, a fled one has faded out.
	 *
	 * @return true from the end of the script for a caught or a fled creature
	 */
	boolean removesBody()
	{
		return leavesHidden(outcome) && scriptAge() >= TargetScript.end(outcome);
	}

	/**
	 * Tells whether the stage starts its normal fade back to the real monster on this tick.
	 *
	 * @return true on the tick a creature that broke free is done
	 */
	boolean standsAgain()
	{
		return outcome == CatchOutcome.BROKE_FREE && scriptAge() == TargetScript.end(outcome);
	}

	/** @return the age {@link TargetScript} is asked about, which counts as if the throw were short */
	private int scriptAge()
	{
		return age - delay;
	}
}
