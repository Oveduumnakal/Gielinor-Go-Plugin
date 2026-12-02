/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import java.awt.Color;
import java.awt.Graphics2D;
import java.util.List;

/**
 * Paints the quick-nav bubbles in the same look as the bubbles over the follower: glass or a coloured band round a dark
 * outline, with the page's picture on it. Storage is greyed when it cannot be chosen. Holds no RuneLite types.
 */
final class QuickNavPainter
{
	private static final Color GREY = new Color(0x808080);
	private static final double HOVER_SCALE = 1.12;

	/**
	 * Paints the bubbles.
	 *
	 * @param g the graphics; its state is restored
	 * @param dots the bubbles, back to front
	 * @param under the one the pointer is on, or null
	 * @param style the window's look
	 */
	void paint(Graphics2D g, List<QuickNav.Dot> dots, QuickNav.Dot under, WindowStyle style)
	{
		Graphics2D copy = (Graphics2D) g.create();
		try
		{
			WindowStyle.prepare(copy);
			for (QuickNav.Dot dot : dots)
			{
				boolean hovered = under != null && under.restX() == dot.restX() && under.restY() == dot.restY();
				disc(copy, dot, hovered, style);
			}
		}
		finally
		{
			copy.dispose();
		}
	}

	private static void disc(Graphics2D g, QuickNav.Dot dot, boolean hovered, WindowStyle style)
	{
		double cx = Math.round(dot.x());
		double cy = Math.round(dot.y());
		double r = dot.radius() * dot.scale() * (hovered && dot.enabled() ? HOVER_SCALE : 1.0);
		Color base = base(dot.tab());
		Color fill = dot.enabled() ? base : WindowTheme.mix(base, GREY, 0.75);
		double seen = dot.alpha() * (dot.enabled() ? 1.0 : BubblePainter.DISABLED_ALPHA);
		FollowerBubblePainter.bubble(g, style, cx, cy, r, fill, seen, hovered && dot.enabled(),
			() -> TabGlyphs.draw(g, dot.tab(), cx, cy, r));
	}

	/**
	 * Gives the colour of a page's bubble.
	 *
	 * @param tab the page
	 * @return the colour
	 */
	static Color base(WindowTab tab)
	{
		switch (tab)
		{
			case BAG: return new Color(0x4C9A3F);
			case COLLECTION: return new Color(0x7A5CB8);
			case TASKS: return new Color(0xE0A030);
			case BATTLE: return new Color(0xC0483C);
			case STORAGE: return new Color(0x3F7FA8);
			default: return new Color(0x6C7A89);
		}
	}
}
