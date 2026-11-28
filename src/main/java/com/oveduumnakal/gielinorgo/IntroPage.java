/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.Polygon;
import java.awt.Rectangle;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * The first-run intro inside the painted window: who is speaking, what stands beside them and their words in a dialog
 * box, typed out a letter at a time. It replaces the page area while it is open, like the change log, and the header
 * and tabs stay. Where the intro stands is held by an {@link IntroFlow}; this page paints it and turns input into
 * steps. Holds no RuneLite types.
 */
final class IntroPage
{
	/** The id of the X button's hit, which leaves the intro for later. */
	static final String ID_LEAVE = "btn:intro-leave";

	/** The id of the Skip button's hit. */
	static final String ID_SKIP = "btn:intro-skip";

	/** The id of the hit that covers the page, so a click anywhere moves on. */
	static final String ID_NEXT = "area:intro-next";

	/** The most rows a line of the script may take. */
	static final int TEXT_ROWS = 2;

	/** How long the jar shakes before the Man is out, in milliseconds. */
	static final long SHAKE_MS = 700;

	private static final double CLOSE_WIDTH_UNITS = 56;
	private static final double TOP_UNITS = 36;
	private static final double SKIP_WIDTH_UNITS = 88;
	private static final double SKIP_HEIGHT_UNITS = 30;
	private static final double SHAKE_UNITS = 5;
	private static final String JAR_WORD = "glass";

	/** What the intro asks of the plugin. */
	interface Cast
	{
		/** An intro there is none of, so nothing is offered. */
		Cast NONE = new Cast()
		{
			@Override
			public boolean ready()
			{
				return false;
			}

			@Override
			public IntroFlow start(boolean replay, long nowMs)
			{
				return null;
			}

			@Override
			public IdleStrip speaker(IntroScript.Speaker who, IntroScript.Emote emote)
			{
				return null;
			}

			@Override
			public void finish()
			{
				return;
			}
		};

		/** @return whether there is a script to play */
		boolean ready();

		/**
		 * Starts the intro from its first line.
		 *
		 * @param replay whether this is a replay
		 * @param nowMs the time in milliseconds
		 * @return where the intro stands, or null when there is nothing to play
		 */
		IntroFlow start(boolean replay, long nowMs);

		/**
		 * @param who the speaker
		 * @param emote what they do; {@link IntroScript.Emote#NONE} for standing
		 * @return the pictures, or null while there are none
		 */
		IdleStrip speaker(IntroScript.Speaker who, IntroScript.Emote emote);

		/** Records that the intro was finished or skipped. */
		void finish();
	}

	/** Where the parts of the page sit. */
	static final class Parts
	{
		/** The X button. */
		final Rectangle leave;

		/** The room above the dialog box for the speaker and what is beside them. */
		final Rectangle stage;

		/** The dialog box. */
		final Rectangle dialog;

		/** The Skip button. */
		final Rectangle skip;

		private Parts(WindowStyle st, Rectangle body, int rowHeight, int nameHeight)
		{
			int pad = st.metrics().pad;
			leave = new Rectangle(body.x + pad, body.y + pad, st.px(CLOSE_WIDTH_UNITS), st.px(TOP_UNITS));
			int skipW = st.px(SKIP_WIDTH_UNITS);
			int skipH = st.px(SKIP_HEIGHT_UNITS);
			skip = new Rectangle(body.x + body.width - pad - skipW, body.y + body.height - pad - skipH, skipW, skipH);
			int dialogH = nameHeight + TEXT_ROWS * rowHeight + pad;
			dialog = new Rectangle(body.x + pad, skip.y - pad / 2 - dialogH, body.width - 2 * pad, dialogH);
			int top = leave.y + leave.height;
			stage = new Rectangle(body.x + pad, top, body.width - 2 * pad, Math.max(0, dialog.y - pad / 2 - top));
		}
	}

	private final IntroFlow flow;
	private final Cast cast;
	private long jarMs = -1;

	/**
	 * Creates the page.
	 *
	 * @param flow where the intro stands
	 * @param cast the speakers and what finishing does
	 */
	IntroPage(IntroFlow flow, Cast cast)
	{
		this.flow = flow;
		this.cast = cast;
	}

	/** @return where the intro stands */
	IntroFlow flow()
	{
		return flow;
	}

	/**
	 * Moves on, as a click, Space or Enter does: first the rest of the line, then the next one.
	 *
	 * @param nowMs the time in milliseconds
	 * @param mode the motion mode; with it off, lines are never typed out
	 * @return what happened; the intro is recorded as finished at {@link IntroFlow.Step#END}
	 */
	IntroFlow.Step advance(long nowMs, MotionMode mode)
	{
		return ended(flow.advance(nowMs, typewriter(mode)));
	}

	/**
	 * Goes back a line.
	 *
	 * @param nowMs the time in milliseconds
	 * @return what happened
	 */
	IntroFlow.Step back(long nowMs)
	{
		return flow.back(nowMs);
	}

	/**
	 * Skips. The intro counts as seen from here on, wherever it leads.
	 *
	 * @param nowMs the time in milliseconds
	 * @return what happened
	 */
	IntroFlow.Step skip(long nowMs)
	{
		if (!flow.canSkip())
			return IntroFlow.Step.NOTHING;

		cast.finish();
		return flow.skip(nowMs);
	}

	private IntroFlow.Step ended(IntroFlow.Step step)
	{
		if (step == IntroFlow.Step.END)
			cast.finish();

		return step;
	}

	private static boolean typewriter(MotionMode mode)
	{
		return mode != MotionMode.OFF;
	}

	/**
	 * Lays the page out.
	 *
	 * @param st the style
	 * @param body the page area
	 * @return where its parts sit
	 */
	static Parts parts(WindowStyle st, Rectangle body)
	{
		FontMetrics regular = metrics(st.font(WindowFonts.Face.REGULAR, WindowFonts.BODY_UNITS));
		FontMetrics bold = metrics(st.font(WindowFonts.Face.BOLD, WindowFonts.BODY_UNITS));
		return new Parts(st, body, regular.getHeight(), bold.getHeight());
	}

	/**
	 * @param st the style
	 * @param parts the page's parts
	 * @return the width a row of words may take in the dialog box
	 */
	static int textWidth(WindowStyle st, Parts parts)
	{
		WindowStyle.Metrics metrics = st.metrics();
		return Math.max(1, parts.dialog.width - 3 * metrics.pad - metrics.slant);
	}

	/**
	 * Breaks words into rows no wider than the room. A word longer than a row has one of its own.
	 *
	 * @param text the words
	 * @param fm the measures of the font
	 * @param width the room in pixels
	 * @return the rows, with the spaces kept at their ends, so their lengths add up to the text's
	 */
	static List<String> wrap(String text, FontMetrics fm, int width)
	{
		List<String> rows = new ArrayList<>();
		StringBuilder row = new StringBuilder();
		for (String word : text.split("(?<= )"))
		{
			if (row.length() > 0 && fm.stringWidth((row + word).trim()) > width)
			{
				rows.add(row.toString());
				row.setLength(0);
			}

			row.append(word);
		}

		if (row.length() > 0)
			rows.add(row.toString());

		return rows;
	}

	/**
	 * Lists the page's hits, the page-wide one first so the buttons lie over it.
	 *
	 * @param st the style
	 * @param body the page area
	 * @return the hits
	 */
	List<Hit> hits(WindowStyle st, Rectangle body)
	{
		Parts parts = parts(st, body);
		List<Hit> hits = new ArrayList<>(Arrays.asList(
			new Hit(ID_NEXT, Hit.Kind.AREA, body, -1, true, ""),
			new Hit(ID_LEAVE, Hit.Kind.BUTTON, parts.leave, WindowShell.PAGE_ORDER, true, "Leave for now (Esc)")));
		if (flow.canSkip())
			hits.add(new Hit(ID_SKIP, Hit.Kind.BUTTON, parts.skip, WindowShell.PAGE_ORDER + 1, true,
				"Skip the rest of the intro"));

		return hits;
	}

	/**
	 * Paints the page.
	 *
	 * @param g the graphics
	 * @param ctx what the frame needs
	 * @param sink hears every string drawn
	 */
	void paint(Graphics2D g, PageContext ctx, PageText.Sink sink)
	{
		WindowStyle st = ctx.style;
		Rectangle body = ctx.body;
		Parts parts = parts(st, body);
		PageText text = new PageText(st, sink);
		st.panel(g, new Rectangle2D.Double(body.x, body.y, body.width, body.height));

		Rectangle2D leave = rect(parts.leave);
		st.closeButton(g, leave, ctx.hoverOf(ID_LEAVE), ctx.pressOf(ID_LEAVE));
		ring(g, ctx, ID_LEAVE, leave);
		Font small = st.font(WindowFonts.Face.SMALL, WindowFonts.SMALL_UNITS);
		Rectangle counter = new Rectangle(body.x + body.width / 2, parts.leave.y,
			body.width / 2 - st.metrics().pad, parts.leave.height);
		text.draw(g, flow.line().section() + " / " + flow.sections(), counter, small, ThemeColor.SUBTEXT,
			PageText.Align.RIGHT);

		stage(g, ctx, parts.stage, text);
		dialog(g, ctx, parts, text);

		if (flow.canSkip())
		{
			Rectangle2D skip = rect(parts.skip);
			st.button(g, skip, "Skip", false, false, ctx.hoverOf(ID_SKIP), ctx.pressOf(ID_SKIP));
			ring(g, ctx, ID_SKIP, skip);
		}
	}

	private void dialog(Graphics2D g, PageContext ctx, Parts parts, PageText text)
	{
		WindowStyle st = ctx.style;
		int pad = st.metrics().pad;
		Rectangle box = parts.dialog;
		st.row(g, rect(box), false, 0, 0);
		Font bold = st.font(WindowFonts.Face.BOLD, WindowFonts.BODY_UNITS);
		Font regular = st.font(WindowFonts.Face.REGULAR, WindowFonts.BODY_UNITS);
		FontMetrics bm = g.getFontMetrics(bold);
		FontMetrics rm = g.getFontMetrics(regular);
		int x = box.x + pad + st.metrics().slant / 2;
		int width = textWidth(st, parts);
		int y = box.y + pad / 2;
		text.draw(g, flow.line().speaker().label(), new Rectangle(x, y, width, bm.getHeight()), bold,
			ThemeColor.ROW_TEXT, PageText.Align.LEFT);
		y += bm.getHeight();

		int left = flow.shownChars(ctx.now, typewriter(ctx.mode));
		for (String row : wrap(flow.line().text(), rm, width))
		{
			if (left <= 0)
				break;

			String shown = row.substring(0, Math.min(left, row.length())).trim();
			if (!shown.isEmpty())
				text.draw(g, shown, new Rectangle(x, y, width, rm.getHeight()), regular, ThemeColor.ROW_TEXT,
					PageText.Align.LEFT);

			left -= row.length();
			y += rm.getHeight();
		}

		if (flow.typed(ctx.now, typewriter(ctx.mode)) && flow.line().kind() == IntroScript.Kind.TALK)
		{
			int size = Math.max(4, pad / 2);
			int right = box.x + box.width - pad - st.metrics().slant / 2;
			int middle = box.y + box.height - pad / 2 - size;
			g.setColor(st.color(ThemeColor.ACCENT));
			g.fillPolygon(new Polygon(new int[] {right - size, right, right - size},
				new int[] {middle - size, middle, middle + size}, 3));
		}
	}

	private void stage(Graphics2D g, PageContext ctx, Rectangle stage, PageText text)
	{
		IntroScript.Picture picture = flow.line().picture();
		if (picture == IntroScript.Picture.NONE)
		{
			jarMs = -1;
			speaker(g, ctx, flow.line().speaker(), stage);
			return;
		}

		Rectangle left = new Rectangle(stage.x, stage.y, stage.width * 2 / 5, stage.height);
		Rectangle right = new Rectangle(left.x + left.width, stage.y, stage.width - left.width, stage.height);
		speaker(g, ctx, IntroScript.Speaker.WOM, left);
		if (picture == IntroScript.Picture.STYLES)
		{
			jarMs = -1;
			styles(g, ctx, right, text);
		}
		else
		{
			jar(g, ctx, right);
		}
	}

	private void speaker(Graphics2D g, PageContext ctx, IntroScript.Speaker who, Rectangle room)
	{
		int side = Math.min(room.width, room.height);
		BufferedImage image = picture(ctx, who);
		if (image == null || side <= 0)
			return;

		CrispImages.draw(g, image, room.x + (room.width - side) / 2.0, room.y + room.height - side, side);
	}

	/** The one speaking plays the line's emote once as it starts; otherwise a speaker stands. */
	private BufferedImage picture(PageContext ctx, IntroScript.Speaker who)
	{
		IntroScript.Line line = flow.line();
		if (ctx.mode.loops() && who == line.speaker() && line.emote() != IntroScript.Emote.NONE)
		{
			IdleStrip emote = cast.speaker(who, line.emote());
			long into = ctx.now - flow.since();
			if (emote != null && into >= 0 && into < emote.length())
				return emote.at(into);
		}

		IdleStrip standing = cast.speaker(who, IntroScript.Emote.NONE);
		return standing == null ? null : standing.at(ctx.mode.loops() ? ctx.now : 0L);
	}

	/** The jar beside the Man. It shakes before he is out, and takes him back on the word that says so. */
	private void jar(Graphics2D g, PageContext ctx, Rectangle room)
	{
		if (jarMs < 0)
			jarMs = ctx.now;

		boolean shaking = ctx.mode.moves() && ctx.now - jarMs < SHAKE_MS;
		boolean shut = flow.line().picture() == IntroScript.Picture.JAR_SHUT && shutNow(ctx);
		int side = Math.max(0, Math.min(room.height * 3 / 5, room.width / 2));
		if (side == 0)
			return;

		double x = room.x + (room.width / 2 - side) / 2.0;
		double y = room.y + room.height - side;
		if (shaking)
			x += Math.sin((ctx.now - jarMs) / 30.0) * ctx.style.px(SHAKE_UNITS);

		if (shaking || shut)
		{
			JarIcons.draw(g, JarType.BRONZE, x, y, side);
			return;
		}

		JarIcons.drawOpen(g, JarType.BRONZE, x, y, side);
		Rectangle beside = new Rectangle(room.x + room.width / 2, room.y, room.width / 2, room.height);
		speaker(g, ctx, IntroScript.Speaker.MAN, beside);
	}

	private boolean shutNow(PageContext ctx)
	{
		String words = flow.line().text();
		int at = words.indexOf(JAR_WORD);
		return at < 0 || flow.shownChars(ctx.now, typewriter(ctx.mode)) >= at;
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

	private static void ring(Graphics2D g, PageContext ctx, String id, Rectangle2D box)
	{
		if (ctx.focused && id.equals(ctx.highlight))
			ctx.style.focusRing(g, ctx.style.outline(WindowStyle.Kind.BUTTON, box));
	}

	private static Rectangle2D rect(Rectangle r)
	{
		return new Rectangle2D.Double(r.x, r.y, r.width, r.height);
	}

	private static FontMetrics metrics(Font font)
	{
		Graphics2D g = new BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB).createGraphics();
		try
		{
			return g.getFontMetrics(font);
		}
		finally
		{
			g.dispose();
		}
	}
}
