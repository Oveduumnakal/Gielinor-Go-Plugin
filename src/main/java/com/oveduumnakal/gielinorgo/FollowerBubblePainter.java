/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Composite;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.Shape;
import java.awt.geom.Arc2D;
import java.awt.geom.Area;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.util.Arrays;
import java.util.List;

/**
 * Paints the bubbles over the follower in the same look as the wild creature bubbles: glass, a coloured band round a
 * dark outline, or paper with a pencilled rim ({@link PencilRing}). A creature shows its portrait with its health round
 * the rim, an item its picture. Holds no RuneLite types.
 */
final class FollowerBubblePainter
{
	private static final Color SWITCH_BASE = new Color(0x2AA7A0);
	private static final Color ITEM_BASE = new Color(0x4C9A3F);
	private static final Color RUN_BASE = new Color(0xE0A030);
	private static final Color MEMBER_BASE = new Color(0x6C7A89);
	private static final Color GREY = new Color(0x808080);
	static final Color OUTLINE = new Color(0x141414);
	static final Color GLYPH = new Color(0xF2F2F2);
	private static final Color HEALTHY = new Color(0x5BC44A);
	private static final Color HURT = new Color(0xE0B030);
	private static final Color LOW = new Color(0xD8463A);
	private static final double INNER = 0.8;

	/** How large numbers are written by hand, in pixels. */
	private static final double HAND_SIZE = 13;

	private final PortraitCache portraits;
	private final BubbleShards shards = new BubbleShards();
	private final BubbleThreads threads = new BubbleThreads();

	/**
	 * Makes a painter.
	 *
	 * @param portraits where creature pictures come from, or null to draw none
	 */
	FollowerBubblePainter(PortraitCache portraits)
	{
		this.portraits = portraits;
	}

	/**
	 * Paints the bubbles.
	 *
	 * @param g the graphics; its state is restored
	 * @param dots the bubbles, back to front
	 * @param under the one the pointer is on, or null
	 * @param style the window's look
	 */
	void paint(Graphics2D g, List<FollowerBubbles.Dot> dots, FollowerBubbles.Dot under, WindowStyle style)
	{
		Graphics2D copy = (Graphics2D) g.create();
		try
		{
			WindowStyle.prepare(copy);
			for (FollowerBubbles.Dot dot : dots)
			{
				boolean hovered = under != null && under.x() == dot.restX() && under.y() == dot.restY();
				disc(copy, dot, hovered, style);
			}
		}
		finally
		{
			copy.dispose();
		}
	}

	private void disc(Graphics2D g, FollowerBubbles.Dot dot, boolean hovered, WindowStyle style)
	{
		if (style.animation() == WindowAnimation.SHARD && dot.flight() != null)
		{
			shards.paint(g, dot.flight(), layer -> disc(layer, dot.landed(), false, style));
			return;
		}

		if (style.animation() == WindowAnimation.SKETCH && dot.flight() != null)
		{
			threads.paint(g, style.theme(), dot.flight(), dot.radius(), key(dot, style),
				layer -> disc(layer, dot.landed(), false, style));
			return;
		}

		double cx = Math.round(dot.x());
		double cy = Math.round(dot.y());
		double r = dot.radius() * dot.scale() * (hovered ? 1.12 : 1.0);
		Color base = base(dot.kind());
		Color fill = dot.enabled() ? base : WindowTheme.mix(base, GREY, 0.75);
		double seen = dot.alpha() * (dot.enabled() ? 1.0 : BubblePainter.DISABLED_ALPHA);
		bubble(g, style, cx, cy, r, fill, seen, hovered, () -> face(g, dot, cx, cy, r, style.theme().paper()));
	}

	/** @return what the bubble shows, the same for bubbles that look alike */
	private Object key(FollowerBubbles.Dot dot, WindowStyle style)
	{
		FollowerOffer.Member member = dot.member();
		FollowerOffer.Item item = dot.item();
		boolean pictured = member != null && portraits != null
			&& portraits.image(member.species(), member.npcId()) != null;
		return Arrays.asList(style.theme(), dot.kind(), dot.enabled(), member == null ? null : member.species(),
			member == null ? 0 : member.npcId(), member == null ? 0 : member.level(), pictured,
			item == null ? null : item.type(), item == null ? 0 : item.count());
	}

	/**
	 * Paints one round bubble: its shadow, the glass or the coloured band, then whatever the caller draws on it, then
	 * a ring when it is hovered. Nothing is drawn for a bubble that is too small or too faint to see.
	 *
	 * @param g the graphics, already prepared
	 * @param style the window's look
	 * @param cx the centre across
	 * @param cy the centre down
	 * @param r the radius
	 * @param fill the colour of the glass or band
	 * @param seen how opaque the bubble and its face are, from 0 to 1
	 * @param hovered whether the pointer is on it
	 * @param face draws the picture on it, with the same opacity
	 */
	static void bubble(Graphics2D g, WindowStyle style, double cx, double cy, double r, Color fill, double seen,
		boolean hovered, Runnable face)
	{
		if (r < 0.5 || seen <= 0)
			return;

		Composite saved = PageContext.fade(g, seen);
		WindowDepth depth = style.depth();
		Shape disc = depth.shows(WindowDepth.Element.BUBBLE) ? circle(cx, cy, r) : null;
		if (disc != null)
			depth.under(g, WindowDepth.Element.BUBBLE, disc, WindowDepth.Pane.NONE);

		if (style.theme().glass())
		{
			GlassStyle.disc(g, style, cx, cy, r, fill, null);
		}
		else if (style.theme().paper())
		{
			PencilRing.body(g, cx, cy, r, fill);
		}
		else
		{
			Area band = new Area(circle(cx, cy, r));
			band.subtract(new Area(circle(cx, cy, r * INNER)));
			g.setColor(fill);
			g.fill(band);
			g.setColor(new Color(0, 0, 0, 110));
			g.fill(circle(cx, cy, r * INNER));
			g.setColor(OUTLINE);
			g.setStroke(new BasicStroke(2f));
			g.draw(circle(cx, cy, r));
		}

		if (disc != null)
			depth.over(g, WindowDepth.Element.BUBBLE, disc, WindowDepth.Pane.NONE);

		face.run();
		g.setComposite(saved);
		if (hovered && style.theme().paper())
		{
			PencilRing.ring(g, cx, cy, r, PencilRing.PAPER);
		}
		else if (hovered)
		{
			g.setColor(new Color(255, 255, 255, 180));
			g.setStroke(new BasicStroke(2f));
			g.draw(circle(cx, cy, r + 2.5));
		}
	}

	private static Color base(FollowerBubbles.Kind kind)
	{
		switch (kind)
		{
			case SWITCH: return SWITCH_BASE;
			case ITEM: return ITEM_BASE;
			case RUN: return RUN_BASE;
			case POTION: return ITEM_BASE;
			default: return MEMBER_BASE;
		}
	}

	private void face(Graphics2D g, FollowerBubbles.Dot dot, double cx, double cy, double r, boolean paper)
	{
		switch (dot.kind())
		{
			case SWITCH:
				if (!PopupIcons.draw(g, PopupIcons.Icon.SWITCH, cx, cy, r, !dot.enabled(), paper))
					arrows(g, cx, cy, r);

				break;
			case ITEM:
				if (!PopupIcons.draw(g, PopupIcons.Icon.ITEM, cx, cy, r, !dot.enabled(), paper))
					backpack(g, cx, cy, r);

				break;
			case RUN:
				if (!PopupIcons.draw(g, PopupIcons.Icon.RUN, cx, cy, r, !dot.enabled(), paper))
					runner(g, cx, cy, r);

				break;
			case POTION:
				potion(g, dot.item(), cx, cy, r, paper);
				break;
			default:
				member(g, dot.member(), cx, cy, r, paper);
				break;
		}
	}

	private static void potion(Graphics2D g, FollowerOffer.Item item, double cx, double cy, double r, boolean paper)
	{
		String count = Integer.toString(item.count());
		BufferedImage bottle = paper ? ItemIcons.source(item.type(), 2 * PencilIcons.SIDE) : null;
		if (bottle == null)
		{
			ItemIcons.draw(g, item.type(), cx - r * 0.75, cy - r * 0.75, r * 1.5);
			label(g, count, cx + r * 0.55, cy + r * 0.85, paper);
			return;
		}

		double side = r * PopupIcons.PENCILLED_FACE;
		CrispImages.draw(g, PencilIcons.of(item.type(), bottle), cx - side / 2, cy - side / 2, side);
		label(g, count, cx + r * 0.62, cy + r, true);
	}

	private void member(Graphics2D g, FollowerOffer.Member member, double cx, double cy, double r, boolean paper)
	{
		BufferedImage picture = portraits == null ? null : portraits.image(member.species(), member.npcId());
		if (picture != null)
		{
			Shape clip = g.getClip();
			g.clip(circle(cx, cy, r * INNER));
			CrispImages.draw(g, picture, cx - r * INNER, cy - r * INNER, 2 * r * INNER);
			g.setClip(clip);
		}
		else
		{
			label(g, member.name().substring(0, Math.min(2, member.name().length())), cx, cy + 4, paper);
		}

		double health = Math.max(0, Math.min(1, member.health()));
		g.setColor(health > 0.5 ? HEALTHY : health > 0.2 ? HURT : LOW);
		g.setStroke(new BasicStroke(2.5f));
		g.draw(new Arc2D.Double(cx - r + 1.5, cy - r + 1.5, 2 * r - 3, 2 * r - 3, 90, -360 * health, Arc2D.OPEN));
		label(g, Integer.toString(member.level()), cx, cy + r + 3, paper);
	}

	/** Two arrows going round: one to the right on top, one to the left below. */
	private static void arrows(Graphics2D g, double cx, double cy, double r)
	{
		double w = r * 0.5;
		double h = r * 0.28;
		g.setColor(GLYPH);
		g.setStroke(new BasicStroke(2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
		for (int side = -1; side <= 1; side += 2)
		{
			double y = cy + side * h;
			Path2D arrow = new Path2D.Double();
			arrow.moveTo(cx + side * w, y);
			arrow.lineTo(cx - side * w, y);
			arrow.moveTo(cx - side * w * 0.4, y - h * 0.8);
			arrow.lineTo(cx - side * w, y);
			arrow.lineTo(cx - side * w * 0.4, y + h * 0.8);
			g.draw(arrow);
		}
	}

	/** A backpack from the front: a handle, side pockets, the body with its flap seam, buckle and front pocket. */
	static void backpack(Graphics2D g, double cx, double cy, double r)
	{
		double s = r * 0.62;
		g.setColor(GLYPH);
		g.setStroke(new BasicStroke((float) (0.18 * s), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
		g.draw(new Arc2D.Double(cx - 0.36 * s, cy - 1.05 * s, 0.72 * s, 0.70 * s, 0, 180, Arc2D.OPEN));
		g.fill(rounded(cx - 0.96 * s, cy + 0.10 * s, 0.36 * s, 0.72 * s, 0.24 * s));
		g.fill(rounded(cx + 0.60 * s, cy + 0.10 * s, 0.36 * s, 0.72 * s, 0.24 * s));
		g.fill(rounded(cx - 0.70 * s, cy - 0.74 * s, 1.40 * s, 1.74 * s, 0.84 * s));
		g.setColor(OUTLINE);
		g.setStroke(new BasicStroke((float) (0.12 * s), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
		g.draw(new Line2D.Double(cx - 0.70 * s, cy - 0.08 * s, cx + 0.70 * s, cy - 0.08 * s));
		g.draw(rounded(cx - 0.42 * s, cy + 0.30 * s, 0.84 * s, 0.48 * s, 0.20 * s));
		g.fill(rounded(cx - 0.14 * s, cy - 0.22 * s, 0.28 * s, 0.30 * s, 0.08 * s));
	}

	private static RoundRectangle2D rounded(double x, double y, double w, double h, double arc)
	{
		return new RoundRectangle2D.Double(x, y, w, h, arc, arc);
	}

	/** A figure running to the right with speed lines behind it, in thick rounded strokes. */
	private static void runner(Graphics2D g, double cx, double cy, double r)
	{
		double s = r * 0.76;
		g.setColor(GLYPH);
		g.fill(circle(cx + 0.34 * s, cy - 0.66 * s, 0.23 * s));
		limb(g, cx, cy, s, 0.34, new double[] {0.14, -0.28, -0.10, 0.14});
		limb(g, cx, cy, s, 0.19, new double[] {0.12, -0.28, 0.40, -0.01, 0.72, -0.10});
		limb(g, cx, cy, s, 0.19, new double[] {0.10, -0.30, -0.24, -0.30, -0.34, -0.02});
		limb(g, cx, cy, s, 0.23, new double[] {-0.08, 0.14, 0.30, 0.38, 0.20, 0.80});
		limb(g, cx, cy, s, 0.23, new double[] {-0.10, 0.14, -0.30, 0.52, -0.70, 0.56});
		limb(g, cx, cy, s, 0.12, new double[] {-1.00, -0.50, -0.58, -0.50});
		limb(g, cx, cy, s, 0.12, new double[] {-1.08, -0.14, -0.70, -0.14});
		limb(g, cx, cy, s, 0.12, new double[] {-0.94, 0.22, -0.56, 0.22});
	}

	/**
	 * Draws one bent stroke.
	 *
	 * @param width its thickness, as a share of the glyph's size
	 * @param points pairs of across and down from the middle, as shares of the glyph's size
	 */
	private static void limb(Graphics2D g, double cx, double cy, double s, double width, double[] points)
	{
		Path2D path = new Path2D.Double();
		path.moveTo(cx + points[0] * s, cy + points[1] * s);
		for (int i = 2; i < points.length; i += 2)
			path.lineTo(cx + points[i] * s, cy + points[i + 1] * s);

		g.setStroke(new BasicStroke((float) (width * s), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
		g.draw(path);
	}

	private static void label(Graphics2D g, String text, double centre, double baseline, boolean paper)
	{
		if (paper)
		{
			PencilRing.write(g, text, centre, baseline, HAND_SIZE);
			return;
		}

		g.setFont(g.getFont().deriveFont(Font.BOLD, 10f));
		int x = (int) Math.round(centre - g.getFontMetrics().stringWidth(text) / 2.0);
		int y = (int) Math.round(baseline);
		g.setColor(OUTLINE);
		g.drawString(text, x + 1, y + 1);
		g.setColor(GLYPH);
		g.drawString(text, x, y);
	}

	static Ellipse2D circle(double cx, double cy, double r)
	{
		return new Ellipse2D.Double(cx - r, cy - r, 2 * r, 2 * r);
	}
}
