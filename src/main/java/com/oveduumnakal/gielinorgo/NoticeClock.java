/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

/**
 * The timing of the pop-up notice: it pops in, holds, then fades. In {@link MotionMode#FULL} it pops in over 150 ms
 * (scale 0.8 to 1 with an overshoot), holds 2 s and fades over 400 ms. {@link MotionMode#REDUCED} fades in over the
 * same 150 ms with no scale, then holds and fades the same. {@link MotionMode#OFF} shows it at full strength for 2 s
 * and removes it, with no motion. The caller passes the time since the notice appeared. Holds no RuneLite types.
 */
final class NoticeClock
{
	/** The width of a typical notice, in pixels. */
	private static final double TYPICAL_WIDTH = 240;

	/**
	 * How long a typical notice takes to build up. It is the notice's own time, apart from the window's build times
	 * in {@link UiReveal}, so that tuning those leaves the notices as they are.
	 */
	private static final long TYPICAL_BUILD_MS = 397;

	private NoticeClock()
	{
	}

	/** How the notice looks at one moment. */
	static final class Frame
	{
		/** How large to draw the notice, 1 for plain. */
		final double scale;

		/** How solid to draw it, from 0 to 1. */
		final double alpha;

		/** Whether it is still on screen. */
		final boolean visible;

		/** How far it has built up, from 0 to 1; 1 unless it builds up instead of popping and fading. */
		final double built;

		Frame(double scale, double alpha, boolean visible)
		{
			this(scale, alpha, visible, 1.0);
		}

		Frame(double scale, double alpha, boolean visible, double built)
		{
			this.scale = scale;
			this.alpha = alpha;
			this.visible = visible;
			this.built = built;
		}
	}

	/**
	 * Gives the look of a notice that builds up instead of popping and fading (Tessellation and Sketch): it builds up
	 * from its middle, holds, and folds back into its middle over the time it would have faded. It is on screen as
	 * long.
	 *
	 * @param mode the motion mode; the notice only builds up in {@link MotionMode#FULL}
	 * @param elapsedMs the time since the notice appeared
	 * @param buildMs how long it takes to build up, from {@link #buildMs}
	 * @return the frame; the same as {@link #at(MotionMode, long)} when it does not build up
	 */
	static Frame at(MotionMode mode, long elapsedMs, long buildMs)
	{
		if (!mode.moves() || buildMs <= 0)
			return at(mode, elapsedMs);

		long total = totalMs(mode);
		if (elapsedMs < 0 || elapsedMs >= total)
			return new Frame(1.0, 0.0, false);

		long foldStart = total - WindowTimes.NOTICE_FADE;
		if (elapsedMs >= foldStart)
			return new Frame(1.0, 1.0, true, 1.0 - (double) (elapsedMs - foldStart) / WindowTimes.NOTICE_FADE);

		return new Frame(1.0, 1.0, true, Math.min(1.0, (double) elapsedMs / buildMs));
	}

	/**
	 * Gives how long a notice takes to build up in Tessellation and Sketch. The time follows its width, so the shards
	 * spread at the same speed over every notice and a long one takes clearly longer than a short one (#570). Timed by
	 * {@link WindowAnimation#buildMs} as other parts are, all notices would take nearly the same time.
	 *
	 * @param width the notice's width in pixels, without its shadow
	 * @return the time in milliseconds
	 */
	static long buildMs(double width)
	{
		return Math.round(TYPICAL_BUILD_MS * Math.max(0.0, width) / TYPICAL_WIDTH);
	}

	/**
	 * Gives how long the notice is on screen in a mode.
	 *
	 * @param mode the motion mode
	 * @return the time in milliseconds: pop, hold and fade, or only the hold when the mode does not fade
	 */
	static long totalMs(MotionMode mode)
	{
		return mode.fades() ? WindowTimes.NOTICE_POP + WindowTimes.NOTICE_HOLD + WindowTimes.NOTICE_FADE
			: WindowTimes.NOTICE_HOLD;
	}

	/**
	 * Gives the look of the notice some time after it appeared.
	 *
	 * @param mode the motion mode
	 * @param elapsedMs the time since the notice appeared
	 * @return the scale and opacity to draw at, and whether it is still shown
	 */
	static Frame at(MotionMode mode, long elapsedMs)
	{
		if (elapsedMs < 0 || elapsedMs >= totalMs(mode))
			return new Frame(1.0, 0.0, false);

		if (!mode.fades())
			return new Frame(1.0, 1.0, true);

		long pop = WindowTimes.NOTICE_POP;
		if (elapsedMs < pop)
			return popIn(mode, (double) elapsedMs / pop);

		long fadeStart = pop + WindowTimes.NOTICE_HOLD;
		if (elapsedMs < fadeStart)
			return new Frame(1.0, 1.0, true);

		double t = (double) (elapsedMs - fadeStart) / WindowTimes.NOTICE_FADE;
		return new Frame(1.0, 1.0 - Easing.LINEAR.apply(t), true);
	}

	private static Frame popIn(MotionMode mode, double t)
	{
		double alpha = Easing.OUT_CUBIC.apply(t);
		if (!mode.moves())
			return new Frame(1.0, alpha, true);

		double grow = WindowTimes.NOTICE_FROM_SCALE + (1.0 - WindowTimes.NOTICE_FROM_SCALE) * Easing.OUT_BACK.apply(t);
		return new Frame(grow, alpha, true);
	}
}
