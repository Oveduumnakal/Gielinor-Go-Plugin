/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import java.util.HashMap;
import java.util.Map;

/**
 * The mouse-over and press shading of buttons and tabs, eased over {@link WindowTimes#PRESS} milliseconds in
 * {@link MotionMode#FULL} and instant in the other modes. Only the drawing eases: what a click does is not held back.
 * A control asked about for the first time, or again after {@link #GONE_MS} without being drawn, is given its state
 * as it is, so nothing fades on a page that has just come back. Holds no RuneLite types.
 */
final class ControlEase
{
	/** After this long without being drawn, a control was not on screen. */
	static final long GONE_MS = 200;

	private final Map<String, Shade> hovers = new HashMap<>();
	private final Map<String, Shade> presses = new HashMap<>();

	/** One shade of one control, and when it was last drawn. */
	private static final class Shade
	{
		private final Smoothed value;
		private long drawnMs;

		private Shade(double initial)
		{
			value = new Smoothed(initial, WindowTimes.PRESS);
		}
	}

	/**
	 * Gives how far a control shows the mouse-over, for the frame being drawn.
	 *
	 * @param id the control
	 * @param on whether the pointer or the keys are on it
	 * @param mode the motion mode
	 * @param nowMs the time in milliseconds
	 * @return from 0 to 1
	 */
	double hover(String id, boolean on, MotionMode mode, long nowMs)
	{
		return eased(hovers, id, on, mode, nowMs);
	}

	/**
	 * Gives how far a control shows as pressed, for the frame being drawn.
	 *
	 * @param id the control
	 * @param on whether it is held down
	 * @param mode the motion mode
	 * @param nowMs the time in milliseconds
	 * @return from 0 to 1
	 */
	double press(String id, boolean on, MotionMode mode, long nowMs)
	{
		return eased(presses, id, on, mode, nowMs);
	}

	/** Forgets every control, so those drawn next start as they are. */
	void clear()
	{
		hovers.clear();
		presses.clear();
	}

	private static double eased(Map<String, Shade> shades, String id, boolean on, MotionMode mode, long nowMs)
	{
		double target = on ? 1.0 : 0.0;
		if (!mode.moves())
		{
			shades.remove(id);
			return target;
		}

		Shade shade = shades.get(id);
		if (shade == null || nowMs - shade.drawnMs > GONE_MS)
		{
			shade = new Shade(target);
			shades.put(id, shade);
		}

		shade.drawnMs = nowMs;
		shade.value.set(target, nowMs, mode);
		return shade.value.value(nowMs);
	}
}
