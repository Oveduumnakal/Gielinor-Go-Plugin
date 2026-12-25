/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Composite;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.Stroke;
import java.awt.geom.AffineTransform;
import java.awt.geom.Area;
import java.awt.geom.Line2D;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The paint kit of the window: the slanted row, the health and experience bars, a tab with a disabled state, a chip,
 * hover and press shading, the panel, the frame and the notice. It draws at one scale and in one {@link WindowTheme}.
 * Every colour comes from the theme and every size from {@link Metrics}, which depends on the scale only, so both
 * styles have the same shapes, sizes and hit areas. Text is drawn at whole multiples of the RuneScape fonts' native
 * size (see {@link WindowFonts}). Everything draws through a {@link Graphics2D}, so a test paints into a
 * {@code BufferedImage}. A style is cheap to make each frame.
 */
final class WindowStyle
{
	/** The share of a health bar under which it turns to the warning colour. */
	static final double HP_WARNING_BELOW = 0.50;

	/** The share of a health bar under which it turns to the danger colour. */
	static final double HP_DANGER_BELOW = 0.20;

	/** The colours that fill bars and marks and are too weak for text on paper as they are. */
	private static final Set<ThemeColor> PAPER_WEAK = Collections.unmodifiableSet(EnumSet.of(ThemeColor.GOLD,
		ThemeColor.HP_WARNING, ThemeColor.HP_DANGER, ThemeColor.XP_FILL, ThemeColor.JAR_FILL));

	/** How much of the row's text colour shows in the empty part of the lead row's experience bar. */
	static final double LEAD_TRACK = 0.28;

	/** How far the solid look lifts a move's outline from its body colour to its light one, so it reads on grey. */
	private static final double FLAT_OUTLINE_LIGHT = 0.25;

	private static volatile WashSource shared = WashSource.NONE;

	/** How much of the button's height an X takes. */
	private static final double CROSS_SHARE = 0.46;

	/** How far the resize grip is moved in on paper, at scale 1, so it stays on the sheet, whose edge wanders. */
	private static final double PAPER_GRIP_IN = 6;

	private static final Map<String, Long> FADES = new ConcurrentHashMap<>();

	private final WindowTheme theme;
	private final WindowAnimation animation;
	private final double scale;
	private final Metrics metrics;
	private final WashSource washes;
	private final WindowDepth depth;
	private final Hand hand;

	private WindowStyle(WindowTheme theme, WindowAnimation animation, double scale, WashSource washes, Hand hand)
	{
		this.theme = theme;
		this.animation = animation;
		this.scale = scale;
		this.metrics = new Metrics(scale);
		this.washes = washes;
		this.depth = new WindowDepth(scale);
		this.hand = hand;
	}

	/**
	 * Sets the wash source every style made from now on uses for its glass surfaces. The plugin sets it once, to its
	 * {@link Backdrops}, when it starts, and clears it when it stops.
	 *
	 * @param source the source, or null for none
	 */
	static void share(WashSource source)
	{
		shared = source == null ? WashSource.NONE : source;
	}

	/**
	 * Gives a style like this one that takes its washes from another source, for a test or a preview.
	 *
	 * @param source the source
	 * @return the style
	 */
	WindowStyle withWashes(WashSource source)
	{
		return new WindowStyle(theme, animation, scale, source, hand);
	}

	/**
	 * Gives a style like this one for painting into a picture off screen whose top-left corner is at a place on the
	 * screen, so its glass still reads the scene where the picture will be shown.
	 *
	 * @param x where the picture's left edge is on the screen, in pixels
	 * @param y where the picture's top edge is on the screen, in pixels
	 * @return the style
	 */
	WindowStyle shifted(int x, int y)
	{
		WashSource under = washes;
		return withWashes((surface, box) -> under.wash(surface, new Rectangle(box.x + x, box.y + y, box.width,
			box.height)));
	}

	/**
	 * @param theme the colours
	 * @param scale the window scale, from {@link WindowFit#scale}
	 * @return a style that paints in the theme at the scale, whose parts fade in and out
	 */
	static WindowStyle of(WindowTheme theme, double scale)
	{
		return of(theme, WindowAnimation.SMOOTH, scale);
	}

	/**
	 * @param theme the colours
	 * @param animation how the parts painted in it come and go
	 * @param scale the window scale, from {@link WindowFit#scale}
	 * @return a style that paints in the theme at the scale
	 */
	static WindowStyle of(WindowTheme theme, WindowAnimation animation, double scale)
	{
		return new WindowStyle(theme, animation, scale, shared, Hand.steady());
	}

	/**
	 * @param how how the parts painted in it come and go
	 * @return a style that is otherwise like this one
	 */
	WindowStyle animated(WindowAnimation how)
	{
		return new WindowStyle(theme, how, scale, washes, hand);
	}

	/**
	 * @param drawer the hand everything painted in it is drawn by, which only the Field journal shows
	 * @return a style that is otherwise like this one, and leaves the pencil out when this one does
	 */
	WindowStyle drawnBy(Hand drawer)
	{
		return new WindowStyle(theme, animation, scale, washes, hand.inkOnly ? drawer.inkOnly() : drawer);
	}

	/** @return a style like this one that leaves the pencil strokes out, see {@link Hand#inkOnly()} */
	WindowStyle inkOnly()
	{
		return drawnBy(hand.inkOnly());
	}

	/** @return the hand everything painted in this style is drawn by */
	Hand hand()
	{
		return hand;
	}

	/** @return how the parts painted in this style come and go */
	WindowAnimation animation()
	{
		return animation;
	}

	/** @return the theme this style paints in */
	WindowTheme theme()
	{
		return theme;
	}

	/** @return the window scale this style paints at */
	double scale()
	{
		return scale;
	}

	/** @return the sizes in pixels; the same in every theme */
	Metrics metrics()
	{
		return metrics;
	}

	/** @return the depth this frame draws: sides, bevels, shadows and pane heights */
	WindowDepth depth()
	{
		return depth;
	}

	/**
	 * @param name which colour
	 * @return the theme's colour of that name
	 */
	Color color(ThemeColor name)
	{
		return theme.color(name);
	}

	/**
	 * Gives the colour that text of a theme colour is written in. The glass looks write the faint, accent and green
	 * text lighter than the colour that fills bars and marks, so small text reads over a bright scene (#721).
	 *
	 * @param name which colour
	 * @return the colour for text
	 */
	Color textColor(ThemeColor name)
	{
		boolean weak = name == ThemeColor.SUBTEXT || name == ThemeColor.ACCENT || name == ThemeColor.HP_FILL
			|| theme.paper() && PAPER_WEAK.contains(name);
		return weak ? textColor(color(name)) : color(name);
	}

	/**
	 * Gives the colour that text of a plain colour, such as a rarity's, is written in: lightened in the glass looks
	 * when it is too weak over a bright scene, and darkened in the Field journal. Where a rarity is written in its
	 * colour, the word says which it is, so Rare and Epic may come out alike once lightened (#725).
	 *
	 * @param color the colour, one that is meant for a dark surface
	 * @return the colour for text
	 */
	Color textColor(Color color)
	{
		return theme.glass() ? GlassStyle.readable(color, color(ThemeColor.WINDOW)) : inked(color);
	}

	/**
	 * Gives the colour that text of a plain colour is written in where only bright paper needs another one: darkened
	 * in the Field journal when it is too weak there, and as it is in every other theme.
	 *
	 * @param color the colour, one that is meant for a dark surface
	 * @return the colour for text
	 */
	Color inked(Color color)
	{
		return theme.paper() ? PaperStyle.readable(color, color(ThemeColor.PORTRAIT_BACKDROP)) : color;
	}

	/**
	 * Fills a small mark in a plain colour, such as a rarity's square. On paper a thin ink line goes round it, as the
	 * pale colours are hard to see there.
	 *
	 * @param g the graphics
	 * @param shape the mark
	 * @param color its colour
	 */
	void mark(Graphics2D g, Shape shape, Color color)
	{
		if (theme.paper())
		{
			Stroke saved = g.getStroke();
			g.setColor(color(ThemeColor.PANEL_BORDER));
			g.setStroke(new BasicStroke(2f));
			g.draw(shape);
			g.setStroke(saved);
		}

		g.setColor(color);
		g.fill(shape);
	}

	/**
	 * Tells whether a row or a panel is bright, so signs on it take their deeper shade. The lead row is always the
	 * other way round from the rest of the window.
	 *
	 * @param lead whether it is the lead row
	 * @return true when it is bright
	 */
	boolean brightUnder(boolean lead)
	{
		return lead != theme.paper();
	}

	/**
	 * @param units a length in layout units
	 * @return the length in pixels, rounded
	 */
	int px(double units)
	{
		return (int) Math.round(units * scale);
	}

	/**
	 * @param face which RuneScape font
	 * @param units the wanted size in layout units; the font is drawn at a sharp whole multiple of its native size
	 * @return the font
	 */
	Font font(WindowFonts.Face face, double units)
	{
		return ofStep(face, WindowFonts.step(units, scale));
	}

	/**
	 * Gives the largest sharp font that lets a text fit a width: the wanted size, or the next whole multiple down
	 * until the text fits, and the native size at the least. A label never spills out of its tab or button.
	 *
	 * @param g the graphics, for the font's measures
	 * @param face which RuneScape font
	 * @param units the wanted size in layout units
	 * @param text the text to draw
	 * @param maxWidth the room in pixels
	 * @return the font
	 */
	Font fitted(Graphics2D g, WindowFonts.Face face, double units, String text, int maxWidth)
	{
		for (int step = WindowFonts.step(units, scale); step > 1; step--)
		{
			Font candidate = ofStep(face, step);
			if (g.getFontMetrics(candidate).stringWidth(text) <= maxWidth)
				return candidate;
		}

		Font smallest = ofStep(face, 1);
		return theme.paper() ? HandLetters.fitted(g, smallest, text, maxWidth) : smallest;
	}

	private Font ofStep(WindowFonts.Face face, int step)
	{
		return theme.paper() ? HandLetters.ofStep(face, step) : WindowFonts.ofStep(face, step);
	}

	/**
	 * Sets the rendering hints the kit expects: smooth shapes, antialiased text with whole-pixel advances.
	 *
	 * @param g the graphics to set up
	 */
	static void prepare(Graphics2D g)
	{
		g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
		g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
		g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
		g.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_OFF);
		g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
	}

	/**
	 * Gives the colour name a health bar uses at a fill level.
	 *
	 * @param fraction the share of health left, from 0 to 1
	 * @return the fill colour name: plain, warning under half, danger under a fifth
	 */
	static ThemeColor hpColor(double fraction)
	{
		if (fraction < HP_DANGER_BELOW)
			return ThemeColor.HP_DANGER;

		if (fraction < HP_WARNING_BELOW)
			return ThemeColor.HP_WARNING;

		return ThemeColor.HP_FILL;
	}

	/**
	 * The kinds of element in the window. Within a look each kind has one slant, so every element of a kind has the
	 * same shape. The glass look stands the large shapes upright (#782): bodies, panels and cells there have no lean.
	 */
	enum Kind
	{
		/** A card, modal, menu, tooltip or notice: the large shapes, slanted in the solid look. */
		BODY,
		/** The main window and the pinned boxes: plain rectangles with soft corners in every look. */
		FRAME,
		/** A boxed section inside a window. */
		PANEL,
		/** A party row, a portrait frame or a pin button. */
		ROW,
		/** The plate behind a jar in the Bag: a row too narrow for a row's lean. */
		CELL,
		/** A tab. */
		TAB,
		/** A button. */
		BUTTON,
		/** A small label such as a style or a trait. */
		CHIP,
		/** A health, experience or time bar. */
		BAR,
		/** A search box or the thumb of a scroll bar. */
		FIELD
	}

	/**
	 * Gives how far the sides of an element lean.
	 *
	 * @param kind the kind of element
	 * @return the lean in pixels
	 */
	int skew(Kind kind)
	{
		if (theme.paper())
			return 0;

		if (theme.glass() && (kind == Kind.BODY || kind == Kind.PANEL || kind == Kind.CELL))
			return 0;

		switch (kind)
		{
			case FRAME:
				return 0;
			case BODY:
				return metrics.slant;
			case PANEL:
				return metrics.slant / 2;
			case ROW:
				return metrics.slant;
			case CELL:
				return metrics.slant / 3;
			case TAB:
				return metrics.tabSlant;
			case BUTTON:
			case CHIP:
				return metrics.chipSlant;
			default:
				return metrics.barSlant;
		}
	}

	/**
	 * Gives how far the sides of a creature's picture lean: half a row's lean in the solid look, none in the others.
	 *
	 * @return the lean in pixels
	 */
	double pictureSkew()
	{
		return theme.glass() || theme.paper() ? 0.0 : metrics.slant / 2.0;
	}

	/**
	 * Gives the box a body is drawn over: a body is drawn wider than its content box by its lean (half on each side),
	 * so the content stays inside the slanted sides. Other kinds are drawn over their box.
	 *
	 * @param kind the kind of element
	 * @param box the element's content box
	 * @return the box to draw the outline over
	 */
	Rectangle2D drawn(Kind kind, Rectangle2D box)
	{
		if (kind != Kind.BODY)
			return box;

		double half = skew(kind) / 2.0;
		return new Rectangle2D.Double(box.getX() - half, box.getY(), box.getWidth() + 2 * half, box.getHeight());
	}

	/**
	 * Gives the outline of an element. Every fill, border, shadow, clip and highlight of the element uses this one
	 * outline, so nothing is painted as a plain rectangle. The solid look has sharp slants; the glass look rounds the
	 * tips by {@link GlassTokens#TIP_ROUND} of the element's height (at most {@link GlassTokens#TIP_MAX} pixels).
	 *
	 * @param kind the kind of element
	 * @param box the element's box
	 * @return the outline
	 */
	Shape outline(Kind kind, Rectangle2D box)
	{
		if (kind == Kind.FRAME && !theme.paper())
			return Shapes.roundedSlant(box, 0, GlassTokens.TIP_MAX * scale);

		return slant(drawn(kind, box), skew(kind));
	}

	/**
	 * Gives the slanted outline of a box at a lean of the caller's choice: sharp in the solid look, with soft tips in
	 * the glass look.
	 *
	 * @param box the box the outline fits in
	 * @param skew how far the sides lean, in pixels
	 * @return the outline
	 */
	Shape slant(Rectangle2D box, double skew)
	{
		if (theme.paper())
			return PaperStyle.shape(box, scale, hand);

		if (!theme.glass())
			return Slant.shape(box, skew);

		double radius = Math.min(box.getHeight() * GlassTokens.TIP_ROUND, GlassTokens.TIP_MAX * scale);
		return Shapes.roundedSlant(box, skew, radius);
	}

	/**
	 * Gives the filled part of a slanted bar, still slanted the same way: sharp in the solid look, with soft tips in
	 * the glass look.
	 *
	 * @param box the box of the whole bar
	 * @param skew how far the sides lean, in pixels
	 * @param fraction the filled share, from 0 to 1
	 * @return the outline of the filled part
	 */
	Shape filled(Rectangle2D box, double skew, double fraction)
	{
		if (theme.paper())
			return PaperStyle.filled(box, fraction);

		if (!theme.glass())
			return Slant.filled(box, skew, fraction);

		double radius = Math.min(box.getHeight() * GlassTokens.TIP_ROUND, GlassTokens.TIP_MAX * scale);
		return Shapes.roundedFilled(box, skew, fraction, radius);
	}

	/**
	 * Gives how far a body's paint reaches beyond its content box on every side: its lean, and its shadows.
	 *
	 * @return the room in pixels
	 */
	int bodyPad()
	{
		return theme.glass() ? GlassPanel.pad(this) : metrics.slant / 2 + metrics.shadow + 1;
	}

	/**
	 * Paints the window: a soft shadow, the body and the frame.
	 *
	 * @param g the graphics
	 * @param box the window bounds
	 */
	void window(Graphics2D g, Rectangle box)
	{
		window(g, box, null);
	}

	/**
	 * Paints a window-like body that has a wash source of its own surface name: the tracker, the party box or the
	 * battle controls.
	 *
	 * @param g the graphics, painting on the screen's own pixels
	 * @param box the body's bounds
	 * @param surface the surface's name, for its wash
	 */
	void windowOn(Graphics2D g, Rectangle box, String surface)
	{
		body(g, Kind.BODY, box, washFor(g, surface, new Rectangle2D.Double(box.x, box.y, box.width, box.height)));
	}

	/**
	 * Paints a pinned box, the tracker or the party box: the window's body as a plain rectangle with soft corners.
	 *
	 * @param g the graphics, painting on the screen's own pixels
	 * @param box the box's bounds
	 * @param surface the surface's name, for its wash
	 */
	void pinnedOn(Graphics2D g, Rectangle box, String surface)
	{
		body(g, Kind.FRAME, box, washFor(g, surface, new Rectangle2D.Double(box.x, box.y, box.width, box.height)));
	}

	/**
	 * Paints the wash under a window, inside its outline, for a caller that caches the rest (see
	 * {@link #windowStill}). Nothing is painted in the solid look.
	 *
	 * @param g the graphics, painting on the screen's own pixels
	 * @param box the window bounds
	 * @param wash the scene wash, or null
	 */
	void washUnder(Graphics2D g, Rectangle box, BufferedImage wash)
	{
		if (theme.glass())
			GlassPanel.wash(g, outline(Kind.FRAME, box), this, wash, Readability.BODY);
	}

	/**
	 * Paints the window without its wash: the solid window as it is, or the glass window's still layer (shadows, tint,
	 * sheen and bevel), which is the same every frame and so can be cached.
	 *
	 * @param g the graphics
	 * @param box the window bounds
	 * @param overWash whether a wash is drawn under it, which makes the glass tint thinner
	 */
	void windowStill(Graphics2D g, Rectangle box, boolean overWash)
	{
		if (theme.glass())
		{
			Shape frame = outline(Kind.FRAME, box);
			GlassPanel.still(g, frame, this, overWash);
			GlassStyle.border(g, frame, this, 1.0);
		}
		else
		{
			body(g, Kind.FRAME, box, null);
		}
	}

	/**
	 * Paints the window over a wash: in the glass look the wash of the scene round it is drawn inside its outline,
	 * under the glass; in the solid look the wash is ignored.
	 *
	 * @param g the graphics
	 * @param box the window bounds
	 * @param wash the scene wash, stretched over the window and its shadow room, or null
	 */
	void window(Graphics2D g, Rectangle box, BufferedImage wash)
	{
		body(g, Kind.BODY, box, wash);
	}

	private void body(Graphics2D g, Kind kind, Rectangle box, BufferedImage wash)
	{
		if (theme.glass())
		{
			Shape glass = outline(kind, box);
			GlassPanel.paint(g, glass, this, wash, Readability.BODY);
			if (kind == Kind.FRAME)
				GlassStyle.border(g, glass, this, 1.0);

			return;
		}

		Shape body = outline(kind, box);
		if (theme.paper())
		{
			PaperStyle.sheet(g, drawn(kind, box), scale, hand);
			return;
		}

		g.setColor(color(ThemeColor.SHADOW));
		g.fill(outline(kind, new Rectangle2D.Double(box.x, box.y + metrics.shadow, box.width, box.height)));
		g.setColor(color(ThemeColor.WINDOW));
		g.fill(body);
		g.setColor(color(ThemeColor.FRAME));
		g.setStroke(new BasicStroke(metrics.border));
		g.draw(outline(kind, inset(box, metrics.border / 2.0)));
	}

	/**
	 * Paints the header bar that holds the tabs.
	 *
	 * @param g the graphics
	 * @param box the header bounds
	 */
	void header(Graphics2D g, Rectangle2D box)
	{
		if (theme.glass())
		{
			g.setColor(GlassTokens.white(GlassTokens.RAISED_FILL * 0.7));
			g.fill(box);
			GlassStyle.bevel(g, box, this, GlassTokens.SMALL_BEVEL, GlassTokens.SMALL_BEVEL_LIGHT * 0.7,
				GlassTokens.SMALL_BEVEL_DARK * 0.7);
			return;
		}

		if (theme.paper())
		{
			PaperStyle.header(g, box, scale, hand);
			return;
		}

		g.setColor(color(ThemeColor.HEADER));
		g.fill(box);
	}

	/**
	 * Goes over the window's edge again after the header was painted on it. Only the Field journal needs it, whose
	 * edge is a line of its own that the header would cover.
	 *
	 * @param g the graphics
	 * @param box the window bounds
	 */
	void rim(Graphics2D g, Rectangle2D box)
	{
		if (theme.paper())
			PaperStyle.rim(g, box, scale, hand);
	}

	/**
	 * Gives the wash a glass surface lies on: the surface's footprint (its body and the room its shadows take),
	 * measured on the screen through the graphics' transform, is asked of the wash source. The graphics must paint on
	 * the screen's own pixels, not into a cached layer.
	 *
	 * @param g the graphics
	 * @param surface the surface's name, one wash is kept per name
	 * @param box the surface's content box
	 * @return the wash, or null in the solid look or when there is none yet
	 */
	BufferedImage washFor(Graphics2D g, String surface, Rectangle2D box)
	{
		if (!theme.glass())
			return null;

		int pad = bodyPad();
		Rectangle2D over = drawn(Kind.BODY, box);
		Rectangle2D footprint = new Rectangle2D.Double(over.getX() - pad, over.getY() - pad, over.getWidth() + 2 * pad,
			over.getHeight() + 2 * pad);
		AffineTransform toScreen = g.getTransform();
		return washes.wash(surface, toScreen.createTransformedShape(footprint).getBounds());
	}

	private void paintPopup(Graphics2D g, Shape body, String surface, BufferedImage wash,
		List<Readability.Need> needs)
	{
		double solid = firm(surface) ? GlassTokens.POPUP_TINT : GlassTokens.TINT_SOLID;
		paintPopup(g, body, surface, wash, needs, solid);
	}

	/**
	 * Tells whether a pop-up is one that must read over any scene: a tooltip or a popup menu. A dialog keeps the tint
	 * of the window.
	 */
	private static boolean firm(String surface)
	{
		return "tooltip".equals(surface) || "menu".equals(surface);
	}

	private void paintPopup(Graphics2D g, Shape body, String surface, BufferedImage wash,
		List<Readability.Need> needs, double solid)
	{
		if (wash == null)
		{
			FADES.remove(surface);
			GlassPanel.paint(g, body, this, null, needs, solid);
			return;
		}

		long now = System.currentTimeMillis();
		long since = now - FADES.computeIfAbsent(surface, name -> now);
		double t = Math.min(1.0, since / (double) GlassTokens.WASH_FADE_MS);
		if (t >= 1.0)
		{
			GlassPanel.paint(g, body, this, wash, needs, solid);
			return;
		}

		Composite saved = g.getComposite();
		float alpha = saved instanceof AlphaComposite ? ((AlphaComposite) saved).getAlpha() : 1f;
		g.setComposite(AlphaComposite.SrcOver.derive(alpha * (float) (1.0 - t)));
		GlassPanel.paint(g, body, this, null, needs, solid);
		g.setComposite(AlphaComposite.SrcOver.derive(alpha * (float) t));
		GlassPanel.paint(g, body, this, wash, needs, solid);
		g.setComposite(saved);
	}

	/**
	 * Paints a pop-up box: a tooltip, the right-click menu or a modal's dialog. The solid look has an optional shadow
	 * and a fill with a border; the glass look has a raised glass body over its own wash.
	 *
	 * @param g the graphics
	 * @param box the box
	 * @param surface the surface's name, for its wash
	 * @param fill the colour name of the solid fill
	 * @param border the colour name of the solid border
	 * @param shadow whether the solid look drops a shadow
	 * @param needs the text colours that sit on it, for the readability guard
	 */
	void popup(Graphics2D g, Rectangle2D box, String surface, ThemeColor fill, ThemeColor border, boolean shadow,
		List<Readability.Need> needs)
	{
		Shape outline = outline(Kind.BODY, box);
		depth.under(g, WindowDepth.Element.PANEL, outline, WindowDepth.Pane.NONE);
		popupBody(g, box, surface, fill, border, shadow, needs);
		depth.over(g, WindowDepth.Element.PANEL, outline, WindowDepth.Pane.NONE);
	}

	private void popupBody(Graphics2D g, Rectangle2D box, String surface, ThemeColor fill, ThemeColor border,
		boolean shadow, List<Readability.Need> needs)
	{
		if (theme.glass())
		{
			Shape body = outline(Kind.BODY, box);
			paintPopup(g, body, surface, washFor(g, surface, box), needs);
			GlassStyle.border(g, body, this, 1.0);
			return;
		}

		if (theme.paper())
		{
			PaperStyle.sheet(g, box, scale, hand);
			return;
		}

		if (shadow)
		{
			g.setColor(color(ThemeColor.SHADOW));
			g.fill(outline(Kind.BODY, new Rectangle2D.Double(box.getX(), box.getY() + metrics.shadow, box.getWidth(),
				box.getHeight())));
		}

		box(g, box, Kind.BODY, fill, border);
	}

	/**
	 * Gives the outline a {@link #panel} of this box has, to cut something to the panel's rounded corners.
	 *
	 * @param box the section bounds
	 * @return the rounded outline
	 */
	Shape panelShape(Rectangle2D box)
	{
		return outline(Kind.PANEL, box);
	}

	/**
	 * Paints a boxed section of a page.
	 *
	 * @param g the graphics
	 * @param box the section bounds
	 */
	void panel(Graphics2D g, Rectangle2D box)
	{
		panel(g, box, WindowDepth.Pane.NONE);
	}

	/**
	 * Paints a boxed section of a page that is one of the page's panes, at that pane's height.
	 *
	 * @param g the graphics
	 * @param box the section bounds
	 * @param pane which pane it is
	 */
	void panel(Graphics2D g, Rectangle2D box, WindowDepth.Pane pane)
	{
		Shape panel = outline(Kind.PANEL, box);
		depth.under(g, WindowDepth.Element.PANEL, panel, pane);
		if (theme.glass())
		{
			GlassStyle.pressed(g, panel, this, GlassTokens.black(GlassTokens.INSET_FILL));
			GlassStyle.borderInset(g, panel, this, 1.0);
		}
		else if (theme.paper())
		{
			PaperStyle.part(g, panel, PaperStyle.Part.SLIP, scale, hand);
		}
		else
		{
			box(g, box, Kind.PANEL, ThemeColor.PANEL_BOX, ThemeColor.PANEL_BORDER);
		}

		depth.over(g, WindowDepth.Element.PANEL, panel, pane);
	}

	/**
	 * Paints a card on a page: a slanted shape with a panel fill and a border in the solid look, pressed in in the
	 * glass look. The caller gives the outline, so the card has the shape of its element.
	 *
	 * @param g the graphics
	 * @param shape the card's outline
	 */
	void card(Graphics2D g, Shape shape)
	{
		card(g, shape, WindowDepth.Pane.NONE);
	}

	/**
	 * Paints a card that is one of the page's panes, at that pane's height.
	 *
	 * @param g the graphics
	 * @param shape the card's outline
	 * @param pane which pane it is
	 */
	void card(Graphics2D g, Shape shape, WindowDepth.Pane pane)
	{
		depth.under(g, WindowDepth.Element.PANEL, shape, pane);
		if (theme.glass())
		{
			GlassStyle.pressed(g, shape, this, GlassTokens.black(GlassTokens.INSET_FILL));
			GlassStyle.borderInset(g, shape, this, 1.0);
		}
		else if (theme.paper())
		{
			PaperStyle.part(g, shape, PaperStyle.Part.SLIP, scale, hand);
		}
		else
		{
			g.setColor(color(ThemeColor.PANEL_BOX));
			g.fill(shape);
			Stroke saved = g.getStroke();
			g.setColor(color(ThemeColor.PANEL_BORDER));
			g.setStroke(new BasicStroke(Math.max(1f, metrics.border)));
			g.draw(shape);
			g.setStroke(saved);
		}

		depth.over(g, WindowDepth.Element.PANEL, shape, pane);
	}

	/**
	 * Paints the body of a small label that stands apart: a chip fill and a border in the solid look, a raised chip in
	 * the glass look.
	 *
	 * @param g the graphics
	 * @param shape the label's outline
	 */
	void chipBody(Graphics2D g, Shape shape)
	{
		chipBody(g, shape, WindowDepth.Pane.NONE);
	}

	/**
	 * Paints the body of a small label that belongs to one of the page's panes, at that pane's height.
	 *
	 * @param g the graphics
	 * @param shape the label's outline
	 * @param pane which pane it belongs to
	 */
	void chipBody(Graphics2D g, Shape shape, WindowDepth.Pane pane)
	{
		chipBody(g, shape, false, pane);
	}

	/**
	 * Paints the body of a small label that stands out, such as a badge: the accent colour.
	 *
	 * @param g the graphics
	 * @param shape the label's outline
	 */
	void accentChip(Graphics2D g, Shape shape)
	{
		chipBody(g, shape, true, WindowDepth.Pane.NONE);
	}

	private void chipBody(Graphics2D g, Shape shape, boolean accent, WindowDepth.Pane pane)
	{
		chipBody(g, shape, accent, color(ThemeColor.PANEL_BORDER), pane);
	}

	/** Paints a chip; the edge is the colour of the solid look's thin border, which the glass look does not draw. */
	private void chipBody(Graphics2D g, Shape shape, boolean accent, Color edge, WindowDepth.Pane pane)
	{
		depth.under(g, WindowDepth.Element.CHIP, shape, pane);
		if (theme.glass())
		{
			GlassStyle.chip(g, shape, this, accent);
		}
		else if (theme.paper())
		{
			PaperStyle.part(g, shape, accent ? PaperStyle.Part.INKED : PaperStyle.Part.CHIP, scale, hand);
			if (!accent && !edge.equals(color(ThemeColor.PANEL_BORDER)))
				PaperStyle.edge(g, shape, edge, scale, hand);
		}
		else
		{
			g.setColor(color(accent ? ThemeColor.CHIP_ACCENT : ThemeColor.CHIP));
			g.fill(shape);
			Stroke saved = g.getStroke();
			g.setColor(edge);
			g.setStroke(new BasicStroke(Math.max(1f, metrics.border)));
			g.draw(shape);
			g.setStroke(saved);
		}

		depth.over(g, WindowDepth.Element.CHIP, shape, pane);
	}

	/**
	 * Paints a move's pill: a raised chip whose metal outline has the colours of the kind of attack. The solid look
	 * paints a flat chip with a thin border in that colour.
	 *
	 * @param g the graphics
	 * @param shape the pill's outline
	 * @param outline the three colours (light, middle, dark) of the outline, from {@link GlassTokens}
	 */
	void chipBody(Graphics2D g, Shape shape, Color[] outline)
	{
		chipBody(g, shape, outline, WindowDepth.Pane.NONE);
	}

	/**
	 * Paints a move's pill that belongs to one of the page's panes, at that pane's height.
	 *
	 * @param g the graphics
	 * @param shape the pill's outline
	 * @param outline the three colours (light, middle, dark) of the outline, from {@link GlassTokens}
	 * @param pane which pane it belongs to
	 */
	void chipBody(Graphics2D g, Shape shape, Color[] outline, WindowDepth.Pane pane)
	{
		if (!theme.glass())
		{
			chipBody(g, shape, false, theme.paper() ? outline[2] : flatOutline(outline), pane);
			return;
		}

		depth.under(g, WindowDepth.Element.CHIP, shape, pane);
		GlassStyle.chip(g, shape, this, false, outline);
		depth.over(g, WindowDepth.Element.CHIP, shape, pane);
	}

	/**
	 * Gives the one colour a move's outline has in the solid look, which has no metal: its body colour, lifted a
	 * little towards its light one.
	 *
	 * @param outline the three colours (light, middle, dark) of the outline, from {@link GlassTokens}
	 * @return the colour of the thin border
	 */
	static Color flatOutline(Color[] outline)
	{
		return WindowTheme.mix(outline[1], outline[0], FLAT_OUTLINE_LIGHT);
	}

	/**
	 * Paints a bond heart: raised metal in the glass look, a flat fill in the solid look; an empty one is pressed in
	 * with a dull red border in the glass look and an outline in the solid look.
	 *
	 * @param g the graphics
	 * @param shape the heart's outline
	 * @param filled whether the heart is earned
	 * @param gold whether the bond is complete
	 */
	void heart(Graphics2D g, Shape shape, boolean filled, boolean gold)
	{
		if (theme.glass())
		{
			GlassStyle.heart(g, shape, this, filled, gold);
			return;
		}

		if (filled)
		{
			g.setColor(color(gold ? ThemeColor.GOLD : ThemeColor.HP_DANGER));
			g.fill(shape);
		}
		else
		{
			g.setColor(color(ThemeColor.PANEL_BORDER));
			g.draw(shape);
		}
	}

	/**
	 * Fills a shape with the accent: silver in the glass look, the
	 * flat accent colour in the solid look.
	 *
	 * @param g the graphics
	 * @param shape the shape to fill
	 */
	void fillAccent(Graphics2D g, Shape shape)
	{
		if (theme.glass())
		{
			GlassStyle.metalFill(g, shape, GlassMetal.SILVER, GlassTokens.METAL_ALPHA);
			return;
		}

		g.setColor(color(ThemeColor.ACCENT));
		g.fill(shape);
	}

	/**
	 * Paints a groove: the track of a scroll bar, in the glass look pressed into the surface.
	 *
	 * @param g the graphics
	 * @param shape the groove's outline
	 */
	void groove(Graphics2D g, Shape shape)
	{
		GlassStyle.groove(g, shape, this);
	}

	/**
	 * Fills the highlighted entry of a list, such as a menu row.
	 *
	 * @param g the graphics
	 * @param shape the entry's outline
	 */
	void select(Graphics2D g, Shape shape)
	{
		g.setColor(theme.glass() ? GlassTokens.white(GlassTokens.LIFTED_FILL) : color(ThemeColor.SELECTION));
		g.fill(shape);
	}

	/**
	 * Paints a slanted box: a fill and a border on the outline of its kind. The panel, the menu and the modal's dialog
	 * are painted by this.
	 *
	 * @param g the graphics
	 * @param box the box
	 * @param kind the kind of element, which sets the lean
	 * @param fill the colour name of the fill
	 * @param border the colour name of the border
	 */
	void box(Graphics2D g, Rectangle2D box, Kind kind, ThemeColor fill, ThemeColor border)
	{
		g.setColor(color(fill));
		g.fill(outline(kind, box));
		g.setColor(color(border));
		g.setStroke(new BasicStroke(metrics.border));
		g.draw(outline(kind, inset(box, metrics.border / 2.0)));
	}

	/**
	 * Paints a slanted row, with its outline and the hover and press shading. The returned shape is the row's
	 * slanted outline, to clip a portrait to or to hit-test with {@link Slant#contains}.
	 *
	 * @param g the graphics
	 * @param box the row's box
	 * @param lead whether this is the lead row, which has its own colours
	 * @param hover how much the pointer is on the row, from 0 to 1
	 * @param press how much the row is pressed, from 0 to 1
	 * @return the slanted shape of the row
	 */
	Shape row(Graphics2D g, Rectangle2D box, boolean lead, double hover, double press)
	{
		return row(g, Kind.ROW, box, lead, GlassTokens.QUIET_BORDER, hover, press);
	}

	/**
	 * Paints something shaped as a row that is not a quiet row of a list: a button, a box of words, or a row that is
	 * ticked. It looks as {@link #row} does, but keeps the whole of its border in the glass looks.
	 *
	 * @param g the graphics
	 * @param box the box
	 * @param lead whether it is painted in the lead row's colours
	 * @param hover how much the pointer is on it, from 0 to 1
	 * @param press how much it is pressed, from 0 to 1
	 * @return its slanted shape
	 */
	Shape plate(Graphics2D g, Rectangle2D box, boolean lead, double hover, double press)
	{
		return row(g, Kind.ROW, box, lead, 1.0, hover, press);
	}

	/**
	 * Paints the plate behind a jar in the Bag, a narrow cell. It is painted as a row is, the chosen jar's in the lead
	 * row's colours, with less lean.
	 *
	 * @param g the graphics
	 * @param box the cell
	 * @param chosen whether this is the jar thrown next
	 * @param hover how much the pointer is on the cell, from 0 to 1
	 * @param press how much the cell is pressed, from 0 to 1
	 * @return the slanted shape of the plate
	 */
	Shape cell(Graphics2D g, Rectangle2D box, boolean chosen, double hover, double press)
	{
		return row(g, Kind.CELL, box, chosen, 1.0, hover, press);
	}

	private Shape row(Graphics2D g, Kind kind, Rectangle2D box, boolean lead, double border, double hover,
		double press)
	{
		Shape shape = outline(kind, box);
		depth.under(g, WindowDepth.Element.ROW, shape, WindowDepth.Pane.NONE);
		if (theme.glass())
		{
			GlassStyle.row(g, shape, this, lead, border, hover, press);
		}
		else if (theme.paper())
		{
			PaperStyle.part(g, shape, lead ? PaperStyle.Part.WAX : PaperStyle.Part.ROW, scale, hand);
			shade(g, shape, hover, press);
		}
		else
		{
			g.setColor(color(lead ? ThemeColor.LEAD_ROW : ThemeColor.ROW));
			g.fill(shape);
			shade(g, shape, hover, press);
			g.setColor(color(lead ? ThemeColor.LEAD_BORDER : ThemeColor.ROW_BORDER));
			g.setStroke(new BasicStroke(metrics.border));
			g.draw(outline(kind, inset(box, metrics.border / 2.0)));
		}

		depth.over(g, WindowDepth.Element.ROW, shape, WindowDepth.Pane.NONE);
		return shape;
	}

	/**
	 * @param lead whether text sits on the lead row
	 * @return the colour name for text on a row
	 */
	static ThemeColor rowText(boolean lead)
	{
		return lead ? ThemeColor.LEAD_TEXT : ThemeColor.ROW_TEXT;
	}

	/**
	 * Paints the resize grip: three short diagonal lines in the bottom-right corner of the window.
	 *
	 * @param g the graphics
	 * @param box the grip's square, in the window's corner
	 * @param active how much the grip is being dragged, from 0 to 1
	 */
	void grip(Graphics2D g, Rectangle2D box, double active)
	{
		if (theme.glass())
		{
			GlassStyle.grip(g, this, box, active);
			return;
		}

		AffineTransform saved = g.getTransform();
		if (theme.paper())
			g.translate(-PAPER_GRIP_IN * scale, -PAPER_GRIP_IN * scale);

		Color base = color(ThemeColor.SUBTEXT);
		g.setColor(WindowTheme.mix(base, color(ThemeColor.ACCENT), active));
		g.setStroke(new BasicStroke(Math.max(1f, metrics.border)));
		double step = box.getWidth() / 4.0;
		double right = box.getMaxX() - metrics.border;
		double bottom = box.getMaxY() - metrics.border;
		for (int i = 1; i <= 3; i++)
			g.draw(new Line2D.Double(right - i * step, bottom, right, bottom - i * step));

		g.setTransform(saved);
	}

	/**
	 * Lays the hover light and the press dark over a shape.
	 *
	 * @param g the graphics
	 * @param shape what to shade
	 * @param hover how much the pointer is on it, from 0 to 1
	 * @param press how much it is pressed, from 0 to 1
	 */
	void shade(Graphics2D g, Shape shape, double hover, double press)
	{
		if (theme.glass())
		{
			GlassStyle.shade(g, shape, hover, press);
			return;
		}

		if (hover > 0)
		{
			g.setColor(WindowTheme.fade(color(ThemeColor.HOVER_SHADE), hover));
			g.fill(shape);
		}

		if (press > 0)
		{
			g.setColor(WindowTheme.fade(color(ThemeColor.PRESS_SHADE), press));
			g.fill(shape);
		}
	}

	/**
	 * Draws the ring around what has keyboard focus or is highlighted: white on the outline with a thin dark line
	 * outside it, the same in every look (#729).
	 *
	 * @param g the graphics
	 * @param shape the outline to ring
	 */
	void focusRing(Graphics2D g, Shape shape)
	{
		float white = ringWhite();
		float dark = ringDark();
		Area edge = new Area(new BasicStroke(white + 2 * dark).createStrokedShape(shape));
		edge.subtract(new Area(shape));
		Stroke stroke = g.getStroke();
		g.setColor(color(ThemeColor.FOCUS_RING_EDGE));
		g.fill(edge);
		g.setColor(color(ThemeColor.FOCUS_RING));
		g.setStroke(new BasicStroke(white));
		g.draw(shape);
		g.setStroke(stroke);
	}

	/** @return how far {@link #focusRing} reaches outside the outline it rings, in pixels, rounded up */
	int ringReach()
	{
		return (int) Math.ceil(ringWhite() / 2f + ringDark());
	}

	private float ringWhite()
	{
		return Math.max(2f, metrics.border);
	}

	private float ringDark()
	{
		return Math.max(1f, Math.round(ringWhite() / 2f));
	}

	/**
	 * Draws a coloured ring around one of several things that is picked out.
	 *
	 * @param g the graphics
	 * @param shape the outline to ring
	 * @param ring the colour name of the ring
	 */
	void pickedRing(Graphics2D g, Shape shape, ThemeColor ring)
	{
		if (theme.glass())
		{
			GlassStyle.focus(g, shape, this, color(ring));
			return;
		}

		g.setColor(color(ring));
		g.setStroke(new BasicStroke(Math.max(2f, metrics.border)));
		g.draw(shape);
	}

	/**
	 * Paints a slanted bar: an empty track and a filled part.
	 *
	 * @param g the graphics
	 * @param box the bar's box
	 * @param fraction the filled share, from 0 to 1
	 * @param fill the colour name of the filled part
	 * @param track the colour name of the empty part
	 */
	void bar(Graphics2D g, Rectangle2D box, double fraction, ThemeColor fill, ThemeColor track)
	{
		if (theme.glass())
		{
			GlassStyle.bar(g, this, box, fraction, fill);
			return;
		}

		if (theme.paper())
		{
			PaperStyle.bar(g, box, filled(box, metrics.barSlant, fraction), color(fill), scale,
				hand);
			return;
		}

		g.setColor(color(track));
		g.fill(outline(Kind.BAR, box));
		if (fraction > 0)
		{
			g.setColor(color(fill));
			g.fill(filled(box, metrics.barSlant, fraction));
		}
	}

	/**
	 * Paints a health bar, in the plain, warning or danger colour for its level.
	 *
	 * @param g the graphics
	 * @param box the bar's box
	 * @param fraction the share of health left, from 0 to 1
	 */
	void hpBar(Graphics2D g, Rectangle2D box, double fraction)
	{
		bar(g, box, fraction, hpColor(fraction), ThemeColor.HP_TRACK);
	}

	/**
	 * Paints an experience bar.
	 *
	 * @param g the graphics
	 * @param box the bar's box
	 * @param fraction the share of the level done, from 0 to 1
	 */
	void xpBar(Graphics2D g, Rectangle2D box, double fraction)
	{
		bar(g, box, fraction, ThemeColor.XP_FILL, ThemeColor.XP_TRACK);
	}

	/**
	 * Paints the experience bar of the lead row. The row has the accent colour, which is also the colour of the usual
	 * bar, so this one is filled in the row's text colour over a faint track of the same (#722).
	 *
	 * @param g the graphics
	 * @param box the bar's box
	 * @param fraction the share of the level done, from 0 to 1
	 */
	void leadXpBar(Graphics2D g, Rectangle2D box, double fraction)
	{
		Color ink = color(ThemeColor.LEAD_TEXT);
		g.setColor(WindowTheme.fade(ink, LEAD_TRACK));
		g.fill(filled(box, metrics.barSlant, 1.0));
		if (fraction > 0)
		{
			g.setColor(ink);
			g.fill(filled(box, metrics.barSlant, fraction));
		}
	}

	/**
	 * Paints a tab. A disabled tab has its own colours and no hover shading.
	 *
	 * @param g the graphics
	 * @param box the tab's box
	 * @param label the tab's name
	 * @param active whether this is the selected tab
	 * @param disabled whether the tab cannot be chosen
	 * @param hover how much the pointer is on the tab, from 0 to 1
	 */
	void tab(Graphics2D g, Rectangle2D box, String label, boolean active, boolean disabled, double hover)
	{
		Shape shape = outline(Kind.TAB, box);
		depth.under(g, WindowDepth.Element.BUTTON, shape, WindowDepth.Pane.NONE);
		Color text = color(disabled ? ThemeColor.TAB_DISABLED_TEXT
			: active ? ThemeColor.TAB_ACTIVE_TEXT : ThemeColor.TAB_TEXT);
		if (theme.glass())
		{
			GlassStyle.tab(g, shape, this, active, disabled, hover);
			if (active && !disabled)
				text = GlassMetal.SILVER.accentHigh();
		}
		else if (theme.paper())
		{
			PaperStyle.part(g, shape, disabled ? PaperStyle.Part.OFF
				: active ? PaperStyle.Part.TAB_ON : PaperStyle.Part.TAB, scale, hand);
			if (!disabled)
				shade(g, shape, active ? 0 : hover, 0);
		}
		else
		{
			ThemeColor body = disabled ? ThemeColor.TAB_DISABLED : active ? ThemeColor.TAB_ACTIVE : ThemeColor.TAB;
			g.setColor(color(body));
			g.fill(shape);
			if (!disabled)
				shade(g, shape, active ? 0 : hover, 0);
		}

		depth.over(g, WindowDepth.Element.BUTTON, shape, WindowDepth.Pane.NONE);
		Font font = fitted(g, WindowFonts.Face.BOLD, WindowFonts.BODY_UNITS, label,
			(int) box.getWidth() - 2 * metrics.tabSlant);
		FontMetrics fm = g.getFontMetrics(font);
		text(g, label, (int) Math.round(box.getCenterX() - fm.stringWidth(label) / 2.0),
			baseline(box, fm), font, text);
	}

	/**
	 * Paints a button: a slanted label that shrinks to 97% while pressed. A disabled button has its own colours and
	 * no hover or press shading.
	 *
	 * @param g the graphics
	 * @param box the button's box
	 * @param label the button's text
	 * @param primary whether it is the main choice, which stands out
	 * @param disabled whether it cannot be pressed
	 * @param hover how much the pointer is on it, from 0 to 1
	 * @param press how much it is pressed, from 0 to 1
	 */
	void button(Graphics2D g, Rectangle2D box, String label, boolean primary, boolean disabled, double hover,
		double press)
	{
		button(g, box, label, primary, disabled, hover, press, WindowDepth.Pane.NONE);
	}

	/**
	 * Paints a button that belongs to one of the page's panes, at that pane's height.
	 *
	 * @param g the graphics
	 * @param box the button's box
	 * @param label the button's text
	 * @param primary whether it is the main choice, which stands out
	 * @param disabled whether it cannot be pressed
	 * @param hover how much the pointer is on it, from 0 to 1
	 * @param press how much it is pressed, from 0 to 1
	 * @param pane which pane it belongs to
	 */
	void button(Graphics2D g, Rectangle2D box, String label, boolean primary, boolean disabled, double hover,
		double press, WindowDepth.Pane pane)
	{
		button(g, box, label, label, primary, disabled, hover, press, pane);
	}

	/**
	 * Paints a button whose text is sized to fit another label, so buttons that stand together use one font.
	 *
	 * @param g the graphics
	 * @param box the button's box
	 * @param label the button's text
	 * @param fitAs the text the font is fitted to, usually the longest label of the buttons that stand together
	 * @param primary whether it is the main choice, which stands out
	 * @param disabled whether it cannot be pressed
	 * @param hover how much the pointer is on it, from 0 to 1
	 * @param press how much it is pressed, from 0 to 1
	 * @param pane which pane it belongs to
	 */
	void button(Graphics2D g, Rectangle2D box, String label, String fitAs, boolean primary, boolean disabled,
		double hover, double press, WindowDepth.Pane pane)
	{
		button(g, box, label, fitAs, WindowFonts.Face.BOLD, primary, disabled, hover, press, pane);
	}

	/**
	 * Picks the font of a button whose words may be too long for it: the bold one while the words fit in it, else
	 * the narrower small one.
	 *
	 * @param g the graphics, for the font's measures
	 * @param width the button's width in pixels
	 * @param label the longest text the button shows
	 * @return the font to pass to {@link #button}
	 */
	WindowFonts.Face buttonFace(Graphics2D g, double width, String label)
	{
		int room = (int) width - 2 * metrics.chipSlant;
		Font bold = fitted(g, WindowFonts.Face.BOLD, WindowFonts.BODY_UNITS, label, room);
		return g.getFontMetrics(bold).stringWidth(label) <= room ? WindowFonts.Face.BOLD : WindowFonts.Face.SMALL;
	}

	/**
	 * Paints a button in a chosen font.
	 *
	 * @param g the graphics
	 * @param box the button's box
	 * @param label the button's text
	 * @param fitAs the text the font's size is fitted to
	 * @param face the font, usually from {@link #buttonFace}
	 * @param primary whether it is the main choice, which stands out
	 * @param disabled whether it cannot be pressed
	 * @param hover how much the pointer is on it, from 0 to 1
	 * @param press how much it is pressed, from 0 to 1
	 * @param pane which pane it belongs to
	 */
	void button(Graphics2D g, Rectangle2D box, String label, String fitAs, WindowFonts.Face face, boolean primary,
		boolean disabled, double hover, double press, WindowDepth.Pane pane)
	{
		paintButton(g, box, primary, disabled, hover, press, pane, (gg, color) ->
		{
			Font font = fitted(gg, face, WindowFonts.BODY_UNITS, fitAs,
				(int) box.getWidth() - 2 * metrics.chipSlant);
			FontMetrics fm = gg.getFontMetrics(font);
			text(gg, label, (int) Math.round(box.getCenterX() - fm.stringWidth(label) / 2.0), baseline(box, fm), font,
				color);
		});
	}

	/**
	 * Paints a button that shows an X instead of a label, drawn as a vector so it stays sharp at every size. It is
	 * shaped, shaded and pressed like {@link #button}.
	 *
	 * @param g the graphics
	 * @param box the button's box
	 * @param hover how much the pointer is on it, from 0 to 1
	 * @param press how much it is pressed, from 0 to 1
	 */
	void closeButton(Graphics2D g, Rectangle2D box, double hover, double press)
	{
		paintButton(g, box, false, false, hover, press, WindowDepth.Pane.NONE, (gg, ink) ->
		{
			double side = Math.min(box.getHeight(), box.getWidth() - 2 * metrics.chipSlant) * CROSS_SHARE;
			gg.setColor(color(ink));
			Icons.cross(gg, box.getCenterX() - side / 2.0, box.getCenterY() - side / 2.0, side);
		});
	}

	/** Paints what sits on a button over its body, in the colour of the button's text. */
	private interface ButtonContent
	{
		/**
		 * @param g the graphics, already shrunk for a press
		 * @param text the colour name of the button's text
		 */
		void paint(Graphics2D g, ThemeColor text);
	}

	private void paintButton(Graphics2D g, Rectangle2D box, boolean primary, boolean disabled, double hover,
		double press, WindowDepth.Pane pane, ButtonContent content)
	{
		AffineTransform saved = g.getTransform();
		double shrink = 1.0 - (1.0 - WindowTimes.PRESS_SCALE) * Math.max(0.0, Math.min(1.0, press));
		g.translate(box.getCenterX(), box.getCenterY());
		g.scale(shrink, shrink);
		g.translate(-box.getCenterX(), -box.getCenterY());
		Shape shape = outline(Kind.BUTTON, box);
		depth.under(g, WindowDepth.Element.BUTTON, shape, pane);
		ThemeColor body = disabled ? ThemeColor.TAB_DISABLED : primary ? ThemeColor.CHIP_ACCENT : ThemeColor.CHIP;
		ThemeColor text = disabled ? ThemeColor.TAB_DISABLED_TEXT
			: primary ? ThemeColor.CHIP_ACCENT_TEXT : ThemeColor.CHIP_TEXT;
		if (theme.glass())
		{
			GlassStyle.button(g, shape, this, primary, disabled, hover, press);
		}
		else if (theme.paper())
		{
			PaperStyle.part(g, shape, disabled ? PaperStyle.Part.OFF
				: primary ? PaperStyle.Part.INKED : PaperStyle.Part.CHIP, scale, hand);
			if (!disabled)
				shade(g, shape, hover, press);
		}
		else
		{
			g.setColor(color(body));
			g.fill(shape);
			if (!disabled)
				shade(g, shape, hover, press);
		}

		depth.over(g, WindowDepth.Element.BUTTON, shape, pane);
		content.paint(g, text);
		g.setTransform(saved);
	}

	/**
	 * Gives the width a chip needs, so a row of chips can be laid out before it is painted.
	 *
	 * @param g the graphics, for the font's measures
	 * @param label the chip's text
	 * @return the width in pixels
	 */
	int chipWidth(Graphics2D g, String label)
	{
		FontMetrics fm = g.getFontMetrics(font(WindowFonts.Face.SMALL, WindowFonts.SMALL_UNITS));
		return fm.stringWidth(label) + 2 * metrics.chipPad;
	}

	/**
	 * Paints a chip, a small slanted label such as a style or a trait.
	 *
	 * @param g the graphics
	 * @param x the left edge
	 * @param y the top edge
	 * @param label the chip's text
	 * @param accent whether it stands out
	 * @return the chip's width in pixels
	 */
	int chip(Graphics2D g, int x, int y, String label, boolean accent)
	{
		return chip(g, x, y, label, accent, WindowDepth.Pane.NONE);
	}

	/**
	 * Paints a chip that belongs to one of the page's panes, at that pane's height.
	 *
	 * @param g the graphics
	 * @param x the left edge
	 * @param y the top edge
	 * @param label the chip's text
	 * @param accent whether it stands out
	 * @param pane which pane it belongs to
	 * @return the chip's width in pixels
	 */
	int chip(Graphics2D g, int x, int y, String label, boolean accent, WindowDepth.Pane pane)
	{
		int w = chipWidth(g, label);
		Rectangle2D box = new Rectangle2D.Double(x, y, w, metrics.chipHeight);
		Shape shape = outline(Kind.CHIP, box);
		depth.under(g, WindowDepth.Element.CHIP, shape, pane);
		if (theme.glass())
		{
			GlassStyle.chip(g, shape, this, accent);
		}
		else if (theme.paper())
		{
			PaperStyle.part(g, shape, accent ? PaperStyle.Part.INKED : PaperStyle.Part.CHIP, scale, hand);
		}
		else
		{
			g.setColor(color(accent ? ThemeColor.CHIP_ACCENT : ThemeColor.CHIP));
			g.fill(shape);
		}

		depth.over(g, WindowDepth.Element.CHIP, shape, pane);
		Font font = font(WindowFonts.Face.SMALL, WindowFonts.SMALL_UNITS);
		text(g, label, x + metrics.chipPad, baseline(box, g.getFontMetrics(font)), font,
			accent ? ThemeColor.CHIP_ACCENT_TEXT : ThemeColor.CHIP_TEXT);
		return w;
	}

	/**
	 * Paints the pop-up notice: a pill with the text in it, as firm and as bordered as a tooltip, drawn around a
	 * centre point, so a pop that scales the notice keeps it centred.
	 *
	 * @param g the graphics
	 * @param message the notice text
	 * @param cx the centre x
	 * @param cy the centre y
	 * @param grow the size factor, 1 for plain; a pop in goes from 0.8 to 1 with an overshoot
	 * @param opacity the share of opacity, from 0 to 1
	 */
	void notice(Graphics2D g, String message, double cx, double cy, double grow, double opacity)
	{
		if (opacity <= 0)
			return;

		Font font = font(WindowFonts.Face.BOLD, WindowFonts.BODY_UNITS);
		FontMetrics fm = g.getFontMetrics(font);
		double w = fm.stringWidth(message) + 2.0 * metrics.pad;
		double h = fm.getHeight() + metrics.pad;
		AffineTransform saved = g.getTransform();
		Composite savedComposite = g.getComposite();
		g.translate(cx, cy);
		g.scale(grow, grow);
		g.setComposite(AlphaComposite.SrcOver.derive((float) Math.max(0.0, Math.min(1.0, opacity))));
		Rectangle2D box = new Rectangle2D.Double(-w / 2.0, -h / 2.0, w, h);
		if (theme.glass())
		{
			Shape pill = outline(Kind.BODY, box);
			GlassStyle.shadowsSmall(g, pill, this, 1.0);
			BufferedImage wash = washFor(g, "notice", box);
			GlassPanel.wash(g, pill, this, wash, Readability.NOTICE);
			g.setColor(GlassPanel.tint(this, wash != null ? GlassTokens.TINT_OVER_WASH : GlassTokens.POPUP_TINT));
			g.fill(pill);
			GlassStyle.bevel(g, pill, this, GlassTokens.SMALL_BEVEL, GlassTokens.SMALL_BEVEL_LIGHT,
				GlassTokens.SMALL_BEVEL_DARK);
			GlassStyle.border(g, pill, this, 1.0);
		}
		else if (theme.paper())
		{
			PaperStyle.sheet(g, box, scale, hand);
		}
		else
		{
			this.box(g, box, Kind.BODY, ThemeColor.NOTICE, ThemeColor.FRAME);
		}

		text(g, message, (int) Math.round(-fm.stringWidth(message) / 2.0), baseline(box, fm), font,
			ThemeColor.NOTICE_TEXT);
		g.setTransform(saved);
		g.setComposite(savedComposite);
	}

	/**
	 * Draws text in a theme colour at a baseline.
	 *
	 * @param g the graphics
	 * @param s the text
	 * @param x the left edge
	 * @param baselineY the baseline
	 * @param font the font, from {@link #font}
	 * @param colour the colour name
	 */
	void text(Graphics2D g, String s, int x, int baselineY, Font font, ThemeColor colour)
	{
		text(g, s, x, baselineY, font, textColor(colour));
	}

	/**
	 * Draws text in a plain colour at a baseline, for a colour that is not part of the theme, such as a rarity's.
	 *
	 * @param g the graphics
	 * @param s the text
	 * @param x the left edge
	 * @param baselineY the baseline
	 * @param font the font, from {@link #font}
	 * @param colour the colour
	 */
	void text(Graphics2D g, String s, int x, int baselineY, Font font, Color colour)
	{
		g.setFont(font);
		g.setColor(colour);
		if (theme.paper())
			HandLetters.draw(g, s, x, baselineY, font, hand);
		else
			g.drawString(s, x, baselineY);
	}

	/**
	 * Cuts a text to a width, ending with an ellipsis when it does not fit.
	 *
	 * @param s the text
	 * @param fm the measures of the font it is drawn in
	 * @param maxWidth the room in pixels
	 * @return the text if it fits, else its start and "..."; empty if not even the ellipsis fits
	 */
	static String ellipsize(String s, FontMetrics fm, int maxWidth)
	{
		if (fm.stringWidth(s) <= maxWidth)
			return s;

		String dots = "...";
		if (fm.stringWidth(dots) > maxWidth)
			return "";

		int end = s.length();
		while (end > 0 && fm.stringWidth(s.substring(0, end).trim() + dots) > maxWidth)
			end--;

		return s.substring(0, end).trim() + dots;
	}

	private static int baseline(Rectangle2D box, FontMetrics fm)
	{
		return (int) Math.round(box.getCenterY() + (fm.getAscent() - fm.getDescent()) / 2.0);
	}

	private static Rectangle2D inset(Rectangle2D box, double by)
	{
		return new Rectangle2D.Double(box.getX() + by, box.getY() + by, box.getWidth() - 2 * by,
			box.getHeight() - 2 * by);
	}

	/**
	 * Every size the kit draws with, in pixels. It depends on the scale and on nothing else, so it is the same in
	 * every theme; {@code WindowThemeTest} holds it to that.
	 */
	static final class Metrics
	{
		/** The lean of a row's sides, in layout units. */
		static final double SLANT_UNITS = 14;

		/** The height of a party row, in layout units. */
		static final double ROW_UNITS = 64;

		/** The height of a tab, in layout units. */
		static final double TAB_UNITS = 44;

		/** The height of a health or experience bar, in layout units. */
		static final double BAR_UNITS = 12;

		/** The height of a chip, in layout units. */
		static final double CHIP_UNITS = 26;

		/** The padding inside boxes, in layout units. */
		static final double PAD_UNITS = 12;

		/** The corner radius, in layout units. */
		static final double CORNER_UNITS = 6;

		/** How far a hovered row nudges right, in layout units. */
		static final double NUDGE_UNITS = 4;

		/** The lean of a row's sides, in pixels. */
		final int slant;

		/** The height of a party row, in pixels. */
		final int row;

		/** The height of a tab, in pixels. */
		final int tab;

		/** The height of a bar, in pixels. */
		final int bar;

		/** The height of a chip, in pixels. */
		final int chipHeight;

		/** The padding inside boxes, in pixels. */
		final int pad;

		/** The corner radius, in pixels. */
		final int corner;

		/** The outline width, in pixels; at least 1. */
		final int border;

		/** The drop shadow offset, in pixels. */
		final int shadow;

		/** The hover nudge, in pixels. */
		final int nudge;

		/** The lean of a bar's sides, in pixels. */
		final int barSlant;

		/** The lean of a tab's sides, in pixels. */
		final int tabSlant;

		/** The lean of a chip's sides, in pixels. */
		final int chipSlant;

		/** The padding at each end of a chip's text, in pixels. */
		final int chipPad;

		/** The pixel size of small print, a sharp whole multiple of the native font size; icons match it. */
		final int text;

		Metrics(double scale)
		{
			slant = round(SLANT_UNITS, scale);
			row = round(ROW_UNITS, scale);
			tab = round(TAB_UNITS, scale);
			bar = round(BAR_UNITS, scale);
			chipHeight = round(CHIP_UNITS, scale);
			pad = round(PAD_UNITS, scale);
			corner = round(CORNER_UNITS, scale);
			border = Math.max(1, round(2, scale));
			shadow = Math.max(1, round(3, scale));
			nudge = round(NUDGE_UNITS, scale);
			barSlant = round(BAR_UNITS / 2, scale);
			tabSlant = round(SLANT_UNITS / 2, scale);
			chipSlant = round(CHIP_UNITS / 3, scale);
			chipPad = round(10, scale);
			text = WindowFonts.pixelSize(WindowFonts.SMALL_UNITS, scale);
		}

		private static int round(double units, double scale)
		{
			return (int) Math.round(units * scale);
		}

		@Override
		public boolean equals(Object other)
		{
			if (!(other instanceof Metrics))
				return false;

			Metrics m = (Metrics) other;
			return slant == m.slant && row == m.row && tab == m.tab && bar == m.bar && chipHeight == m.chipHeight
				&& pad == m.pad && corner == m.corner && border == m.border && shadow == m.shadow
				&& nudge == m.nudge && barSlant == m.barSlant && tabSlant == m.tabSlant
				&& chipSlant == m.chipSlant && chipPad == m.chipPad && text == m.text;
		}

		@Override
		public int hashCode()
		{
			return Objects.hash(slant, row, tab, bar, chipHeight, pad, corner, border, shadow, nudge, barSlant,
				tabSlant, chipSlant, chipPad, text);
		}
	}
}
