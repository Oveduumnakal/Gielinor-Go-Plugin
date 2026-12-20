/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.Shape;
import java.awt.geom.Rectangle2D;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * What the intro asks the player to pick: the battle type, the window's look and the first creature. It says where
 * each button and card sits and paints them. Holds no RuneLite types.
 */
final class IntroChoices
{
	/** The window looks offered, in the order shown. */
	static final List<WindowTheme> THEMES = Collections.unmodifiableList(Arrays.asList(WindowTheme.RUNELITE_DARK,
		WindowTheme.RUNELITE_GLASS, WindowTheme.RUNELITE_GLASS_STEEL, WindowTheme.RUNELITE_DARK_BUILD,
		WindowTheme.RUNELITE_GLASS_BUILD, WindowTheme.RUNELITE_GLASS_STEEL_BUILD));

	private static final List<String> BATTLE_LABELS = Arrays.asList("Automatic", "Turn based");
	private static final List<String> BATTLE_TIPS = Arrays.asList("A battle is one click and plays itself",
		"You choose each turn: Attack, Switch, Catch or Run");
	private static final List<String> THEME_LABELS = Arrays.asList("RuneLite dark", "Bronze glass", "Steel glass",
		"RuneLite dark build-up", "Bronze glass build-up", "Steel glass build-up");
	private static final double BUTTON_WIDTH_UNITS = 170;
	private static final double BUTTON_HEIGHT_UNITS = 30;
	private static final double BUTTON_GAP_UNITS = 8;
	private static final String PICK = "Pick a card, then press Confirm.";

	private IntroChoices()
	{
	}

	/**
	 * @param kind what the line asks for
	 * @return the labels of the buttons it offers; none when it is not a battle type or a look
	 */
	static List<String> labels(IntroScript.Kind kind)
	{
		if (kind == IntroScript.Kind.BATTLE_TYPE)
			return BATTLE_LABELS;

		return kind == IntroScript.Kind.THEME ? THEME_LABELS : Collections.emptyList();
	}

	/**
	 * @param kind what the line asks for
	 * @param option the button's place
	 * @return what the button's tooltip says
	 */
	static String tip(IntroScript.Kind kind, int option)
	{
		return kind == IntroScript.Kind.BATTLE_TYPE ? BATTLE_TIPS.get(option)
			: "Look at the window in " + THEME_LABELS.get(option);
	}

	/**
	 * @param flow where the intro stands
	 * @return the place of the button picked on this line, or -1
	 */
	static int picked(IntroFlow flow)
	{
		IntroScript.Kind kind = flow.line().kind();
		if (kind == IntroScript.Kind.BATTLE_TYPE)
			return flow.turnBased() ? 1 : 0;

		return kind == IntroScript.Kind.THEME ? THEMES.indexOf(flow.theme()) : -1;
	}

	/**
	 * @param st the style
	 * @param stage the room above the dialog box
	 * @param count how many buttons
	 * @return one box per button, stacked right of the host
	 */
	static List<Rectangle> options(WindowStyle st, Rectangle stage, int count)
	{
		if (count <= 0)
			return Collections.emptyList();

		Rectangle room = IntroStage.right(stage);
		int gap = st.px(BUTTON_GAP_UNITS);
		int height = Math.max(1, Math.min(st.px(BUTTON_HEIGHT_UNITS), (room.height - (count - 1) * gap) / count));
		int width = Math.min(room.width - gap, st.px(BUTTON_WIDTH_UNITS));
		int x = room.x + (room.width - width) / 2;
		int y = room.y + (room.height - count * height - (count - 1) * gap) / 2;
		List<Rectangle> boxes = new ArrayList<>();
		for (int i = 0; i < count; i++)
			boxes.add(new Rectangle(x, y + i * (height + gap), width, height));

		return boxes;
	}

	/**
	 * @param st the style
	 * @param stage the room above the dialog box
	 * @param count how many cards
	 * @return one box per card, in a row across the stage, above the words about the one picked
	 */
	static List<Rectangle> cards(WindowStyle st, Rectangle stage, int count)
	{
		int n = Math.max(1, count);
		int gap = Math.max(2, st.metrics().pad / 2);
		int width = (stage.width - (n + 1) * gap) / n;
		int words = st.px(2 * WindowFonts.SMALL_UNITS + 6);
		int natural = Math.max(1, width - st.metrics().slant - 2 * gap) + words + 2 * gap;
		int room = Math.max(1, stage.height - detailHeight(st) - 2 * gap);
		int height = Math.min(room, natural);
		int top = stage.y + gap + Math.max(0, (room - height) / 2);
		List<Rectangle> boxes = new ArrayList<>();
		for (int i = 0; i < count; i++)
			boxes.add(new Rectangle(stage.x + gap + i * (width + gap), top, width, height));

		return boxes;
	}

	private static int detailHeight(WindowStyle st)
	{
		return st.px(2 * WindowFonts.SMALL_UNITS + 14);
	}

	/**
	 * Paints the battle type or look buttons, the picked one standing out.
	 *
	 * @param g the graphics
	 * @param ctx what the frame needs
	 * @param stage the room above the dialog box
	 * @param flow where the intro stands
	 */
	static void paintOptions(Graphics2D g, PageContext ctx, Rectangle stage, IntroFlow flow)
	{
		WindowStyle st = ctx.style;
		List<String> labels = labels(flow.line().kind());
		List<Rectangle> boxes = options(st, stage, labels.size());
		for (int i = 0; i < boxes.size(); i++)
		{
			String id = IntroPage.optionId(i);
			Rectangle2D box = rect(boxes.get(i));
			st.button(g, box, labels.get(i), picked(flow) == i, false, ctx.hoverOf(id), ctx.pressOf(id));
			if (ctx.focused && id.equals(ctx.highlight))
				st.focusRing(g, st.outline(WindowStyle.Kind.BUTTON, box));
		}
	}

	/**
	 * Paints the starter cards and the words about the one picked.
	 *
	 * @param g the graphics
	 * @param ctx what the frame needs
	 * @param stage the room above the dialog box
	 * @param offer the creatures on offer
	 * @param picked the place of the card picked, or -1
	 * @param cast where moving pictures come from
	 * @param pictures where creature pictures are, or null for none
	 * @param text draws the words
	 */
	static void paintCards(Graphics2D g, PageContext ctx, Rectangle stage, List<StarterView> offer, int picked,
		IntroPage.Cast cast, PortraitCache pictures, PageText text)
	{
		WindowStyle st = ctx.style;
		List<Rectangle> boxes = cards(st, stage, offer.size());
		for (int i = 0; i < boxes.size(); i++)
			card(g, ctx, boxes.get(i), IntroPage.cardId(i), offer.get(i), i == picked, cast, pictures, text);

		Font small = st.font(WindowFonts.Face.SMALL, WindowFonts.SMALL_UNITS);
		FontMetrics sm = g.getFontMetrics(small);
		int pad = st.metrics().pad;
		int below = boxes.isEmpty() ? stage.y + stage.height - 2 * sm.getHeight() - pad / 3
			: boxes.get(0).y + boxes.get(0).height + Math.max(2, pad / 2);
		Rectangle line = new Rectangle(stage.x + pad, below, stage.width - 2 * pad, sm.getHeight());
		if (picked < 0 || picked >= offer.size())
		{
			text.draw(g, PICK, line, small, ThemeColor.SUBTEXT, PageText.Align.CENTER);
			return;
		}

		StarterView starter = offer.get(picked);
		String rating = starter.creature().name() + ": " + starter.creature().rating()
			.label() + " rolls";
		text.draw(g, rating, line, small, ThemeColor.TEXT, PageText.Align.CENTER);
		line.y += sm.getHeight();
		text.draw(g, starter.growsInto(), line, small, ThemeColor.SUBTEXT, PageText.Align.CENTER);
	}

	private static void card(Graphics2D g, PageContext ctx, Rectangle card, String id, StarterView starter,
		boolean picked, IntroPage.Cast cast, PortraitCache pictures, PageText text)
	{
		WindowStyle st = ctx.style;
		Shape shape = st.row(g, rect(card), picked, ctx.hoverOf(id), ctx.pressOf(id));
		Font small = st.font(WindowFonts.Face.SMALL, WindowFonts.SMALL_UNITS);
		FontMetrics sm = g.getFontMetrics(small);
		int gap = Math.max(2, st.metrics().pad / 3);
		int slant = st.metrics().slant;
		int words = 2 * sm.getHeight();
		int side = Math.max(0, Math.min(card.width - slant - 2 * gap, card.height - words - 2 * gap));
		RowModel model = RowModel.of(starter.creature(), 1);
		IdleStrip moving = ctx.mode.loops() ? cast.creature(starter.creature().name(), starter.creature().npcId())
			: null;
		if (pictures != null && side > 0)
			PortraitFrame.paint(g, st, pictures, model,
				new Rectangle2D.Double(card.x + (card.width - side) / 2.0, card.y + gap, side, side),
				slant / 2.0, 0, ctx.now, ctx.mode, moving);

		ThemeColor color = WindowStyle.rowText(picked);
		Rectangle name = new Rectangle(card.x + slant / 2, card.y + card.height - words - gap / 2,
			card.width - slant, sm.getHeight());
		text.draw(g, model.name(), name, small, color, PageText.Align.CENTER);
		name.y += sm.getHeight();
		text.draw(g, starter.creature().type()
			.label(), name, small, color, PageText.Align.CENTER);
		if (ctx.focused && id.equals(ctx.highlight))
			st.focusRing(g, shape);
	}

	private static Rectangle2D rect(Rectangle r)
	{
		return new Rectangle2D.Double(r.x, r.y, r.width, r.height);
	}
}
