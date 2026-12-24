/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import java.awt.Graphics2D;
import java.util.List;

/**
 * Paints the quick-nav bubbles with the painter of the bubbles over a wild creature ({@link BubblePainter}), so they
 * share its glass or coloured band, its pixel-art pictures and its hover ring. Storage is greyed when it cannot be
 * chosen. Holds no RuneLite types.
 */
final class QuickNavPainter
{
	private final BubblePainter bubbles;

	/**
	 * Creates the painter.
	 *
	 * @param bubbles the painter of the bubbles over a wild creature, which also draws the Battle picture
	 */
	QuickNavPainter(BubblePainter bubbles)
	{
		this.bubbles = bubbles;
	}

	/**
	 * Paints the bubbles.
	 *
	 * @param g the graphics; its state is restored
	 * @param dots the bubbles, back to front
	 * @param style the window's look
	 */
	void paint(Graphics2D g, List<QuickNav.Dot> dots, WindowStyle style)
	{
		Graphics2D copy = (Graphics2D) g.create();
		try
		{
			WindowStyle.prepare(copy);
			for (QuickNav.Dot dot : dots)
			{
				if (style.animation() == WindowAnimation.SHARD && dot.flight() != null)
				{
					bubbles.navFlight(copy, style, dot.tab(), dot.flight(), dot.radius(), !dot.enabled());
					continue;
				}

				bubbles.navBubble(copy, style, dot.tab(), Math.round(dot.x()), Math.round(dot.y()),
					dot.radius() * dot.scale(), dot.alpha(), dot.hover(), !dot.enabled());
			}
		}
		finally
		{
			copy.dispose();
		}
	}
}
