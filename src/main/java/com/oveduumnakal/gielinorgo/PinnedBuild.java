/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import java.util.function.BiConsumer;
import java.util.function.LongSupplier;
import java.util.function.Supplier;

/**
 * Builds a box pinned to the game screen (the tracker or the party box) up from the screen edge it sits nearest, each
 * time it comes into view, in Tessellation and Sketch with Full window animations. In Smooth it simply shows, as it
 * always has. Holds no RuneLite types.
 */
final class PinnedBuild
{
	private final Supplier<MotionMode> motion;
	private final Supplier<WindowAnimation> animation;
	private final LongSupplier clock;
	private final UiReveal reveal = new UiReveal();
	private boolean shown;
	private long shownMs;

	/**
	 * @param motion the Window animations setting
	 * @param animation the Animation setting
	 * @param clock the time in milliseconds
	 */
	PinnedBuild(Supplier<MotionMode> motion, Supplier<WindowAnimation> animation, LongSupplier clock)
	{
		this.motion = motion;
		this.animation = animation;
		this.clock = clock;
	}

	/** Records that the box is out of view, so it builds up again when it comes back. */
	void hidden()
	{
		shown = false;
	}

	/**
	 * Gives the point a pinned box grows from: the middle of its side that faces the nearest screen edge.
	 *
	 * @param box where the box is on the canvas
	 * @param canvasWidth the canvas width
	 * @param canvasHeight the canvas height
	 * @return the point, in the box's own pixels with (0, 0) at its top-left corner
	 */
	static Point2D source(Rectangle box, int canvasWidth, int canvasHeight)
	{
		int left = box.x;
		int right = canvasWidth - (box.x + box.width);
		int top = box.y;
		int bottom = canvasHeight - (box.y + box.height);
		int nearest = Math.min(Math.min(left, right), Math.min(top, bottom));
		if (nearest == left)
			return new Point2D.Double(0, box.height / 2.0);

		if (nearest == right)
			return new Point2D.Double(box.width, box.height / 2.0);

		return nearest == top ? new Point2D.Double(box.width / 2.0, 0)
			: new Point2D.Double(box.width / 2.0, box.height);
	}

	/**
	 * Paints the box at (0, 0), built up as far as it has come since it came into view.
	 *
	 * @param g the graphics
	 * @param plain the style
	 * @param size the box's size
	 * @param onCanvas where the box is on the canvas, or null before it was first drawn
	 * @param canvasWidth the canvas width
	 * @param canvasHeight the canvas height
	 * @param painter paints the box, given the graphics and the style to paint in
	 */
	void paint(Graphics2D g, WindowStyle plain, Dimension size, Rectangle onCanvas, int canvasWidth, int canvasHeight,
		BiConsumer<Graphics2D, WindowStyle> painter)
	{
		long now = clock.getAsLong();
		if (!shown)
		{
			shown = true;
			shownMs = now;
			reveal.renew();
		}

		WindowStyle style = plain.drawnBy(reveal.hand());
		WindowAnimation how = animation.get();
		if (!how.builds() || !motion.get().moves() || onCanvas == null || onCanvas.isEmpty())
		{
			painter.accept(g, style);
			return;
		}

		long buildMs = how.buildMs(size.width, size.height, style.scale());
		double built = Math.max(0.0, Math.min(1.0, (double) (now - shownMs) / buildMs));
		Rectangle box = new Rectangle(onCanvas.x, onCanvas.y, size.width, size.height);
		int shadow = style.bodyPad();
		reveal.paint(g, style.animated(how), new Rectangle2D.Double(-shadow, -shadow, size.width + 2.0 * shadow,
			size.height + 2.0 * shadow), source(box, canvasWidth, canvasHeight), built, painter);
	}
}
