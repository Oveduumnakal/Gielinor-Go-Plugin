/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Composite;
import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.Stroke;
import java.awt.geom.AffineTransform;
import java.awt.geom.Path2D;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.util.HashMap;
import java.util.Map;
import java.util.Random;
import java.util.function.BiConsumer;

/**
 * Shows a part of the window, a menu or a pop-up building up: from small triangles, the way creatures build up from
 * theirs, in the Tessellation animation, or line by line in the Sketch one ({@link SketchReveal}). In Tessellation the
 * part is painted as usual into a picture off screen, cut into a lattice of triangles of mixed sizes, and each triangle
 * shows once the growth, spreading out from the place the part came from (the jar button, the tab clicked, the
 * pointer), reaches it. A triangle eases in over the last fifth of the growth with a glow of its own colour on its
 * edge. Run backwards, the same growth folds the part back into its source. A part can also be held as a picture and
 * cleared away from the source outward, ahead of what takes its place. Triangles come in three sizes, each twice the
 * one below, and each sets off a little early or late ({@link ShardVariety}), so the growing edge is ragged. Each time
 * a part opens it is cut in another of the patterns ({@link #renew}, {@link ShardPattern}), of which the triangles are
 * one; what is said here of triangles goes for the shards of all of them, though not the three sizes. They are
 * sized to the part: the main window is about 45 of the smallest across, and smaller parts use smaller triangles in
 * proportion, as do their times ({@link WindowAnimation#buildMs}). What folds away starts {@link #HEAD_START} of the
 * way in, so it shows at once. One reveal is kept per place that uses it, holding its picture and lattice between
 * frames. Holds no RuneLite types.
 */
final class UiReveal
{
	/** The share of the growth over which one triangle eases in. */
	static final double FRONT = 0.2;

	/**
	 * How far into its movement a closing window or a leaving page starts, so triangles go on the first frame after
	 * the click and not only once the growth has reached the first of them.
	 */
	static final double HEAD_START = 0.12;

	/** The smallest triangle side, in pixels. */
	static final double MIN_CELL = 3;

	/** The triangle side of the main window as a share of the square root of its area: the medium size. */
	static final double MAIN_CELL_SHARE = 11.2 / Math.sqrt(500.0 * 330.0);

	private static final double ROW = Math.sqrt(3) / 2;
	private static final int BINS = 4;

	/** How many times a triangle may be split in four: twice, which makes three sizes. */
	private static final int MOST_SPLITS = 2;

	/** The chance that one of the biggest triangles is split in four. */
	private static final double FIRST_SPLIT = 0.72;

	/** The chance that each of those four is split again. */
	private static final double SECOND_SPLIT = 0.6;

	/** Picks the pattern of sizes. It is fixed, so a part whose source moves while it grows keeps its triangles. */
	private static final long PATTERN = 566;

	private static final double FIRST_OPACITY = 0.55;
	private static final double GLOW_FILL = 0.34;
	private static final double GLOW_EDGE = 0.8;
	private static final int GLOW_MIN_ALPHA = 40;
	private static final int GLOW_STEPS = 6;
	private static final double FAINTEST_GLOW = 0.1;

	/**
	 * How big a shard is on average in the patterns other than the triangles, as a multiple of {@link Lattice#cell}
	 * squared: twice what the triangles are on average.
	 */
	static final double TILE_AREA = 1.45;

	private final ShardPicker picker;
	private ShardPattern pattern = ShardPattern.TRIANGLES;
	private Hand hand = Hand.steady();
	private BufferedImage image;
	private Lattice lattice;
	private Rectangle held;
	private final SketchReveal sketch = new SketchReveal();
	private WindowStyle heldStyle;

	/** What the picture shows, as the caller told it apart, or null when the next frame must paint it again. */
	private Object pictured;
	private Dimension picturedSize;

	/** Creates a reveal that picks its patterns by itself. */
	UiReveal()
	{
		this(new ShardPicker());
	}

	/** @param picker picks the patterns; parts that show one after another in the same place share one */
	UiReveal(ShardPicker picker)
	{
		this.picker = picker;
	}

	/**
	 * Picks a new pattern, a new way to draw in Sketch and a new hand to be drawn by, for a part that opens now.
	 * They stay until the next call, so a part closes the way it opened. Before the first call it is the triangles,
	 * and lines and colours outward.
	 */
	void renew()
	{
		pattern = picker.next();
		hand = Hand.next();
		sketch.renew(picker.nextMix());
	}

	/**
	 * Cuts in a pattern picked elsewhere. Another pattern than before means another part, which also gets a new way to
	 * be drawn in Sketch.
	 *
	 * @param next the pattern to cut in from now on
	 */
	void cutIn(ShardPattern next)
	{
		if (next == pattern)
			return;

		pattern = next;
		hand = Hand.next();
		sketch.renew(picker.nextMix());
	}

	/** @return the hand the part is drawn by in the Field journal, the same one until the next part opens */
	Hand hand()
	{
		return hand;
	}

	/** @return how parts are drawn in Sketch now */
	SketchMix mix()
	{
		return sketch.mix();
	}

	/** @return the pattern parts are cut in now */
	ShardPattern pattern()
	{
		return pattern;
	}

	/**
	 * Gives the side of the smallest triangles a part is cut into; the others are two and four times as big.
	 *
	 * @param width the part's width in pixels
	 * @param height the part's height in pixels
	 * @return the side in pixels, in half pixels, never below {@link #MIN_CELL}
	 */
	static double cell(double width, double height)
	{
		double side = MAIN_CELL_SHARE * Math.sqrt(Math.max(0.0, width * height));
		return Math.max(MIN_CELL, Math.round(side * 2) / 2.0);
	}

	/**
	 * Gives how far a triangle has come in.
	 *
	 * @param progress how far the growth has come, from 0 to 1
	 * @param key when the triangle starts, from 0 (at the source) to 1 (farthest away)
	 * @return 0 before it starts, 1 once it is in, between while it eases in
	 */
	static double arrival(double progress, double key)
	{
		double q = (progress - key * (1.0 - FRONT)) / FRONT;
		return Math.max(0.0, Math.min(1.0, q));
	}

	/**
	 * Gives the colour of the glow on a triangle's edge: the triangle's own colour, lighter and a little richer.
	 *
	 * @param rgb the triangle's colour, as 0xRRGGBB
	 * @return the glow colour, opaque
	 */
	static Color glow(int rgb)
	{
		float[] hsb = Color.RGBtoHSB(rgb >> 16 & 0xFF, rgb >> 8 & 0xFF, rgb & 0xFF, null);
		float hue = hsb[0];
		float sat = hsb[1];
		float max = hsb[2];
		double light = max * (1 - sat / 2);
		double hslSat = light <= 0 || light >= 1 ? 0 : (max - light) / Math.min(light, 1 - light);
		double nextLight = Math.min(0.8, light + 0.2 + 0.14 * hslSat);
		double nextSat = hslSat > 0.08 ? Math.min(1.0, hslSat + 0.2) : hslSat;
		double nextMax = nextLight + nextSat * Math.min(nextLight, 1 - nextLight);
		double hsbSat = nextMax <= 0 ? 0 : 2 * (1 - nextLight / nextMax);
		return Color.getHSBColor(hue, (float) hsbSat, (float) nextMax);
	}

	/**
	 * Paints a part, built up as far as the growth has come. At 1 or more it is simply painted.
	 *
	 * @param g the graphics
	 * @param style the style the part paints in
	 * @param area the part's bounds, with its shadow, in the graphics' units
	 * @param source where the growth starts, in the graphics' units; it may lie outside the part
	 * @param progress how far the growth has come, from 0 (nothing) to 1 (all of it)
	 * @param painter paints the part, given the graphics to paint on and the style to paint in, whose glass reads the
	 *     scene where the part really is
	 */
	void paint(Graphics2D g, WindowStyle style, Rectangle2D area, Point2D source, double progress,
		BiConsumer<Graphics2D, WindowStyle> painter)
	{
		paint(g, style, area, source, progress, null, painter);
	}

	/**
	 * Paints a part as {@link #paint(Graphics2D, WindowStyle, Rectangle2D, Point2D, double, BiConsumer)} does, but
	 * paints its picture again only when what it shows has changed. Painting a whole window takes longer than cutting
	 * it into triangles, and doing both on every frame of the growth made the game stutter.
	 *
	 * @param g the graphics
	 * @param style the style the part paints in
	 * @param area the part's bounds, with its shadow, in the graphics' units
	 * @param source where the growth starts, in the graphics' units; it may lie outside the part
	 * @param progress how far the growth has come, from 0 (nothing) to 1 (all of it)
	 * @param content tells what the part shows now from what it showed before, by its equals; null for a part that
	 *     changes all the time and is painted on every frame
	 * @param painter paints the part, given the graphics to paint on and the style to paint in
	 */
	void paint(Graphics2D g, WindowStyle style, Rectangle2D area, Point2D source, double progress, Object content,
		BiConsumer<Graphics2D, WindowStyle> painter)
	{
		if (progress >= 1.0)
		{
			pictured = null;
			Shape onDevice = g.getTransform().createTransformedShape(area);
			rest(style, onDevice.getBounds());
			painter.accept(g, style);
			return;
		}

		if (progress <= 0.0 || area.isEmpty())
		{
			sketch.rest();
			return;
		}

		AffineTransform toDevice = g.getTransform();
		Rectangle onDevice = toDevice.createTransformedShape(area).getBounds();
		if (onDevice.isEmpty())
			return;

		held = null;
		picture(g, style, onDevice, content, painter);
		Point2D from = toDevice.transform(source, null);
		if (style.animation() == WindowAnimation.SKETCH)
			sketch.paint(g, image, onDevice, from, progress, style,
				style.theme().paper() ? () -> inked(g, style, onDevice, painter) : null);
		else
			shatter(g, image, onDevice, from, progress, false);
	}

	/**
	 * Paints a part that is there in full, from its picture while what it shows has not changed.
	 *
	 * @param g the graphics
	 * @param style the style the part paints in
	 * @param area the part's bounds, with its shadow, in the graphics' units
	 * @param content tells what the part shows now from what it showed before, by its equals; null to paint the part
	 *     itself, for one that is moving
	 * @param painter paints the part, given the graphics to paint on and the style to paint in
	 */
	void whole(Graphics2D g, WindowStyle style, Rectangle2D area, Object content,
		BiConsumer<Graphics2D, WindowStyle> painter)
	{
		AffineTransform toDevice = g.getTransform();
		Rectangle onDevice = toDevice.createTransformedShape(area).getBounds();
		rest(style, onDevice);
		if (content == null || onDevice.isEmpty())
		{
			pictured = null;
			painter.accept(g, style);
			return;
		}

		held = null;
		picture(g, style, onDevice, content, painter);
		g.setTransform(new AffineTransform());
		g.drawImage(image, onDevice.x, onDevice.y, onDevice.x + onDevice.width, onDevice.y + onDevice.height, 0, 0,
			onDevice.width, onDevice.height, null);
		g.setTransform(toDevice);
	}

	private void rest(WindowStyle style, Rectangle onDevice)
	{
		sketch.rest();
		if (style.animation() == WindowAnimation.SKETCH && !onDevice.isEmpty())
			sketch.ready(onDevice, style.scale());
	}

	/** Makes the picture show a part, painting it only when its content or its size is not what it shows already. */
	private void picture(Graphics2D g, WindowStyle style, Rectangle onDevice, Object content,
		BiConsumer<Graphics2D, WindowStyle> painter)
	{
		if (content != null && content.equals(pictured) && onDevice.getSize().equals(picturedSize))
			return;

		pictured = null;
		long rough = PaperPrints.roughs();
		render(g, style, onDevice, painter);
		pictured = PaperPrints.roughs() == rough ? content : null;
		picturedSize = onDevice.getSize();
	}

	/**
	 * Paints a part into this reveal's picture and keeps it there, without showing it, for {@link #clear} to take away.
	 *
	 * @param g the graphics the part would be painted on
	 * @param style the style the part paints in
	 * @param area the part's bounds, in the graphics' units
	 * @param painter paints the part
	 */
	void hold(Graphics2D g, WindowStyle style, Rectangle2D area, BiConsumer<Graphics2D, WindowStyle> painter)
	{
		AffineTransform toDevice = g.getTransform();
		pictured = null;
		heldStyle = style;
		held = toDevice.createTransformedShape(area).getBounds();
		if (!held.isEmpty())
			PaperPrints.whole(() -> render(g, style, held, painter));
	}

	/**
	 * Paints what is left of the held part as it clears away, from the source outward: the triangle nearest the source
	 * goes first, so something else can grow from the same source behind it. Nothing is painted when no part is held or
	 * its size has changed since.
	 *
	 * @param g the graphics
	 * @param area the part's bounds now, in the graphics' units
	 * @param source where the clearing starts, in the graphics' units
	 * @param gone how far the clearing has come, from 0 (all of the part is there) to 1 (nothing is)
	 */
	void clear(Graphics2D g, Rectangle2D area, Point2D source, double gone)
	{
		AffineTransform toDevice = g.getTransform();
		Rectangle onDevice = toDevice.createTransformedShape(area).getBounds();
		if (gone >= 1.0 || held == null || held.isEmpty() || !held.getSize().equals(onDevice.getSize()))
			return;

		Point2D from = toDevice.transform(source, null);
		if (heldStyle.animation() == WindowAnimation.SKETCH)
			sketch.clear(g, image, onDevice, from, Math.max(0.0, gone));
		else
			shatter(g, image, onDevice, from, Math.max(0.0, gone), true);
	}

	/** Forgets the held part and its picture. */
	void release()
	{
		held = null;
		heldStyle = null;
		image = null;
		pictured = null;
	}

	private void render(Graphics2D g, WindowStyle style, Rectangle onDevice,
		BiConsumer<Graphics2D, WindowStyle> painter)
	{
		render(g, style, onDevice, painter, picture(onDevice.width, onDevice.height));
	}

	/** Paints a part without its pencil strokes, which the pen of the Sketch animation would take for lines. */
	private static BufferedImage inked(Graphics2D g, WindowStyle style, Rectangle onDevice,
		BiConsumer<Graphics2D, WindowStyle> painter)
	{
		BufferedImage out = new BufferedImage(onDevice.width, onDevice.height, BufferedImage.TYPE_INT_ARGB_PRE);
		PaperPrints.whole(() -> render(g, style.inkOnly(), onDevice, painter, out));
		PaperPrints.enough();
		return out;
	}

	private static void render(Graphics2D g, WindowStyle style, Rectangle onDevice,
		BiConsumer<Graphics2D, WindowStyle> painter, BufferedImage picture)
	{
		Graphics2D off = picture.createGraphics();
		try
		{
			off.setRenderingHints(g.getRenderingHints());
			off.setFont(g.getFont());
			AffineTransform shifted = AffineTransform.getTranslateInstance(-onDevice.x, -onDevice.y);
			shifted.concatenate(g.getTransform());
			off.setTransform(shifted);
			painter.accept(off, style.shifted(onDevice.x, onDevice.y));
		}
		finally
		{
			off.dispose();
		}
	}

	private void shatter(Graphics2D g, BufferedImage picture, Rectangle onDevice, Point2D from, double progress,
		boolean clearing)
	{
		Lattice cut = lattice(onDevice.width, onDevice.height, from.getX() - onDevice.x, from.getY() - onDevice.y);
		AffineTransform savedTransform = g.getTransform();
		Composite savedComposite = g.getComposite();
		Object savedAntialias = g.getRenderingHint(RenderingHints.KEY_ANTIALIASING);
		Stroke savedStroke = g.getStroke();
		try
		{
			g.setTransform(AffineTransform.getTranslateInstance(onDevice.x, onDevice.y));
			g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
			draw(g, picture, cut, progress, clearing, savedComposite);
		}
		finally
		{
			g.setTransform(savedTransform);
			g.setComposite(savedComposite);
			g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, savedAntialias);
			g.setStroke(savedStroke);
		}
	}

	private BufferedImage picture(int width, int height)
	{
		if (image == null || image.getWidth() < width || image.getHeight() < height
			|| image.getWidth() > 2 * width && image.getHeight() > 2 * height)
		{
			image = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB_PRE);
			return image;
		}

		Graphics2D clear = image.createGraphics();
		clear.setComposite(AlphaComposite.Clear);
		clear.fillRect(0, 0, image.getWidth(), image.getHeight());
		clear.dispose();
		return image;
	}

	private Lattice lattice(int width, int height, double fromX, double fromY)
	{
		if (lattice == null || lattice.pattern != pattern || !lattice.fits(width, height, fromX, fromY))
			lattice = new Lattice(pattern, width, height, cell(width, height), fromX, fromY);

		return lattice;
	}

	private static void draw(Graphics2D g, BufferedImage picture, Lattice cut, double progress, boolean clearing,
		Composite under)
	{
		float own = under instanceof AlphaComposite ? ((AlphaComposite) under).getAlpha() : 1f;
		Path2D.Float done = new Path2D.Float(Path2D.WIND_NON_ZERO);
		Path2D.Float[] easing = new Path2D.Float[BINS];
		for (int i = 0; i < BINS; i++)
			easing[i] = new Path2D.Float(Path2D.WIND_NON_ZERO);

		int count = cut.size();
		double[] heat = new double[count];
		for (int i = 0; i < count; i++)
		{
			double arrived = arrival(progress, cut.key[i]);
			double q = clearing ? 1.0 - arrived : arrived;
			if (q <= 0)
				continue;

			if (q >= 1)
			{
				cut.add(done, i);
				continue;
			}

			double eased = Easing.OUT_CUBIC.apply(q);
			heat[i] = 1.0 - eased;
			cut.add(easing[Math.min(BINS - 1, (int) (eased * BINS))], i);
		}

		Shape clip = g.getClip();
		g.setComposite(AlphaComposite.SrcOver.derive(own));
		g.clip(done);
		g.drawImage(picture, 0, 0, null);
		g.setClip(clip);
		for (int i = 0; i < BINS; i++)
		{
			double opacity = FIRST_OPACITY + (1.0 - FIRST_OPACITY) * (i + 0.5) / BINS;
			g.setComposite(AlphaComposite.SrcOver.derive((float) (own * opacity)));
			g.clip(easing[i]);
			g.drawImage(picture, 0, 0, null);
			g.setClip(clip);
		}

		Map<Integer, Path2D.Float> glows = new HashMap<>();
		for (int i = 0; i < count; i++)
		{
			if (heat[i] < FAINTEST_GLOW)
				continue;

			int argb = picture.getRGB(cut.sampleX(i, picture.getWidth()), cut.sampleY(i, picture.getHeight()));
			int alpha = argb >>> 24;
			if (alpha < GLOW_MIN_ALPHA)
				continue;

			int strength = Math.min(GLOW_STEPS - 1, (int) (heat[i] * alpha / 255.0 * GLOW_STEPS));
			int bucket = (argb & 0xF0F0F0) << 4 | strength;
			cut.add(glows.computeIfAbsent(bucket, b -> new Path2D.Float(Path2D.WIND_NON_ZERO)), i);
		}

		float edge = (float) Math.max(0.5, Math.min(1.6, cut.cell * 0.06));
		g.setStroke(new BasicStroke(edge, BasicStroke.CAP_BUTT, BasicStroke.JOIN_BEVEL));
		for (Map.Entry<Integer, Path2D.Float> each : glows.entrySet())
		{
			int bucket = each.getKey();
			double strength = ((bucket & 0xF) + 0.5) / GLOW_STEPS;
			int rgb = bucket >>> 4 & 0xF0F0F0 | 0x080808;
			g.setColor(glow(rgb));
			g.setComposite(AlphaComposite.SrcOver.derive((float) Math.min(1.0, own * strength * GLOW_FILL)));
			g.fill(each.getValue());
			g.setComposite(AlphaComposite.SrcOver.derive((float) Math.min(1.0, own * strength * GLOW_EDGE)));
			g.draw(each.getValue());
		}
	}

	/** Cuts big triangles into smaller ones by chance and keeps what comes out. */
	private static final class Cutter
	{
		private final Random random;
		private final ShardSheet sheet;

		private Cutter(Random random, int room)
		{
			this.random = random;
			sheet = new ShardSheet(room);
		}

		/**
		 * Keeps a triangle, or splits it in four at the middles of its sides and does the same with each. One with
		 * next to no area, at the edge of the part, is dropped.
		 *
		 * @param a a corner
		 * @param b another
		 * @param c the third
		 * @param split how many times it has been split already
		 */
		private void cut(double[] a, double[] b, double[] c, int split)
		{
			if (split < MOST_SPLITS && random.nextDouble() < (split == 0 ? FIRST_SPLIT : SECOND_SPLIT))
			{
				double[] ab = middle(a, b);
				double[] bc = middle(b, c);
				double[] ca = middle(c, a);
				cut(a, ab, ca, split + 1);
				cut(ab, b, bc, split + 1);
				cut(ca, bc, c, split + 1);
				cut(ab, bc, ca, split + 1);
				return;
			}

			int steps = 1 << MOST_SPLITS - split;
			double[] corners = new double[6 * steps];
			side(corners, 0, a, b, steps);
			side(corners, 2 * steps, b, c, steps);
			side(corners, 4 * steps, c, a, steps);
			sheet.add(corners, corners.length, 1.0 - split / (double) MOST_SPLITS);
		}

		/**
		 * Puts a corner at every place along a side where a smaller neighbour may end, so both are drawn along the very
		 * same lines and no pixel is left bare between them.
		 */
		private static void side(double[] corners, int at, double[] from, double[] to, int steps)
		{
			for (int i = 0; i < steps; i++)
			{
				corners[at + 2 * i] = from[0] + (to[0] - from[0]) * i / steps;
				corners[at + 2 * i + 1] = from[1] + (to[1] - from[1]) * i / steps;
			}
		}

		private static double[] middle(double[] a, double[] b)
		{
			return new double[] {(a[0] + b[0]) / 2, (a[1] + b[1]) / 2};
		}
	}

	/**
	 * A part's area cut into shards in one of the patterns, each with the time it starts. In {@link
	 * ShardPattern#TRIANGLES} rows of big triangles alternate pointing up and down; the outer ones are clipped to the
	 * area, and most are split in four, some of those once more. The other patterns repeat a few tiles ({@link
	 * Tiling}). A shard's start is its distance from the source, moved a little early or late, a small one by more than
	 * a big one, then scaled so the first starts at 0 and the last at 1.
	 */
	static final class Lattice
	{
		final ShardPattern pattern;
		final int width;
		final int height;
		final double cell;
		final double fromX;
		final double fromY;

		/** The corners of all shards, x and y in turn. */
		final float[] points;

		/** Where each shard's corners start in {@link #points}, and at the end where the last one's stop. */
		final int[] starts;
		final double[] key;

		Lattice(ShardPattern pattern, int width, int height, double cell, double fromX, double fromY)
		{
			this.pattern = pattern;
			this.width = width;
			this.height = height;
			this.cell = cell;
			this.fromX = fromX;
			this.fromY = fromY;
			Random random = new Random(PATTERN);
			ShardSheet sheet = pattern.tiling() == null ? triangles(random)
				: pattern.tiling().cut(width, height, TILE_AREA * cell * cell);
			points = sheet.points();
			starts = sheet.starts();
			key = keys(sheet, random);
		}

		private ShardSheet triangles(Random random)
		{
			double big = cell * (1 << MOST_SPLITS);
			double rowHeight = big * ROW;
			int rows = (int) Math.ceil(height / rowHeight);
			int cols = (int) Math.ceil(width / big) + 2;
			Cutter cutter = new Cutter(random, rows * (cols + 1) * 2 << 2 * MOST_SPLITS);
			for (int r = 0; r < rows; r++)
			{
				for (int c = 0; c <= cols; c++)
				{
					double[] topLeft = vertex(r, c, big);
					double[] topRight = vertex(r, c + 1, big);
					double[] bottomLeft = vertex(r + 1, c, big);
					double[] bottomRight = vertex(r + 1, c + 1, big);
					if (r % 2 == 0)
					{
						cutter.cut(topLeft, topRight, bottomLeft, 0);
						cutter.cut(bottomLeft, bottomRight, topRight, 0);
					}
					else
					{
						cutter.cut(bottomLeft, bottomRight, topLeft, 0);
						cutter.cut(topLeft, topRight, bottomRight, 0);
					}
				}
			}

			return cutter.sheet;
		}

		/** @return how many shards there are */
		int size()
		{
			return starts.length - 1;
		}

		boolean fits(int w, int h, double x, double y)
		{
			return w == width && h == height && Math.abs(x - fromX) < 0.5 && Math.abs(y - fromY) < 0.5;
		}

		private double[] vertex(int row, int col, double side)
		{
			double x = (col - 1) * side + (row % 2 == 1 ? side / 2 : 0);
			double y = row * side * ROW;
			return new double[]{ShardSheet.halvable(Math.max(0, Math.min(width, x)), MOST_SPLITS),
				ShardSheet.halvable(Math.max(0, Math.min(height, y)), MOST_SPLITS)};
		}

		private double[] keys(ShardSheet sheet, Random random)
		{
			int count = size();
			double[] out = new double[count];
			double near = Double.MAX_VALUE;
			double reach = 0;
			for (int i = 0; i < count; i++)
			{
				out[i] = Math.hypot(middle(i, 0) - fromX, middle(i, 1) - fromY);
				near = Math.min(near, out[i]);
				reach = Math.max(reach, out[i]);
			}

			reach -= near;
			double first = Double.MAX_VALUE;
			double last = -Double.MAX_VALUE;
			for (int i = 0; i < count; i++)
			{
				out[i] += reach * ShardVariety.shift(random, sheet.size(i));
				first = Math.min(first, out[i]);
				last = Math.max(last, out[i]);
			}

			double span = last - first;
			for (int i = 0; i < count; i++)
				out[i] = span <= 0 ? 0 : (out[i] - first) / span;

			return out;
		}

		void add(Path2D.Float path, int i)
		{
			int first = starts[i];
			path.moveTo(points[first], points[first + 1]);
			for (int o = first + 2; o < starts[i + 1]; o += 2)
				path.lineTo(points[o], points[o + 1]);

			path.closePath();
		}

		/** Gives the middle of a shard's corners, across for axis 0 and down for axis 1. */
		private double middle(int i, int axis)
		{
			double sum = 0;
			for (int o = starts[i]; o < starts[i + 1]; o += 2)
				sum += points[o + axis];

			return 2 * sum / (starts[i + 1] - starts[i]);
		}

		Shape shard(int i)
		{
			Path2D.Float path = new Path2D.Float();
			add(path, i);
			return path;
		}

		int sampleX(int i, int limit)
		{
			return Math.max(0, Math.min(limit - 1, (int) middle(i, 0)));
		}

		int sampleY(int i, int limit)
		{
			return Math.max(0, Math.min(limit - 1, (int) middle(i, 1)));
		}
	}
}
