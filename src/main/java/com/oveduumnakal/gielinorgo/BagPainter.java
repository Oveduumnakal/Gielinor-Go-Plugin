/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import java.awt.AlphaComposite;
import java.awt.Composite;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.Shape;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * Paints the Bag page and lists its hits: the trainer box, the jars to pick from, the healing items, and the eggs
 * with their progress. A click on a jar selects it for throwing; a click on the title changes it when more than one is
 * earned; the rest are for the tooltips. Holds no RuneLite types.
 */
final class BagPainter
{
	/** The id of the trainer title's hit. */
	static final String ID_TITLE = "bag:title";

	/** The id of the button that switches the automatic choice of jar. */
	static final String ID_AUTO = "bag:auto";

	/** The start of a jar hit's id, followed by its place in the list of jars shown. */
	static final String JAR_PREFIX = "bag:jar:";

	private static final String ITEM_PREFIX = "bag:item:";
	private static final String HELD_PREFIX = "bag:held:";
	private static final String EGG_PREFIX = "bag:egg:";

	/** The start of an egg's pin button's id, followed by the egg's place in the list. */
	static final String PIN_PREFIX = "bag:pin:";

	/** The gap left round a picture inside its cell, in pixels. */
	private static final int CELL_PAD = 2;

	/** The gap between what a picture draws and its count, in pixels. */
	private static final int COUNT_GAP = 1;

	/** The least room kept clear between a count and its cell's slanted right side, in pixels. */
	private static final int MIN_COUNT_MARGIN = 4;

	/** The smallest picture a very long count may leave, in pixels. */
	private static final int MIN_ICON = 8;

	/** A pixel of a picture counts as drawn when it is more opaque than this. */
	private static final int DRAWN_ALPHA = 40;

	private static final double DIM = 0.4;

	private final PageText.Sink sink;
	private final Map<BufferedImage, double[]> spans = new WeakHashMap<>();

	/**
	 * Creates the painter.
	 *
	 * @param sink hears what text is drawn, for tests
	 */
	BagPainter(PageText.Sink sink)
	{
		this.sink = sink;
	}

	/**
	 * @param place a place in the list of jars shown
	 * @return the id of that jar's hit
	 */
	static String jarId(int place)
	{
		return JAR_PREFIX + place;
	}

	/**
	 * @param id a hit's id
	 * @return the place in the list of eggs that a pin button's id names, or -1 when it is not an egg pin's
	 */
	static int pinPlace(String id)
	{
		if (id == null || !id.startsWith(PIN_PREFIX))
			return -1;

		try
		{
			return Integer.parseInt(id.substring(PIN_PREFIX.length()));
		}
		catch (NumberFormatException e)
		{
			return -1;
		}
	}

	/**
	 * @param id a hit's id
	 * @return the place in the list of jars shown that the id names, or -1 when it is not a jar's
	 */
	static int jarPlace(String id)
	{
		if (id == null || !id.startsWith(JAR_PREFIX))
			return -1;

		try
		{
			return Integer.parseInt(id.substring(JAR_PREFIX.length()));
		}
		catch (NumberFormatException e)
		{
			return -1;
		}
	}

	/**
	 * Lists the page's hits in focus order.
	 *
	 * @param layout where everything sits
	 * @param style the style the page was laid out in
	 * @param state what the page shows
	 * @return the hits: the title, every jar, every egg's pin button, then the areas that only carry tooltips
	 */
	List<Hit> hits(BagLayout layout, WindowStyle style, PanelState state)
	{
		List<Hit> hits = new ArrayList<>();
		int order = WindowShell.PAGE_ORDER;
		boolean switchable = state.titles().size() > 1;
		hits.add(new Hit(ID_TITLE, Hit.Kind.BUTTON, layout.titleLine, switchable ? order++ : -1, switchable,
			switchable ? "Click to change title" : "Earn a title to show it here"));
		hits.add(new Hit(ID_AUTO, Hit.Kind.BUTTON, layout.autoButton, order++, true, BagText.AUTO_TIP));
		List<JarType> shown = BagText.jarsShown(state);
		for (int i = 0; i < shown.size() && i < layout.jarCells.length; i++)
			hits.add(new Hit(jarId(i), Hit.Kind.BUTTON, layout.jarCells[i], order++, true,
				BagText.jarTip(shown.get(i), count(state.jars(), shown.get(i)))));

		int used = state.tracker().count(TrackerView.Kind.EGG);
		for (int i = 0; i < layout.eggRows.length; i++)
		{
			EggView egg = state.eggs().get(i);
			Rectangle pin = PinButton.bounds(style, layout.eggRows[i], layout.eggLine);
			hits.add(PinButton.hit(PIN_PREFIX + i, pin, order++, egg.pinned(),
				PinButton.refusal(TrackerView.Kind.EGG, egg.pinned(), false, used)));
		}

		ItemType[] types = ItemType.values();
		for (int i = 0; i < types.length; i++)
			hits.add(new Hit(ITEM_PREFIX + i, Hit.Kind.AREA, layout.itemCells[i], -1, true,
				BagText.itemTip(types[i], count(state.items(), types[i]))));

		int cell = 0;
		for (Map.Entry<HeldItem, Integer> owned : state.heldItems().entrySet())
		{
			if (cell < layout.heldCells.length)
				hits.add(new Hit(HELD_PREFIX + cell, Hit.Kind.AREA, layout.heldCells[cell], -1, true,
					BagText.heldTip(owned.getKey(), owned.getValue())));

			cell++;
		}

		for (int i = 0; i < layout.eggRows.length; i++)
			hits.add(new Hit(EGG_PREFIX + i, Hit.Kind.AREA,
				PinButton.rest(style, layout.eggRows[i], layout.eggLine), -1, true,
				BagText.eggTip(state.eggs().get(i))));

		hits.add(new Hit("bag:steps", Hit.Kind.AREA, layout.stepsLine, -1, true,
			state.starters().isEmpty() ? BagText.stepsTip(state.stepProgress()) : GoGame.STARTER_FIRST_TEXT));
		hits.add(new Hit("bag:level", Hit.Kind.AREA, layout.trainerBar, -1, true,
			BagText.trainerTip(state.trainerLevel(), state.trainerProgress())));
		return hits;
	}

	/**
	 * Paints the page.
	 *
	 * @param g the graphics, with (0, 0) at the window's corner
	 * @param ctx what the frame needs
	 * @param layout where everything sits
	 * @param state what the page shows
	 */
	void paint(Graphics2D g, PageContext ctx, BagLayout layout, PanelState state)
	{
		WindowStyle st = ctx.style;
		PageText text = new PageText(st, sink);
		Font regular = st.font(WindowFonts.Face.REGULAR, WindowFonts.BODY_UNITS);
		Font small = st.font(WindowFonts.Face.SMALL, WindowFonts.SMALL_UNITS);
		st.panel(g, rect(layout.trainer), WindowDepth.Pane.BAG_TRAINER);
		st.panel(g, rect(layout.jars), WindowDepth.Pane.BAG_JARS);
		st.panel(g, rect(layout.items), WindowDepth.Pane.BAG_HEALING_ITEMS);
		st.panel(g, rect(layout.eggs), WindowDepth.Pane.BAG_EGGS);

		trainer(g, ctx, text, layout, state, regular, small);
		Rectangle heading = new Rectangle(layout.jarsHeading.x, layout.jarsHeading.y,
			layout.autoButton.x - layout.jarsHeading.x, layout.jarsHeading.height);
		text.draw(g, "Throw", heading, small, ThemeColor.SUBTEXT, PageText.Align.LEFT);
		autoButton(g, ctx, layout, state);
		jars(g, ctx, text, layout, state);
		text.draw(g, "Healing items", layout.itemsHeading, small, ThemeColor.SUBTEXT, PageText.Align.LEFT);
		items(g, ctx, text, layout, state);
		held(g, ctx, text, layout, state, small);
		text.draw(g, "Eggs", layout.eggsHeading, small, ThemeColor.SUBTEXT, PageText.Align.LEFT);
		eggs(g, ctx, text, layout, state, regular, small);
	}

	private void trainer(Graphics2D g, PageContext ctx, PageText text, BagLayout layout, PanelState state,
		Font regular, Font small)
	{
		WindowStyle st = ctx.style;
		boolean titled = state.shownTitle() != null;
		String name = BagText.titleName(state.shownTitle()) + " Lv " + state.trainerLevel();
		text.draw(g, name, layout.titleLine, regular, titled ? ThemeColor.GOLD : ThemeColor.TEXT,
			PageText.Align.LEFT);
		if (ctx.focused && ID_TITLE.equals(ctx.highlight))
			st.focusRing(g, st.outline(WindowStyle.Kind.CHIP, rect(layout.titleLine)));

		int won = state.battlesWon();
		text.draw(g, won + (won == 1 ? " battle won" : " battles won"), layout.winsLine, small, ThemeColor.SUBTEXT,
			PageText.Align.RIGHT);
		st.xpBar(g, rect(layout.trainerBar), state.trainerProgress());
		text.draw(g, "Next jar " + state.stepProgress() + " / " + GoGame.TILES_PER_JAR, layout.stepsLine, small,
			ThemeColor.SUBTEXT, PageText.Align.LEFT);
		st.bar(g, rect(layout.stepsBar), state.stepProgress() / (double) GoGame.TILES_PER_JAR, ThemeColor.JAR_FILL,
			ThemeColor.XP_TRACK);
	}

	private void jars(Graphics2D g, PageContext ctx, PageText text, BagLayout layout, PanelState state)
	{
		List<JarType> shown = BagText.jarsShown(state);
		int cells = Math.min(shown.size(), layout.jarCells.length);
		if (cells == 0)
			return;

		for (int i = 0; i < cells; i++)
		{
			JarType type = shown.get(i);
			boolean selected = !state.autoJar() && type == state.selectedJar();
			int count = count(state.jars(), type);
			Rectangle box = layout.jarCells[i];
			cell(g, ctx, text, box, jarId(i), selected, JarIcons.source(type, JarIcons.pixels(g, side(box))), count,
				count > 0 || selected);
		}
	}

	/** Draws the switch of the automatic choice, lit while it is on. */
	private void autoButton(Graphics2D g, PageContext ctx, BagLayout layout, PanelState state)
	{
		Shape shape = ctx.style.outline(WindowStyle.Kind.BUTTON, rect(layout.autoButton));
		ctx.style.button(g, rect(layout.autoButton), BagText.autoLabel(state.autoJar()), state.autoJar(), false,
			ctx.buttonHover(ID_AUTO), ctx.buttonPress(ID_AUTO));
		if (ctx.focused && ID_AUTO.equals(ctx.highlight))
			ctx.style.focusRing(g, shape);
	}

	private void items(Graphics2D g, PageContext ctx, PageText text, BagLayout layout, PanelState state)
	{
		ItemType[] types = ItemType.values();
		for (int i = 0; i < types.length; i++)
		{
			int count = count(state.items(), types[i]);
			Rectangle box = layout.itemCells[i];
			cell(g, ctx, text, box, ITEM_PREFIX + i, false,
				ItemIcons.source(types[i], JarIcons.pixels(g, side(box))), count, count > 0);
		}
	}

	/** Draws each kind of held item the player has, under the jars. */
	private void held(Graphics2D g, PageContext ctx, PageText text, BagLayout layout, PanelState state, Font small)
	{
		if (layout.heldCells.length == 0)
			return;

		text.draw(g, "Held items", layout.heldHeading, small, ThemeColor.SUBTEXT, PageText.Align.LEFT);
		int place = 0;
		for (Map.Entry<HeldItem, Integer> owned : state.heldItems().entrySet())
		{
			if (place >= layout.heldCells.length)
				break;

			Rectangle box = layout.heldCells[place];
			cell(g, ctx, text, box, HELD_PREFIX + place, false,
				HeldIcons.source(owned.getKey(), JarIcons.pixels(g, side(box))), owned.getValue(), true);
			place++;
		}
	}

	private static int side(Rectangle cell)
	{
		return Math.max(1, Math.min(cell.width, cell.height) - CELL_PAD);
	}

	/** Where a cell's picture and count go, side by side. */
	static final class Spot
	{
		/** The side of the picture's square. */
		final int size;

		/** The left edge of the picture's square, which may reach past what it draws. */
		final double left;

		/** The left edge of the count. */
		final int countX;

		private Spot(int size, double left, int countX)
		{
			this.size = size;
			this.left = left;
			this.countX = countX;
		}
	}

	/**
	 * Places a picture and its count side by side in the middle of the cell, so the count never covers the picture and
	 * both stand on the plate behind them. The picture keeps its full size unless the count leaves too little room.
	 *
	 * @param cell the cell
	 * @param span where the picture starts and stops drawing, each as a share of its width
	 * @param wide the width of the count, or 0 when none is written
	 * @param margin the room to keep clear at the cell's right side, where a count is
	 * @return where they go
	 */
	static Spot spot(Rectangle cell, double[] span, int wide, int margin)
	{
		double drawn = Math.max(0.01, span[1] - span[0]);
		int size = side(cell);
		int gap = wide > 0 ? COUNT_GAP : 0;
		int clear = wide > 0 ? margin : 0;
		int room = cell.width - clear - gap - wide - 1;
		if (drawn * size > room)
			size = Math.max(MIN_ICON, (int) Math.floor(room / drawn));

		double picture = drawn * size;
		double centred = cell.x + (cell.width - picture - gap - wide) / 2.0;
		double furthest = cell.x + cell.width - clear - wide - gap - picture - 1;
		double start = Math.max(cell.x, Math.min(centred, furthest));
		int countX = (int) Math.ceil(start + picture) + COUNT_GAP;
		return new Spot(size, start - span[0] * size, countX);
	}

	/**
	 * @param count how many the player has
	 * @return what is written beside the picture: nothing for one, and thousands as {@code 1k}, so it always fits
	 */
	static String countLabel(int count)
	{
		if (count == 1)
			return "";

		return count < 1000 ? String.valueOf(count) : count / 1000 + "k";
	}

	/**
	 * @param image a picture
	 * @return where it starts and stops drawing, left to right, each as a share of its width
	 */
	static double[] drawnSpan(BufferedImage image)
	{
		int first = image.getWidth();
		int last = -1;
		for (int x = 0; x < image.getWidth(); x++)
		{
			for (int y = 0; y < image.getHeight(); y++)
			{
				if (image.getRGB(x, y) >>> 24 > DRAWN_ALPHA)
				{
					first = Math.min(first, x);
					last = x;
					break;
				}
			}
		}

		if (last < 0)
			return new double[] {0, 1};

		return new double[] {first / (double) image.getWidth(), (last + 1) / (double) image.getWidth()};
	}

	/**
	 * Draws one thing in the Bag: its picture, with its count beside the picture's lower right. A count of one is not
	 * written. Only the selected jar, and a jar under the mouse or the keyboard, gets a box behind it.
	 */
	private void cell(Graphics2D g, PageContext ctx, PageText text, Rectangle box, String id, boolean selected,
		BufferedImage icon, int count, boolean bright)
	{
		WindowStyle st = ctx.style;
		boolean pressable = id.startsWith(JAR_PREFIX);
		double hover = pressable ? ctx.hoverOf(id) : 0;
		double press = pressable ? ctx.pressOf(id) : 0;
		boolean focused = ctx.focused && id.equals(ctx.highlight);
		if (selected || focused || hover > 0 || press > 0)
		{
			Shape shape = st.cell(g, rect(box), selected, hover, press);
			if (focused)
				st.focusRing(g, shape);
		}

		Font small = st.font(WindowFonts.Face.SMALL, WindowFonts.SMALL_UNITS);
		FontMetrics metrics = g.getFontMetrics(small);
		String label = countLabel(count);
		int wide = label.isEmpty() ? 0 : metrics.stringWidth(label) + 1;
		int margin = Math.max(MIN_COUNT_MARGIN, st.skew(WindowStyle.Kind.CELL) + st.metrics().border);
		Spot spot = spot(box, spans.computeIfAbsent(icon, BagPainter::drawnSpan), wide, margin);
		Composite saved = g.getComposite();
		if (!bright)
			g.setComposite(AlphaComposite.SrcOver.derive((float) DIM));

		CrispImages.draw(g, icon, spot.left, box.y + (box.height - spot.size) / 2.0, spot.size);
		g.setComposite(saved);
		if (label.isEmpty())
			return;

		Rectangle words = new Rectangle(spot.countX, box.y + box.height / 2, wide, box.height - box.height / 2);
		ThemeColor ink = bright ? WindowStyle.rowText(selected) : ThemeColor.SUBTEXT;
		text.draw(g, label, words, small, ink, PageText.Align.LEFT);
	}

	private void eggs(Graphics2D g, PageContext ctx, PageText text, BagLayout layout, PanelState state, Font regular,
		Font small)
	{
		WindowStyle st = ctx.style;
		List<EggView> eggs = state.eggs();
		if (eggs.isEmpty())
		{
			text.draw(g, "No eggs yet", new Rectangle(layout.eggsHeading.x, layout.eggsHeading.y
				+ layout.eggsHeading.height, layout.eggsHeading.width, layout.eggsHeading.height), small,
				ThemeColor.SUBTEXT, PageText.Align.LEFT);
			return;
		}

		int used = state.tracker().count(TrackerView.Kind.EGG);
		for (int i = 0; i < layout.eggRows.length; i++)
		{
			EggView egg = eggs.get(i);
			Rectangle row = PinButton.rest(st, layout.eggRows[i], layout.eggLine);
			int half = layout.eggLine;
			text.draw(g, egg.label(), new Rectangle(row.x, row.y, row.width, half), small, ThemeColor.TEXT,
				PageText.Align.LEFT);
			String steps = egg.tilesLeft() <= 0 ? "Ready" : BagText.steps(egg.tilesLeft());
			text.draw(g, steps, new Rectangle(row.x, row.y, row.width, half), small, ThemeColor.SUBTEXT,
				PageText.Align.RIGHT);
			Rectangle bar = new Rectangle(row.x, row.y + half + 1, row.width, Math.max(3, st.metrics().bar / 2));
			st.xpBar(g, rect(bar), egg.progress());
			PinButton.paint(g, ctx, PinButton.bounds(st, layout.eggRows[i], layout.eggLine), PIN_PREFIX + i,
				egg.pinned(), PinButton.refusal(TrackerView.Kind.EGG, egg.pinned(), false, used) == null);
		}

		if (layout.eggsMore.width > 0)
			text.draw(g, "+" + (eggs.size() - layout.eggRows.length) + " more", layout.eggsMore, small,
				ThemeColor.SUBTEXT, PageText.Align.LEFT);
	}

	private static <T> int count(Map<T, Integer> owned, T key)
	{
		Integer found = owned.get(key);
		return found == null ? 0 : found;
	}

	private static Rectangle2D rect(Rectangle r)
	{
		return new Rectangle2D.Double(r.x, r.y, r.width, r.height);
	}

	/** How big a grid of cells draws its pictures and counts. */
	private static final class CountFit
	{
		private final int size;
		private final int pad;
		private final int right;
		private final Font font;

		private CountFit(int size, int pad, int right, Font font)
		{
			this.size = size;
			this.pad = pad;
			this.right = right;
			this.font = font;
		}
	}
}
