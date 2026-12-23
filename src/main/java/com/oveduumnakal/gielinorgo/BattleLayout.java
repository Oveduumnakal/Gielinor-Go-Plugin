/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import java.awt.FontMetrics;
import java.awt.Rectangle;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Places the {@link BattleBlock}s of the Battle page in one tall column, measuring every wrapped line so a card is
 * exactly as tall as its words. Boxes are in content coordinates: (0, 0) is the column's top left corner, before any
 * scrolling. Pure geometry; the fonts come in as measures. Holds no RuneLite types.
 */
final class BattleLayout
{
	private static final double GAP_UNITS = 6;
	private static final double STRIPE_UNITS = 3;
	private static final double BUTTON_UNITS = 34;

	/** A city's badge is this many title lines tall. */
	private static final int CITY_BADGE_LINES = 2;

	/** One block, placed. */
	static final class Placed
	{
		/** The block. */
		final BattleBlock block;

		/** The block's whole box. */
		final Rectangle box;

		/** The box of a card's title, or of a heading's or note's words. */
		final Rectangle title;

		/** The box of a card's status word. */
		final Rectangle status;

		/** The box of each item of a card, in order; a button row's box covers the row. */
		final List<Rectangle> items = new ArrayList<>();

		/** The boxes of the buttons of each button row, in order, empty lists for text items. */
		final List<List<Rectangle>> buttons = new ArrayList<>();

		/** The card's stripe. */
		final Rectangle stripe;

		/** The square of the sigil badge, or an empty box when the block shows none. */
		Rectangle badge = new Rectangle();

		Placed(BattleBlock block, Rectangle box, Rectangle title, Rectangle status, Rectangle stripe)
		{
			this.block = block;
			this.box = box;
			this.title = title;
			this.status = status;
			this.stripe = stripe;
		}
	}

	/** The measures of the three fonts the page uses. */
	static final class Fonts
	{
		final FontMetrics bold;
		final FontMetrics regular;
		final FontMetrics small;

		/**
		 * @param bold the bold font's measures
		 * @param regular the regular font's measures
		 * @param small the small font's measures
		 */
		Fonts(FontMetrics bold, FontMetrics regular, FontMetrics small)
		{
			this.bold = bold;
			this.regular = regular;
			this.small = small;
		}
	}

	private final List<Placed> placed;
	private final int height;

	private BattleLayout(List<Placed> placed, int height)
	{
		this.placed = placed;
		this.height = height;
	}

	/** @return every block, placed, top to bottom */
	List<Placed> placed()
	{
		return placed;
	}

	/** @return the height of the whole column */
	int height()
	{
		return height;
	}

	/**
	 * Places the blocks.
	 *
	 * @param blocks the blocks, top to bottom
	 * @param width the width of the column
	 * @param style the style
	 * @param fonts the measures of the fonts
	 * @return the layout
	 */
	static BattleLayout of(List<BattleBlock> blocks, int width, WindowStyle style, Fonts fonts)
	{
		int pad = style.metrics().pad;
		int gap = style.px(GAP_UNITS);
		int y = 0;
		List<Placed> out = new ArrayList<>();
		for (BattleBlock block : blocks)
		{
			Placed one;
			if (block.kind() == BattleBlock.Kind.HEADING)
			{
				int h = fonts.small.getHeight() + gap;
				one = words(block, new Rectangle(0, y + gap / 2, width, fonts.small.getHeight()), y, h, width);
				if (block.sigil() != BattleBlock.Sigil.NONE)
				{
					int side = fonts.small.getHeight();
					one.badge = new Rectangle(0, one.title.y, side, side);
					one.title.setBounds(side + pad / 2, one.title.y, width - side - pad / 2, side);
				}
			}
			else if (block.kind() == BattleBlock.Kind.NOTE)
			{
				int lines = TextLayout.plain(block.text(), fonts.small, width - 2 * pad, 0).lineCount();
				int h = lines * fonts.small.getHeight() + gap;
				one = words(block, new Rectangle(pad / 2, y, width - pad, lines * fonts.small.getHeight()), y, h,
					width);
			}
			else if (block.isInline())
			{
				one = inline(block, y, width, style, fonts);
			}
			else
			{
				one = card(block, y, width, style, fonts);
			}

			out.add(one);
			y += one.box.height + (block.kind() == BattleBlock.Kind.CARD ? gap : 0);
		}

		return new BattleLayout(out, y + gap);
	}

	private static Placed words(BattleBlock block, Rectangle title, int y, int height, int width)
	{
		return new Placed(block, new Rectangle(0, y, width, height), title, new Rectangle(), new Rectangle());
	}

	private static Placed card(BattleBlock block, int y, int width, WindowStyle style, Fonts fonts)
	{
		int pad = style.metrics().pad;
		int gap = style.px(GAP_UNITS);
		int stripeW = Math.max(2, style.px(STRIPE_UNITS));
		int x = stripeW + pad;
		int inner = Math.max(0, width - x - pad);
		int top = y + pad;
		int titleH = fonts.bold.getHeight();
		boolean badged = block.sigil() != BattleBlock.Sigil.NONE;
		boolean city = badged && !block.city().isEmpty();
		int side = badged ? titleH * (city ? CITY_BADGE_LINES : 1) : 0;
		int badgeW = city ? side + gap / 2 : side;
		int badgeBottom = top + side;
		int statusW = block.status().isEmpty() ? 0 : fonts.small.stringWidth(block.status()) + pad;
		statusW = Math.min(statusW, inner / 2);
		Rectangle title = new Rectangle(x, top, Math.max(0, inner - statusW - badgeW), titleH);
		Rectangle status = new Rectangle(x + inner - statusW - badgeW, top, statusW, titleH);
		int cursor = top + titleH + gap / 2;
		List<Rectangle> items = new ArrayList<>();
		List<List<Rectangle>> buttons = new ArrayList<>();
		int buttonH = Math.max(style.px(BUTTON_UNITS), fonts.bold.getHeight() + pad);
		for (BattleBlock.Item item : block.items())
		{
			if (item.isButtons())
			{
				cursor = Math.max(cursor, badgeBottom) + gap / 2;
				items.add(new Rectangle(x, cursor, inner, buttonH));
				buttons.add(row(item.buttons().size(), x, cursor, inner, buttonH, gap));
				cursor += buttonH;
			}
			else
			{
				FontMetrics fm = item.small() ? fonts.small : fonts.regular;
				int wide = cursor < badgeBottom ? Math.max(0, inner - badgeW) : inner;
				int lines = Math.max(1, TextLayout.plain(item.text(), fm, wide, 0).lineCount());
				items.add(new Rectangle(x, cursor, wide, lines * fm.getHeight()));
				buttons.add(new ArrayList<>());
				cursor += lines * fm.getHeight();
			}
		}

		int bottom = Math.max(cursor, badgeBottom) + pad;
		Rectangle box = new Rectangle(0, y, width, bottom - y);
		Placed placed = new Placed(block, box, title, status, new Rectangle(0, y, stripeW, box.height));
		if (badged)
			placed.badge = new Rectangle(x + inner - side, top, side, side);

		placed.items.addAll(items);
		placed.buttons.addAll(buttons);
		return placed;
	}

	/**
	 * Places an inline card: its badge, its words and its one button side by side, each centred on the card's height.
	 */
	private static Placed inline(BattleBlock block, int y, int width, WindowStyle style, Fonts fonts)
	{
		int pad = style.metrics().pad;
		int stripeW = Math.max(2, style.px(STRIPE_UNITS));
		int x = stripeW + pad;
		int inner = Math.max(0, width - x - pad);
		int titleH = fonts.bold.getHeight();
		int side = block.sigil() == BattleBlock.Sigil.NONE ? 0 : titleH * CITY_BADGE_LINES;
		BattleBlock.Btn button = block.items()
			.stream()
			.filter(BattleBlock.Item::isButtons)
			.findFirst()
			.map(item -> item.buttons().get(0))
			.orElseThrow(() -> new IllegalStateException("An inline card needs a button: " + block.id()));
		int buttonH = button.isArrow() ? Math.max(style.px(BUTTON_UNITS) * 3 / 4, titleH + pad / 2)
			: Math.max(style.px(BUTTON_UNITS), titleH + pad);
		int buttonW = button.isArrow() ? buttonH
			: Math.min(inner / 3, fonts.bold.stringWidth(button.label()) + pad * 5);
		int left = x + (side > 0 ? side + pad : 0);
		int words = Math.max(0, x + inner - buttonW - pad - left);
		List<Integer> heights = new ArrayList<>();
		int textH = titleH;
		for (BattleBlock.Item item : block.items())
		{
			FontMetrics fm = item.small() ? fonts.small : fonts.regular;
			int lines = item.isButtons() ? 0 : Math.max(1, TextLayout.plain(item.text(), fm, words, 0).lineCount());
			heights.add(lines * fm.getHeight());
			textH += lines * fm.getHeight();
		}

		int tall = Math.max(textH, Math.max(side, buttonH));
		int top = y + pad;
		int cursor = top + (tall - textH) / 2;
		int statusW = block.status().isEmpty() ? 0 : Math.min(words / 2, fonts.small.stringWidth(block.status()) + pad);
		Rectangle title = new Rectangle(left, cursor, words - statusW, titleH);
		Rectangle status = new Rectangle(left + words - statusW, cursor, statusW, titleH);
		Rectangle box = new Rectangle(0, y, width, tall + 2 * pad);
		Placed placed = new Placed(block, box, title, status, new Rectangle(0, y, stripeW, box.height));
		if (side > 0)
			placed.badge = new Rectangle(x, top + (tall - side) / 2, side, side);

		cursor += titleH;
		for (int i = 0; i < block.items().size(); i++)
		{
			if (block.items().get(i).isButtons())
			{
				Rectangle at = new Rectangle(x + inner - buttonW, top + (tall - buttonH) / 2, buttonW, buttonH);
				placed.items.add(at);
				placed.buttons.add(Collections.singletonList(at));
				continue;
			}

			placed.items.add(new Rectangle(left, cursor, words, heights.get(i)));
			placed.buttons.add(new ArrayList<>());
			cursor += heights.get(i);
		}

		return placed;
	}

	private static List<Rectangle> row(int count, int x, int y, int width, int height, int gap)
	{
		List<Rectangle> boxes = new ArrayList<>();
		int each = (width - (count - 1) * gap) / Math.max(1, count);
		for (int i = 0; i < count; i++)
			boxes.add(new Rectangle(x + i * (each + gap), y, each, height));

		return boxes;
	}
}
