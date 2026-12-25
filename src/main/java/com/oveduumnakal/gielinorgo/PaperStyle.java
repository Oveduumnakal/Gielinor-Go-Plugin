/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.Paint;
import java.awt.RadialGradientPaint;
import java.awt.Shape;
import java.awt.Stroke;
import java.awt.geom.AffineTransform;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.awt.geom.PathIterator;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;

/**
 * Paints the Field journal theme as if someone had drawn it: parchment with a grain, boxes inked by hand and gone over
 * twice, fills in coloured pencil with slivers left bare, a cross-hatched leather header and a wax-red lead row. How
 * much every line strays is up to the {@link Hand}. {@link WindowStyle} calls it where the other themes paint flat
 * fills or glass, so nothing here decides where anything sits. Holds no RuneLite types.
 */
final class PaperStyle
{
	/** What a piece of the window is made of. */
	enum Part
	{
		/** The window, a pinned box or a pop-up. */
		SHEET(0xEDDDB4, 0xDFCB98, 0x4A3018, 1.6),
		/** A boxed section of a page: a lighter slip. */
		SLIP(0xF6EBCD, 0xF1E3BF, 0x8A6A3E, 1.0),
		/** A row of a list. */
		ROW(0xF2E6C5, 0xECDDB5, 0xA98C5E, 1.0),
		/** The lead row, and anything else picked: red wax with a gilt line inside it. */
		WAX(0x9C3A2C, 0x7A241B, 0x4E130D, 1.4),
		/** A tab that is not selected. */
		TAB(0xD6BE8A, 0xC6AB72, 0x4A3018, 1.0),
		/** The selected tab. */
		TAB_ON(0xF7EDD0, 0xEDDDB4, 0x4A3018, 1.2),
		/** A button or a chip. */
		CHIP(0xF3E5C0, 0xDCC590, 0x6B4A28, 1.0),
		/** A button or a chip that stands out: blue ink. */
		INKED(0x3A6D90, 0x274E69, 0x1B374A, 1.0),
		/** A button or a tab that is switched off. */
		OFF(0xD3BF92, 0xC9B485, 0xA08657, 1.0),
		/** A groove: a text box, a scroll bar's track or an empty bar. */
		GROOVE(0xEFE2BF, 0xF7EED6, 0x8A6A3E, 1.0);

		private final Color top;
		private final Color bottom;
		private final Color edge;
		private final double edgeWidth;

		Part(int top, int bottom, int edge, double edgeWidth)
		{
			this.top = new Color(top);
			this.bottom = new Color(bottom);
			this.edge = new Color(edge);
			this.edgeWidth = edgeWidth;
		}
	}

	/** The colour weak text is mixed towards until it reads. */
	private static final Color INK = new Color(0x1C1006);

	/** The bare paper that shows where the pencil did not reach. */
	private static final Color BARE = new Color(0xE8D7AC);

	/** The least side, at scale 1, of a sheet whose edge wanders instead of being a drawn box: the main window. */
	private static final double WANDERS_FROM = 300;

	/** How far inside its box a wandering edge runs, how far it strays, and how far apart its turns are. */
	private static final double EDGE_INSIDE = 3.4;
	private static final double EDGE_STRAYS = 1.9;
	private static final double EDGE_STRAYS_LOOSE = 1.1;
	private static final double EDGE_TURNS = 46;

	/** How far a box of this height, at scale 1, and higher ones stray in full; lower ones stray less. */
	private static final double FULL_HEIGHT = 24;

	/** How far a curve may be from the straight pieces it is measured by, in pixels. */
	private static final double FLAT = 0.05;

	/** How much a line strays the second time over, beside the first. */
	private static final double AGAIN = 0.7;

	/** The slant of pencil strokes. */
	private static final double SLANT = -0.85;
	private static final double STROKE_WIDTH = 3.1;

	/** How pale the wash under the pencil is: a dark part keeps more of its colour. */
	private static final double PALE = 0.8;
	private static final double PALE_DEEP = 0.24;
	private static final double PALE_BAR = 0.3;

	/** The header's crossed strokes: how far apart and how wide they are, and their slant. */
	private static final double HATCH_GAP = 4.5;
	private static final double HATCH_WIDTH = 1.35;
	private static final double HATCH_SLANT = 0.8;
	private static final Color HATCH = new Color(0x4C, 0x2C, 0x16, 215);
	private static final Color LEATHER_TOP = new Color(0x8A5C37);
	private static final Color LEATHER_BOTTOM = new Color(0x754A2A);

	/** How far the header's seam sits from its lower edge, at scale 1. */
	private static final double SEAM = 4;

	private static final Color GILT_LINE = new Color(240, 201, 138, 190);
	private static final Color AGED_EDGE = new Color(122, 78, 28, 10);
	private static final Color STITCH = new Color(232, 207, 152, 120);
	private static final Color DROP = new Color(0, 0, 0, 20);
	private static final int AGED_RINGS = 8;
	private static final double AGED_STEP = 1.8;
	private static final int DROP_STEPS = 5;

	private PaperStyle()
	{
	}

	/**
	 * Gives the outline of an element: a box whose sides bow a little, or an edge that wanders for a big sheet.
	 *
	 * @param box the element's box
	 * @param scale the window scale
	 * @param hand whose drawing it is
	 * @return the outline, which stays inside the box
	 */
	static Shape shape(Rectangle2D box, double scale, Hand hand)
	{
		if (wanders(box, scale))
			return wandering(box, scale, hand);

		double strays = Math.min(box.getHeight() * 0.05, 0.8 * hand.loose * scale);
		return bowed(inside(box, 0.2 * hand.loose * scale + strays), hand.chance(box, 1), strays);
	}

	private static boolean wanders(Rectangle2D box, double scale)
	{
		return box.getWidth() > WANDERS_FROM * scale && box.getHeight() > WANDERS_FROM * scale;
	}

	/** Gives a box made smaller on every side, but never by more than half. */
	private static Rectangle2D inside(Rectangle2D box, double by)
	{
		double x = Math.min(by, box.getWidth() / 4);
		double y = Math.min(by, box.getHeight() / 4);
		return new Rectangle2D.Double(box.getX() + x, box.getY() + y, box.getWidth() - 2 * x, box.getHeight() - 2 * y);
	}

	private static double[][] corners(Rectangle2D box)
	{
		return new double[][] {{box.getX(), box.getY()}, {box.getMaxX(), box.getY()}, {box.getMaxX(), box.getMaxY()},
			{box.getX(), box.getMaxY()}};
	}

	/** Gives the box a shape fills. Java 18 and older count the points that only bend a curve, which lie outside it. */
	private static Rectangle2D bounds(Shape shape)
	{
		double[] at = new double[6];
		double left = Double.MAX_VALUE;
		double up = Double.MAX_VALUE;
		double right = -Double.MAX_VALUE;
		double down = -Double.MAX_VALUE;
		for (PathIterator points = shape.getPathIterator(null, FLAT); !points.isDone(); points.next())
		{
			if (points.currentSegment(at) == PathIterator.SEG_CLOSE)
				continue;

			left = Math.min(left, at[0]);
			up = Math.min(up, at[1]);
			right = Math.max(right, at[0]);
			down = Math.max(down, at[1]);
		}

		return right < left ? new Rectangle2D.Double() : new Rectangle2D.Double(left, up, right - left, down - up);
	}

	/** Gives a closed outline whose corners miss a little and whose sides bow. */
	private static Shape bowed(Rectangle2D box, Random chance, double strays)
	{
		double[][] corners = corners(box);
		for (double[] corner : corners)
		{
			corner[0] += Hand.off(chance, strays);
			corner[1] += Hand.off(chance, strays);
		}

		Path2D path = new Path2D.Double();
		path.moveTo(corners[0][0], corners[0][1]);
		for (int i = 0; i < 4; i++)
		{
			double[] a = corners[i];
			double[] b = corners[(i + 1) % 4];
			double t = 0.3 + chance.nextDouble() * 0.4;
			path.quadTo(a[0] + (b[0] - a[0]) * t + Hand.off(chance, strays),
				a[1] + (b[1] - a[1]) * t + Hand.off(chance, strays), b[0], b[1]);
		}

		path.closePath();
		return path;
	}

	/** Gives an edge that wanders in and out along all four sides and goes softly round the corners. */
	private static Shape wandering(Rectangle2D box, double scale, Hand hand)
	{
		Random chance = hand.chance(box, 2);
		double strays = (EDGE_STRAYS + EDGE_STRAYS_LOOSE * hand.loose) * scale;
		double[][] corners = corners(inside(box, EDGE_INSIDE * scale));
		List<double[]> turns = new ArrayList<>();
		for (int i = 0; i < 4; i++)
		{
			double[] a = corners[i];
			double[] b = corners[(i + 1) % 4];
			double length = Math.hypot(b[0] - a[0], b[1] - a[1]);
			int count = Math.max(3, (int) (length / (EDGE_TURNS * scale)));
			for (int k = 0; k < count; k++)
			{
				double t = (k + (k == 0 ? 0 : Hand.off(chance, 0.3))) / count;
				double out = Hand.off(chance, strays);
				turns.add(new double[] {a[0] + (b[0] - a[0]) * t + (b[1] - a[1]) / length * out,
					a[1] + (b[1] - a[1]) * t - (b[0] - a[0]) / length * out});
			}
		}

		Path2D path = new Path2D.Double();
		double[] last = turns.get(turns.size() - 1);
		path.moveTo((last[0] + turns.get(0)[0]) / 2, (last[1] + turns.get(0)[1]) / 2);
		for (int i = 0; i < turns.size(); i++)
		{
			double[] a = turns.get(i);
			double[] b = turns.get((i + 1) % turns.size());
			path.quadTo(a[0], a[1], (a[0] + b[0]) / 2, (a[1] + b[1]) / 2);
		}

		path.closePath();
		return path;
	}

	/**
	 * Gives the filled part of a bar.
	 *
	 * @param box the box of the whole bar
	 * @param fraction the filled share, from 0 to 1
	 * @return the outline of the filled part
	 */
	static Shape filled(Rectangle2D box, double fraction)
	{
		double width = box.getWidth() * Math.max(0.0, Math.min(1.0, fraction));
		return new Rectangle2D.Double(box.getX(), box.getY(), width, box.getHeight());
	}

	/**
	 * Darkens a text colour just enough that it reads on a paper colour. A colour that already reads is kept.
	 *
	 * @param color the text colour
	 * @param paper the darkest paper the text is written on
	 * @return the colour, mixed with as little ink as needed
	 */
	static Color readable(Color color, Color paper)
	{
		Color inked = color;
		for (int step = 1; step <= 100 && WindowTheme.contrast(inked, paper) < GlassTokens.TEXT_CONTRAST; step++)
			inked = WindowTheme.mix(color, INK, step / 100.0);

		return inked;
	}

	/**
	 * Paints a sheet: the body of the window, a pinned box or a pop-up, with its shadow and its aged edges.
	 *
	 * @param g the graphics
	 * @param box the sheet's box
	 * @param scale the window scale
	 * @param hand whose drawing it is
	 */
	static void sheet(Graphics2D g, Rectangle2D box, double scale, Hand hand)
	{
		Shape shape = shape(box, scale, hand);
		if (hand.inkOnly)
		{
			g.setColor(Part.SHEET.top);
			g.fill(shape);
			rim(g, box, scale, hand);
			return;
		}

		Stroke stroke = g.getStroke();
		g.setColor(DROP);
		for (int i = 1; i <= DROP_STEPS; i++)
		{
			g.translate(0, i / 2.0);
			g.setStroke(new BasicStroke(i));
			g.draw(shape);
			g.translate(0, -i / 2.0);
		}

		g.setStroke(stroke);
		grained(g, shape);
		for (int i = 1; i <= AGED_RINGS; i++)
			inner(g, shape, i * AGED_STEP * scale, AGED_EDGE);

		rim(g, box, scale, hand);
	}

	/**
	 * Inks the edge of a sheet, over whatever was painted on it since.
	 *
	 * @param g the graphics
	 * @param box the sheet's box
	 * @param scale the window scale
	 * @param hand whose drawing it is
	 */
	static void rim(Graphics2D g, Rectangle2D box, double scale, Hand hand)
	{
		if (!wanders(box, scale))
		{
			ink(g, box, Part.SHEET.edge, 1.5 * scale, scale, hand, 20, true);
			return;
		}

		Shape shape = wandering(box, scale, hand);
		Stroke stroke = g.getStroke();
		g.setColor(Part.SHEET.edge);
		g.setStroke(round(1.7 * scale));
		g.draw(shape);
		Rectangle2D bounds = bounds(shape);
		AffineTransform again = AffineTransform.getTranslateInstance(bounds.getCenterX(), bounds.getCenterY());
		again.rotate(0.0011 * hand.loose);
		again.scale(1 - 1.6 * scale / bounds.getWidth(), 1 - 2.2 * scale / bounds.getHeight());
		again.translate(-bounds.getCenterX(), -bounds.getCenterY());
		g.setStroke(round(scale));
		g.draw(again.createTransformedShape(shape));
		g.setStroke(stroke);
	}

	/**
	 * Paints an element: coloured in with a pencil and inked round, with a gilt line inside a wax row.
	 *
	 * @param g the graphics
	 * @param shape the outline
	 * @param part what it is made of
	 * @param scale the window scale
	 * @param hand whose drawing it is
	 */
	static void part(Graphics2D g, Shape shape, Part part, double scale, Hand hand)
	{
		Rectangle2D box = bounds(shape);
		PaperPrints.draw(g, around(box, scale), hand, Arrays.asList(part, scale, box.getWidth(), box.getHeight()),
			own -> part(own, box, part, scale, hand), own -> rough(own, box, part.top, part.edge));
	}

	/** Draws a box the quick way, for the few frames until its drawing's turn comes. */
	private static void rough(Graphics2D g, Rectangle2D box, Color fill, Color edge)
	{
		Rectangle2D in = inside(box, 1);
		g.setColor(fill);
		g.fill(in);
		g.setColor(edge);
		g.draw(in);
	}

	/** Gives the room a drawing takes, whose strokes go past its box a little. */
	private static Rectangle2D around(Rectangle2D box, double scale)
	{
		double more = 4 * Math.max(1, scale);
		return new Rectangle2D.Double(box.getX() - more, box.getY() - more, box.getWidth() + 2 * more,
			box.getHeight() + 2 * more);
	}

	private static void part(Graphics2D g, Rectangle2D box, Part part, double scale, Hand hand)
	{
		colour(g, box, part, scale, hand);
		if (part == Part.WAX)
			ink(g, inside(box, 0.5 * scale), GILT_LINE, 0.8 * scale, scale, hand, 23, false);

		Color edge = WindowTheme.mix(part.edge, Part.SHEET.edge, 0.35);
		ink(g, box, edge, Math.max(0.9, part.edgeWidth * scale), scale, hand, 24 + part.ordinal(), true);
	}

	/**
	 * Paints a bar: bare paper, the filled part coloured in, and the ink edge round both.
	 *
	 * @param g the graphics
	 * @param box the box of the whole bar
	 * @param filled the outline of the filled part
	 * @param color the colour of the filled part
	 * @param scale the window scale
	 * @param hand whose drawing it is
	 */
	static void bar(Graphics2D g, Rectangle2D box, Shape filled, Color color, double scale, Hand hand)
	{
		double width = filled.getBounds2D().getWidth();
		PaperPrints.draw(g, around(box, scale), hand,
			Arrays.asList("bar", scale, box.getWidth(), box.getHeight(), width, color),
			own -> bar(own, box, width, color, scale, hand), own ->
			{
				rough(own, box, BARE, Part.GROOVE.edge);
				own.setColor(color);
				own.fill(new Rectangle2D.Double(box.getX() + 1, box.getY() + 1, Math.max(0, width - 2),
					Math.max(1, box.getHeight() - 2)));
			});
	}

	private static void bar(Graphics2D g, Rectangle2D box, double width, Color color, double scale, Hand hand)
	{
		double height = box.getHeight();
		g.setColor(BARE);
		g.fill(inside(box, 0.6));
		if (width > 1)
		{
			Rectangle2D in = new Rectangle2D.Double(box.getX() + 0.8, box.getY() + height * 0.14,
				Math.max(1, width - 1.6), height * 0.72);
			g.setColor(hand.inkOnly ? color : WindowTheme.mix(color, BARE, PALE_BAR));
			g.fill(bowed(in, hand.chance(box, 9), height * 0.06 * hand.loose));
			double wide = Math.max(1.3, height * 0.34);
			g.setColor(color);
			scribble(g, inside(in, wide * 0.4), wide, wide * (1 + 0.32 * hand.loose), height * 0.14 * hand.loose, hand,
				hand.chance(box, 49));
		}

		ink(g, box, Part.GROOVE.edge, Math.max(0.7, Math.min(scale, height * 0.16)), scale, hand, 29, false);
	}

	/**
	 * Paints an element's ink edge alone, for a body that has been filled with something else.
	 *
	 * @param g the graphics
	 * @param shape the outline
	 * @param color the colour of the ink
	 * @param scale the window scale
	 * @param hand whose drawing it is
	 */
	static void edge(Graphics2D g, Shape shape, Color color, double scale, Hand hand)
	{
		Rectangle2D box = bounds(shape);
		PaperPrints.draw(g, around(box, scale), hand,
			Arrays.asList("edge", scale, box.getWidth(), box.getHeight(), color),
			own -> ink(own, box, color, Math.max(1.0, scale), scale, hand, 31, true), own ->
			{
				own.setColor(color);
				own.draw(inside(box, 1));
			});
	}

	/**
	 * Paints the leather header: brown pencil, crossed with a darker one, and a stitched seam.
	 *
	 * @param g the graphics, clipped to the window
	 * @param box the header bounds
	 * @param scale the window scale
	 * @param hand whose drawing it is
	 */
	static void header(Graphics2D g, Rectangle2D box, double scale, Hand hand)
	{
		Paint paint = g.getPaint();
		Stroke stroke = g.getStroke();
		Shape clip = g.getClip();
		Random chance = hand.chance(box, 12);
		g.setPaint(new GradientPaint(0, (float) box.getY(), LEATHER_TOP, 0, (float) box.getMaxY(), LEATHER_BOTTOM));
		Rectangle2D over = new Rectangle2D.Double(box.getX() - 6, box.getY() - 6, box.getWidth() + 12,
			box.getHeight() + 5);
		g.fill(bowed(over, chance, 1.1 * hand.loose * scale));
		if (!hand.inkOnly)
		{
			g.clip(new Rectangle2D.Double(over.getX(), over.getY(), over.getWidth(), over.getHeight() - scale));
			g.setColor(HATCH);
			hatch(g, box, chance, -HATCH_SLANT, scale, hand.loose);
			hatch(g, box, chance, HATCH_SLANT, scale, hand.loose);
			g.setClip(clip);
		}

		g.setColor(STITCH);
		g.setStroke(new BasicStroke((float) (1.2 * scale), BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER, 10f,
			new float[] {(float) (5 * scale), (float) (4 * scale)}, 0f));
		double seam = box.getMaxY() - SEAM * scale;
		Path2D path = new Path2D.Double();
		Hand.line(path, box.getX() + 4 * scale, seam, box.getMaxX() - 4 * scale, seam, hand.chance(box, 13),
			hand.loose * 1.6, 0.5);
		g.draw(path);
		g.setStroke(stroke);
		g.setPaint(paint);
	}

	/** Draws single strokes across a box at one slant, each with its own bend and spacing. */
	private static void hatch(Graphics2D g, Rectangle2D box, Random chance, double slant, double scale, double loose)
	{
		double steep = Math.abs(Math.sin(slant));
		double half = box.getHeight() / steep / 2 + 6;
		double reach = (box.getWidth() + box.getHeight()) / 2;
		Path2D path = new Path2D.Double();
		double x = box.getCenterX() - reach;
		while (x < box.getCenterX() + reach)
		{
			double way = slant + Hand.off(chance, 0.05 * loose);
			double dx = Math.cos(way) * half;
			double dy = Math.sin(way) * half;
			Hand.line(path, x - dx, box.getCenterY() - dy, x + dx, box.getCenterY() + dy, chance, loose * 0.7, 0.5);
			x += HATCH_GAP * scale / steep * (1 + Hand.off(chance, 0.22 * loose));
		}

		g.setStroke(round(HATCH_WIDTH * scale));
		g.draw(path);
	}

	/** Inks the four sides of a box, each gone over twice when the box is to stand out. */
	private static void ink(Graphics2D g, Rectangle2D box, Color color, double width, double scale, Hand hand, int salt,
		boolean twice)
	{
		Random chance = hand.chance(box, salt);
		double small = Math.min(1, box.getHeight() / (FULL_HEIGHT * scale));
		double rough = hand.loose * (0.35 + 0.65 * small);
		double[][] corners = corners(inside(box, (0.6 + 0.7 * hand.loose * small) * scale));
		Stroke stroke = g.getStroke();
		g.setStroke(round(width));
		g.setColor(color);
		for (int pass = 0; pass < (twice ? 2 : 1); pass++)
		{
			Path2D path = new Path2D.Double();
			for (int i = 0; i < 4; i++)
			{
				double[] a = corners[i];
				double[] b = corners[(i + 1) % 4];
				Hand.line(path, a[0], a[1], b[0], b[1], chance, pass == 0 ? rough : rough * AGAIN, 0.75);
			}

			g.draw(path);
		}

		g.setStroke(stroke);
	}

	/** Colours a box in: a pale wash that misses the outline a little, and the pencil over it. */
	private static void colour(Graphics2D g, Rectangle2D box, Part part, double scale, Hand hand)
	{
		Paint was = g.getPaint();
		double small = Math.min(1, box.getHeight() / (FULL_HEIGHT * scale));
		double pale = part == Part.WAX || part == Part.INKED ? PALE_DEEP : PALE;
		g.setColor(hand.inkOnly ? part.top
			: WindowTheme.mix(part.top, BARE, Math.min(0.8, pale * (0.75 + 0.25 * hand.loose))));
		double misses = 0.9 * hand.loose * small * scale;
		g.fill(bowed(inside(box, 0.9 * scale), hand.chance(box, 60 + part.ordinal()), misses));
		double wide = STROKE_WIDTH * scale * Math.min(1.5, 0.9 + box.getHeight() / (260 * scale));
		g.setPaint(new GradientPaint(0, (float) box.getY(), part.top, 0, (float) box.getMaxY() + 1, part.bottom));
		scribble(g, inside(box, (1.5 + 0.9 * hand.loose * small) * scale), wide, wide * (0.98 + 0.2 * hand.loose),
			3.2 * hand.loose * small * scale, hand, hand.chance(box, 40 + part.ordinal()));
		g.setPaint(was);
	}

	/** Goes over a box with one zigzag that leaves slivers bare and stops short of the edge here and there. */
	private static void scribble(Graphics2D g, Rectangle2D box, double wide, double gap, double shy, Hand hand,
		Random chance)
	{
		if (hand.inkOnly)
		{
			g.fill(box);
			return;
		}

		double slant = SLANT + Hand.off(chance, 0.12);
		double c = Math.cos(slant);
		double s = Math.sin(slant);
		double reach = Math.hypot(box.getWidth(), box.getHeight()) / 2;
		Path2D path = new Path2D.Double();
		boolean back = false;
		for (double o = -reach; o <= reach; o += gap * (1 + Hand.off(chance, 0.32 * hand.loose)))
		{
			double x = box.getCenterX() - s * o;
			double y = box.getCenterY() + c * o;
			double enters = Math.max((box.getX() - x) / c, (box.getMaxY() - y) / s) + chance.nextDouble() * shy;
			double leaves = Math.min((box.getMaxX() - x) / c, (box.getY() - y) / s) - chance.nextDouble() * shy;
			if (leaves <= enters)
				continue;

			double from = back ? leaves : enters;
			double to = back ? enters : leaves;
			double bow = Hand.off(chance, Math.min(2.2, (leaves - enters) * 0.03) * hand.loose);
			back = !back;
			if (path.getCurrentPoint() == null)
				path.moveTo(x + c * from, y + s * from);
			else
				path.lineTo(x + c * from, y + s * from);

			path.quadTo(x + c * (from + to) / 2 - s * bow, y + s * (from + to) / 2 + c * bow, x + c * to, y + s * to);
		}

		Stroke stroke = g.getStroke();
		g.setStroke(round(wide));
		g.draw(path);
		g.setStroke(stroke);
	}

	private static BasicStroke round(double width)
	{
		return new BasicStroke((float) width, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND);
	}

	/** Fills a sheet with its colours and the grain of the paper. */
	private static void grained(Graphics2D g, Shape shape)
	{
		Rectangle2D box = bounds(shape);
		Paint paint = g.getPaint();
		g.setPaint(new GradientPaint(0, (float) box.getY(), Part.SHEET.top, 0, (float) box.getMaxY() + 1,
			Part.SHEET.bottom));
		g.fill(shape);
		g.setPaint(paint);
		Shape clip = g.getClip();
		g.clip(shape);
		for (int y = (int) box.getY(); y < box.getMaxY(); y += Grain.SIDE)
		{
			for (int x = (int) box.getX(); x < box.getMaxX(); x += Grain.SIDE)
				g.drawImage(Grain.TILE, x, y, null);
		}

		g.setClip(clip);
	}

	/** Strokes a line just inside an outline. */
	private static void inner(Graphics2D g, Shape shape, double width, Color color)
	{
		Shape clip = g.getClip();
		Stroke stroke = g.getStroke();
		g.clip(shape);
		g.setColor(color);
		g.setStroke(new BasicStroke((float) (2 * width)));
		g.draw(shape);
		g.setStroke(stroke);
		g.setClip(clip);
	}

	/** The grain of the paper, one tile that repeats: short fibres, light and dark, and a few faint stains. */
	private static final class Grain
	{
		private static final int SIDE = 512;
		private static final int FIBRES = 2600;
		private static final int STAINS = 9;
		private static final long SEED = 794;
		private static final Color LIGHT = new Color(255, 248, 226, 34);
		private static final Color DARK = new Color(122, 85, 40, 20);
		private static final BufferedImage TILE = tile();

		private static BufferedImage tile()
		{
			BufferedImage image = new BufferedImage(SIDE, SIDE, BufferedImage.TYPE_INT_ARGB);
			Graphics2D g = image.createGraphics();
			WindowStyle.prepare(g);
			Random random = new Random(SEED);
			for (int i = 0; i < FIBRES; i++)
			{
				double x = random.nextInt(SIDE);
				double y = random.nextInt(SIDE);
				double angle = random.nextDouble() * 2 * Math.PI;
				double length = 2 + random.nextInt(9);
				g.setColor(random.nextInt(3) == 0 ? LIGHT : DARK);
				g.draw(new Line2D.Double(x, y, x + Math.cos(angle) * length, y + Math.sin(angle) * length));
			}

			for (int i = 0; i < STAINS; i++)
				stain(g, random);

			g.dispose();
			return image;
		}

		/** Paints a stain that lies wholly inside the tile, so the tile repeats without a cut edge. */
		private static void stain(Graphics2D g, Random random)
		{
			int radius = 60 + random.nextInt(120);
			int x = radius + random.nextInt(SIDE - 2 * radius);
			int y = radius + random.nextInt(SIDE - 2 * radius);
			g.setPaint(new RadialGradientPaint(x, y, radius, new float[] {0f, 0.7f, 1f}, new Color[]
			{
				new Color(138, 94, 38, 26), new Color(138, 94, 38, 14), new Color(138, 94, 38, 0)
			}));
			g.fillOval(x - radius, y - radius, 2 * radius, 2 * radius);
		}
	}
}
