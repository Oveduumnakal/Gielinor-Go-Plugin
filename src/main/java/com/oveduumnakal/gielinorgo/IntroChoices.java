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
import java.util.stream.Collectors;

/**
 * What the intro asks the player to pick: the battle type, the window's look, how it opens and the first creature. It
 * says where each button and card sits and paints them. Holds no RuneLite types.
 */
final class IntroChoices
{
	/**
	 * The layout size of the intro's small print: that of the speech text beside it, so both take a whole step up at
	 * the same window size. The narrower small font still sets it apart.
	 */
	static final double SMALL_UNITS = WindowFonts.BODY_UNITS;

	/** The themes offered, in the order shown. */
	static final List<WindowLook> THEMES = Collections.unmodifiableList(Arrays.asList(WindowLook.values()));

	/** The animations offered, in the order shown. */
	static final List<WindowAnimation> ANIMATIONS = Collections.unmodifiableList(
		Arrays.asList(WindowAnimation.values()));

	private static final List<String> BATTLE_LABELS = Arrays.asList("Automatic", "Turn based");
	private static final List<String> BATTLE_TIPS = Arrays.asList("A battle is one click and plays itself",
		"You choose each turn: Attack, Switch, Catch or Run");
	private static final List<String> THEME_LABELS = Collections.unmodifiableList(THEMES.stream()
		.map(WindowLook::toString)
		.collect(Collectors.toList()));
	private static final List<String> ANIMATION_LABELS = Collections.unmodifiableList(ANIMATIONS.stream()
		.map(WindowAnimation::toString)
		.collect(Collectors.toList()));
	private static final List<String> ANIMATION_TIPS = Arrays.asList("The window fades in and out",
		"The window, creatures and bubbles build up from shards", "The window is drawn line by line, then coloured");
	private static final double BUTTON_WIDTH_UNITS = 170;
	private static final double BUTTON_HEIGHT_UNITS = 30;
	private static final double BUTTON_GAP_UNITS = 8;
	private static final String PICK = "Pick a card, then press Confirm.";

	private IntroChoices()
	{
	}

	/**
	 * @param kind what the line asks for
	 * @return the labels of the buttons it offers; none when it is not a battle type, a theme or an animation
	 */
	static List<String> labels(IntroScript.Kind kind)
	{
		if (kind == IntroScript.Kind.BATTLE_TYPE)
			return BATTLE_LABELS;

		if (kind == IntroScript.Kind.ANIMATION)
			return ANIMATION_LABELS;

		return kind == IntroScript.Kind.THEME ? THEME_LABELS : Collections.emptyList();
	}

	/**
	 * @param kind what the line asks for
	 * @param option the button's place
	 * @return what the button's tooltip says
	 */
	static String tip(IntroScript.Kind kind, int option)
	{
		if (kind == IntroScript.Kind.ANIMATION)
			return ANIMATION_TIPS.get(option);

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

		if (kind == IntroScript.Kind.ANIMATION)
			return ANIMATIONS.indexOf(flow.animation());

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
		int width = Math.min(room.width - gap, Math.max(st.px(BUTTON_WIDTH_UNITS), lookWidth(st)));
		int x = room.x + (room.width - width) / 2;
		int y = room.y + (room.height - count * height - (count - 1) * gap) / 2;
		List<Rectangle> boxes = new ArrayList<>();
		for (int i = 0; i < count; i++)
			boxes.add(new Rectangle(x, y + i * (height + gap), width, height));

		return boxes;
	}

	/** @return the width that holds every look's name at the size of the speech text, so all of them share one size */
	private static int lookWidth(WindowStyle st)
	{
		FontMetrics fm = IntroPage.metrics(st.font(WindowFonts.Face.BOLD, WindowFonts.BODY_UNITS));
		int widest = 0;
		for (String label : THEME_LABELS)
			widest = Math.max(widest, fm.stringWidth(label));

		return widest + 2 * st.metrics().chipSlant + st.metrics().pad;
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
		int words = 2 * smallLine(st) + st.px(6);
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
		return 2 * smallLine(st) + st.px(14);
	}

	private static int smallLine(WindowStyle st)
	{
		return IntroPage.metrics(st.font(WindowFonts.Face.SMALL, SMALL_UNITS))
			.getHeight();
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
			st.button(g, box, labels.get(i), picked(flow) == i, false, ctx.buttonHover(id), ctx.buttonPress(id));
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

		Font small = st.font(WindowFonts.Face.SMALL, SMALL_UNITS);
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
		Shape shape = st.plate(g, rect(card), picked, ctx.hoverOf(id), ctx.pressOf(id));
		Font small = st.font(WindowFonts.Face.SMALL, SMALL_UNITS);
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
				st.pictureSkew(), 0, ctx.now, ctx.mode, moving);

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
