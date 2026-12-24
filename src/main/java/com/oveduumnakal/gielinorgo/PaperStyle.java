/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Composite;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.Paint;
import java.awt.RadialGradientPaint;
import java.awt.Rectangle;
import java.awt.Shape;
import java.awt.Stroke;
import java.awt.TexturePaint;
import java.awt.geom.Line2D;
import java.awt.geom.Rectangle2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.util.Random;

/**
 * Paints the Field journal theme: parchment with a grain, thin ink edges, a leather header with a stitched seam and a
 * wax-red lead row. {@link WindowStyle} calls it where the other themes paint flat fills or glass, with the outline
 * it would have used itself, so nothing here decides where anything sits. Holds no RuneLite types.
 */
final class PaperStyle
{
	/** What a piece of the window is made of. */
	enum Part
	{
		/** The window, a pinned box or a pop-up. */
		SHEET(0xEDDDB4, 0xDFCB98, 0x4A3018, 1.6, 1.0f),
		/** A boxed section of a page: a lighter slip with a fine second line inside it. */
		SLIP(0xF6EBCD, 0xF1E3BF, 0x8A6A3E, 1.0, 0.6f),
		/** A row of a list. */
		ROW(0xF2E6C5, 0xECDDB5, 0xA98C5E, 1.0, 0f),
		/** The lead row, and anything else picked: red wax with a gilt line inside it. */
		WAX(0x9C3A2C, 0x7A241B, 0x4E130D, 1.4, 0.5f),
		/** A tab that is not selected. */
		TAB(0xD6BE8A, 0xC6AB72, 0x4A3018, 1.0, 0f),
		/** The selected tab. */
		TAB_ON(0xF7EDD0, 0xEDDDB4, 0x4A3018, 1.2, 0f),
		/** A button or a chip. */
		CHIP(0xF3E5C0, 0xDCC590, 0x6B4A28, 1.0, 0f),
		/** A button or a chip that stands out: blue ink. */
		INKED(0x3A6D90, 0x274E69, 0x1B374A, 1.0, 0f),
		/** A button or a tab that is switched off. */
		OFF(0xD3BF92, 0xC9B485, 0xA08657, 1.0, 0f),
		/** A groove: a text box, a scroll bar's track or an empty bar. */
		GROOVE(0xEFE2BF, 0xF7EED6, 0x8A6A3E, 1.0, 0f);

		private final Color top;
		private final Color bottom;
		private final Color edge;
		private final double edgeWidth;
		private final float grain;

		Part(int top, int bottom, int edge, double edgeWidth, float grain)
		{
			this.top = new Color(top);
			this.bottom = new Color(bottom);
			this.edge = new Color(edge);
			this.edgeWidth = edgeWidth;
			this.grain = grain;
		}
	}

	/** The colour weak text is mixed towards until it reads. */
	private static final Color INK = new Color(0x1C1006);

	/** The largest corner radius, at scale 1. */
	private static final double CORNER = 3;

	/** The corner radius as a share of the element's height. */
	private static final double CORNER_SHARE = 0.2;

	/** How far the fine line inside a slip or a wax row sits from the edge, at scale 1. */
	private static final double INSET = 3;

	/** The least height, at scale 1, of a slip that has a fine line inside it. */
	private static final double LINED_HEIGHT = 40;

	/** The most of a bar's height its edge takes at the top and at the bottom, so a thin bar still shows its fill. */
	private static final double BAR_EDGE_SHARE = 0.12;

	private static final Color FINE_LINE = new Color(138, 106, 62, 110);
	private static final Color GILT_LINE = new Color(240, 201, 138, 190);
	private static final Color AGED_EDGE = new Color(122, 78, 28, 10);
	private static final Color LEATHER_TOP = new Color(0x6B4425);
	private static final Color LEATHER_BOTTOM = new Color(0x54331A);
	private static final Color STITCH = new Color(232, 207, 152, 120);
	private static final Color DROP = new Color(0, 0, 0, 20);
	private static final int AGED_RINGS = 8;
	private static final double AGED_STEP = 1.8;
	private static final int DROP_STEPS = 5;

	private PaperStyle()
	{
	}

	/**
	 * Gives the outline of an element: a rectangle with slightly soft corners.
	 *
	 * @param box the element's box
	 * @param scale the window scale
	 * @return the outline
	 */
	static Shape shape(Rectangle2D box, double scale)
	{
		double arc = 2 * Math.min(Math.min(box.getWidth(), box.getHeight()) * CORNER_SHARE, CORNER * scale);
		return new RoundRectangle2D.Double(box.getX(), box.getY(), box.getWidth(), box.getHeight(), arc, arc);
	}

	/**
	 * Gives the filled part of a bar.
	 *
	 * @param box the box of the whole bar
	 * @param fraction the filled share, from 0 to 1
	 * @param scale the window scale
	 * @return the outline of the filled part
	 */
	static Shape filled(Rectangle2D box, double fraction, double scale)
	{
		double width = box.getWidth() * Math.max(0.0, Math.min(1.0, fraction));
		return shape(new Rectangle2D.Double(box.getX(), box.getY(), width, box.getHeight()), scale);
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
	 * @param shape the outline
	 * @param scale the window scale
	 */
	static void sheet(Graphics2D g, Shape shape, double scale)
	{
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
		fill(g, shape, Part.SHEET);
		for (int i = 1; i <= AGED_RINGS; i++)
			inner(g, shape, i * AGED_STEP * scale, AGED_EDGE);

		edge(g, shape, Part.SHEET, scale);
	}

	/**
	 * Paints an element: its fill, its grain and its ink edge, and the fine line inside a slip or a wax row.
	 *
	 * @param g the graphics
	 * @param shape the outline
	 * @param part what it is made of
	 * @param scale the window scale
	 */
	static void part(Graphics2D g, Shape shape, Part part, double scale)
	{
		fill(g, shape, part);
		edge(g, shape, part, scale);
		boolean lined = part == Part.SLIP && shape.getBounds2D()
			.getHeight() > LINED_HEIGHT * scale;
		if (lined || part == Part.WAX)
			fineLine(g, shape, part == Part.WAX ? GILT_LINE : FINE_LINE, scale);
	}

	/**
	 * Paints a bar: a groove, the filled part in it, and the ink edge over both.
	 *
	 * @param g the graphics
	 * @param shape the outline of the whole bar
	 * @param filled the outline of the filled part
	 * @param color the colour of the filled part
	 * @param scale the window scale
	 */
	static void bar(Graphics2D g, Shape shape, Shape filled, Color color, double scale)
	{
		fill(g, shape, Part.GROOVE);
		Shape clip = g.getClip();
		g.clip(shape);
		g.setColor(color);
		g.fill(filled);
		g.setClip(clip);
		double height = shape.getBounds2D()
			.getHeight();
		inner(g, shape, Math.min(Math.max(1.0, scale), height * BAR_EDGE_SHARE), Part.GROOVE.edge);
	}

	/**
	 * Paints an element's ink edge alone, for a body that has been filled with something else.
	 *
	 * @param g the graphics
	 * @param shape the outline
	 * @param color the colour of the ink
	 * @param scale the window scale
	 */
	static void edge(Graphics2D g, Shape shape, Color color, double scale)
	{
		inner(g, shape, Math.max(1.0, scale), color);
	}

	/**
	 * Paints the leather header with its stitched seam.
	 *
	 * @param g the graphics
	 * @param box the header bounds
	 * @param scale the window scale
	 */
	static void header(Graphics2D g, Rectangle2D box, double scale)
	{
		Paint paint = g.getPaint();
		Stroke stroke = g.getStroke();
		g.setPaint(new GradientPaint(0, (float) box.getY(), LEATHER_TOP, 0, (float) box.getMaxY(), LEATHER_BOTTOM));
		g.fill(box);
		double seam = box.getMaxY() - INSET * scale;
		g.setColor(STITCH);
		g.setStroke(new BasicStroke((float) (1.2 * scale), BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER, 10f,
			new float[] {(float) (5 * scale), (float) (4 * scale)}, 0f));
		g.draw(new Line2D.Double(box.getX(), seam, box.getMaxX(), seam));
		g.setStroke(stroke);
		g.setPaint(paint);
	}

	private static void fill(Graphics2D g, Shape shape, Part part)
	{
		Rectangle2D box = shape.getBounds2D();
		Paint paint = g.getPaint();
		g.setPaint(new GradientPaint(0, (float) box.getY(), part.top, 0, (float) box.getMaxY() + 1, part.bottom));
		g.fill(shape);
		if (part.grain > 0)
		{
			Composite composite = g.getComposite();
			float alpha = composite instanceof AlphaComposite ? ((AlphaComposite) composite).getAlpha() : 1f;
			g.setComposite(AlphaComposite.SrcOver.derive(alpha * part.grain));
			g.setPaint(new TexturePaint(Grain.TILE, new Rectangle((int) box.getX(), (int) box.getY(), Grain.SIDE,
				Grain.SIDE)));
			g.fill(shape);
			g.setComposite(composite);
		}

		g.setPaint(paint);
	}

	private static void edge(Graphics2D g, Shape shape, Part part, double scale)
	{
		inner(g, shape, Math.max(1.0, part.edgeWidth * scale), part.edge);
	}

	/** Strokes a line just inside an outline, so an element never grows past its box. */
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

	private static void fineLine(Graphics2D g, Shape shape, Color color, double scale)
	{
		Rectangle2D box = shape.getBounds2D();
		double by = INSET * scale;
		if (box.getWidth() <= 4 * by || box.getHeight() <= 4 * by)
			return;

		Stroke stroke = g.getStroke();
		g.setColor(color);
		g.setStroke(new BasicStroke((float) (0.8 * scale)));
		g.draw(new Rectangle2D.Double(box.getX() + by, box.getY() + by, box.getWidth() - 2 * by,
			box.getHeight() - 2 * by));
		g.setStroke(stroke);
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
