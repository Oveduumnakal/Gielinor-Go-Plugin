/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import java.awt.geom.Point2D;

/**
 * How far one action bubble has come on its way out or back, for the Tessellation looks, where its shards fly over one
 * by one ({@link BubbleShards}) instead of the whole bubble growing along its path. Immutable. Holds no RuneLite types.
 */
final class BubbleFlight
{
	private final Point2D origin;
	private final Point2D rest;
	private final double bend;
	private final double built;
	private final ShardPattern pattern;

	private BubbleFlight(Point2D origin, Point2D rest, double bend, double built, ShardPattern pattern)
	{
		this.origin = origin;
		this.rest = rest;
		this.bend = bend;
		this.built = built;
		this.pattern = pattern;
	}

	/**
	 * Gives a bubble's flight now.
	 *
	 * @param origin where the bubble comes from
	 * @param rest where it comes to rest
	 * @param bend the path's sideways bend, as for {@link BubbleMotion#position}
	 * @param tween the tween of the bubble's progress
	 * @param now the time
	 * @param mode the motion mode
	 * @return the flight, or null when the bubble is out or things may not move, so it is painted whole
	 */
	static BubbleFlight of(Point2D origin, Point2D rest, double bend, Tween tween, long now, MotionMode mode)
	{
		return of(origin, rest, bend, tween, now, mode, ShardPattern.TRIANGLES);
	}

	/**
	 * Gives a bubble's flight now, in a pattern. It is to stay the same from the bubble's way out to the end of its way
	 * back.
	 *
	 * @param origin where the bubble comes from
	 * @param rest where it comes to rest
	 * @param bend the path's sideways bend, as for {@link BubbleMotion#position}
	 * @param tween the tween of the bubble's progress
	 * @param now the time
	 * @param mode the motion mode
	 * @param pattern the pattern its shards are cut in
	 * @return the flight, or null when the bubble is out or things may not move, so it is painted whole
	 */
	static BubbleFlight of(Point2D origin, Point2D rest, double bend, Tween tween, long now, MotionMode mode,
		ShardPattern pattern)
	{
		double built = tween.steady(now);
		return !mode.moves() || built >= 1.0 ? null
			: new BubbleFlight(origin, rest, bend, Math.max(0.0, built), pattern);
	}

	/** @return where the bubble comes from */
	Point2D origin()
	{
		return origin;
	}

	/** @return where it comes to rest */
	Point2D rest()
	{
		return rest;
	}

	/** @return how much of it has come over, from 0 to 1, in even time */
	double built()
	{
		return built;
	}

	/** @return the pattern its shards are cut in */
	ShardPattern pattern()
	{
		return pattern;
	}

	/**
	 * Gives where something is on the way over.
	 *
	 * @param t how far along the path, from 0 at the origin to 1 at rest
	 * @return the point
	 */
	Point2D.Double at(double t)
	{
		return BubbleMotion.position(origin, rest, bend, t, MotionMode.FULL);
	}
}
