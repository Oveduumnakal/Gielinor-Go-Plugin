/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.Shape;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;

/**
 * Draws the two panels of the {@link BattleDemo}, Automatic and Turn based side by side. The one the pointer or the
 * keys are on, or else the selected one, is in colour and the other is darkened. With looping motion off each panel
 * lists its four beats instead. Holds no RuneLite types.
 */
final class BattleDemoPainter
{
	private static final String MINE = "Imp";
	private static final String FOE = "Chicken";
	private static final String[] TITLES = {"Automatic", "Turn based"};
	private static final String[] CONTROLS = {"Attack", "Item", "Catch"};
	private static final double BUTTON_UNITS = 22;
	private static final double BAR_UNITS = 6;
	private static final double DARK = 0.55;

	private BattleDemoPainter()
	{
	}

	/**
	 * @param st the style
	 * @param stage the room above the dialog box
	 * @return the two panels, automatic first
	 */
	static List<Rectangle> panels(WindowStyle st, Rectangle stage)
	{
		int gap = Math.max(2, st.metrics().pad / 2);
		int width = (stage.width - 3 * gap) / 2;
		List<Rectangle> boxes = new ArrayList<>();
		for (int i = 0; i < 2; i++)
			boxes.add(new Rectangle(stage.x + gap + i * (width + gap), stage.y + gap / 2, width, stage.height - gap));

		return boxes;
	}

	/**
	 * Paints both panels.
	 *
	 * @param g the graphics
	 * @param ctx what the frame needs
	 * @param stage the room above the dialog box
	 * @param flow where the intro stands
	 * @param ms how long the demo has run, in milliseconds
	 * @param cast where moving pictures come from
	 * @param pictures where still pictures are, or null for none
	 * @param text draws the words
	 */
	static void paint(Graphics2D g, PageContext ctx, Rectangle stage, IntroFlow flow, long ms, IntroPage.Cast cast,
		PortraitCache pictures, PageText text)
	{
		int lit = BattleDemo.lit(ctx.highlight, flow.turnBased());
		List<Rectangle> boxes = panels(ctx.style, stage);
		for (int i = 0; i < boxes.size(); i++)
		{
			WindowStyle st = ctx.style;
			String id = IntroPage.optionId(i);
			boolean selected = flow.turnBased() == (i == 1);
			Rectangle box = boxes.get(i);
			Shape shape = st.row(g, rect(box), false, ctx.hoverOf(id), ctx.pressOf(id));
			ThemeColor colour = WindowStyle.rowText(false);
			Font bold = st.font(WindowFonts.Face.BOLD, WindowFonts.SMALL_UNITS);
			int row = g.getFontMetrics(bold)
				.getHeight();
			int pad = Math.max(2, st.metrics().pad / 3);
			Rectangle inner = new Rectangle(box.x + st.metrics().slant / 2 + pad, box.y + pad / 2,
				box.width - st.metrics().slant - 2 * pad, box.height - pad);
			text.draw(g, TITLES[i], new Rectangle(inner.x, inner.y, inner.width, row), bold, colour,
				PageText.Align.CENTER);
			Rectangle rest = new Rectangle(inner.x, inner.y + row, inner.width, Math.max(0, inner.height - row));
			if (ctx.mode.loops())
				scene(g, ctx, rest, i == 1, BattleDemo.at(i == 1, ms), cast, pictures, colour, text);
			else
				list(g, st, rest, i == 1, colour, text);

			if (i != lit)
			{
				g.setColor(WindowTheme.fade(Color.BLACK, DARK));
				g.fill(shape);
			}

			if (selected)
				st.focusRing(g, shape, ThemeColor.ACCENT);

			if (ctx.focused && id.equals(ctx.highlight))
				st.focusRing(g, shape);
		}
	}

	private static void list(Graphics2D g, WindowStyle st, Rectangle room, boolean turnBased, ThemeColor colour,
		PageText text)
	{
		Font small = st.font(WindowFonts.Face.SMALL, WindowFonts.SMALL_UNITS);
		int row = g.getFontMetrics(small)
			.getHeight();
		int y = room.y + Math.max(0, (room.height - BattleDemo.BEATS * row) / 2);
		for (int i = 0; i < BattleDemo.BEATS; i++)
		{
			text.draw(g, BattleDemo.caption(turnBased, i), new Rectangle(room.x, y, room.width, row), small, colour,
				PageText.Align.CENTER);
			y += row;
		}
	}

	private static void scene(Graphics2D g, PageContext ctx, Rectangle room, boolean turnBased, BattleDemo.Frame frame,
		IntroPage.Cast cast, PortraitCache pictures, ThemeColor colour, PageText text)
	{
		WindowStyle st = ctx.style;
		Font small = st.font(WindowFonts.Face.SMALL, WindowFonts.SMALL_UNITS);
		FontMetrics sm = g.getFontMetrics(small);
		int button = st.px(BUTTON_UNITS);
		int bar = Math.max(3, st.px(BAR_UNITS));
		int gap = Math.max(2, st.metrics().pad / 4);
		Rectangle caption = new Rectangle(room.x, room.y + room.height - sm.getHeight(), room.width, sm.getHeight());
		int buttons = caption.y - gap - button;
		int bars = buttons - gap - bar;
		int half = room.width / 2;
		int side = Math.max(0, Math.min(half - 2 * gap, bars - gap - room.y));
		int top = bars - gap - side;
		double mineX = room.x + (half - side) / 2.0;
		double foeX = room.x + half + (room.width - half - side) / 2.0;
		double reach = Math.max(0, foeX - mineX - side) / 2 + side * 0.1;

		creature(g, ctx, cast, pictures, MINE, mineX + frame.mineLunge * reach, top, side);
		st.hpBar(g, new Rectangle2D.Double(mineX, bars, side, bar), frame.mineHp);
		double ballSide = side * 0.4;
		if (frame.jar >= 1.0)
		{
			JarIcons.draw(g, JarType.BRONZE, (int) (foeX + (side - ballSide) / 2), (int) (top + side - ballSide),
				(int) ballSide);
		}
		else
		{
			Graphics2D turned = (Graphics2D) g.create();
			if (frame.foeDown)
				turned.rotate(Math.PI / 2, foeX + side / 2.0, top + side * 0.65);

			creature(turned, ctx, cast, pictures, FOE, foeX - frame.foeLunge * reach, top, side);
			turned.dispose();
			if (frame.jar >= 0)
			{
				double x = mineX + (foeX - mineX) * frame.jar + (side - ballSide) / 2;
				double y = top + (side - ballSide) * frame.jar - Math.sin(Math.PI * frame.jar) * side * 0.3;
				JarIcons.draw(g, JarType.BRONZE, (int) x, (int) Math.max(room.y, y), (int) ballSide);
			}
		}

		st.hpBar(g, new Rectangle2D.Double(foeX, bars, side, bar), frame.foeHp);
		controls(g, st, new Rectangle(room.x, buttons, room.width, button), turnBased, frame);
		text.draw(g, BattleDemo.caption(turnBased, frame.beat), caption, small, colour, PageText.Align.CENTER);
	}

	private static void creature(Graphics2D g, PageContext ctx, IntroPage.Cast cast, PortraitCache pictures,
		String name, double x, double y, int side)
	{
		IdleStrip moving = cast.creature(name, 0);
		if (moving != null)
		{
			PortraitFrame.scaled(g, moving.at(ctx.now), x, y, side);
			return;
		}

		BufferedImage still = pictures == null ? null : pictures.image(name, 0);
		if (still != null && side > 0)
			CrispImages.draw(g, still, x, y, side);
	}

	/** Turn based shows its three buttons; automatic shows only the one bubble there is to click, if any. */
	private static void controls(Graphics2D g, WindowStyle st, Rectangle row, boolean turnBased,
		BattleDemo.Frame frame)
	{
		int gap = Math.max(2, st.metrics().pad / 4);
		int width = (row.width - 2 * gap) / 3;
		Rectangle middle = new Rectangle(row.x + width + gap, row.y, width, row.height);
		if (!frame.controls)
		{
			button(g, st, middle, "Battle", frame.press == BattleDemo.Press.BATTLE);
		}
		else if (turnBased)
		{
			BattleDemo.Press[] presses = {BattleDemo.Press.ATTACK, BattleDemo.Press.HEAL, BattleDemo.Press.JAR};
			for (int i = 0; i < CONTROLS.length; i++)
				button(g, st, new Rectangle(row.x + i * (width + gap), row.y, width, row.height), CONTROLS[i],
					frame.press == presses[i]);
		}
		else if (frame.beat == 1)
		{
			button(g, st, middle, "Bag", frame.press == BattleDemo.Press.HEAL);
		}
		else if (frame.beat == 3 && frame.jar < 0)
		{
			button(g, st, middle, "Jar", frame.press == BattleDemo.Press.JAR);
		}
	}

	private static void button(Graphics2D g, WindowStyle st, Rectangle box, String label, boolean pressed)
	{
		st.button(g, rect(box), label, pressed, false, pressed ? 1.0 : 0.0, pressed ? 1.0 : 0.0);
	}

	private static Rectangle2D rect(Rectangle r)
	{
		return new Rectangle2D.Double(r.x, r.y, r.width, r.height);
	}
}
