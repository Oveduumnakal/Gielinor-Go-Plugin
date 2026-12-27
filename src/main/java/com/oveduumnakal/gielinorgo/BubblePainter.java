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
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.Paint;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.Stroke;
import java.awt.geom.AffineTransform;
import java.awt.geom.Area;
import java.awt.geom.Ellipse2D;
import java.awt.geom.NoninvertibleTransformException;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * Paints a {@link BubbleFrame}: the round action bubbles above a wild creature and the abbreviated card beside them.
 * In the Field journal theme the bubbles are drawn by hand ({@link PencilRing}).
 * It draws exactly what the frame says, in its position, size and opacity; the only state it keeps between frames is
 * the card's glass background ({@link GlassPanel}, cached). The bubbles are world objects and have their own fixed
 * colours ({@link JarPalette}); the card follows the window theme of the {@link WindowStyle} it is given, on tinted
 * glass. Everything is drawn with vector shapes, bundled pictures and the kit's
 * fonts, and the graphics are left exactly as they were found. Holds no RuneLite types.
 */
final class BubblePainter
{
	/** The width of the card at scale 1 in layout units; it grows only to fit what it holds. */
	static final int CARD_UNITS = 190;

	/** The widest the card grows to fit its chips, in layout units; chips that still do not fit take another row. */
	static final int CARD_MAX_UNITS = 250;

	/** The widest the card grows to fit its warnings and the chain's line, in layout units. */
	static final int CARD_LINES_UNITS = 270;

	/** The factor applied to the opacity of a greyed bubble. */
	static final double DISABLED_ALPHA = 0.8;

	/** The side, in the glyph's own units, of the square the glyphs are drawn in before they are scaled. */
	private static final int GLYPH_UNITS = 32;

	/** The side, in whole pixels at the glyph's natural size, of the grid the Battle and Info glyphs are drawn on. */
	static final int GRID = 16;

	private static final double INNER_RATIO = 0.8;
	private static final double JAR_PX = 22.0;

	/** The same on a bubble of the Field journal, whose rim is wider. */
	private static final double PAPER_JAR_PX = 20.0;
	private static final double INNER_OPACITY = 0.1;
	private static final double SPRITE_SHRINK = 0.85;
	private static final double SPRITE_BOX = 1.6;
	private static final Color SWORD_GREY = new Color(0x8A9098);
	private static final double FULL_RADIUS = 13.5;
	private static final float DISABLED_SPRITE = 0.55f;

	/** The radius at which a jar picture is drawn at its natural size. */
	private static final double NATURAL_RADIUS = 15.0;

	static final Color OUTLINE = new Color(0x141414);
	static final Color INNER = new Color(0xF2F2F2);
	private static final Color GREY = new Color(0x808080);
	static final Color DISABLED_GLYPH = new Color(0xD0D0D0);
	private static final Color INFO_GLYPH = new Color(0x0D2B3E);
	private static final Color INFO_HALO = new Color(0xF2F2F2);
	private static final Color KNOCKED_OUT = new Color(0xFFD23F);
	private static final Color BADGE = new Color(0, 0, 0, 199);
	private static final int BADGE_COLS = 3;
	private static final int BADGE_ROWS = 5;
	private static final double BADGE_UNIT_RADIUS = 7.5;
	private static final double BADGE_ANCHOR = 0.8;
	private static final String[][] BADGE_GLYPHS = {
		{"111", "101", "101", "101", "111"},
		{"010", "110", "010", "010", "111"},
		{"111", "001", "111", "100", "111"},
		{"111", "001", "111", "001", "111"},
		{"101", "101", "111", "001", "001"},
		{"111", "100", "111", "001", "111"},
		{"111", "100", "111", "101", "111"},
		{"111", "001", "001", "001", "001"},
		{"111", "101", "111", "101", "111"},
		{"111", "101", "111", "001", "111"},
		{"000", "010", "111", "010", "000"}
	};

	private final Supplier<BufferedImage> combatSprite;
	private final WashSource washes;
	private final UiReveal cardReveal = new UiReveal();
	private final BubbleShards shards = new BubbleShards();
	private final BubbleThreads threads = new BubbleThreads();

	/** Turns a place on the picture a flying bubble is cut from into its place on the screen; null on the screen. */
	private AffineTransform pictureToScreen;

	/** Creates a painter that draws its own crossed swords on the Battle bubble. */
	BubblePainter()
	{
		this(() -> null);
	}

	/**
	 * Creates a painter. It holds the sprite lookup and the card's cached glass, so one can be kept for the whole
	 * session.
	 *
	 * @param combatSprite the game's combat tab picture for the Battle bubble, or a supplier of null while it is not
	 *        loaded, in which case the painter draws its own crossed swords
	 */
	BubblePainter(Supplier<BufferedImage> combatSprite)
	{
		this(combatSprite, WashSource.NONE);
	}

	/**
	 * Creates a painter whose glass card takes its colours from the scene round it.
	 *
	 * @param combatSprite the game's combat tab picture for the Battle bubble, or a supplier of null while it is not
	 *        loaded, in which case the painter draws its own crossed swords
	 * @param washes gives the wash of the scene round the card; {@link WashSource#NONE} for none
	 */
	BubblePainter(Supplier<BufferedImage> combatSprite, WashSource washes)
	{
		this.combatSprite = combatSprite;
		this.washes = washes;
	}

	/**
	 * Measures the card at scale 1: about {@value #CARD_UNITS} layout units wide, wider when its chips, its warnings
	 * or the chain's line need it, and as tall as its lines need: the name and level, the chips on as many rows as
	 * they take, the record when there is one, the four stats, the words when there are any, the odds, the flee
	 * warning, the knocked-out line and the chain's line when there is one.
	 *
	 * @param g the graphics, for the fonts' measures
	 * @param content the words, or null
	 * @param style the style, which sets the pixel sizes
	 * @return the size in pixels; a small default for null content
	 */
	Dimension cardSize(Graphics2D g, WildCardContent content, WindowStyle style)
	{
		if (content == null)
			return new Dimension(style.px(CARD_UNITS), style.px(40));

		int pad = style.px(8);
		int gap = style.px(4);
		int chips = 0;
		for (SummaryContent.Chip chip : content.chips())
			chips += style.chipWidth(g, chip.label()) + gap;

		FontMetrics sm = g.getFontMetrics(style.font(WindowFonts.Face.SMALL, WindowFonts.SMALL_UNITS));
		int longest = 0;
		for (String whole : new String[] {WildCardContent.FLEE_LINE, content.knockedOutLine(), content.chainLine()})
			longest = whole == null ? longest : Math.max(longest, sm.stringWidth(whole));

		int width = Math.max(style.px(CARD_UNITS), Math.min(style.px(CARD_MAX_UNITS), chips - gap + 2 * pad));
		width = Math.max(width, Math.min(style.px(CARD_LINES_UNITS), longest + 2 * pad));
		int line = lineHeight(g, style);
		int lines = content.stats().size();
		List<Point> places = chipPlaces(g, content.chips(), width - 2 * pad, style);
		int chipRows = places.isEmpty() ? 0 : places.get(places.size() - 1).y;
		int height = pad + style.px(24) + gap + chipRows + style.metrics().chipHeight + gap;
		if (content.recordLabel() != null)
			height += line;

		height += lines * line;
		if (content.words() != null && !content.words().isEmpty())
			height += line;

		height += 2 * line;
		if (content.knockedOutLine() != null)
			height += line;

		if (content.chainLine() != null)
			height += line;

		return new Dimension(width, height + pad);
	}

	/**
	 * Places the card's chips side by side, on a new row when the next one would not fit, so none is left out.
	 *
	 * @param g the graphics, for the fonts' measures
	 * @param chips the chips, in order
	 * @param inner the width of a row in pixels
	 * @param style the style
	 * @return each chip's top left corner, from the top left of the first row
	 */
	static List<Point> chipPlaces(Graphics2D g, List<SummaryContent.Chip> chips, int inner, WindowStyle style)
	{
		int gap = style.px(4);
		List<Point> places = new ArrayList<>();
		int x = 0;
		int y = 0;
		for (SummaryContent.Chip chip : chips)
		{
			int w = style.chipWidth(g, chip.label());
			if (x > 0 && x + w > inner)
			{
				x = 0;
				y += style.metrics().chipHeight + gap;
			}

			places.add(new Point(x, y));
			x += w + gap;
		}

		return places;
	}

	/**
	 * Paints the discs back to front, then the card. The transform, composite, clip, font, paint, stroke and rendering
	 * hints of the graphics are restored before it returns.
	 *
	 * @param g the graphics
	 * @param frame what to paint
	 * @param style the style the card is drawn in
	 * @param now the clock in milliseconds; reserved, since every animated number is already in the frame
	 */
	void paint(Graphics2D g, BubbleFrame frame, WindowStyle style, long now)
	{
		AffineTransform transform = g.getTransform();
		Composite composite = g.getComposite();
		Shape clip = g.getClip();
		Font font = g.getFont();
		Paint paint = g.getPaint();
		Stroke stroke = g.getStroke();
		RenderingHints hints = new RenderingHints(null);
		hints.putAll(g.getRenderingHints());
		try
		{
			WindowStyle.prepare(g);
			for (BubbleFrame.Disc disc : frame.discs())
				disc(g, disc, style);

			if (frame.card() != null)
				card(g, frame.card(), style);
		}
		finally
		{
			g.setTransform(transform);
			g.setComposite(composite);
			g.setClip(clip);
			g.setFont(font);
			g.setPaint(paint);
			g.setStroke(stroke);
			g.setRenderingHints(hints);
		}
	}

	private static double clamp(double v)
	{
		return Math.max(0.0, Math.min(1.0, v));
	}

	private static void alpha(Graphics2D g, double a)
	{
		g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, (float) clamp(a)));
	}

	private static Color withAlpha(Color c, double a)
	{
		return new Color(c.getRed(), c.getGreen(), c.getBlue(), (int) Math.round(255 * clamp(a)));
	}

	private static Ellipse2D circle(double cx, double cy, double r)
	{
		return new Ellipse2D.Double(cx - r, cy - r, 2 * r, 2 * r);
	}

	private void disc(Graphics2D g, BubbleFrame.Disc d, WindowStyle style)
	{
		if (style.animation().builds() && d.flight() != null)
		{
			BubbleFrame.Disc landed = d.landed();
			Object key = Arrays.asList(style.theme(), d.kind(), d.jar(), d.count(), d.disabled(), d.selected());
			fly(g, style, d.flight(), landed.painted(), key, layer -> disc(layer, landed, style));
			return;
		}

		double r = d.painted();
		if (r < 0.5 || d.alpha() <= 0)
			return;

		double cx = Math.round(d.x());
		double cy = Math.round(d.y());
		boolean jar = d.kind() == BubbleKind.JAR || d.kind() == BubbleKind.CLUSTER_JAR;
		Color base = d.kind() == BubbleKind.BATTLE ? JarPalette.BATTLE_BASE
			: d.kind() == BubbleKind.INFO ? JarPalette.INFO_BASE : JarPalette.of(d.jar());
		Color fill = d.disabled() ? WindowTheme.mix(base, GREY, 0.75) : base;
		double opacity = d.alpha() * (d.disabled() ? DISABLED_ALPHA : 1.0);
		boolean paper = style.theme().paper();
		body(g, style, cx, cy, r, fill, opacity, d.disabled(), d.pulse(), () -> discWash(g, d, cx, cy, r, style));
		if (jar)
			jarFace(g, d, fill, opacity, style);
		else if (d.kind() == BubbleKind.BATTLE)
			battleFace(g, cx, cy, r, d.disabled(), paper);
		else
			infoFace(g, cx, cy, r, d.disabled(), paper);

		if (paper)
		{
			paperRings(g, d, fill, cx, cy, r);
			return;
		}

		g.setStroke(new BasicStroke(2f));
		double ring = r + 2.5;
		if (d.selected())
		{
			g.setColor(WindowTheme.mix(fill, Color.WHITE, 0.5));
			g.draw(circle(cx, cy, ring));
			ring += 2.5;
		}

		if (d.hover() > 0)
		{
			g.setColor(withAlpha(Color.WHITE, 0.7 * clamp(d.hover())));
			g.draw(circle(cx, cy, ring));
		}

		if (jar && d.count() > 0)
			badge(g, d);
	}

	/** Paints what goes over a bubble of the Field journal: the rings when it is picked or hovered, and its count. */
	private static void paperRings(Graphics2D g, BubbleFrame.Disc d, Color fill, double cx, double cy, double r)
	{
		double round = r;
		if (d.selected())
		{
			PencilRing.ring(g, cx, cy, round, WindowTheme.mix(fill, Color.WHITE, 0.25));
			round += 2.5;
		}

		if (d.hover() > 0)
		{
			alpha(g, d.hover() * d.alpha());
			PencilRing.ring(g, cx, cy, round, PencilRing.PAPER);
		}

		if (d.count() <= 0 || d.jar() == null)
			return;

		alpha(g, d.alpha());
		PencilRing.write(g, d.count() > 99 ? "99+" : String.valueOf(d.count()), cx + 0.62 * r, cy + r, 0.95 * r);
	}

	/**
	 * Paints a bubble on its way over, as shards or drawn by a pen. Its glass reads the scene where the bubble comes to
	 * rest.
	 */
	private void fly(Graphics2D g, WindowStyle style, BubbleFlight flight, double r, Object key,
		Consumer<Graphics2D> whole)
	{
		AffineTransform screen = g.getTransform();
		Consumer<Graphics2D> placed = layer ->
		{
			try
			{
				pictureToScreen = layer.getTransform().createInverse();
				pictureToScreen.preConcatenate(screen);
				whole.accept(layer);
			}
			catch (NoninvertibleTransformException e)
			{
				whole.accept(layer);
			}
			finally
			{
				pictureToScreen = null;
			}
		};
		if (style.animation() == WindowAnimation.SHARD)
			shards.paint(g, flight, placed);
		else
			threads.paint(g, style.theme(), flight, r, key, placed);
	}

	private Rectangle onScreen(Graphics2D g, Rectangle2D footprint)
	{
		Shape moved = g.getTransform().createTransformedShape(footprint);
		return pictureToScreen == null ? moved.getBounds()
			: pictureToScreen.createTransformedShape(moved).getBounds();
	}

	/**
	 * Paints a flying bubble of the quick-nav set, as shards in Tessellation and drawn by a pen in Sketch.
	 *
	 * @param g the graphics, already prepared; its state is restored
	 * @param style the window's look
	 * @param tab the page the bubble opens
	 * @param flight how far the bubble has come
	 * @param r the radius at rest
	 * @param disabled whether it is greyed
	 */
	void navFlight(Graphics2D g, WindowStyle style, WindowTab tab, BubbleFlight flight, double r, boolean disabled)
	{
		double cx = Math.round(flight.rest().getX());
		double cy = Math.round(flight.rest().getY());
		Object key = Arrays.asList(style.theme(), tab, disabled);
		fly(g, style, flight, r, key, layer -> navBubble(layer, style, tab, cx, cy, r, 1.0, 0.0, disabled));
	}

	/**
	 * Paints a bubble of the quick-nav set round the jar that opens the window, in the look of the bubbles over a wild
	 * creature: the same glass or coloured band, the same pixel-art pictures with a dark outline, and the same ring
	 * when hovered. The Battle bubble is the Battle bubble of a wild creature.
	 *
	 * @param g the graphics, already prepared; its composite, stroke and transform are restored
	 * @param style the window's look
	 * @param tab the page the bubble opens
	 * @param cx the centre across, in whole pixels
	 * @param cy the centre down, in whole pixels
	 * @param r the radius now, growth included
	 * @param alpha how opaque, from 0 to 1
	 * @param hover how hovered, from 0 to 1, for the white ring
	 * @param disabled whether it is greyed
	 */
	void navBubble(Graphics2D g, WindowStyle style, WindowTab tab, double cx, double cy, double r, double alpha,
		double hover, boolean disabled)
	{
		if (r < 0.5 || alpha <= 0)
			return;

		Composite composite = g.getComposite();
		Stroke stroke = g.getStroke();
		AffineTransform transform = g.getTransform();
		try
		{
			Color base = TabGlyphs.base(tab);
			Color fill = disabled ? WindowTheme.mix(base, GREY, 0.75) : base;
			double opacity = alpha * (disabled ? DISABLED_ALPHA : 1.0);
			body(g, style, cx, cy, r, fill, opacity, disabled, 0, () -> navWash(g, tab, cx, cy, r, style));
			PopupIcons.Icon icon = PopupIcons.of(tab);
			if (icon == null || !PopupIcons.draw(g, icon, cx, cy, r, disabled, style.theme().paper()))
				TabGlyphs.draw(g, tab, cx, cy, glyphUnit(1.2 * r), disabled);

			if (hover > 0 && style.theme().paper())
			{
				alpha(g, hover * alpha);
				PencilRing.ring(g, cx, cy, r, PencilRing.PAPER);
			}
			else if (hover > 0)
			{
				g.setStroke(new BasicStroke(2f));
				g.setColor(withAlpha(Color.WHITE, 0.7 * clamp(hover)));
				g.draw(circle(cx, cy, r + 2.5));
			}
		}
		finally
		{
			g.setComposite(composite);
			g.setStroke(stroke);
			g.setTransform(transform);
		}
	}

	/**
	 * Paints everything of a bubble but its picture and rings: its shadow, the pulse, the glass or the coloured band.
	 * The opacity stays set on the graphics for the picture.
	 */
	private void body(Graphics2D g, WindowStyle style, double cx, double cy, double r, Color fill, double opacity,
		boolean disabled, double pulse, Supplier<BufferedImage> wash)
	{
		alpha(g, opacity);
		boolean glass = style.theme().glass();
		boolean paper = style.theme().paper();
		if (!glass && !paper)
		{
			Area shadow = new Area(circle(cx, cy + 2, r));
			shadow.subtract(new Area(circle(cx, cy, r)));
			g.setColor(new Color(0, 0, 0, 77));
			g.fill(shadow);
		}

		if (pulse > 0)
		{
			double p = clamp(pulse);
			g.setColor(withAlpha(KNOCKED_OUT, 0.5 * (1 - p)));
			g.setStroke(new BasicStroke(2f));
			g.draw(circle(cx, cy, r + 2 + 3 * p));
		}

		WindowDepth depth = style.depth();
		Shape disc = depth.shows(WindowDepth.Element.BUBBLE) ? circle(cx, cy, r) : null;
		if (disc != null)
			depth.under(g, WindowDepth.Element.BUBBLE, disc, WindowDepth.Pane.NONE);

		if (glass)
		{
			GlassStyle.disc(g, style, cx, cy, r, fill, wash.get());
		}
		else if (paper)
		{
			PencilRing.body(g, cx, cy, r, fill);
		}
		else
		{
			Area band = new Area(circle(cx, cy, r));
			band.subtract(new Area(circle(cx, cy, r * INNER_RATIO)));
			g.setColor(fill);
			g.fill(band);
			g.setColor(withAlpha(WindowTheme.mix(fill, Color.WHITE, 0.35), 0.6));
			g.setStroke(new BasicStroke(1f));
			g.draw(circle(cx, cy, Math.max(0.5, r - 1.25)));
			g.setColor(withAlpha(OUTLINE, 0.85));
			g.setStroke(new BasicStroke(2f));
			g.draw(circle(cx, cy, r));
			g.setColor(withAlpha(disabled ? WindowTheme.mix(INNER, GREY, 0.3) : INNER, INNER_OPACITY));
			g.fill(circle(cx, cy, r * INNER_RATIO));
		}

		if (disc != null)
			depth.over(g, WindowDepth.Element.BUBBLE, disc, WindowDepth.Pane.NONE);
	}

	private BufferedImage navWash(Graphics2D g, WindowTab tab, double cx, double cy, double r, WindowStyle style)
	{
		int pad = GlassStyle.discPad(style);
		Rectangle2D footprint = new Rectangle2D.Double(cx - r - pad, cy - r - pad, 2 * (r + pad), 2 * (r + pad));
		return washes.wash("bubble:NAV:" + tab, onScreen(g, footprint));
	}

	private BufferedImage discWash(Graphics2D g, BubbleFrame.Disc d, double cx, double cy, double r,
		WindowStyle style)
	{
		int pad = GlassStyle.discPad(style);
		Rectangle2D footprint = new Rectangle2D.Double(cx - r - pad, cy - r - pad, 2 * (r + pad), 2 * (r + pad));
		String jar = d.jar() == null ? "" : ":" + d.jar();
		return washes.wash("bubble:" + d.kind() + jar, onScreen(g, footprint));
	}

	private void jarFace(Graphics2D g, BubbleFrame.Disc d, Color fill, double opacity, WindowStyle style)
	{
		double r = d.painted();
		double cx = Math.round(d.x());
		double cy = Math.round(d.y());
		boolean paper = style.theme().paper();
		double side = (paper ? PAPER_JAR_PX : JAR_PX) * r / NATURAL_RADIUS;
		BufferedImage jar = JarIcons.source(d.jar(), paper ? 2 * PencilIcons.SIDE : JarIcons.pixels(g, side));
		BufferedImage image = paper && jar != null ? PencilIcons.of(d.jar(), jar) : jar;
		if (image != null)
		{
			if (d.disabled())
				alpha(g, opacity * 0.5);

			CrispImages.draw(g, image, cx - side / 2.0, cy - side / 2.0, side);
			alpha(g, opacity);
			return;
		}

		AffineTransform saved = g.getTransform();
		double size = r * 1.0;
		g.translate(cx - size / 2.0, cy - size / 2.0);
		g.scale(size / GLYPH_UNITS, size / GLYPH_UNITS);
		g.setColor(d.disabled() ? GREY : fill);
		Icons.jar(g, 0, 0, GLYPH_UNITS);
		g.setTransform(saved);
	}

	static double glyphUnit(double size)
	{
		double unit = size / GRID;
		return unit >= 0.75 ? Math.max(1, Math.round(unit)) : unit;
	}

	private static void square(Graphics2D g, int x, int y, int grow)
	{
		g.fillRect(x - grow, y - grow, 2 + 2 * grow, 2 + 2 * grow);
	}

	private static void blades(Graphics2D g, int grow)
	{
		for (int i = 1; i <= 12; i++)
		{
			square(g, i, i, grow);
			square(g, 14 - i, i, grow);
		}

		for (int i = 9; i <= 11; i++)
		{
			square(g, i, 20 - i, grow);
			square(g, 14 - i, 20 - i, grow);
		}
	}

	private void spriteFace(Graphics2D g, BufferedImage sprite, double cx, double cy, double r, boolean disabled)
	{
		double ratio = SPRITE_BOX * r / Math.max(sprite.getWidth(), sprite.getHeight());
		double scale = (r >= FULL_RADIUS ? Math.max(1, Math.floor(ratio)) : ratio) * SPRITE_SHRINK;
		int w = (int) Math.round(sprite.getWidth() * scale);
		int h = (int) Math.round(sprite.getHeight() * scale);
		Object hint = g.getRenderingHint(RenderingHints.KEY_INTERPOLATION);
		Composite saved = g.getComposite();
		g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, scale == Math.rint(scale)
			? RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR : RenderingHints.VALUE_INTERPOLATION_BILINEAR);
		if (disabled && saved instanceof AlphaComposite)
			g.setComposite(AlphaComposite.SrcOver.derive(((AlphaComposite) saved).getAlpha() * DISABLED_SPRITE));

		g.drawImage(sprite, (int) Math.round(cx - w / 2.0), (int) Math.round(cy - h / 2.0), w, h, null);
		g.setComposite(saved);
		if (hint != null)
			g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, hint);
	}

	private void battleFace(Graphics2D g, double cx, double cy, double r, boolean disabled, boolean paper)
	{
		if (PopupIcons.draw(g, PopupIcons.Icon.COMBAT, cx, cy, r, disabled, paper))
			return;

		BufferedImage sprite = combatSprite.get();
		if (sprite != null)
		{
			spriteFace(g, sprite, cx, cy, r, disabled);
			return;
		}

		double unit = glyphUnit(1.2 * r);
		AffineTransform saved = g.getTransform();
		g.translate(Math.round(cx - GRID * unit / 2.0), Math.round(cy - GRID * unit / 2.0));
		g.scale(unit, unit);
		g.setColor(withAlpha(OUTLINE, 0.85));
		blades(g, 1);
		g.setColor(disabled ? DISABLED_GLYPH : SWORD_GREY);
		blades(g, 0);
		g.setTransform(saved);
	}

	private void infoFace(Graphics2D g, double cx, double cy, double r, boolean disabled, boolean paper)
	{
		if (PopupIcons.draw(g, PopupIcons.Icon.INFO, cx, cy, r, disabled, paper))
			return;

		double unit = glyphUnit(1.1 * r);
		AffineTransform saved = g.getTransform();
		g.translate(Math.round(cx - GRID * unit / 2.0), Math.round(cy - GRID * unit / 2.0));
		g.scale(unit, unit);
		g.setColor(withAlpha(INFO_HALO, 0.9));
		infoShape(g, 1);
		g.setColor(disabled ? new Color(0x707070) : INFO_GLYPH);
		infoShape(g, 0);
		g.setTransform(saved);
	}

	private static void infoShape(Graphics2D g, int grow)
	{
		g.fillRect(6 - grow, 1 - grow, 4 + 2 * grow, 4 + 2 * grow);
		g.fillRect(4 - grow, 6 - grow, 6 + 2 * grow, 2 + 2 * grow);
		g.fillRect(6 - grow, 6 - grow, 4 + 2 * grow, 8 + 2 * grow);
		g.fillRect(4 - grow, 12 - grow, 8 + 2 * grow, 2 + 2 * grow);
	}

	private void badge(Graphics2D g, BubbleFrame.Disc d)
	{
		String text = d.count() > 99 ? "99+" : String.valueOf(d.count());
		int unit = Math.max(1, (int) Math.round(d.painted() / BADGE_UNIT_RADIUS));
		int height = (BADGE_ROWS + 2) * unit;
		int digitsWidth = (text.length() * (BADGE_COLS + 1) - 1) * unit;
		int width = Math.max(height, digitsWidth + 2 * unit + (digitsWidth % 2 == 0 ? 0 : 1));
		long right = Math.round(Math.round(d.x()) + BADGE_ANCHOR * d.painted());
		long bottom = Math.round(Math.round(d.y()) + BADGE_ANCHOR * d.painted());
		int left = (int) (right - width);
		int top = (int) (bottom - height);
		g.setColor(BADGE);
		g.fill(new RoundRectangle2D.Double(left, top, width, height, height, height));
		g.setColor(Color.WHITE);
		int x = left + (width - digitsWidth) / 2;
		for (char c : text.toCharArray())
		{
			String[] rows = BADGE_GLYPHS[c == '+' ? 10 : c - '0'];
			for (int row = 0; row < BADGE_ROWS; row++)
			{
				for (int col = 0; col < BADGE_COLS; col++)
				{
					if (rows[row].charAt(col) == '1')
						g.fillRect(x + col * unit, top + (row + 1) * unit, unit, unit);
				}
			}

			x += (BADGE_COLS + 1) * unit;
		}
	}

	private int lineHeight(Graphics2D g, WindowStyle style)
	{
		return g.getFontMetrics(style.font(WindowFonts.Face.SMALL, WindowFonts.SMALL_UNITS)).getHeight()
			+ style.px(2);
	}

	private void card(Graphics2D g, BubbleFrame.Card card, WindowStyle style)
	{
		WildCardContent content = card.content();
		if (content == null || card.alpha() <= 0)
			return;

		Rectangle box = card.bounds();
		double s = card.scale();
		double ax = card.side() == BubbleFrame.Side.LEFT ? box.x + box.width
			: card.side() == BubbleFrame.Side.ABOVE ? box.x + box.width / 2.0 : box.x;
		double ay = card.side() == BubbleFrame.Side.ABOVE ? box.y + box.height : box.y + box.height / 2.0;
		cardReveal.cutIn(card.pattern());
		WindowStyle washed = style.withWashes(washes)
			.drawnBy(cardReveal.hand());
		washed.hand().from(box.x, box.y);
		if (style.animation().builds() && card.built() < 1.0)
		{
			int shadow = style.bodyPad();
			cardReveal.paint(g, washed, new Rectangle2D.Double(box.x - shadow, box.y - shadow,
				box.width + 2.0 * shadow, box.height + 2.0 * shadow), new Point2D.Double(ax, ay), card.built(),
				(layer, st) -> cardBody(layer, card, st));
			return;
		}

		g.translate(ax, ay);
		g.scale(s, s);
		g.translate(-ax, -ay);
		alpha(g, card.alpha());
		cardBody(g, card, washed);
	}

	private void cardBody(Graphics2D g, BubbleFrame.Card card, WindowStyle style)
	{
		WildCardContent content = card.content();
		Rectangle box = card.bounds();
		if (style.theme().glass())
			style.window(g, box, style.washFor(g, "card", rect(box)));
		else
			style.window(g, box);

		if (card.pinned())
		{
			style.focusRing(g, style.outline(WindowStyle.Kind.BODY, rect(box)));
		}
		else
		{
			g.setColor(JarPalette.INFO_BASE);
			g.setStroke(new BasicStroke((float) Math.max(1.0, style.scale())));
			g.draw(style.outline(WindowStyle.Kind.BODY, rect(box)));
		}

		PageText text = new PageText(style, PageText.Sink.NONE);
		int pad = style.px(8);
		int gap = style.px(4);
		int left = box.x + pad;
		int inner = box.width - 2 * pad;
		Font small = style.font(WindowFonts.Face.SMALL, WindowFonts.SMALL_UNITS);
		FontMetrics sm = g.getFontMetrics(small);
		int line = lineHeight(g, style);
		int y = box.y + pad;
		int nameH = style.px(24);
		int levelW = sm.stringWidth(content.level());
		Rectangle level = new Rectangle(left + inner - levelW, y, levelW, nameH);
		text.draw(g, content.level(), level, small, ThemeColor.SUBTEXT, PageText.Align.RIGHT);
		Rectangle name = new Rectangle(left, y, Math.max(0, inner - levelW - gap), nameH);
		Color nameColor = style.textColor(new Color(content.nameRgb()));
		text.draw(g, content.name(), name, text.nameFont(g, content.name(), name.width, WindowFonts.BODY_UNITS),
			nameColor, PageText.Align.LEFT);
		y += nameH + gap;
		List<Point> places = chipPlaces(g, content.chips(), inner, style);
		for (int i = 0; i < places.size(); i++)
		{
			SummaryContent.Chip chip = content.chips().get(i);
			style.chip(g, left + places.get(i).x, y + places.get(i).y, chip.label(), chip.style());
		}

		y += (places.isEmpty() ? 0 : places.get(places.size() - 1).y) + style.metrics().chipHeight + gap;
		if (content.recordLabel() != null)
		{
			int icon = Math.max(8, line - style.px(6));
			g.setColor(style.inked(new Color(content.recordRgb())));
			Icons.mark(g, recordKind(content.recordLabel()), left, y + (line - icon) / 2.0, icon);
			Rectangle label = new Rectangle(left + icon + gap, y, Math.max(0, inner - icon - gap), line);
			text.draw(g, content.recordLabel(), label, small, style.inked(new Color(content.recordRgb())),
				PageText.Align.LEFT);
			y += line;
		}

		y = stats(g, content, style, text, small, new Rectangle(left, y, inner, line));
		if (content.words() != null && !content.words().isEmpty())
		{
			text.draw(g, content.words(), new Rectangle(left, y, inner, line), small, ThemeColor.SUBTEXT,
				PageText.Align.LEFT);
			y += line;
		}

		text.draw(g, content.odds(), new Rectangle(left, y, inner, line), small, ThemeColor.TEXT,
			PageText.Align.LEFT);
		y += line;
		text.draw(g, WildCardContent.FLEE_LINE, new Rectangle(left, y, inner, line), small, ThemeColor.SUBTEXT,
			PageText.Align.LEFT);
		y += line;
		if (content.knockedOutLine() != null)
		{
			text.draw(g, content.knockedOutLine(), new Rectangle(left, y, inner, line), small,
				style.inked(KNOCKED_OUT),
				PageText.Align.LEFT);
			y += line;
		}

		if (content.chainLine() != null)
			text.draw(g, content.chainLine(), new Rectangle(left, y, inner, line), small, ThemeColor.GOLD,
				PageText.Align.LEFT);
	}

	private static Rectangle2D rect(Rectangle box)
	{
		return new Rectangle2D.Double(box.x, box.y, box.width, box.height);
	}

	private static WildRecord.Kind recordKind(String label)
	{
		for (WildRecord.Kind kind : WildRecord.Kind.values())
			if (kind.name().equalsIgnoreCase(label))
				return kind;

		return WildRecord.Kind.NEW;
	}

	private int stats(Graphics2D g, WildCardContent content, WindowStyle style, PageText text, Font small,
		Rectangle first)
	{
		FontMetrics sm = g.getFontMetrics(small);
		int labelW = sm.stringWidth("Defence");
		int valueW = sm.stringWidth("+99%");
		int gap = style.px(4);
		int y = first.y;
		List<WildCardContent.StatRow> rows = content.stats();
		for (WildCardContent.StatRow row : rows)
		{
			Rectangle label = new Rectangle(first.x, y, labelW, first.height);
			text.draw(g, row.label(), label, small, ThemeColor.TEXT, PageText.Align.LEFT);
			Rectangle value = new Rectangle(first.x + first.width - valueW, y, valueW, first.height);
			text.draw(g, row.percentText(), value, small, ThemeColor.SUBTEXT, PageText.Align.RIGHT);
			int barX = label.x + labelW + gap;
			int barW = Math.max(0, value.x - gap - barX);
			int barH = Math.max(3, style.metrics().bar * 3 / 4);
			if (barW > 0)
			{
				Rectangle2D bar = new Rectangle2D.Double(barX, y + (first.height - barH) / 2.0, barW, barH);
				style.xpBar(g, bar, row.fraction());
			}

			y += first.height;
		}

		return y;
	}
}
