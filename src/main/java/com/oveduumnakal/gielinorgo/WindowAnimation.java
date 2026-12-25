/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

/**
 * How the window, its pages and the pop-ups come and go, picked with the Animation setting in any theme. How much
 * they move at all is {@link MotionMode}'s. Holds no RuneLite types.
 */
public enum WindowAnimation
{
	/** They fade in and out. */
	SMOOTH("Smooth", 0, 0),

	/**
	 * They build up from small shards, cut in another pattern each time, and so do creatures and bubbles. What a new
	 * player starts with. The name in code is what older settings hold, from when it was called Shard (#800).
	 */
	SHARD("Tessellation", 200, 650),

	/**
	 * Their lines are drawn first and the colours come in behind them, in another {@link SketchMix} each time.
	 * Creatures and bubbles are drawn too, always the same way.
	 */
	SKETCH("Sketch", 260, 800);

	private final String label;
	private final long fastestMs;
	private final long slowestMs;

	WindowAnimation(String label, long fastestMs, long slowestMs)
	{
		this.label = label;
		this.fastestMs = fastestMs;
		this.slowestMs = slowestMs;
	}

	/**
	 * Gives the animation that stands for the setting that came before the list, "Shard look" (#795).
	 *
	 * @param shardLook what "Shard look" was saved as
	 * @return the animation
	 */
	static WindowAnimation ofOldSetting(String shardLook)
	{
		return "false".equals(shardLook) ? SMOOTH : SHARD;
	}

	/** @return true when a part builds up through {@link UiReveal} instead of fading */
	boolean builds()
	{
		return slowestMs > 0;
	}

	/** @return how long the smallest part takes to build, in milliseconds */
	long fastestMs()
	{
		return fastestMs;
	}

	/** @return how long the main window takes to build, in milliseconds; nothing takes longer */
	long slowestMs()
	{
		return slowestMs;
	}

	/**
	 * Gives how long a part takes to build: larger parts take longer, the main window longest.
	 *
	 * @param width the part's width in pixels
	 * @param height the part's height in pixels
	 * @param scale the window scale, so the main window at any size takes the same time
	 * @return the time in milliseconds, from {@link #fastestMs} to {@link #slowestMs}; 0 for one that fades
	 */
	long buildMs(double width, double height, double scale)
	{
		double main = WindowFit.DESIGN_W * WindowFit.DESIGN_H * scale * scale;
		double share = main <= 0 ? 1.0 : Math.sqrt(Math.max(0.0, width * height) / main);
		double ms = fastestMs + (slowestMs - fastestMs) * share;
		return Math.round(Math.max(fastestMs, Math.min(slowestMs, ms)));
	}

	@Override
	public String toString()
	{
		return label;
	}
}
