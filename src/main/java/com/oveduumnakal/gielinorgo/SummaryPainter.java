/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Composite;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.Shape;
import java.awt.Stroke;
import java.awt.geom.AffineTransform;
import java.awt.geom.Rectangle2D;
import java.util.List;

/**
 * Paints the Summary page of one creature, in two columns. Left: the header pill with the round style badge, the
 * image box with the chips along its top edge, and the Description box with its "Grows into..." line. Right: the
 * Stats box, the Nature box with the bond hearts under it, and the Moves box; the action buttons run along the foot.
 * The words come from {@link SummaryContent} and the boxes from {@link SummaryLayout}. In full motion the portrait
 * grows out of the row it was opened from, the stat bars fill one after another and the move pills pop in one by
 * one; in the other modes everything is simply there. The health bar is as long as the creature's health roll, like
 * the other stat bars, and always in the health green, since it says nothing about the health it has now. All text is
 * drawn through {@link PageText}. Holds no RuneLite types.
 */
final class SummaryPainter
{
	private static final double HELD_UNITS = 26;
	private static final Color HELD_PLATE = new Color(0, 0, 0, 150);

	/** The tooltip of the portrait and name area. */
	static final String HEADER_TIP = "Right-click or press Enter for the creature's menu";

	/** The id of the tooltip over the Stats box, which says each stat's roll and net change. */
	static final String ID_STATS = "summary:stats";

	/** The id of the tooltip over the bond hearts. */
	static final String ID_BOND = "summary:bond";

	/** The heading of the Stats box. */
	static final String STATS_HEADING = "Stats";

	/** The heading of the Nature box. */
	static final String NATURE_HEADING = "Nature";

	/** The heading of the Moves box. */
	static final String MOVES_HEADING = "Moves";

	/** The heading of the Description box. */
	static final String DESCRIPTION_HEADING = "Description";

	private final PortraitCache pictures;
	private SummaryScene scene;
	private IdleStrip.Source idle;
	private final PageText.Sink sink;

	/**
	 * Creates the painter.
	 *
	 * @param pictures where creature pictures are
	 * @param sink hears every string drawn, for tests
	 */
	SummaryPainter(PortraitCache pictures, PageText.Sink sink)
	{
		this.pictures = pictures;
		this.sink = sink;
	}

	/**
	 * Paints the page.
	 *
	 * @param g the graphics
	 * @param ctx the frame's facts
	 * @param layout where everything is
	 * @param content what the page says
	 * @param enabled for each button in the order of {@link SummaryLayout#labels()}, whether it can be pressed
	 * @param openedMs when the page opened, in milliseconds
	 * @param origin the portrait box of the row the page grew out of, or null to grow from the middle
	 */
	void paint(Graphics2D g, PageContext ctx, SummaryLayout layout, SummaryContent content, boolean[] enabled,
		long openedMs, Rectangle origin)
	{
		Shape savedClip = g.getClip();
		g.clipRect(ctx.body.x, ctx.body.y, ctx.body.width, ctx.body.height);
		long since = ctx.now - openedMs;
		long growMs = ctx.mode.moveMs(WindowTimes.SUMMARY_GROW);
		double grow = growMs <= 0 ? 1.0 : Easing.OUT_CUBIC.apply(Math.min(1.0, (double) since / growMs));
		left(g, ctx, layout, content, grow, origin);
		Composite saved = PageContext.fade(g, ctx.mode.fades() ? Math.max(0.2, grow) : 1.0);
		description(g, ctx, layout, content);
		stats(g, ctx, layout, content, since);
		nature(g, ctx, layout, content);
		bond(g, ctx, layout, content);
		moves(g, ctx, layout, content, since);
		g.setComposite(saved);
		buttons(g, ctx, layout, enabled);
		g.setClip(savedClip);
	}

	/**
	 * Lets the creature move while it stands.
	 *
	 * @param strips where idle loops come from, or null for still pictures
	 */
	void idle(IdleStrip.Source strips)
	{
		this.idle = strips;
	}

	/**
	 * Puts biome backgrounds behind the creature.
	 *
	 * @param backgrounds what paints them, or null for the plain portrait
	 */
	void scenery(SummaryScene backgrounds)
	{
		this.scene = backgrounds;
	}

	private void left(Graphics2D g, PageContext ctx, SummaryLayout layout, SummaryContent content, double grow,
		Rectangle origin)
	{
		WindowStyle st = ctx.style;
		Rectangle target = layout.portrait;
		if (target.width > 0 && target.height > 0)
		{
			Rectangle from = origin == null ? shrunk(target) : origin;
			double x = from.x + (target.x - from.x) * grow;
			double y = from.y + (target.y - from.y) * grow;
			double w = from.width + (target.width - from.width) * grow;
			double h = from.height + (target.height - from.height) * grow;
			double bob = Loop.wave(ctx.mode, ctx.now, WindowTimes.PORTRAIT_BOB, 0) * st.scale();
			Rectangle2D box = new Rectangle2D.Double(x, y, w, h);
			double top = layout.chips.y + layout.chips.height;
			RowModel row = content.row();
			CreatureView view = row.view();
			IdleStrip moving = idle == null || !ctx.mode.loops() ? null : idle.strip(row.species(), view.npcId());
			double lift = moving == null ? bob : 0;
			WindowDepth depth = st.depth();
			Shape frame = depth.shows(WindowDepth.Element.PANEL) ? st.panelShape(box) : null;
			if (frame != null)
				depth.under(g, WindowDepth.Element.PANEL, frame, WindowDepth.Pane.SUMMARY_PORTRAIT);

			if (scene == null || !scene.paint(g, ctx, pictures, content.row(), new Rectangle2D[] {box, target}, top,
				lift, moving))
				PortraitFrame.paint(g, st, pictures, content.row(), box, st.pictureSkew(), lift, ctx.now,
					ctx.mode, moving);

			if (frame != null)
				depth.over(g, WindowDepth.Element.PANEL, frame, WindowDepth.Pane.SUMMARY_PORTRAIT);
		}

		header(g, ctx, layout, content);
		chips(g, ctx, layout, content);
		CreatureView shown = content.row().view();
		held(g, ctx, layout, shown.held());
		if (ctx.focused && WindowPages.ID_SUMMARY_MENU.equals(ctx.highlight))
			st.focusRing(g, st.outline(WindowStyle.Kind.PANEL, new Rectangle2D.Double(layout.left.x, layout.left.y,
				layout.left.width, layout.left.height)));
	}

	/** Names what the creature holds, with its picture, along the bottom of the portrait. */
	private void held(Graphics2D g, PageContext ctx, SummaryLayout layout, HeldItem item)
	{
		Rectangle box = layout.portrait;
		if (item == null || box.width <= 0 || box.height <= 0)
			return;

		WindowStyle st = ctx.style;
		Font small = st.font(WindowFonts.Face.SMALL, WindowFonts.SMALL_UNITS);
		int size = (int) Math.round(HELD_UNITS * st.scale());
		int pad = Math.max(2, size / 8);
		FontMetrics metrics = g.getFontMetrics(small);
		int width = Math.min(box.width - 2 * pad, size + metrics.stringWidth(item.label()) + 3 * pad);
		Rectangle plate = new Rectangle(box.x + pad, box.y + box.height - size - 2 * pad, width, size + pad);
		g.setColor(HELD_PLATE);
		g.fillRoundRect(plate.x, plate.y, plate.width, plate.height, size / 3, size / 3);
		HeldIcons.draw(g, item, plate.x + pad / 2.0, plate.y + pad / 2.0, size);
		st.text(g, item.label(), plate.x + size + pad,
			plate.y + (plate.height + metrics.getAscent() - metrics.getDescent()) / 2, small, Color.WHITE);
	}

	private static Rectangle shrunk(Rectangle target)
	{
		int w = target.width * 6 / 10;
		int h = target.height * 6 / 10;
		return new Rectangle(target.x + (target.width - w) / 2, target.y + (target.height - h) / 2, w, h);
	}

	private void header(Graphics2D g, PageContext ctx, SummaryLayout layout, SummaryContent content)
	{
		Rectangle box = layout.header;
		if (box.height <= 0 || box.width <= 0)
			return;

		WindowStyle st = ctx.style;
		PageText text = new PageText(st, sink);
		int d = box.height;
		Shape pill = st.outline(WindowStyle.Kind.CHIP, new Rectangle2D.Double(box.x + d / 2.0, box.y,
			Math.max(0, box.width - d / 2.0), box.height));
		st.card(g, pill, WindowDepth.Pane.SUMMARY_NAME_BAR);
		Shape badge = st.outline(WindowStyle.Kind.CHIP, new Rectangle2D.Double(box.x, box.y, d, d));
		st.accentChip(g, badge);
		double icon = d * 0.62;
		g.setColor(st.color(ThemeColor.CHIP_ACCENT_TEXT));
		Icons.style(g, content.style(), box.x + (d - icon) / 2.0, box.y + (d - icon) / 2.0, icon);

		int pad = Math.max(3, st.metrics().pad / 2);
		int x0 = box.x + d + pad;
		int end = box.x + box.width - d / 2 - pad;
		Font small = st.font(WindowFonts.Face.SMALL, WindowFonts.SMALL_UNITS);
		Font bold = st.font(WindowFonts.Face.BOLD, WindowFonts.BODY_UNITS);
		FontMetrics bm = g.getFontMetrics(bold);
		int levelW = bm.stringWidth(content.levelBadge());
		int levelX = Math.max(x0, end - levelW);
		text.draw(g, content.levelBadge(), new Rectangle(levelX, box.y, Math.max(0, end - levelX), box.height), bold,
			ThemeColor.TEXT, PageText.Align.RIGHT);
		int icons = content.gender() == null ? 0 : Math.max(8, box.height / 2);
		int nameRoom = Math.max(0, levelX - pad - x0 - (icons > 0 ? icons + pad : 0));
		Font title = text.nameFont(g, content.title(), nameRoom, WindowFonts.BODY_UNITS);
		String shown = text.draw(g, content.title(), new Rectangle(x0, box.y, nameRoom, box.height), title,
			ThemeColor.TEXT, PageText.Align.LEFT);
		int x = x0 + g.getFontMetrics(title).stringWidth(shown) + pad;
		if (icons > 0 && x + icons <= levelX)
		{
			g.setColor(GenderColors.of(content.gender(), st.brightUnder(false)));
			Icons.gender(g, content.gender(), x, box.y + (box.height - icons) / 2.0, icons);
			x += icons + pad;
		}

		if (!content.subtitle().isEmpty() && levelX - pad - x > 0)
			text.draw(g, content.subtitle(), new Rectangle(x, box.y, levelX - pad - x, box.height), small,
				ThemeColor.SUBTEXT, PageText.Align.LEFT);
	}

	private void chips(Graphics2D g, PageContext ctx, SummaryLayout layout, SummaryContent content)
	{
		Rectangle box = layout.chips;
		WindowStyle st = ctx.style;
		int x = box.x + st.metrics().chipSlant;
		int gap = Math.max(2, st.metrics().pad / 3);
		for (SummaryContent.Chip chip : content.chipRow())
		{
			int w = st.chipWidth(g, chip.label());
			if (box.height < st.metrics().chipHeight || x + w > box.x + box.width)
				return;

			if (scene != null && !chip.style())
				scene.frost(g, st.outline(WindowStyle.Kind.CHIP, new Rectangle2D.Double(x, box.y, w,
					st.metrics().chipHeight)));

			st.chip(g, x, box.y, chip.label(), chip.style(), WindowDepth.Pane.SUMMARY_TYPE_BADGES);
			x += w + gap + st.metrics().chipSlant;
		}
	}

	/**
	 * Paints a box with its heading centred along the top and a line under it.
	 *
	 * @return whether the box has any room, so the caller paints its content
	 */
	private boolean frame(Graphics2D g, WindowStyle st, SummaryLayout layout, Rectangle box, String heading,
		WindowDepth.Pane pane)
	{
		if (box.height < layout.headingH || box.width <= 0)
			return false;

		st.panel(g, new Rectangle2D.Double(box.x, box.y, box.width, box.height), pane);
		Font bold = st.font(WindowFonts.Face.SMALL, WindowFonts.SMALL_UNITS);
		new PageText(st, sink).draw(g, heading, layout.heading(box), bold, ThemeColor.TEXT, PageText.Align.CENTER);
		g.setColor(st.color(ThemeColor.PANEL_BORDER));
		Rectangle rule = layout.inside(box, box.y + layout.headingH, Math.max(1, st.metrics().border / 2));
		g.fill(rule);
		return true;
	}

	private void stats(Graphics2D g, PageContext ctx, SummaryLayout layout, SummaryContent content, long since)
	{
		WindowStyle st = ctx.style;
		if (!frame(g, st, layout, layout.stats, STATS_HEADING, WindowDepth.Pane.SUMMARY_STATS))
			return;

		PageText text = new PageText(st, sink);
		Font small = st.font(WindowFonts.Face.SMALL, WindowFonts.SMALL_UNITS);
		FontMetrics sm = g.getFontMetrics(small);
		List<SummaryContent.BarLine> bars = content.bars();
		long fillMs = ctx.mode.moveMs(WindowTimes.SUMMARY_GROW);
		int labelW = sm.stringWidth("Attack");
		int valueW = Math.max(sm.stringWidth("100%"), sm.stringWidth("+5"));
		int gap = Math.max(2, layout.pad);
		for (int i = 0; i < bars.size() && i < SummaryLayout.BAR_ROWS; i++)
		{
			SummaryContent.BarLine line = bars.get(i);
			Rectangle row = layout.statRow(i);
			text.draw(g, line.label(), new Rectangle(row.x, row.y, labelW, row.height), small, ThemeColor.TEXT,
				PageText.Align.LEFT);
			Rectangle val = new Rectangle(row.x + row.width - valueW, row.y, valueW, row.height);
			text.draw(g, line.valueText(), val, small, ThemeColor.SUBTEXT, PageText.Align.RIGHT);
			int barX = row.x + labelW + gap;
			int barW = Math.max(0, val.x - gap - barX);
			double t = fillMs <= 0 ? 1.0 : Math.max(0.0, Math.min(1.0,
				(double) (since - (long) i * WindowTimes.SUMMARY_STAGGER) / fillMs));
			int barH = Math.max(3, Math.min(st.metrics().bar * 3 / 4, row.height - 2));
			Rectangle2D bar = new Rectangle2D.Double(barX, row.y + (row.height - barH) / 2.0, barW, barH);
			double fill = line.fraction() * Easing.OUT_CUBIC.apply(t);
			if (barW > 0 && i == 0)
				st.bar(g, bar, fill, ThemeColor.HP_FILL, ThemeColor.HP_TRACK);
			else if (barW > 0)
				st.xpBar(g, bar, fill);
		}
	}

	private void nature(Graphics2D g, PageContext ctx, SummaryLayout layout, SummaryContent content)
	{
		WindowStyle st = ctx.style;
		Rectangle box = layout.nature;
		if (!frame(g, st, layout, box, NATURE_HEADING, WindowDepth.Pane.SUMMARY_NATURE))
			return;

		PageText text = new PageText(st, sink);
		Font small = st.font(WindowFonts.Face.SMALL, WindowFonts.SMALL_UNITS);
		int lineH = g.getFontMetrics(small).getHeight();
		int y = box.y + layout.headingH + layout.pad;
		if (y + lineH > box.y + box.height)
			return;

		text.draw(g, content.natureName(), layout.inside(box, y, lineH), small, ThemeColor.TEXT, PageText.Align.LEFT);
		y += lineH;
		for (String effect : content.natureLines())
		{
			if (y + lineH > box.y + box.height)
				return;

			text.draw(g, effect, layout.inside(box, y, lineH), small, ThemeColor.SUBTEXT, PageText.Align.LEFT);
			y += lineH;
		}
	}

	/**
	 * Gives the outline colours of a move's pill by the kind of attack. Melee is a red family, a hue for each style: an
	 * orange-red for stab, red for slash, a magenta-crimson for crush. Ranged is green and magic is blue.
	 *
	 * @param style the move's combat style
	 * @return the three colours of the outline, light, middle and dark
	 */
	static Color[] moveOutline(CombatType style)
	{
		switch (style)
		{
			case STAB:
				return GlassTokens.OUTLINE_STAB;
			case CRUSH:
				return GlassTokens.OUTLINE_CRUSH;
			case RANGED:
				return GlassTokens.OUTLINE_RANGED;
			case MAGIC:
				return GlassTokens.OUTLINE_MAGIC;
			default:
				return GlassTokens.OUTLINE_SLASH;
		}
	}

	private void bond(Graphics2D g, PageContext ctx, SummaryLayout layout, SummaryContent content)
	{
		Rectangle box = layout.bond;
		if (box.height < 6 || box.width <= 0)
			return;

		WindowStyle st = ctx.style;
		Shape pill = st.outline(WindowStyle.Kind.CHIP, new Rectangle2D.Double(box.x, box.y, box.width, box.height));
		st.card(g, pill, WindowDepth.Pane.SUMMARY_HEARTS);
		int hearts = BondRules.MAX_HEARTS;
		int between = 2;
		int size = Math.max(4, Math.min(box.height - 2 * Math.max(1, layout.pad / 2),
			(box.width - 2 * layout.pad - (hearts - 1) * between) / hearts));
		int total = hearts * size + (hearts - 1) * between;
		int x = box.x + (box.width - total) / 2;
		int y = box.y + (box.height - size) / 2;
		boolean full = content.hearts() >= hearts;
		for (int i = 0; i < hearts; i++)
			st.heart(g, Icons.heart(x + i * (size + between), y, size), i < content.hearts(), full);
	}

	private void description(Graphics2D g, PageContext ctx, SummaryLayout layout, SummaryContent content)
	{
		WindowStyle st = ctx.style;
		Rectangle box = layout.description;
		if (!frame(g, st, layout, box, DESCRIPTION_HEADING, WindowDepth.Pane.SUMMARY_DESCRIPTION))
			return;

		PageText text = new PageText(st, sink);
		Font small = st.font(WindowFonts.Face.SMALL, WindowFonts.SMALL_UNITS);
		Rectangle body = layout.descriptionText();
		if (body.height > 0)
			text.drawWrapped(g, content.description(), body, small, ThemeColor.SUBTEXT);

		Rectangle grows = layout.growsLine();
		String right = content.evolvesWhen() != null ? content.evolvesWhen() : content.caught();
		int rightW = right.isEmpty() ? 0 : Math.min(g.getFontMetrics(small).stringWidth(right), grows.width / 2);
		int gap = rightW > 0 ? layout.pad : 0;
		text.draw(g, content.evolution(), new Rectangle(grows.x, grows.y, grows.width - rightW - gap, grows.height),
			small, ThemeColor.TEXT, PageText.Align.LEFT);
		if (rightW > 0)
			text.draw(g, right, new Rectangle(grows.x + grows.width - rightW, grows.y, rightW, grows.height), small,
				ThemeColor.SUBTEXT, PageText.Align.RIGHT);
	}

	private void moves(Graphics2D g, PageContext ctx, SummaryLayout layout, SummaryContent content, long since)
	{
		WindowStyle st = ctx.style;
		Rectangle box = layout.moves;
		if (!frame(g, st, layout, box, MOVES_HEADING, WindowDepth.Pane.SUMMARY_MOVES))
			return;

		PageText text = new PageText(st, sink);
		if (ctx.focused && WindowPages.ID_MOVES.equals(ctx.highlight))
			st.focusRing(g, st.outline(WindowStyle.Kind.PANEL, new Rectangle2D.Double(box.x, box.y, box.width,
				box.height)));

		Font regular = st.font(WindowFonts.Face.REGULAR, WindowFonts.BODY_UNITS);
		Font small = st.font(WindowFonts.Face.SMALL, WindowFonts.SMALL_UNITS);
		List<SummaryContent.MoveLine> moves = content.moves();
		long popMs = ctx.mode.moveMs(WindowTimes.SUMMARY_GROW);
		if (moves.isEmpty() && content.pendingMove() == null)
			text.draw(g, SummaryContent.NO_MOVES, layout.movePill(0), small, ThemeColor.SUBTEXT, PageText.Align.LEFT);

		for (int i = 0; i < SummaryContent.MAX_MOVES; i++)
		{
			boolean pendingPill = i == moves.size() && content.pendingMove() != null;
			if (i >= moves.size() && !pendingPill)
				continue;

			Rectangle pill = layout.movePill(i);
			double t = popMs <= 0 ? 1.0 : Math.max(0.0, Math.min(1.0,
				(double) (since - (long) i * WindowTimes.SUMMARY_STAGGER) / popMs));
			AffineTransform at = g.getTransform();
			Composite saved = PageContext.fade(g, t);
			double pop = popMs <= 0 ? 1.0 : 0.8 + 0.2 * Easing.OUT_BACK.apply(t);
			g.translate(pill.getCenterX(), pill.getCenterY());
			g.scale(pop, pop);
			g.translate(-pill.getCenterX(), -pill.getCenterY());
			Shape shape = st.outline(WindowStyle.Kind.CHIP, new Rectangle2D.Double(pill.x, pill.y, pill.width,
				pill.height));
			if (pendingPill || i >= moves.size())
				st.chipBody(g, shape, WindowDepth.Pane.SUMMARY_MOVE_PILLS);
			else
				st.chipBody(g, shape, moveOutline(moves.get(i).style()), WindowDepth.Pane.SUMMARY_MOVE_PILLS);

			int icon = Math.max(4, pill.height * 6 / 10);
			int inset = Math.max(3, (pill.height - icon) / 2 + 2);
			double iconY = pill.y + (pill.height - icon) / 2.0;
			Rectangle name = new Rectangle(pill.x + inset + icon + inset, pill.y,
				Math.max(0, pill.width - 2 * inset - icon - inset), pill.height);
			Rectangle close = tight(pill, inset, icon);
			if (pendingPill)
			{
				g.setColor(st.color(ThemeColor.GOLD));
				g.fill(Icons.star(pill.x + inset + icon / 2.0, iconY + icon / 2.0, icon / 2.0 + 1));
				String words = content.pendingMove();
				if (!fitsPill(g, st, words, close.width))
					words = words.substring(SummaryContent.NEW_MOVE_PREFIX.length());

				moveName(g, st, text, words, name, close, ThemeColor.TEXT);
			}
			else
			{
				SummaryContent.MoveLine move = moves.get(i);
				g.setColor(st.color(ThemeColor.CHIP_TEXT));
				Icons.style(g, move.style(), pill.x + inset, iconY, icon);
				moveName(g, st, text, move.name(), name, close, ThemeColor.CHIP_TEXT);
			}

			g.setComposite(saved);
			g.setTransform(at);
		}

		if (content.pendingMove() != null && moves.size() >= SummaryContent.MAX_MOVES)
		{
			double r = Math.max(4.0, g.getFontMetrics(regular).getHeight() / 3.0);
			g.setColor(st.color(ThemeColor.GOLD));
			Rectangle top = layout.inside(box, box.y + 1, (int) Math.ceil(2 * r));
			g.fill(Icons.star(top.x + top.width - r, box.y + r + 1, r));
		}
	}

	/**
	 * Gives a pill's room for words when they do not fit the usual room: closer to the icon and the pill's end.
	 *
	 * @param pill the pill
	 * @param inset the pill's usual inset
	 * @param icon the side of its icon
	 * @return the wider room
	 */
	private static Rectangle tight(Rectangle pill, int inset, int icon)
	{
		int x = pill.x + inset + icon + inset / 2;
		return new Rectangle(x, pill.y, Math.max(0, pill.x + pill.width - inset / 2 - x), pill.height);
	}

	private static boolean fitsPill(Graphics2D g, WindowStyle st, String words, int room)
	{
		Font small = st.font(WindowFonts.Face.SMALL, WindowFonts.BODY_UNITS);
		return g.getFontMetrics(small).stringWidth(words) <= room;
	}

	/**
	 * Draws the words of a move pill: in the regular font while they fit, else in the small one, which also takes
	 * the pill's wider room when it needs it (#772).
	 */
	private static void moveName(Graphics2D g, WindowStyle st, PageText text, String words, Rectangle usual,
		Rectangle tight, ThemeColor colour)
	{
		Font font = st.font(WindowFonts.Face.REGULAR, WindowFonts.BODY_UNITS);
		if (g.getFontMetrics(font).stringWidth(words) > usual.width)
			font = st.font(WindowFonts.Face.SMALL, WindowFonts.BODY_UNITS);

		Rectangle room = g.getFontMetrics(font).stringWidth(words) <= usual.width ? usual : tight;
		text.draw(g, words, room, font, colour, PageText.Align.LEFT);
	}

	private void buttons(Graphics2D g, PageContext ctx, SummaryLayout layout, boolean[] enabled)
	{
		WindowStyle st = ctx.style;
		String[] labels = layout.labels();
		for (int i = 0; i < labels.length; i++)
		{
			String id = WindowPages.summaryButtonId(i);
			Rectangle b = layout.buttons[i];
			Rectangle2D shape = new Rectangle2D.Double(b.x, b.y, b.width, b.height);
			st.button(g, shape, labels[i], false, !enabled[i], ctx.buttonHover(id), ctx.buttonPress(id),
				WindowDepth.Pane.SUMMARY_BUTTONS);
			if (ctx.focused && id.equals(ctx.highlight))
				st.focusRing(g, st.outline(WindowStyle.Kind.BUTTON, shape));
		}
	}
}
