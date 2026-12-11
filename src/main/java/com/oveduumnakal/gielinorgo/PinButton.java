/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import java.awt.Composite;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.geom.AffineTransform;
import java.awt.geom.Rectangle2D;

/**
 * The pin button on a task row and on an egg row: where it sits, how it is drawn, its hit and its words. The square
 * sits at the right end of the top line of the row, and the row's own words and bar stop short of it. Holds no
 * RuneLite types.
 */
final class PinButton
{
	/** The side of the button's square in layout units. */
	static final double UNITS = 22;

	/** The words on a button that pins. */
	static final String PIN_TIP = "Pin to the tracker";

	/** The words on a button that unpins. */
	static final String UNPIN_TIP = "Unpin from the tracker";

	private static final double GAP_UNITS = 6;
	private static final double DIM = 0.35;
	private static final double UNPINNED = 0.5;
	private static final double UNPINNED_LIT = 0.85;
	private static final double PRESSED_SIZE = 0.9;
	private static final double STILL_LIT_SIZE = 1.12;
	private static final double WIGGLE_DEGREES = 16;
	private static final int WIGGLE_SWINGS = 2;
	private static final long WIGGLE_MS = 500;
	private static final long BRIGHTEN_MS = 150;

	private PinButton()
	{
	}

	/**
	 * @param style the style
	 * @param line the height of the line of words at the top of the row, which the button sits in
	 * @return the width at the right end of the row that the button takes, gap included
	 */
	static int column(WindowStyle style, int line)
	{
		return side(style, line) + style.px(GAP_UNITS);
	}

	/**
	 * @param style the style
	 * @param row a row's box
	 * @param line the height of the line of words at the top of the row
	 * @return the button's square, at the right end of that line
	 */
	static Rectangle bounds(WindowStyle style, Rectangle row, int line)
	{
		int side = side(style, line);
		return new Rectangle(row.x + row.width - side, row.y + Math.max(0, (line - side) / 2), side, side);
	}

	/**
	 * @param style the style
	 * @param row a row's box
	 * @param line the height of the line of words at the top of the row
	 * @return the part of the row the button leaves free, for the row's own words, bar and hit
	 */
	static Rectangle rest(WindowStyle style, Rectangle row, int line)
	{
		return new Rectangle(row.x, row.y, Math.max(0, row.width - column(style, line)), row.height);
	}

	/**
	 * Decides why a button cannot be pressed.
	 *
	 * @param kind whether the button pins a task or an egg
	 * @param pinned whether the thing is pinned now
	 * @param finished whether it is a finished task
	 * @param used how many things of that kind are pinned
	 * @return null when the button can be pressed, otherwise the reason
	 */
	static String refusal(TrackerView.Kind kind, boolean pinned, boolean finished, int used)
	{
		return PinRules.canPin(kind, used, pinned, finished);
	}

	/**
	 * Makes the button's hit.
	 *
	 * @param id the hit's id
	 * @param bounds the button's square
	 * @param order the place in the focus order
	 * @param pinned whether the thing is pinned now
	 * @param refusal why the button cannot be pressed, or null
	 * @return the hit; a disabled one carries the reason as its tooltip
	 */
	static Hit hit(String id, Rectangle bounds, int order, boolean pinned, String refusal)
	{
		return new Hit(id, Hit.Kind.BUTTON, bounds, order, refusal == null,
			refusal != null ? refusal : pinned ? UNPIN_TIP : PIN_TIP);
	}

	/**
	 * Paints the button: a bare push pin, gold when pinned, grey and half see-through when not, and fainter still when
	 * it cannot be pressed. A pin that gets the highlight wiggles once, and a grey one brightens. Where the window does
	 * not move, the highlighted pin is drawn a little larger instead. The focus ring shows only when the keys put the
	 * highlight there, never under the pointer.
	 *
	 * @param g the graphics
	 * @param ctx what the frame needs
	 * @param box the button's square
	 * @param id the hit's id
	 * @param pinned whether the thing is pinned now
	 * @param enabled whether the button can be pressed
	 */
	static void paint(Graphics2D g, PageContext ctx, Rectangle box, String id, boolean pinned, boolean enabled)
	{
		boolean lit = enabled && ctx.hoverOf(id) > 0;
		long litFor = ctx.highlightedFor();
		double size = 1;
		if (enabled && ctx.pressOf(id) > 0)
			size = PRESSED_SIZE;
		else if (lit && !ctx.mode.moves())
			size = STILL_LIT_SIZE;

		Composite saved = PageContext.fade(g, opacity(ctx.mode, pinned, enabled, lit, litFor));
		AffineTransform plain = g.getTransform();
		g.translate(box.getCenterX(), box.getCenterY());
		if (lit)
			g.rotate(wiggle(ctx.mode, litFor));

		g.scale(size, size);
		PinIcons.draw(g, pinned, -box.width / 2.0, -box.height / 2.0, box.width);
		g.setTransform(plain);
		g.setComposite(saved);
		if (enabled && ctx.focused && ctx.keyed() && id.equals(ctx.highlight))
		{
			ctx.style.focusRing(g, ctx.style.outline(WindowStyle.Kind.ROW,
				new Rectangle2D.Double(box.x, box.y, box.width, box.height)));
		}
	}

	/**
	 * @param mode the motion mode
	 * @param litFor how long the pin has had the highlight, in milliseconds
	 * @return how far the pin is turned, in radians: two swings that die away, then 0
	 */
	static double wiggle(MotionMode mode, long litFor)
	{
		if (!mode.moves() || litFor < 0 || litFor >= WIGGLE_MS)
			return 0;

		double t = litFor / (double) WIGGLE_MS;
		return Math.toRadians(WIGGLE_DEGREES) * Math.sin(t * WIGGLE_SWINGS * 2 * Math.PI) * (1 - t);
	}

	/**
	 * @param mode the motion mode
	 * @param pinned whether the thing is pinned now
	 * @param enabled whether the button can be pressed
	 * @param lit whether the button has the highlight
	 * @param litFor how long it has had it, in milliseconds
	 * @return how solid the pin is drawn, from 0 to 1
	 */
	static double opacity(MotionMode mode, boolean pinned, boolean enabled, boolean lit, long litFor)
	{
		if (!enabled)
			return DIM;

		if (pinned)
			return 1;

		if (!lit)
			return UNPINNED;

		long fade = mode.fadeMs(BRIGHTEN_MS);
		double t = fade <= 0 ? 1.0 : Math.max(0.0, Math.min(1.0, litFor / (double) fade));
		return UNPINNED + (UNPINNED_LIT - UNPINNED) * t;
	}

	private static int side(WindowStyle style, int line)
	{
		return Math.max(1, Math.min(style.px(UNITS), line));
	}
}
