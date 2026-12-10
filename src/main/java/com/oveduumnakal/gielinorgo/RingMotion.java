/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

/**
 * How the jar toggle rings for a new player, like a phone with an incoming call: in short bursts it rocks side to side
 * while curved ring arcs pulse out on both sides, then it rests. With "Window animations" on Reduced the jar keeps
 * still and the arcs show without pulsing; with Off nothing rings.
 */
final class RingMotion
{
	/** One burst and the rest after it. */
	static final long PERIOD_MS = 2_400;

	/** How long one burst of ringing lasts, from the start of each period. */
	static final long BURST_MS = 900;

	/** How many times the jar rocks to each side in one burst. */
	static final int WOBBLES = 6;

	/** How far the jar tips to each side at most, in degrees. */
	static final double MAX_DEGREES = 14.0;

	/** How strongly the arcs show on Reduced, where they do not pulse. */
	static final double STILL_STRENGTH = 0.8;

	/** How far behind the inner arc the outer arc lights up, as a share of a burst. */
	static final double OUTER_LAG = 0.15;

	private RingMotion()
	{
	}

	/**
	 * Where in its period the ringing is.
	 *
	 * @param sinceMs time since the ringing started, in milliseconds
	 * @return the time into the current period, from 0 to just under {@link #PERIOD_MS}; 0 before the start
	 */
	private static long inPeriod(long sinceMs)
	{
		return sinceMs < 0 ? 0 : Math.floorMod(sinceMs, PERIOD_MS);
	}

	/**
	 * The jar's tilt at a moment of the ringing. It rocks during each burst, strongest in the middle of it, and is
	 * level during the rest.
	 *
	 * @param mode the "Window animations" setting
	 * @param sinceMs time since the ringing started, in milliseconds
	 * @return the tilt in radians, positive clockwise; 0 unless the setting is Full and a burst is on
	 */
	static double angle(MotionMode mode, long sinceMs)
	{
		if (!mode.moves())
			return 0.0;

		long t = inPeriod(sinceMs);
		if (t >= BURST_MS)
			return 0.0;

		double share = (double) t / BURST_MS;
		double envelope = Math.sin(Math.PI * share);
		return Math.toRadians(MAX_DEGREES) * envelope * Math.sin(2.0 * Math.PI * WOBBLES * share);
	}

	/**
	 * How strongly a ring arc shows at a moment of the ringing. During a burst an arc fades in and out once; the outer
	 * arc lags behind the inner one, so the ring seems to spread outward.
	 *
	 * @param mode the "Window animations" setting
	 * @param sinceMs time since the ringing started, in milliseconds
	 * @param outer true for the outer arc, false for the inner one
	 * @return from 0 (hidden) to 1 (full); {@link #STILL_STRENGTH} at all times on Reduced, 0 on Off
	 */
	static double arcStrength(MotionMode mode, long sinceMs, boolean outer)
	{
		if (mode == MotionMode.OFF)
			return 0.0;

		if (!mode.loops())
			return STILL_STRENGTH;

		double share = (double) inPeriod(sinceMs) / BURST_MS - (outer ? OUTER_LAG : 0.0);
		if (share <= 0.0 || share >= 1.0)
			return 0.0;

		return Math.sin(Math.PI * share);
	}
}
