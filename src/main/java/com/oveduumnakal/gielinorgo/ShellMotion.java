/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

/**
 * The motion of the window shell: opening, closing and the locked shake. Each is a function of the motion mode and the
 * time since it started, so tests need no clock. Full motion scales (0.94 to 1) and fades, Reduced only fades over
 * 80 ms, and Off is instant. Holds no RuneLite types.
 */
final class ShellMotion
{
	/** How long a built-up window takes to fold away, as a share of the time it took to build. */
	static final double FOLD_SHARE = 0.65;

	private ShellMotion()
	{
	}

	/** What the shell is doing. */
	enum Phase
	{
		/** Opening. */
		OPEN,

		/** Closing because the player closed it. */
		CLOSE,

		/** Closing because of combat or a battle: a quick fade with no scale. */
		COMBAT_CLOSE
	}

	/** How the shell looks at one moment. */
	static final class Frame
	{
		/** How large to draw the window, 1 for plain. */
		final double scale;

		/** How solid to draw the window, from 0 to 1. */
		final double alpha;

		/** Whether the motion is over: an open window rests at alpha 1, a closed one is gone. */
		final boolean done;

		/** How far the window has built up, from 0 to 1; 1 unless it builds up instead of fading. */
		final double built;

		Frame(double scale, double alpha, boolean done)
		{
			this(scale, alpha, done, 1.0);
		}

		Frame(double scale, double alpha, boolean done, double built)
		{
			this.scale = scale;
			this.alpha = alpha;
			this.done = done;
			this.built = built;
		}
	}

	/**
	 * Gives the look of a shell that builds up instead of fading (Tessellation and Sketch): it grows from its source
	 * while opening and folds back into it while closing, at full size and opacity. Closing takes {@link #FOLD_SHARE}
	 * of the build time and starts {@link UiReveal#HEAD_START} of the way in. A combat close still fades.
	 *
	 * @param mode the motion mode; the shell only builds up in {@link MotionMode#FULL}
	 * @param phase what the shell is doing
	 * @param elapsedMs the time since the phase started
	 * @param buildMs how long the build takes, from {@link WindowAnimation#buildMs}
	 * @return the frame; the same as {@link #frame} when the shell does not build up
	 */
	static Frame built(MotionMode mode, Phase phase, long elapsedMs, long buildMs)
	{
		if (!mode.moves() || phase == Phase.COMBAT_CLOSE || buildMs <= 0)
			return frame(mode, phase, elapsedMs);

		boolean opening = phase == Phase.OPEN;
		long total = opening ? buildMs : Math.round(FOLD_SHARE * buildMs);
		boolean done = elapsedMs >= total;
		double t = Math.max(0.0, Math.min(1.0, (double) elapsedMs / total));
		double built = opening ? t : (1.0 - UiReveal.HEAD_START) * (1.0 - t);
		double rest = opening ? 1.0 : 0.0;
		return new Frame(1.0, done ? rest : 1.0, done, built);
	}

	/**
	 * Gives how far into a built-up phase the window shows as much as it does now, so that a build or a fold that is
	 * interrupted carries on from there instead of starting over.
	 *
	 * @param next the phase that takes over, {@link Phase#OPEN} or {@link Phase#CLOSE}
	 * @param built how far the window is built up now, from 0 to 1
	 * @param buildMs how long the build takes
	 * @return the time already spent in the phase, in milliseconds; 0 for a fold from a window built further than a
	 *     fold starts
	 */
	static long resumeMs(Phase next, double built, long buildMs)
	{
		if (next == Phase.OPEN)
			return Math.round(built * buildMs);

		double left = Math.min(1.0, built / (1.0 - UiReveal.HEAD_START));
		return Math.round((1.0 - left) * Math.round(FOLD_SHARE * buildMs));
	}

	/**
	 * Gives how long a phase lasts in a mode.
	 *
	 * @param mode the motion mode
	 * @param phase what the shell is doing
	 * @return the time in milliseconds; 0 in {@link MotionMode#OFF}
	 */
	static long durationMs(MotionMode mode, Phase phase)
	{
		long full = phase == Phase.OPEN ? WindowTimes.OPEN
			: phase == Phase.CLOSE ? WindowTimes.CLOSE : WindowTimes.COMBAT_CLOSE;
		return mode.fadeMs(full);
	}

	/**
	 * Gives the look of the shell some time after a phase started.
	 *
	 * @param mode the motion mode
	 * @param phase what the shell is doing
	 * @param elapsedMs the time since the phase started
	 * @return the scale and opacity to draw at, and whether the motion is over
	 */
	static Frame frame(MotionMode mode, Phase phase, long elapsedMs)
	{
		long total = durationMs(mode, phase);
		boolean done = elapsedMs >= total;
		double t = total <= 0 ? 1.0 : Math.max(0.0, Math.min(1.0, (double) elapsedMs / total));
		boolean opening = phase == Phase.OPEN;
		boolean scales = mode.moves() && phase != Phase.COMBAT_CLOSE;
		double eased = Easing.OUT_CUBIC.apply(t);
		double alpha = opening ? eased : 1.0 - Easing.LINEAR.apply(t);
		double shrink = (1.0 - WindowTimes.OPEN_FROM_SCALE) * eased;
		double scale = !scales ? 1.0 : opening ? WindowTimes.OPEN_FROM_SCALE + shrink : 1.0 - shrink;
		double rest = opening ? 1.0 : 0.0;
		return new Frame(done ? 1.0 : scale, done ? rest : alpha, done);
	}

	/**
	 * Gives the sideways offset of the shake a locked toggle or tab makes when clicked.
	 *
	 * @param mode the motion mode; only {@link MotionMode#FULL} shakes
	 * @param elapsedMs the time since the click
	 * @param amplitude how far the shake moves at most, in pixels
	 * @return the offset in pixels, 0 when the shake is over or the mode does not shake
	 */
	static double shake(MotionMode mode, long elapsedMs, double amplitude)
	{
		if (!mode.loops() || elapsedMs < 0 || elapsedMs >= WindowTimes.SHAKE)
			return 0.0;

		double t = (double) elapsedMs / WindowTimes.SHAKE;
		return Math.sin(t * 2.0 * Math.PI * 2.0) * amplitude * (1.0 - t);
	}
}
