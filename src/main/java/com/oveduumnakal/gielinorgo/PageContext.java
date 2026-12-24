/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import java.awt.AlphaComposite;
import java.awt.Composite;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Rectangle;

/**
 * What a page needs to paint one frame, gathered by the shell so each page gets the same things: the style, the motion
 * mode, the time, the snapshot, the page area, which hit has the highlight and whether the window has keyboard focus.
 * Immutable. Holds no RuneLite types.
 */
final class PageContext
{
	/** The style to paint in. */
	final WindowStyle style;

	/** How much the page moves. */
	final MotionMode mode;

	/** The time in milliseconds. */
	final long now;

	/** What the game looks like now. */
	final WindowSnapshot snapshot;

	/** The page area in window pixels. */
	final Rectangle body;

	/** The id of the highlighted hit, or null. */
	final String highlight;

	/** Whether the window has keyboard focus, so the highlight shows a ring. */
	final boolean focused;

	/** The id of the hit being pressed, or null. */
	final String pressed;

	/** Where the pointer is over the window, or null when it is away. */
	private Point pointer;

	/** When the highlight came to the hit that has it, in milliseconds; long ago unless said. */
	private long highlightedAt;

	/**
	 * Says when the highlight came to the hit that has it.
	 *
	 * @param ms the time in milliseconds
	 * @return these facts
	 */
	PageContext highlightedAt(long ms)
	{
		this.highlightedAt = ms;
		return this;
	}

	/** @return how long the highlighted hit has had the highlight, in milliseconds */
	long highlightedFor()
	{
		return now - highlightedAt;
	}

	/**
	 * Gives the same facts for a part that is painted into a picture of its own.
	 *
	 * @param other the style to paint that part in
	 * @return these facts with that style
	 */
	PageContext in(WindowStyle other)
	{
		return new PageContext(other, mode, now, snapshot, body, highlight, focused, pressed).pointer(pointer)
			.highlightedAt(highlightedAt)
			.keyed(keyed)
			.eased(eases);
	}

	/** Whether the keys, not the pointer, put the highlight where it is. */
	private boolean keyed;

	/**
	 * Says whether the keys put the highlight where it is.
	 *
	 * @param byKeys true for the keys, false for the pointer
	 * @return these facts
	 */
	PageContext keyed(boolean byKeys)
	{
		this.keyed = byKeys;
		return this;
	}

	/** @return whether the keys, not the pointer, put the highlight where it is */
	boolean keyed()
	{
		return keyed;
	}

	/** The eased shading of the buttons, or null to show their state at once. */
	private ControlEase eases;

	/**
	 * Says what eases the buttons' shading.
	 *
	 * @param ease what keeps each button's shading from frame to frame
	 * @return these facts
	 */
	PageContext eased(ControlEase ease)
	{
		this.eases = ease;
		return this;
	}

	/**
	 * @param id a button's hit id
	 * @return how far it shows the highlight this frame, from 0 to 1; it eases in and out in Full
	 */
	double buttonHover(String id)
	{
		return eases == null ? hoverOf(id) : eases.hover(id, id.equals(highlight), mode, now);
	}

	/**
	 * @param id a button's hit id
	 * @return how far it shows as pressed this frame, from 0 to 1; it eases in and out in Full
	 */
	double buttonPress(String id)
	{
		return eases == null ? pressOf(id) : eases.press(id, id.equals(pressed), mode, now);
	}

	/**
	 * Says where the pointer is.
	 *
	 * @param at its place in window pixels, or null when it is not over the window
	 * @return these facts
	 */
	PageContext pointer(Point at)
	{
		this.pointer = at;
		return this;
	}

	/** @return where the pointer is over the window, or null */
	Point pointer()
	{
		return pointer;
	}

	/**
	 * Gathers a frame's facts.
	 *
	 * @param style the style
	 * @param mode the motion mode
	 * @param now the time in milliseconds
	 * @param snapshot the snapshot
	 * @param body the page area
	 * @param highlight the highlighted hit's id, or null
	 * @param focused whether the window has keyboard focus
	 * @param pressed the pressed hit's id, or null
	 */
	PageContext(WindowStyle style, MotionMode mode, long now, WindowSnapshot snapshot, Rectangle body,
		String highlight, boolean focused, String pressed)
	{
		this.style = style;
		this.mode = mode;
		this.now = now;
		this.snapshot = snapshot;
		this.body = new Rectangle(body);
		this.highlight = highlight;
		this.focused = focused;
		this.pressed = pressed;
	}

	/**
	 * @param id a hit's id
	 * @return 1 when it has the highlight, else 0
	 */
	double hoverOf(String id)
	{
		return id.equals(highlight) ? 1.0 : 0.0;
	}

	/**
	 * @param id a hit's id
	 * @return 1 while it is pressed, else 0
	 */
	double pressOf(String id)
	{
		return id.equals(pressed) ? 1.0 : 0.0;
	}

	/**
	 * Multiplies the graphics' opacity, keeping what the window's own fade has set.
	 *
	 * @param g the graphics
	 * @param factor the share of the current opacity to keep, from 0 to 1
	 * @return the composite to put back afterwards
	 */
	static Composite fade(Graphics2D g, double factor)
	{
		Composite saved = g.getComposite();
		float own = saved instanceof AlphaComposite ? ((AlphaComposite) saved).getAlpha() : 1f;
		float next = (float) Math.max(0.0, Math.min(1.0, own * factor));
		g.setComposite(AlphaComposite.SrcOver.derive(next));
		return saved;
	}
}
