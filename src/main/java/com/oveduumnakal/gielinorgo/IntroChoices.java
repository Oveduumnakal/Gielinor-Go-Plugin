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
import java.util.stream.Stream;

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

	private static final List<String> BATTLE_TIPS = Arrays.asList("A battle is one click and plays itself",
		"You choose each turn: Attack, Switch, Catch or Run");
	private static final List<String> LOOK_LABELS = Collections.unmodifiableList(
		Stream.concat(THEMES.stream(), ANIMATIONS.stream())
			.map(Object::toString)
			.collect(Collectors.toList()));
	private static final List<String> ANIMATION_TIPS = Arrays.asList("It fades in and out",
		"It builds up from small tiles, in a new pattern each time", "It is drawn line by line, then coloured");
	private static final double BUTTON_WIDTH_UNITS = 150;
	private static final double BUTTON_HEIGHT_UNITS = 28;
	private static final String PICK = "Pick a card, then press Confirm.";

	private IntroChoices()
	{
	}

	/** @return the names on the look buttons: the themes, then the animations */
	static List<String> lookLabels()
	{
		return LOOK_LABELS;
	}

	/**
	 * @param kind what the line asks for
	 * @param option the button's place
	 * @return what the button's tooltip says
	 */
	static String tip(IntroScript.Kind kind, int option)
	{
		if (kind == IntroScript.Kind.BATTLE_TYPE)
			return BATTLE_TIPS.get(option);

		int animation = option - THEMES.size();
		return animation < 0 ? "Look at the window in " + LOOK_LABELS.get(option) : ANIMATION_TIPS.get(animation);
	}

	/**
	 * @param highlight the id of the hit the pointer or the keys are on, or null
	 * @param picked the animation picked
	 * @return the animation the example shows: the one under the pointer, or the one picked
	 */
	static WindowAnimation lit(String highlight, WindowAnimation picked)
	{
		for (int i = 0; i < ANIMATIONS.size(); i++)
		{
			if (IntroPage.optionId(THEMES.size() + i)
				.equals(highlight))
				return ANIMATIONS.get(i);
		}

		return picked;
	}

	/**
	 * @param st the style
	 * @param stage the room above the dialog box
	 * @return one box per look button, in a column at the left: the themes under their heading, then the animations
	 *     under theirs
	 */
	static List<Rectangle> looks(WindowStyle st, Rectangle stage)
	{
		int count = LOOK_LABELS.size();
		int gap = Math.max(2, st.metrics().pad / 3);
		int head = smallLine(st);
		int between = st.metrics().pad;
		int rest = 2 * head + (count - 1) * gap + between + 2 * gap;
		int height = Math.max(1, Math.min(st.px(BUTTON_HEIGHT_UNITS), (stage.height - rest) / count));
		int width = Math.min(stage.width / 2, Math.max(st.px(BUTTON_WIDTH_UNITS), lookWidth(st)));
		int y = stage.y + gap + Math.max(0, (stage.height - rest - count * height) / 2);
		List<Rectangle> boxes = new ArrayList<>();
		for (int i = 0; i < count; i++)
		{
			if (i == 0)
				y += head;
			else if (i == THEMES.size())
				y += head + between;

			boxes.add(new Rectangle(stage.x + st.metrics().pad, y, width, height));
			y += height + gap;
		}

		return boxes;
	}

	/**
	 * @param st the style
	 * @param stage the room above the dialog box
	 * @return the room right of the look buttons, where the example and the words under it go
	 */
	static Rectangle lookRoom(WindowStyle st, Rectangle stage)
	{
		Rectangle button = looks(st, stage).get(0);
		int left = button.x + button.width + st.metrics().pad;
		return new Rectangle(left, stage.y, Math.max(0, stage.x + stage.width - st.metrics().pad / 2 - left),
			stage.height);
	}

	/** @return the width that holds every look's name at the size of the speech text, so all of them share one size */
	private static int lookWidth(WindowStyle st)
	{
		FontMetrics fm = IntroPage.metrics(st.font(WindowFonts.Face.BOLD, WindowFonts.BODY_UNITS));
		int widest = 0;
		for (String label : LOOK_LABELS)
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
	 * Paints the theme and animation buttons, the picked ones standing out, and the example beside them.
	 *
	 * @param g the graphics
	 * @param ctx what the frame needs
	 * @param stage the room above the dialog box
	 * @param flow where the intro stands
	 * @param demo the example
	 * @param text draws the words
	 */
	static void paintLooks(Graphics2D g, PageContext ctx, Rectangle stage, IntroFlow flow, LookDemo demo,
		PageText text)
	{
		WindowStyle st = ctx.style;
		Font small = st.font(WindowFonts.Face.SMALL, SMALL_UNITS);
		int line = smallLine(st);
		List<Rectangle> boxes = looks(st, stage);
		int animation = THEMES.size() + ANIMATIONS.indexOf(flow.animation());
		for (int i = 0; i < boxes.size(); i++)
		{
			Rectangle at = boxes.get(i);
			if (i == 0 || i == THEMES.size())
				text.draw(g, i == 0 ? "Theme" : "Animation", new Rectangle(at.x, at.y - line, at.width, line), small,
					ThemeColor.SUBTEXT, PageText.Align.LEFT);

			String id = IntroPage.optionId(i);
			Rectangle2D box = rect(at);
			boolean picked = i == animation || i == THEMES.indexOf(flow.theme());
			st.button(g, box, LOOK_LABELS.get(i), picked, false, ctx.buttonHover(id), ctx.buttonPress(id));
			if (ctx.focused && id.equals(ctx.highlight))
				st.focusRing(g, st.outline(WindowStyle.Kind.BUTTON, box));
		}

		WindowAnimation shown = lit(ctx.highlight, flow.animation());
		Rectangle room = lookRoom(st, stage);
		int words = line + st.metrics().pad / 2;
		demo.paint(g, ctx, new Rectangle(room.x, room.y, room.width, Math.max(0, room.height - words)), shown);
		text.draw(g, ANIMATION_TIPS.get(ANIMATIONS.indexOf(shown)),
			new Rectangle(room.x, room.y + room.height - words, room.width, line), small, ThemeColor.SUBTEXT,
			PageText.Align.CENTER);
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
