/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import java.awt.Composite;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.Polygon;
import java.awt.Rectangle;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * The first-run intro inside the painted window: a stage with who is speaking and what stands beside them, and their
 * words in a dialog box, typed out a letter at a time. It replaces the page area while it is open, like the change
 * log, and the header and tabs stay. Where the intro stands is held by an {@link IntroFlow}; this page paints it and
 * turns input into steps. The stage is drawn by {@link IntroStage} and the choices by {@link IntroChoices}. Holds no
 * RuneLite types.
 */
final class IntroPage
{
	/** The id of the X button's hit, which leaves the intro for later. */
	static final String ID_LEAVE = "btn:intro-leave";

	/** The id of the Skip button's hit. */
	static final String ID_SKIP = "btn:intro-skip";

	/** The id of the hit that covers the page, so a click anywhere moves on. */
	static final String ID_NEXT = "area:intro-next";

	/** The id of the Confirm button's hit, on a line that asks for a choice. */
	static final String ID_CONFIRM = "btn:intro-confirm";

	/** The id of the jar's hit, on the line that waits for it. */
	static final String ID_JAR = "btn:intro-jar";

	/** The most rows a line of the script may take. */
	static final int TEXT_ROWS = 2;

	private static final String OPTION_PREFIX = "btn:intro-option:";
	private static final String CARD_PREFIX = "btn:intro-card:";
	private static final double CLOSE_WIDTH_UNITS = 56;
	private static final double TOP_UNITS = 36;
	private static final double SKIP_WIDTH_UNITS = 88;
	private static final double SKIP_HEIGHT_UNITS = 30;
	private static final String CONFIRM = "Confirm";

	/** How long one stage picture takes to change over to the next, in milliseconds. */
	private static final long CROSSFADE_MS = 700;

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

			@Override
			public void writeBattleType(boolean turnBased)
			{
				return;
			}

			@Override
			public void writeLook(WindowLook look)
			{
				return;
			}

			@Override
			public void writeAnimation(WindowAnimation animation)
			{
				return;
			}

			@Override
			public void pickStarter(int index)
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

		/**
		 * @param species a creature's species
		 * @param npcId the NPC id it looks like, or 0
		 * @return its standing motion, or null while there is none, in which case it is asked for
		 */
		default IdleStrip creature(String species, int npcId)
		{
			return null;
		}

		/** @return the game's combat tab picture for the demo's Battle bubble, or null to draw crossed swords */
		default BufferedImage combatSprite()
		{
			return null;
		}

		/** Records that the intro was finished or skipped. */
		void finish();

		/**
		 * Writes the battle type the player confirmed.
		 *
		 * @param turnBased true for turn based
		 */
		void writeBattleType(boolean turnBased);

		/**
		 * Writes the theme the player confirmed.
		 *
		 * @param look the theme
		 */
		void writeLook(WindowLook look);

		/**
		 * Writes the animation the player confirmed.
		 *
		 * @param animation the animation
		 */
		void writeAnimation(WindowAnimation animation);

		/**
		 * Takes the starter the player confirmed.
		 *
		 * @param index the creature's place in the offer
		 */
		void pickStarter(int index);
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

		/** The Skip button, or Confirm on a line that asks for a choice. */
		final Rectangle skip;

		/** The Skip button on a line that asks for a choice. */
		final Rectangle beside;

		private Parts(WindowStyle st, WindowStyle chrome, Rectangle body, int rowHeight, int nameHeight)
		{
			int pad = st.metrics().pad;
			int edge = chrome.metrics().pad;
			int leaveW = chrome.px(CLOSE_WIDTH_UNITS);
			leave = new Rectangle(body.x + body.width - edge - leaveW, body.y + edge, leaveW, chrome.px(TOP_UNITS));
			int skipW = chrome.px(SKIP_WIDTH_UNITS);
			int skipH = chrome.px(SKIP_HEIGHT_UNITS);
			skip = new Rectangle(body.x + body.width - edge - skipW, body.y + body.height - edge - skipH, skipW,
				skipH);
			beside = new Rectangle(skip.x - edge / 2 - skipW, skip.y, skipW, skipH);
			int dialogH = nameHeight + TEXT_ROWS * rowHeight + pad;
			dialog = new Rectangle(body.x + pad, skip.y - pad / 2 - dialogH, body.width - 2 * pad, dialogH);
			int top = leave.y + leave.height;
			stage = new Rectangle(body.x + pad, top, body.width - 2 * pad, Math.max(0, dialog.y - pad / 2 - top));
		}
	}

	private final IntroFlow flow;
	private final Cast cast;
	private final IntroStage stage;
	private final LookDemo lookDemo = new LookDemo();
	private final UiReveal sceneReveal = new UiReveal();
	private Object scene;
	private long sceneMs;
	private CreatureView mine;
	private long leavingMs = -1;
	private long demoMs = -1;
	private int demoShown = -1;
	private double chromeScale;
	private WindowStyle chromeStyle;
	private IntroScript.Picture picture;
	private IntroScript.Picture before;
	private long pictureMs;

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
		this.stage = new IntroStage(flow, cast);
	}

	/**
	 * Sets how big the X, Skip and Confirm buttons are drawn: at the scale of the window the player chose, not of the
	 * larger window the intro grows to, so they are as big as every other button.
	 *
	 * @param scale the player's own window scale, or 0 to draw them at the window's scale
	 */
	void chromeScale(double scale)
	{
		chromeScale = scale;
	}

	/** @return the style of the X, Skip and Confirm buttons: the window's, but never bigger than the player's own */
	private WindowStyle chrome(WindowStyle st)
	{
		if (chromeScale <= 0.0 || chromeScale >= st.scale())
			return st;

		if (chromeStyle == null || chromeStyle.theme() != st.theme() || chromeStyle.scale() != chromeScale)
			chromeStyle = WindowStyle.of(st.theme(), chromeScale);

		return chromeStyle;
	}

	/** @return where the intro stands */
	IntroFlow flow()
	{
		return flow;
	}

	/**
	 * @param option the button's place
	 * @return the id of the hit of a battle type or look button
	 */
	static String optionId(int option)
	{
		return OPTION_PREFIX + option;
	}

	/**
	 * @param card the card's place
	 * @return the id of the hit of a starter card
	 */
	static String cardId(int card)
	{
		return CARD_PREFIX + card;
	}

	/**
	 * Moves on, as a click does: first the rest of the line, then the next one. After the last line the player's
	 * creature turns white and shrinks away before the intro ends.
	 *
	 * @param nowMs the time in milliseconds
	 * @param mode the motion mode; with it off, lines are never typed out
	 * @return what happened; the intro is recorded as finished at {@link IntroFlow.Step#END}
	 */
	IntroFlow.Step advance(long nowMs, MotionMode mode)
	{
		if (leavingMs >= 0)
			return IntroFlow.Step.END;

		if (flow.last() && mine != null && mode.moves() && flow.line().picture() == IntroScript.Picture.MINE
			&& flow.typed(nowMs, typewriter(mode)))
		{
			leavingMs = nowMs;
			cast.finish();
			return IntroFlow.Step.NOTHING;
		}

		return ended(flow.advance(nowMs, typewriter(mode)));
	}

	/**
	 * Handles Space or Enter with no button highlighted: as a click, but it also opens a waiting jar.
	 *
	 * @param nowMs the time in milliseconds
	 * @param mode the motion mode
	 * @return what happened
	 */
	IntroFlow.Step key(long nowMs, MotionMode mode)
	{
		if (flow.line().kind() == IntroScript.Kind.OPEN_JAR && flow.typed(nowMs, typewriter(mode)))
			return flow.openJar(nowMs);

		return advance(nowMs, mode);
	}

	/**
	 * @param id a hit's id
	 * @return whether {@link #press} handles it
	 */
	boolean owns(String id)
	{
		return ID_NEXT.equals(id) || ID_SKIP.equals(id) || ID_CONFIRM.equals(id) || ID_JAR.equals(id)
			|| id.startsWith(OPTION_PREFIX) || id.startsWith(CARD_PREFIX);
	}

	/**
	 * Presses one of the page's hits.
	 *
	 * @param id the hit's id
	 * @param panel what the game looks like now, or null
	 * @param nowMs the time in milliseconds
	 * @param mode the motion mode
	 * @return what happened
	 */
	IntroFlow.Step press(String id, PanelState panel, long nowMs, MotionMode mode)
	{
		if (ID_SKIP.equals(id))
			return skip(nowMs);

		if (ID_JAR.equals(id))
			return flow.openJar(nowMs);

		if (ID_CONFIRM.equals(id))
			return confirm(panel, nowMs);

		if (id.startsWith(CARD_PREFIX))
			flow.chooseStarter(Integer.parseInt(id.substring(CARD_PREFIX.length())));
		else if (id.startsWith(OPTION_PREFIX))
			choose(Integer.parseInt(id.substring(OPTION_PREFIX.length())));
		else
			return advance(nowMs, mode);

		return IntroFlow.Step.NOTHING;
	}

	private void choose(int option)
	{
		flow.chooseTurnBased(option == 1);
		int animation = option - IntroChoices.THEMES.size();
		if (option >= 0 && animation < 0)
			flow.chooseTheme(IntroChoices.THEMES.get(option));
		else if (animation >= 0 && animation < IntroChoices.ANIMATIONS.size())
			flow.chooseAnimation(IntroChoices.ANIMATIONS.get(animation));
	}

	/**
	 * Writes the choice on screen. A starter is only sent for: the line moves on once the creature has joined, which
	 * {@link #paint} sees.
	 */
	private IntroFlow.Step confirm(PanelState panel, long nowMs)
	{
		if (flow.line().kind() == IntroScript.Kind.STARTER)
		{
			int picked = flow.starter();
			if (panel == null || picked < 0 || picked >= panel.starters().size())
				return IntroFlow.Step.NOTHING;

			mine = panel.starters()
				.get(picked)
				.creature();
			cast.pickStarter(picked);
			return IntroFlow.Step.NOTHING;
		}

		IntroScript.Kind written = flow.confirm(nowMs);
		if (written == IntroScript.Kind.BATTLE_TYPE)
			cast.writeBattleType(flow.turnBased());

		if (written == IntroScript.Kind.LOOK)
		{
			cast.writeLook(flow.theme());
			cast.writeAnimation(flow.animation());
		}

		return written == null ? IntroFlow.Step.NOTHING : IntroFlow.Step.MOVED;
	}

	/** @return the look to show the window in while one is being picked, else null */
	WindowTheme preview()
	{
		return flow.line().kind() == IntroScript.Kind.LOOK ? WindowTheme.of(flow.theme()) : null;
	}

	/**
	 * @param nowMs the time in milliseconds
	 * @return whether the player's creature has finished shrinking away, so the intro is over
	 */
	boolean gone(long nowMs)
	{
		return leavingMs >= 0 && nowMs - leavingMs >= IntroStage.GO_MS;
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
		return parts(st, st, body);
	}

	private Parts layout(WindowStyle st, Rectangle body)
	{
		return parts(st, chrome(st), body);
	}

	private static Parts parts(WindowStyle st, WindowStyle chrome, Rectangle body)
	{
		FontMetrics regular = metrics(st.font(WindowFonts.Face.REGULAR, WindowFonts.BODY_UNITS));
		FontMetrics bold = metrics(st.font(WindowFonts.Face.BOLD, WindowFonts.BODY_UNITS));
		return new Parts(st, chrome, body, regular.getHeight(), bold.getHeight());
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
	 * @param panel what the game looks like now, or null
	 * @return the hits
	 */
	List<Hit> hits(WindowStyle st, Rectangle body, PanelState panel)
	{
		Parts parts = layout(st, body);
		IntroScript.Kind kind = flow.line().kind();
		List<Hit> hits = new ArrayList<>(Arrays.asList(
			new Hit(ID_NEXT, Hit.Kind.AREA, body, -1, true, ""),
			new Hit(ID_LEAVE, Hit.Kind.BUTTON, parts.leave, WindowShell.PAGE_ORDER, true, "Leave for now (Esc)")));
		int order = WindowShell.PAGE_ORDER + 1;
		if (kind == IntroScript.Kind.OPEN_JAR)
			hits.add(new Hit(ID_JAR, Hit.Kind.BUTTON, IntroStage.jarBox(parts.stage), order++, true,
				"Open the jar"));

		List<Rectangle> options = kind == IntroScript.Kind.BATTLE_TYPE ? BattleDemoPainter.tabs(st, parts.stage)
			: kind == IntroScript.Kind.LOOK ? IntroChoices.looks(st, parts.stage) : Collections.emptyList();
		for (int i = 0; i < options.size(); i++)
			hits.add(new Hit(optionId(i), Hit.Kind.BUTTON, options.get(i), order++, true,
				IntroChoices.tip(kind, i)));

		boolean starter = kind == IntroScript.Kind.STARTER;
		if (starter && panel != null)
		{
			List<StarterView> offer = panel.starters();
			List<Rectangle> cards = IntroChoices.cards(st, parts.stage, offer.size());
			for (int i = 0; i < cards.size(); i++)
				hits.add(new Hit(cardId(i), Hit.Kind.BUTTON, cards.get(i), order++, true,
					offer.get(i).creature().name() + ". " + offer.get(i).growsInto()));
		}

		if (choosing())
		{
			boolean ready = !starter || flow.starter() >= 0;
			hits.add(new Hit(ID_CONFIRM, Hit.Kind.BUTTON, parts.skip, order++, ready,
				ready ? "" : "Pick a card first"));
		}

		if (flow.canSkip())
			hits.add(new Hit(ID_SKIP, Hit.Kind.BUTTON, choosing() ? parts.beside : parts.skip, order, true,
				"Skip the rest of the intro"));

		return hits;
	}

	private boolean choosing()
	{
		IntroScript.Kind kind = flow.line().kind();
		return kind == IntroScript.Kind.BATTLE_TYPE || kind == IntroScript.Kind.LOOK
			|| kind == IntroScript.Kind.STARTER;
	}

	/**
	 * Paints the page. On the starter line it first looks whether the creature has joined, and moves on if so.
	 *
	 * @param g the graphics
	 * @param ctx what the frame needs
	 * @param sink hears every string drawn
	 * @param pictures where creature pictures are, or null for none
	 */
	void paint(Graphics2D g, PageContext ctx, PageText.Sink sink, PortraitCache pictures)
	{
		PanelState panel = ctx.snapshot == null ? null : ctx.snapshot.state();
		joined(panel, ctx.now);
		WindowStyle st = ctx.style;
		Rectangle body = ctx.body;
		Parts parts = layout(st, body);
		WindowStyle chrome = chrome(st);
		PageText text = new PageText(st, sink);
		st.panel(g, new Rectangle2D.Double(body.x, body.y, body.width, body.height));

		Rectangle2D leave = rect(parts.leave);
		chrome.closeButton(g, leave, ctx.buttonHover(ID_LEAVE), ctx.buttonPress(ID_LEAVE));
		ring(g, ctx, chrome, ID_LEAVE, leave);
		Font small = chrome.font(WindowFonts.Face.SMALL, WindowFonts.SMALL_UNITS);
		Rectangle counter = new Rectangle(body.x + chrome.metrics().pad, parts.leave.y,
			body.width / 2 - chrome.metrics().pad, parts.leave.height);
		text.draw(g, flow.line().section() + " / " + flow.sections(), counter, small, ThemeColor.SUBTEXT,
			PageText.Align.LEFT);

		ready(panel);
		stage(g, ctx, parts.stage, panel, pictures, text);
		dialog(g, ctx, parts, text);

		if (choosing())
		{
			boolean ready = flow.line().kind() != IntroScript.Kind.STARTER || flow.starter() >= 0;
			Rectangle2D confirm = rect(parts.skip);
			chrome.button(g, confirm, CONFIRM, CONFIRM, true, !ready, ctx.buttonHover(ID_CONFIRM),
				ctx.buttonPress(ID_CONFIRM), WindowDepth.Pane.NONE);
			ring(g, ctx, chrome, ID_CONFIRM, confirm);
		}

		if (flow.canSkip())
		{
			Rectangle2D skip = rect(choosing() ? parts.beside : parts.skip);
			chrome.button(g, skip, "Skip", CONFIRM, false, false, ctx.buttonHover(ID_SKIP), ctx.buttonPress(ID_SKIP),
				WindowDepth.Pane.NONE);
			ring(g, ctx, chrome, ID_SKIP, skip);
		}
	}

	/** Moves past the starter line once none is on offer any more and there is a creature on the team. */
	private void joined(PanelState panel, long nowMs)
	{
		if (flow.line().kind() != IntroScript.Kind.STARTER || panel == null || !panel.starters().isEmpty()
			|| panel.team().isEmpty())
			return;

		if (mine == null)
			mine = panel.team().get(0);

		flow.starterPicked(nowMs);
	}

	/**
	 * Asks ahead for the motion of the creatures on offer, one at a time, so their cards move as soon as they show.
	 */
	private void ready(PanelState panel)
	{
		if (panel == null)
			return;

		for (StarterView starter : panel.starters())
		{
			if (cast.creature(starter.creature().name(), starter.creature().npcId()) == null)
				return;
		}
	}

	/** @return what the stage shows, the same for lines that go on with one scene */
	private Object scene()
	{
		IntroScript.Line line = flow.line();
		if (line.kind() != IntroScript.Kind.TALK && line.kind() != IntroScript.Kind.OPEN_JAR)
			return line.kind();

		boolean jar = line.picture() == IntroScript.Picture.JAR_WAIT || line.picture() == IntroScript.Picture.JAR_OPEN;
		return jar ? IntroScript.Picture.JAR_SHUT : line.picture();
	}

	/**
	 * @return how far the scene has come on, from 0 to 1. A new scene builds up as the window does in Tessellation and
	 *     Sketch; the first one comes with the window, and in Smooth the speakers fade in on their own
	 */
	private double arrived(PageContext ctx, Rectangle room)
	{
		Object now = scene();
		if (!now.equals(scene))
		{
			sceneMs = scene == null ? Long.MIN_VALUE / 2 : ctx.now;
			scene = now;
			sceneReveal.renew();
		}

		if (!IntroStage.builds(ctx))
			return 1.0;

		WindowAnimation how = ctx.style.animation();
		return Math.min(1.0, UiReveal.HEAD_START + (ctx.now - sceneMs)
			/ (double) how.buildMs(room.width, room.height, ctx.style.scale()));
	}

	private void stage(Graphics2D g, PageContext ctx, Rectangle room, PanelState panel, PortraitCache pictures,
		PageText text)
	{
		IntroStage.backdrop(g, ctx.style, room);
		Point2D floor = new Point2D.Double(room.getCenterX(), IntroStage.floor(room));
		sceneReveal.paint(g, ctx.style, rect(room), floor, arrived(ctx, room),
			(layer, style) -> show(layer, style == ctx.style ? ctx : ctx.in(style), room, panel, pictures, text));
	}

	private void show(Graphics2D g, PageContext ctx, Rectangle room, PanelState panel, PortraitCache pictures,
		PageText text)
	{
		IntroScript.Kind kind = flow.line().kind();
		if (flow.line().picture() != picture)
		{
			before = picture;
			picture = flow.line().picture();
			pictureMs = ctx.now;
		}

		int shown = kind == IntroScript.Kind.BATTLE_TYPE ? BattleDemo.lit(ctx.highlight, flow.turnBased()) : -1;
		if (shown != demoShown)
		{
			demoShown = shown;
			demoMs = ctx.now;
		}

		if (kind == IntroScript.Kind.BATTLE_TYPE)
		{
			BattleDemoPainter.paint(g, ctx, room, flow, ctx.now - demoMs, cast, pictures, text);
		}
		else if (kind == IntroScript.Kind.LOOK)
		{
			IntroChoices.paintLooks(g, ctx, room, flow, lookDemo, text);
		}
		else if (kind == IntroScript.Kind.STARTER)
		{
			if (panel != null)
				IntroChoices.paintCards(g, ctx, room, panel.starters(), flow.starter(), cast, pictures, text);
		}
		else if (flow.line().picture() == IntroScript.Picture.MINE)
		{
			IdleStrip moving = mine == null || !ctx.mode.loops() ? null : cast.creature(mine.name(), mine.npcId());
			BufferedImage still = mine == null || pictures == null ? null : pictures.image(mine.name(), mine.npcId());
			BufferedImage creature = moving == null ? still : moving.at(leavingMs < 0 ? ctx.now : leavingMs);
			double gone = leavingMs < 0 ? 0.0 : (ctx.now - leavingMs) / (double) IntroStage.GO_MS;
			double blend = blend(ctx);
			if (before == IntroScript.Picture.RIVAL && blend < 1.0)
			{
				Composite saved = PageContext.fade(g, 1.0 - blend);
				stage.rival(g, ctx, room);
				g.setComposite(saved);
				saved = PageContext.fade(g, blend);
				stage.sendOff(g, ctx, room, creature, Math.min(1.0, gone));
				g.setComposite(saved);
			}
			else
			{
				stage.sendOff(g, ctx, room, creature, Math.min(1.0, gone));
			}
		}
		else
		{
			stage.paint(g, ctx, room, text);
		}
	}

	/** @return how far the stage has changed over from the picture before it to this line's, from 0 to 1 */
	private double blend(PageContext ctx)
	{
		long fade = IntroStage.builds(ctx) ? 0 : ctx.mode.fadeMs(CROSSFADE_MS);
		return fade <= 0 ? 1.0 : Math.max(0.0, Math.min(1.0, (ctx.now - pictureMs) / (double) fade));
	}

	private void dialog(Graphics2D g, PageContext ctx, Parts parts, PageText text)
	{
		WindowStyle st = ctx.style;
		int pad = st.metrics().pad;
		Rectangle box = parts.dialog;
		st.plate(g, rect(box), false, 0, 0);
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

	private static void ring(Graphics2D g, PageContext ctx, WindowStyle style, String id, Rectangle2D box)
	{
		if (ctx.focused && id.equals(ctx.highlight))
			style.focusRing(g, style.outline(WindowStyle.Kind.BUTTON, box));
	}

	private static Rectangle2D rect(Rectangle r)
	{
		return new Rectangle2D.Double(r.x, r.y, r.width, r.height);
	}

	/**
	 * @param font a font
	 * @return its measures
	 */
	static FontMetrics metrics(Font font)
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
