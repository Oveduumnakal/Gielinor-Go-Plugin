/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.util.function.Function;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

/**
 * Pins the readability of the labels of the glass looks (#324, #721): the window is painted as the game paints it,
 * tinted glass with no wash of the scene, over white, snow, black and other scenes; each element is painted inside it
 * without its label, and the average colour behind the label's place must reach the contrast the label's colour needs.
 */
public class GlassContrastTest
{
	private static final int[] SCENES = {0xFFFFFF, 0xF7FAFF, 0x000000, 0x808080, 0xFFFF00, 0x80C0FF, 0xF4F1E8};
	private static final WindowTheme[] THEMES = {WindowTheme.RUNELITE_GLASS, WindowTheme.RUNELITE_GLASS_STEEL};
	private static final int W = 520;
	private static final int H = 420;
	private static final Rectangle WINDOW = new Rectangle(60, 40, 400, 340);

	/** Paints one element without its label. */
	private interface Element
	{
		void paint(Graphics2D g, WindowStyle st, Rectangle2D box);
	}

	private static BufferedImage sceneOf(int rgb)
	{
		BufferedImage image = WidgetKit.canvas(W, H);
		Graphics2D g = image.createGraphics();
		g.setColor(new Color(rgb));
		g.fillRect(0, 0, W, H);
		g.dispose();
		return image;
	}

	private static Color average(BufferedImage image, Rectangle2D region)
	{
		long r = 0;
		long gr = 0;
		long b = 0;
		int n = 0;
		for (int y = (int) region.getMinY(); y < region.getMaxY(); y++)
		{
			for (int x = (int) region.getMinX(); x < region.getMaxX(); x++)
			{
				int p = image.getRGB(x, y);
				r += p >> 16 & 0xFF;
				gr += p >> 8 & 0xFF;
				b += p & 0xFF;
				n++;
			}
		}

		return new Color((int) (r / n), (int) (gr / n), (int) (b / n));
	}

	private static void check(String what, Function<WindowStyle, Color> text, double minimum, int down,
		Element element)
	{
		for (WindowTheme theme : THEMES)
		{
			for (int scene : SCENES)
			{
				WindowStyle st = WindowStyle.of(theme, 1.0).withWashes(WashSource.NONE);
				BufferedImage image = sceneOf(scene);
				Graphics2D g = WidgetKit.graphics(image);
				st.windowOn(g, WINDOW, "window");
				Rectangle2D box = new Rectangle2D.Double(WINDOW.x + 90, WINDOW.y + down, 130, 34);
				element.paint(g, st, box);
				g.dispose();
				Rectangle2D label = new Rectangle2D.Double(box.getX() + box.getWidth() * 0.25,
					box.getY() + box.getHeight() * 0.25, box.getWidth() * 0.5, box.getHeight() * 0.5);
				double ratio = WindowTheme.contrast(text.apply(st), average(image, label));
				assertTrue(String.format("%s, %s over %06X: %.2f, needs %.1f", what, theme, scene, ratio, minimum),
					ratio >= minimum);
			}
		}
	}

	private static void check(String what, ThemeColor text, double minimum, Element element)
	{
		check(what, st -> st.textColor(text), minimum, 120, element);
	}

	/** Checks a text colour on every surface small text sits on, near the top of the window where glass is lightest. */
	private static void checkSmall(String what, Function<WindowStyle, Color> text, double minimum)
	{
		for (int down : new int[] {6, 120})
		{
			check(what + " on the window", text, minimum, down, (g, st, box) ->
			{
			});
			check(what + " on a panel", text, minimum, down, (g, st, box) -> st.panel(g, box));
			check(what + " on a card", text, minimum, down, (g, st, box) -> st.card(g, box));
			check(what + " on a row", text, minimum, down, (g, st, box) -> st.row(g, box, false, 0, 0));
			check(what + " on a hovered row", text, minimum, down, (g, st, box) -> st.row(g, box, false, 1, 0));
			check(what + " on a pinned box", text, minimum, down,
				(g, st, box) -> st.pinnedOn(g, WINDOW, "tracker"));
		}
	}

	@Test
	public void theSmallTextReadsOverSnow()
	{
		checkSmall("TEXT", st -> st.textColor(ThemeColor.TEXT), 4.5);
		checkSmall("SUBTEXT", st -> st.textColor(ThemeColor.SUBTEXT), 4.5);
		checkSmall("ACCENT", st -> st.textColor(ThemeColor.ACCENT), 4.5);
		checkSmall("HP_FILL", st -> st.textColor(ThemeColor.HP_FILL), 4.5);
		checkSmall("GOLD", st -> st.textColor(ThemeColor.GOLD), 4.5);
	}

	@Test
	public void theRarityTextReadsOverSnow()
	{
		for (Rarity rarity : Rarity.values())
			checkSmall(rarity.label(), st -> st.textColor(rarity.color()), 4.5);
	}

	@Test
	public void aLightenedColourIsWorkedOutOnceAndOnlySoManyAreKept()
	{
		Color window = WindowTheme.RUNELITE_GLASS.color(ThemeColor.WINDOW);
		Color first = GlassStyle.readable(Rarity.RARE.color(), window);

		assertSame(first, GlassStyle.readable(Rarity.RARE.color(), window));
		for (int i = 0; i < 2 * GlassStyle.READABLE_KEPT; i++)
			GlassStyle.readable(new Color(i), window);

		assertEquals(GlassStyle.READABLE_KEPT, GlassStyle.readableKept());
		assertEquals(first, GlassStyle.readable(Rarity.RARE.color(), window));
	}

	@Test
	public void onlyWeakColoursAreMadeLighter()
	{
		WindowStyle glass = WindowStyle.of(WindowTheme.RUNELITE_GLASS, 1.0);
		WindowStyle solid = WindowStyle.of(WindowTheme.RUNELITE_DARK, 1.0);

		assertEquals(glass.color(ThemeColor.GOLD), glass.textColor(glass.color(ThemeColor.GOLD)));
		assertNotEquals(glass.color(ThemeColor.SUBTEXT), glass.textColor(ThemeColor.SUBTEXT));
		assertEquals(solid.color(ThemeColor.SUBTEXT), solid.textColor(ThemeColor.SUBTEXT));
		assertEquals(Rarity.EPIC.color(), solid.textColor(Rarity.EPIC.color()));
	}

	@Test
	public void theTextOnTheWindowReads()
	{
		check("TEXT", ThemeColor.TEXT, 4.5, (g, st, box) -> st.windowOn(g, WINDOW, "window"));
		check("SUBTEXT", ThemeColor.SUBTEXT, 4.5, (g, st, box) -> st.windowOn(g, WINDOW, "window"));
	}

	@Test
	public void theTabLabelsRead()
	{
		check("inactive tab", ThemeColor.TAB_TEXT, 4.5, (g, st, box) -> st.tab(g, box, "", false, false, 0));
		check("hovered tab", ThemeColor.TAB_TEXT, 3.5, (g, st, box) -> st.tab(g, box, "", false, false, 1));
		check("active tab", st -> st.theme().border().accentHigh(), 4.5, 120,
			(g, st, box) -> st.tab(g, box, "", true, false, 0));
		check("disabled tab", ThemeColor.TAB_DISABLED_TEXT, 1.3,
			(g, st, box) -> st.tab(g, box, "", false, true, 0));
	}

	@Test
	public void theButtonAndChipLabelsRead()
	{
		check("plain button", ThemeColor.CHIP_TEXT, 4.5,
			(g, st, box) -> st.button(g, box, "", false, false, 0, 0));
		check("primary button", ThemeColor.CHIP_ACCENT_TEXT, 4.5,
			(g, st, box) -> st.button(g, box, "", true, false, 0, 0));
		check("pressed button", ThemeColor.CHIP_TEXT, 4.5,
			(g, st, box) -> st.button(g, box, "", false, false, 0, 1));
		check("plain chip", ThemeColor.CHIP_TEXT, 4.5,
			(g, st, box) -> st.chip(g, (int) box.getX(), (int) box.getY(), "", false));
	}

	@Test
	public void theRowAndPanelLabelsRead()
	{
		check("plain row", ThemeColor.ROW_TEXT, 4.5, (g, st, box) -> st.row(g, box, false, 0, 0));
		check("lead row", ThemeColor.LEAD_TEXT, 4.5, (g, st, box) -> st.row(g, box, true, 0, 0));
		check("panel text", ThemeColor.TEXT, 4.5, (g, st, box) -> st.panel(g, box));
	}
}
