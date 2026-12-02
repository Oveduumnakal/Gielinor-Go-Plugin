/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import java.awt.BasicStroke;
import java.awt.Graphics2D;
import java.awt.geom.Arc2D;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.awt.geom.RoundRectangle2D;

/**
 * The small pictures that stand for the pages of the painted window on the quick-nav bubbles: a backpack for Bag, a
 * scroll for Collection, a checklist for Tasks, crossed swords for Battle and a chest for Storage. Each is drawn in the
 * light glyph colour inside the circle of the bubble. Holds no RuneLite types.
 */
final class TabGlyphs
{
	private TabGlyphs()
	{
	}

	/**
	 * Draws the picture of a page.
	 *
	 * @param g the graphics; its colour and stroke are changed
	 * @param tab the page; Party has no picture here, as its jar is the one on the screen
	 * @param cx the centre across
	 * @param cy the centre down
	 * @param r the radius of the bubble
	 */
	static void draw(Graphics2D g, WindowTab tab, double cx, double cy, double r)
	{
		g.setColor(FollowerBubblePainter.GLYPH);
		switch (tab)
		{
			case BAG:
				FollowerBubblePainter.backpack(g, cx, cy, r);
				break;
			case COLLECTION:
				scroll(g, cx, cy, r);
				break;
			case TASKS:
				checklist(g, cx, cy, r);
				break;
			case BATTLE:
				double side = r * 1.45;
				Icons.swords(g, (int) Math.round(cx - side / 2), (int) Math.round(cy - side / 2),
					(int) Math.round(side));
				break;
			case STORAGE:
				chest(g, cx, cy, r);
				break;
			default:
				break;
		}
	}

	/** A sheet with three lines of writing, rolled at the top and bottom. */
	private static void scroll(Graphics2D g, double cx, double cy, double r)
	{
		double s = r * 0.62;
		g.fill(new RoundRectangle2D.Double(cx - 0.62 * s, cy - 0.78 * s, 1.24 * s, 1.56 * s, 0.2 * s, 0.2 * s));
		g.fill(new RoundRectangle2D.Double(cx - 0.86 * s, cy - 1.02 * s, 1.72 * s, 0.42 * s, 0.42 * s, 0.42 * s));
		g.fill(new RoundRectangle2D.Double(cx - 0.86 * s, cy + 0.60 * s, 1.72 * s, 0.42 * s, 0.42 * s, 0.42 * s));
		g.setColor(FollowerBubblePainter.OUTLINE);
		g.setStroke(new BasicStroke((float) (0.14 * s), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
		for (int line = -1; line <= 1; line++)
			g.draw(new Line2D.Double(cx - 0.36 * s, cy + line * 0.34 * s, cx + 0.36 * s, cy + line * 0.34 * s));
	}

	/** Three rows, each a box and a line, the top two with a tick in the box. */
	private static void checklist(Graphics2D g, double cx, double cy, double r)
	{
		double s = r * 0.5;
		g.setStroke(new BasicStroke((float) (0.2 * s), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
		for (int row = -1; row <= 1; row++)
		{
			double y = cy + row * 0.78 * s;
			g.draw(new RoundRectangle2D.Double(cx - 1.0 * s, y - 0.3 * s, 0.6 * s, 0.6 * s, 0.14 * s, 0.14 * s));
			g.draw(new Line2D.Double(cx - 0.1 * s, y, cx + 1.0 * s, y));
			if (row < 1)
			{
				Path2D tick = new Path2D.Double();
				tick.moveTo(cx - 0.86 * s, y);
				tick.lineTo(cx - 0.72 * s, y + 0.14 * s);
				tick.lineTo(cx - 0.5 * s, y - 0.16 * s);
				g.draw(tick);
			}
		}
	}

	/** A chest from the front: a domed lid over a body, with a clasp. */
	private static void chest(Graphics2D g, double cx, double cy, double r)
	{
		double s = r * 0.62;
		g.fill(new Arc2D.Double(cx - 1.0 * s, cy - 0.95 * s, 2.0 * s, 1.5 * s, 0, 180, Arc2D.CHORD));
		g.fill(new RoundRectangle2D.Double(cx - 1.0 * s, cy - 0.1 * s, 2.0 * s, 1.1 * s, 0.2 * s, 0.2 * s));
		g.setColor(FollowerBubblePainter.OUTLINE);
		g.setStroke(new BasicStroke((float) (0.14 * s), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
		g.draw(new Line2D.Double(cx - 1.0 * s, cy - 0.1 * s, cx + 1.0 * s, cy - 0.1 * s));
		g.fill(new Ellipse2D.Double(cx - 0.17 * s, cy - 0.2 * s, 0.34 * s, 0.4 * s));
	}
}
