/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import java.awt.AlphaComposite;
import java.awt.Color;
import java.awt.Composite;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Point2D;
import java.awt.image.BufferedImage;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * The dark room above the intro's dialog box: the speakers on their lit platforms, the jar and its guest with what he
 * says written over his head, the rival, the combat style chart and the player's first creature. It remembers when
 * each of these began to move. All feet stand on one floor line. Holds no RuneLite types.
 */
final class IntroStage
{
	/** How long a speaker takes to come into view, in milliseconds. */
	static final long ENTER_MS = 1200;

	/** How long the jar shakes before the Man is out, in milliseconds. */
	static final long SHAKE_MS = 700;

	/** How long the white flash of the opening jar lasts, in milliseconds. */
	static final long FLASH_MS = 250;

	/** How long the Man takes to grow out of the jar, and to shrink back into it, in milliseconds. */
	static final long POP_MS = 450;

	/** How long one of the Man's remarks is up before his next, in milliseconds. */
	static final long REMARK_MS = 2800;

	/** How long the Man's last words are up before the jar takes him back, in milliseconds. */
	static final long SHUT_AFTER_MS = 2200;

	/** How long the player's creature takes to turn white and shrink away, in milliseconds. */
	static final long GO_MS = 1400;

	/** The share of {@link #GO_MS} spent turning white, before the shrinking starts. */
	private static final double WHITEN = 0.35;

	private static final double SHAKE_UNITS = 5;
	private static final double PLATFORM_ALPHA = 0.45;
	private static final double FLASH_ALPHA = 0.9;
	private static final String CLICK_JAR = "Click the jar";

	private final IntroFlow flow;
	private final IntroPage.Cast cast;
	private final Map<IntroScript.Speaker, Long> entered = new EnumMap<>(IntroScript.Speaker.class);
	private long jarMs = -1;
	private long shutMs = -1;
	private IntroScript.Line seen;
	private long seenMs;
	private BufferedImage whiteOf;
	private BufferedImage white;

	/** Where a picture stands: its square, and how far down the square its feet are. */
	private static final class Spot
	{
		private final double x;
		private final double y;
		private final double side;
		private final double floor;

		private Spot(Rectangle room, int floor, double feet, double widest)
		{
			this.floor = floor;
			this.side = Math.max(0.0, Math.min(widest, (floor - room.y) / feet));
			this.x = room.x + (room.width - side) / 2.0;
			this.y = floor - feet * side;
		}
	}

	IntroStage(IntroFlow flow, IntroPage.Cast cast)
	{
		this.flow = flow;
		this.cast = cast;
	}

	/**
	 * @param stage the room above the dialog box
	 * @return the line the feet stand on
	 */
	static int floor(Rectangle stage)
	{
		return stage.y + stage.height - Math.max(3, stage.height / 14);
	}

	/**
	 * @param stage the room above the dialog box
	 * @return the left part, where the host stands when something is beside them
	 */
	static Rectangle left(Rectangle stage)
	{
		return new Rectangle(stage.x, stage.y, stage.width * 2 / 5, stage.height);
	}

	/**
	 * @param stage the room above the dialog box
	 * @return the rest of the stage, right of {@link #left}
	 */
	static Rectangle right(Rectangle stage)
	{
		int taken = stage.width * 2 / 5;
		return new Rectangle(stage.x + taken, stage.y, stage.width - taken, stage.height);
	}

	/**
	 * @param stage the room above the dialog box
	 * @return the square of the jar, where the player clicks to open it
	 */
	static Rectangle jarBox(Rectangle stage)
	{
		Rectangle room = right(stage);
		int side = Math.max(0, Math.min(stage.height * 3 / 5, room.width / 2));
		return new Rectangle(room.x + (room.width / 2 - side) / 2, floor(stage) - side, side, side);
	}

	/**
	 * Fills the room with the dark the speakers stand in.
	 *
	 * @param g the graphics
	 * @param style the style
	 * @param stage the room
	 */
	static void backdrop(Graphics2D g, WindowStyle style, Rectangle stage)
	{
		g.setColor(style.color(ThemeColor.PORTRAIT_BACKDROP));
		g.fill(stage);
	}

	/**
	 * Draws the speaker of the line, and what the line's picture puts beside them.
	 *
	 * @param g the graphics
	 * @param ctx what the frame needs
	 * @param stage the room
	 * @param text draws the words on the stage
	 */
	void paint(Graphics2D g, PageContext ctx, Rectangle stage, PageText text)
	{
		if (seen != flow.line())
		{
			seen = flow.line();
			seenMs = ctx.now;
		}

		IntroScript.Picture picture = flow.line().picture();
		if (picture != IntroScript.Picture.JAR_OPEN && picture != IntroScript.Picture.JAR_SHUT)
		{
			jarMs = -1;
			shutMs = -1;
		}

		switch (picture)
		{
			case JAR_WAIT:
				host(g, ctx, left(stage), floor(stage));
				waitingJar(g, ctx, stage, text);
				break;
			case JAR_OPEN:
			case JAR_SHUT:
				host(g, ctx, left(stage), floor(stage));
				jar(g, ctx, stage, text);
				break;
			case STYLES:
				host(g, ctx, left(stage), floor(stage));
				styles(g, ctx, right(stage), text);
				break;
			case RIVAL:
				Rectangle half = new Rectangle(stage.x, stage.y, stage.width / 2, stage.height);
				host(g, ctx, half, floor(stage));
				speaker(g, ctx, IntroScript.Speaker.BRYN,
					new Rectangle(half.x + half.width, stage.y, stage.width - half.width, stage.height), floor(stage));
				break;
			default:
				speaker(g, ctx, flow.line().speaker(), stage, floor(stage));
				break;
		}
	}

	/**
	 * Draws the host with the player's creature beside them, which turns white and shrinks away as the intro ends.
	 *
	 * @param g the graphics
	 * @param ctx what the frame needs
	 * @param stage the room
	 * @param creature the creature's picture, or null while there is none
	 * @param gone how far the creature is on its way out, from 0 for not yet to 1
	 */
	void sendOff(Graphics2D g, PageContext ctx, Rectangle stage, BufferedImage creature, double gone)
	{
		int floor = floor(stage);
		host(g, ctx, left(stage), floor);
		if (creature == null)
			return;

		Rectangle seen = SummaryScene.trimmed(creature);
		Rectangle room = right(stage);
		double feet = share(seen, creature);
		Spot spot = new Spot(room, floor, feet, Math.min(room.width, stage.height * 4 / 5));
		platform(g, ctx.style, spot.x + spot.side / 2.0, floor, spot.side * 0.8);
		if (gone <= 0.0)
		{
			CrispImages.draw(g, creature, spot.x, spot.y, spot.side);
			return;
		}

		double shrink = Math.max(0.0, (gone - WHITEN) / (1.0 - WHITEN));
		double side = spot.side * (1.0 - shrink);
		double middleX = spot.x + spot.side / 2.0;
		double middleY = spot.y + (seen.y + seen.height / 2.0) / creature.getHeight() * spot.side;
		double x = middleX - side / 2.0;
		double y = middleY - (middleY - spot.y) * (1.0 - shrink);
		if (gone < WHITEN)
			PortraitFrame.scaled(g, creature, x, y, side);

		Composite saved = PageContext.fade(g, gone / WHITEN);
		PortraitFrame.scaled(g, silhouette(ctx.style, creature), x, y, side);
		g.setComposite(saved);
	}

	private BufferedImage silhouette(WindowStyle style, BufferedImage creature)
	{
		if (creature == whiteOf)
			return white;

		white = new BufferedImage(creature.getWidth(), creature.getHeight(), BufferedImage.TYPE_INT_ARGB);
		Graphics2D g = white.createGraphics();
		g.drawImage(creature, 0, 0, null);
		g.setComposite(AlphaComposite.SrcIn);
		g.setColor(style.color(ThemeColor.ROW_TEXT));
		g.fillRect(0, 0, white.getWidth(), white.getHeight());
		g.dispose();
		whiteOf = creature;
		return white;
	}

	private void host(Graphics2D g, PageContext ctx, Rectangle room, int floor)
	{
		speaker(g, ctx, IntroScript.Speaker.WOM, room, floor);
	}

	/** A speaker on a platform, both coming into view the first time the speaker is shown. */
	private void speaker(Graphics2D g, PageContext ctx, IntroScript.Speaker who, Rectangle room, int floor)
	{
		IdleStrip standing = cast.speaker(who, IntroScript.Emote.NONE);
		if (standing == null)
			return;

		Spot spot = spot(standing, room, floor, ctx.now);
		long fade = ctx.mode.fadeMs(ENTER_MS);
		long since = entered.computeIfAbsent(who, unseen -> ctx.now);
		double shown = fade <= 0 ? 1.0 : Math.max(0.0, Math.min(1.0, (ctx.now - since) / (double) fade));
		Composite saved = PageContext.fade(g, shown);
		platform(g, ctx.style, spot.x + spot.side / 2.0, floor, spot.side * 0.7);
		IntroScript.Line line = flow.line();
		IntroScript.Emote emote = who == line.speaker() ? line.emote() : IntroScript.Emote.NONE;
		CrispImages.draw(g, picture(ctx, who, standing, emote, flow.since()), spot.x, spot.y, spot.side);
		g.setComposite(saved);
	}

	private static Spot spot(IdleStrip standing, Rectangle room, int floor, long now)
	{
		BufferedImage any = standing.at(now);
		return new Spot(room, floor, share(standing.shape(), any), room.width);
	}

	/** @return how far down its square a picture's feet are, from 0 to 1 */
	private static double share(Rectangle seen, BufferedImage picture)
	{
		double feet = (seen.y + seen.height) / (double) picture.getHeight();
		return feet < 0.5 ? 1.0 : Math.min(1.0, feet);
	}

	private static void platform(Graphics2D g, WindowStyle style, double middle, int floor, double width)
	{
		double height = width / 5.0;
		g.setColor(WindowTheme.fade(style.color(ThemeColor.GOLD), PLATFORM_ALPHA));
		g.fill(new Ellipse2D.Double(middle - width / 2.0, floor - height / 2.0, width, height));
	}

	/** An emote is played once from the moment it starts; before and after it a speaker stands. */
	private BufferedImage picture(PageContext ctx, IntroScript.Speaker who, IdleStrip standing,
		IntroScript.Emote emote, long starts)
	{
		if (ctx.mode.loops() && emote != IntroScript.Emote.NONE)
		{
			IdleStrip played = cast.speaker(who, emote);
			long into = ctx.now - starts;
			if (played != null && into >= 0 && into < played.length())
				return played.at(into);
		}

		return standing.at(ctx.mode.loops() ? ctx.now : 0L);
	}

	private void waitingJar(Graphics2D g, PageContext ctx, Rectangle stage, PageText text)
	{
		WindowStyle st = ctx.style;
		Rectangle jar = jarBox(stage);
		if (jar.width == 0)
			return;

		double lift = ctx.mode.loops() ? Math.abs(Math.sin(ctx.now / 300.0)) * st.px(SHAKE_UNITS) : 0.0;
		platform(g, st, jar.getCenterX(), floor(stage), jar.width);
		JarIcons.draw(g, JarType.BRONZE, jar.x, jar.y - lift, jar.width);
		Font small = st.font(WindowFonts.Face.SMALL, WindowFonts.SMALL_UNITS);
		FontMetrics sm = g.getFontMetrics(small);
		Rectangle room = right(stage);
		Rectangle words = new Rectangle(room.x, Math.max(stage.y, jar.y - sm.getHeight() - st.px(SHAKE_UNITS)),
			room.width / 2, sm.getHeight());
		text.draw(g, CLICK_JAR, words, small, ThemeColor.ACCENT, PageText.Align.CENTER);
	}

	/** The jar beside the Man: it shakes and flashes, he grows out of it, and he shrinks back in after his words. */
	private void jar(Graphics2D g, PageContext ctx, Rectangle stage, PageText text)
	{
		if (jarMs < 0)
			jarMs = ctx.now;

		Rectangle jar = jarBox(stage);
		if (jar.width == 0)
			return;

		boolean moves = ctx.mode.moves();
		long age = ctx.now - jarMs;
		boolean shaking = moves && age < SHAKE_MS;
		boolean shut = flow.line().picture() == IntroScript.Picture.JAR_SHUT && shutNow(ctx);
		if (!shut)
			shutMs = -1;
		else if (shutMs < 0)
			shutMs = ctx.now;

		platform(g, ctx.style, jar.getCenterX(), floor(stage), jar.width);
		if (shaking)
		{
			double sway = Math.sin(age / 30.0) * ctx.style.px(SHAKE_UNITS);
			JarIcons.draw(g, JarType.BRONZE, jar.x + sway, jar.y, jar.width);
			return;
		}

		double back = shut ? progress(ctx.now - shutMs, moves) : 0.0;
		double out = progress(age - SHAKE_MS, moves);
		Point2D head;
		if (back >= 1.0)
		{
			JarIcons.draw(g, JarType.BRONZE, jar.x, jar.y, jar.width);
			head = new Point2D.Double(jar.getCenterX(), jar.y);
		}
		else
		{
			JarIcons.drawOpen(g, JarType.BRONZE, jar.x, jar.y, jar.width);
			head = man(g, ctx, stage, jar, Math.min(out, 1.0 - back));
		}

		if (moves && age < SHAKE_MS + FLASH_MS)
			flash(g, ctx.style, stage, (age - SHAKE_MS) / (double) FLASH_MS);

		int said = remarkAt(ctx);
		if (said >= 0 && out >= 1.0)
			overhead(g, ctx.style, stage, head, remark(said).text(), text);
	}

	/** @return when the first of the line's remarks is said: as it starts, or once the Man is out of the jar */
	private long remarksStart(PageContext ctx)
	{
		return ctx.mode.moves() ? Math.max(seenMs, jarMs + SHAKE_MS + POP_MS) : seenMs;
	}

	/** @return the place of the remark being said, or -1 for none; the last one stays up */
	private int remarkAt(PageContext ctx)
	{
		long into = ctx.now - remarksStart(ctx);
		if (into < 0)
			return -1;

		return (int) Math.min(remarks() - 1L, into / REMARK_MS);
	}

	private static double progress(long into, boolean moves)
	{
		return moves ? Math.max(0.0, Math.min(1.0, into / (double) POP_MS)) : 1.0;
	}

	/**
	 * Draws the Man, at his full size beside the jar or somewhere between there and its mouth.
	 *
	 * @return the top of his head, where his words go; where it would be while there is no picture of him
	 */
	private Point2D man(Graphics2D g, PageContext ctx, Rectangle stage, Rectangle jar, double out)
	{
		Rectangle room = right(stage);
		Rectangle beside = new Rectangle(room.x + room.width / 2, room.y, room.width - room.width / 2, room.height);
		IdleStrip standing = cast.speaker(IntroScript.Speaker.MAN, IntroScript.Emote.NONE);
		if (standing == null || out <= 0.0)
			return new Point2D.Double(beside.getCenterX(), jar.y);

		int floor = floor(stage);
		Spot spot = spot(standing, beside, floor, ctx.now);
		int said = remarkAt(ctx);
		IntroScript.Emote emote = said < 0 ? IntroScript.Emote.NONE : remark(said).emote();
		BufferedImage image = picture(ctx, IntroScript.Speaker.MAN, standing, emote,
			remarksStart(ctx) + Math.max(0, said) * REMARK_MS);
		double eased = out >= 1.0 ? 1.0 : Easing.OUT_CUBIC.apply(out);
		double side = spot.side * eased;
		double mouthX = jar.getCenterX();
		double mouthY = jar.y + jar.height / 4.0;
		double middle = mouthX + (spot.x + spot.side / 2.0 - mouthX) * eased;
		double feet = mouthY + (spot.floor - mouthY) * eased;
		double share = spot.side <= 0 ? 1.0 : (spot.floor - spot.y) / spot.side;
		double y = feet - share * side;
		if (out >= 1.0)
		{
			platform(g, ctx.style, spot.x + spot.side / 2.0, floor, spot.side * 0.7);
			CrispImages.draw(g, image, spot.x, spot.y, spot.side);
		}
		else
		{
			PortraitFrame.scaled(g, image, middle - side / 2.0, y, side);
		}

		double top = standing.shape().y / (double) image.getHeight();
		return new Point2D.Double(middle, y + top * side);
	}

	/** The Man's words above a point, as the game writes what a player says: yellow, shadowed and all at once. */
	private static void overhead(Graphics2D g, WindowStyle style, Rectangle stage, Point2D head, String said,
		PageText text)
	{
		Font font = style.font(WindowFonts.Face.BOLD, WindowFonts.BODY_UNITS);
		FontMetrics fm = g.getFontMetrics(font);
		int margin = Math.max(2, style.metrics().pad / 2);
		List<String> rows = IntroPage.wrap(said, fm, stage.width - 2 * margin);
		int highest = stage.y + margin;
		int y = Math.max(highest, (int) Math.round(head.getY()) - rows.size() * fm.getHeight());
		for (String row : rows)
		{
			String words = row.trim();
			int width = fm.stringWidth(words) + 2;
			int x = (int) Math.round(head.getX() - width / 2.0);
			x = Math.max(stage.x + margin, Math.min(stage.x + stage.width - margin - width, x));
			text.draw(g, words, new Rectangle(x + 1, y + 1, width, fm.getHeight()), font, ThemeColor.OVERHEAD_SHADOW,
				PageText.Align.LEFT);
			text.draw(g, words, new Rectangle(x, y, width, fm.getHeight()), font, ThemeColor.OVERHEAD,
				PageText.Align.LEFT);
			y += fm.getHeight();
		}
	}

	/** The whole stage turns white and clears again. */
	private static void flash(Graphics2D g, WindowStyle style, Rectangle stage, double through)
	{
		g.setColor(WindowTheme.fade(style.color(ThemeColor.ROW_TEXT), FLASH_ALPHA * (1.0 - through)));
		g.fill(stage);
	}

	private int remarks()
	{
		List<IntroScript.Remark> said = flow.line()
			.remarks();
		return said.size();
	}

	private IntroScript.Remark remark(int at)
	{
		List<IntroScript.Remark> said = flow.line()
			.remarks();
		return said.get(at);
	}

	/** The jar takes the Man back once his last remark has been up long enough to read. */
	private boolean shutNow(PageContext ctx)
	{
		long last = Math.max(0, remarks() - 1L) * REMARK_MS;
		return ctx.now - remarksStart(ctx) >= last + SHUT_AFTER_MS;
	}

	/** One row for each style: its icon and name, then the two it beats. */
	private static void styles(Graphics2D g, PageContext ctx, Rectangle room, PageText text)
	{
		WindowStyle st = ctx.style;
		Font small = st.font(WindowFonts.Face.SMALL, WindowFonts.SMALL_UNITS);
		FontMetrics sm = g.getFontMetrics(small);
		CombatType[] all = CombatType.values();
		int each = Math.max(1, Math.min(sm.getHeight() * 2, room.height / all.length));
		int icon = Math.min(each, sm.getHeight());
		int gap = Math.max(2, st.metrics().pad / 3);
		int name = 0;
		for (CombatType style : all)
			name = Math.max(name, sm.stringWidth(style.label()));

		int column = icon + gap + name;
		int middle = Math.max(0, room.width - 3 * column - 2 * gap);
		int y = room.y + (room.height - each * all.length) / 2;
		for (CombatType style : all)
		{
			style(g, ctx, style, room.x, y + (each - icon) / 2, icon, column, text);
			Rectangle verb = new Rectangle(room.x + column + gap, y + (each - sm.getHeight()) / 2,
				Math.min(middle, column), sm.getHeight());
			text.draw(g, "beats", verb, small, ThemeColor.SUBTEXT, PageText.Align.LEFT);
			int x = verb.x + verb.width + gap;
			int half = Math.max(1, (room.x + room.width - x - gap) / 2);
			for (CombatType other : all)
			{
				if (!style.beats(other))
					continue;

				style(g, ctx, other, x, y + (each - icon) / 2, icon, half, text);
				x += half + gap;
			}

			y += each;
		}
	}

	private static void style(Graphics2D g, PageContext ctx, CombatType style, int x, int y, int icon, int width,
		PageText text)
	{
		WindowStyle st = ctx.style;
		Color saved = g.getColor();
		g.setColor(st.color(ThemeColor.TEXT));
		StyleIcons.draw(g, style, x, y, icon);
		g.setColor(saved);
		Font small = st.font(WindowFonts.Face.SMALL, WindowFonts.SMALL_UNITS);
		int gap = Math.max(2, st.metrics().pad / 3);
		Rectangle box = new Rectangle(x + icon + gap, y + (icon - g.getFontMetrics(small).getHeight()) / 2,
			Math.max(0, width - icon - gap), g.getFontMetrics(small).getHeight());
		text.draw(g, style.label(), box, small, ThemeColor.TEXT, PageText.Align.LEFT);
	}
}
