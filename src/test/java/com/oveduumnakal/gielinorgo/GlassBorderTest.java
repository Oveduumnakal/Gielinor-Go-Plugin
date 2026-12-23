/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.Shape;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.util.Collections;
import java.util.function.Consumer;

import org.junit.Test;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/** Checks the thin metal border of glass buttons and pop-ups and the setting that picks its metal. */
public class GlassBorderTest
{
	private static final Rectangle2D BOX = new Rectangle2D.Double(40, 40, 160, 60);

	private static BufferedImage button(WindowTheme theme, boolean disabled)
	{
		BufferedImage canvas = WidgetKit.canvas(240, 140);
		Graphics2D g = WidgetKit.graphics(canvas);
		WindowStyle.of(theme, 1.0).button(g, BOX, "Rename", false, disabled, 0, 0);
		g.dispose();
		return canvas;
	}

	private static BufferedImage popup(WindowTheme theme, String surface)
	{
		GlassPanel.clear();
		BufferedImage canvas = WidgetKit.canvas(240, 140);
		Graphics2D g = WidgetKit.graphics(canvas);
		WindowStyle.of(theme, 1.0).popup(g, BOX, surface, ThemeColor.TOOLTIP, ThemeColor.PANEL_BORDER, false,
			Collections.emptyList());
		g.dispose();
		return canvas;
	}

	/** The largest amount any pixel is warmer (positive) or cooler (negative) than grey, as red minus blue. */
	private static int strongestTint(BufferedImage image, boolean warm)
	{
		return strongestTint(image, warm, 128);
	}

	private static int strongestTint(BufferedImage image, boolean warm, int leastAlpha)
	{
		int best = 0;
		for (int y = 0; y < image.getHeight(); y++)
		{
			for (int x = 0; x < image.getWidth(); x++)
			{
				int argb = image.getRGB(x, y);
				if ((argb >>> 24) < leastAlpha)
					continue;

				int warmth = (argb >> 16 & 0xFF) - (argb & 0xFF);
				best = Math.max(best, warm ? warmth : -warmth);
			}
		}

		return best;
	}

	@Test
	public void bronzeButtonsWearAWarmBorder()
	{
		BufferedImage image = button(WindowTheme.RUNELITE_GLASS, false);

		assertTrue(strongestTint(image, true) > 60);
		assertTrue(strongestTint(image, false) < 20);
	}

	@Test
	public void steelBlueButtonsWearACoolBorder()
	{
		BufferedImage image = button(WindowTheme.RUNELITE_GLASS_STEEL, false);

		assertTrue(strongestTint(image, false) > 60);
		assertTrue(strongestTint(image, true) < 20);
	}

	/** The strongest opacity of any pixel that is clearly warm: the border line, not the grey glass. */
	private static int warmLineAlpha(BufferedImage image)
	{
		int best = 0;
		for (int y = 0; y < image.getHeight(); y++)
		{
			for (int x = 0; x < image.getWidth(); x++)
			{
				int argb = image.getRGB(x, y);
				if ((argb >> 16 & 0xFF) - (argb & 0xFF) > 60)
					best = Math.max(best, argb >>> 24);
			}
		}

		return best;
	}

	@Test
	public void aDisabledButtonKeepsAFaintBorder()
	{
		int firm = warmLineAlpha(button(WindowTheme.RUNELITE_GLASS, false));
		int faint = warmLineAlpha(button(WindowTheme.RUNELITE_GLASS, true));

		assertTrue("firm " + firm, firm > 200);
		assertTrue("faint " + faint, faint > 60 && faint < 160);
	}

	@Test
	public void tooltipsAndMenusWearTheBorderToo()
	{
		for (String surface : new String[] {"tooltip", "menu", "modal"})
		{
			assertTrue(surface, strongestTint(popup(WindowTheme.RUNELITE_GLASS, surface), true) > 60);
			assertTrue(surface, strongestTint(popup(WindowTheme.RUNELITE_GLASS_STEEL, surface), false) > 60);
		}
	}

	@Test
	public void theSolidLookHasNoMetalBorder()
	{
		assertTrue(strongestTint(button(WindowTheme.RUNELITE_DARK, false), true) < 60);
		assertTrue(strongestTint(popup(WindowTheme.RUNELITE_DARK, "tooltip"), true) < 60);
		assertTrue(strongestTint(popup(WindowTheme.RUNELITE_DARK, "tooltip"), false) < 60);
	}

	@Test
	public void theSettingHasTwoMetalsAndBronzeIsFirst()
	{
		assertEquals(2, GlassBorder.values().length);
		assertEquals(GlassBorder.BRONZE, GlassBorder.values()[0]);
		assertEquals("Bronze", GlassBorder.BRONZE.toString());
		assertEquals("Steel blue", GlassBorder.STEEL_BLUE.toString());
		assertFalse(GlassBorder.BRONZE.high().equals(GlassBorder.STEEL_BLUE.high()));
	}

	private static WindowStyle style(WindowTheme theme)
	{
		return WindowStyle.of(theme, 1.0);
	}

	private static double luminance(int argb)
	{
		return 0.299 * (argb >> 16 & 0xFF) + 0.587 * (argb >> 8 & 0xFF) + 0.114 * (argb & 0xFF);
	}

	/** Gives the luminance of the first (top) and last (bottom) clearly coloured pixel in a column. */
	private static double[] edgeLuminance(BufferedImage image, int x, boolean warm)
	{
		return edgeLuminance(image, x, warm, 128);
	}

	private static double[] edgeLuminance(BufferedImage image, int x, boolean warm, int leastAlpha)
	{
		double top = -1;
		double bottom = -1;
		for (int y = 0; y < image.getHeight(); y++)
		{
			int argb = image.getRGB(x, y);
			int tint = (argb >> 16 & 0xFF) - (argb & 0xFF);
			if ((argb >>> 24) >= leastAlpha && (warm ? tint : -tint) > 40)
			{
				if (top < 0)
					top = luminance(argb);

				bottom = luminance(argb);
			}
		}

		return new double[] {top, bottom};
	}

	@Test
	public void aPlainRaisedTabIsLightAtTheTopEdgeAndAnActiveOneIsDarkThere()
	{
		for (boolean active : new boolean[] {false, true})
		{
			BufferedImage canvas = WidgetKit.canvas(240, 140);
			Graphics2D g = WidgetKit.graphics(canvas);
			style(WindowTheme.RUNELITE_GLASS).tab(g, BOX, "Party", active, false, 0);
			g.dispose();
			double[] edge = edgeLuminance(canvas, 120, true);

			assertTrue("found the border", edge[0] > 0 && edge[1] > 0);
			if (active)
				assertTrue("inset " + edge[0] + " " + edge[1], edge[0] < edge[1]);
			else
				assertTrue("raised " + edge[0] + " " + edge[1], edge[0] > edge[1]);
		}
	}

	@Test
	public void aPlainRowIsInsetAndTheLeadRowIsMetal()
	{
		BufferedImage plain = WidgetKit.canvas(240, 140);
		Graphics2D g = WidgetKit.graphics(plain);
		style(WindowTheme.RUNELITE_GLASS).row(g, BOX, false, 0, 0);
		g.dispose();
		double[] edge = edgeLuminance(plain, 120, true, 48);
		assertTrue("inset " + edge[0] + " " + edge[1], edge[0] > 0 && edge[0] < edge[1]);

		BufferedImage lead = WidgetKit.canvas(240, 140);
		g = WidgetKit.graphics(lead);
		style(WindowTheme.RUNELITE_GLASS).row(g, BOX, true, 0, 0);
		g.dispose();
		int top = lead.getRGB(120, 48);
		int bottom = lead.getRGB(120, 92);
		assertTrue("metal is lighter at the top", luminance(top) > luminance(bottom) + 20);
	}

	/** Paints over opaque black, so the warmest pixel tells how strongly the bronze border shows. */
	private static BufferedImage onBlack(double opacity, Consumer<Graphics2D> paint)
	{
		BufferedImage canvas = WidgetKit.canvas(240, 140);
		Graphics2D g = WidgetKit.graphics(canvas);
		g.setColor(Color.BLACK);
		g.fillRect(0, 0, 240, 140);
		PageContext.fade(g, opacity);
		paint.accept(g);
		g.dispose();
		return canvas;
	}

	private static int[] pixels(BufferedImage image)
	{
		return image.getRGB(0, 0, image.getWidth(), image.getHeight(), null, 0, image.getWidth());
	}

	@Test
	public void aPlainRowsBorderIsAtHalfStrengthAndMultipliesTheFade()
	{
		WindowStyle st = style(WindowTheme.RUNELITE_GLASS);
		int row = strongestTint(onBlack(1.0, g -> st.row(g, BOX, false, 0, 0)), true);
		int whole = strongestTint(onBlack(1.0, g -> st.plate(g, BOX, false, 0, 0)), true);
		int faded = strongestTint(onBlack(0.5, g -> st.row(g, BOX, false, 0, 0)), true);

		assertEquals("half of " + whole, whole / 2.0, row, whole * 0.1);
		assertEquals("half of " + row, row / 2.0, faded, row * 0.15);
	}

	@Test
	public void aRowUnderThePointerAndTheLeadRowKeepTheWholeBorder()
	{
		WindowStyle st = style(WindowTheme.RUNELITE_GLASS);

		assertArrayEquals(pixels(onBlack(1.0, g -> st.plate(g, BOX, false, 1, 0))),
			pixels(onBlack(1.0, g -> st.row(g, BOX, false, 1, 0))));
		assertArrayEquals(pixels(onBlack(1.0, g -> st.plate(g, BOX, true, 0, 0))),
			pixels(onBlack(1.0, g -> st.row(g, BOX, true, 0, 0))));
	}

	@Test
	public void aCreaturePicturesBorderIsAtHalfStrength()
	{
		WindowStyle st = style(WindowTheme.RUNELITE_GLASS);
		RowModel plain = RowModel.of(PartyRig.team(1).get(0), 0);
		int picture = strongestTint(onBlack(1.0,
			g -> PortraitFrame.border(g, st, plain, BOX, BOX, 0, 0, MotionMode.OFF)), true);
		int whole = strongestTint(onBlack(1.0, g -> GlassStyle.borderInset(g, BOX, st, 1.0)), true);

		assertEquals("half of " + whole, whole / 2.0, picture, whole * 0.1);
	}

	@Test
	public void theAccentIsMetalNotFlatOrangeAndSilverWithTheSteelBorder()
	{
		for (WindowTheme theme : new WindowTheme[] {WindowTheme.RUNELITE_GLASS, WindowTheme.RUNELITE_GLASS_STEEL})
		{
			BufferedImage canvas = WidgetKit.canvas(240, 140);
			Graphics2D g = WidgetKit.graphics(canvas);
			style(theme).button(g, BOX, "", true, false, 0, 0);
			g.dispose();
			int top = canvas.getRGB(120, 48);
			int middle = canvas.getRGB(120, 70);
			int bottom = canvas.getRGB(120, 92);

			assertTrue(theme + " gradient " + luminance(top) + " " + luminance(bottom),
				luminance(top) > luminance(bottom) + 25);
			float[] hsb = Color.RGBtoHSB(middle >> 16 & 0xFF, middle >> 8 & 0xFF, middle & 0xFF, null);
			if (theme == WindowTheme.RUNELITE_GLASS)
				assertTrue("orange " + hsb[1], hsb[1] > 0.6 && hsb[0] > 0.07 && hsb[0] < 0.14);
			else
				assertTrue("silver " + hsb[1], hsb[1] < 0.15);
		}
	}

	@Test
	public void theWindowFrameAndThePinnedBoxesWearTheBorder()
	{
		BufferedImage still = WidgetKit.canvas(300, 200);
		Graphics2D g = WidgetKit.graphics(still);
		style(WindowTheme.RUNELITE_GLASS).windowStill(g, new Rectangle(30, 30, 240, 140), false);
		g.dispose();
		assertTrue("frame", strongestTint(still, true) > 60);

		BufferedImage pinned = WidgetKit.canvas(300, 200);
		g = WidgetKit.graphics(pinned);
		style(WindowTheme.RUNELITE_GLASS_STEEL).pinnedOn(g, new Rectangle(30, 30, 240, 140), "tracker");
		g.dispose();
		assertTrue("pinned", strongestTint(pinned, false) > 60);
	}

	@Test
	public void earnedHeartsAreRaisedRedMetalAndEmptyOnesAreGreyWithADullRedEdge()
	{
		Shape heart = Icons.heart(40, 40, 60);
		BufferedImage full = WidgetKit.canvas(140, 140);
		Graphics2D g = WidgetKit.graphics(full);
		style(WindowTheme.RUNELITE_GLASS).heart(g, heart, true, false);
		g.dispose();
		int top = full.getRGB(56, 55);
		int bottom = full.getRGB(70, 88);
		assertTrue("red", (top >> 16 & 0xFF) > (top >> 8 & 0xFF) + 60);
		assertTrue("metal gradient " + luminance(top) + " " + luminance(bottom), luminance(top) > luminance(bottom));

		BufferedImage empty = WidgetKit.canvas(140, 140);
		g = WidgetKit.graphics(empty);
		style(WindowTheme.RUNELITE_GLASS).heart(g, heart, false, false);
		g.dispose();
		int centre = empty.getRGB(55, 55);
		assertTrue("grey fill", Math.abs((centre >> 16 & 0xFF) - (centre & 0xFF)) < 20 && (centre >>> 24) > 150);
		assertTrue("dull red edge", strongestTint(empty, true, 100) > 15);
		assertTrue("dull, not bright", strongestTint(empty, true, 100) < 90);
	}

	@Test
	public void theSolidLooksShowAMovesColourAsAThinReadableBorder()
	{
		for (WindowTheme theme : new WindowTheme[] {WindowTheme.RUNELITE_DARK, WindowTheme.RUNELITE_DARK_SHARD})
		{
			WindowStyle style = WindowStyle.of(theme, 0.5);
			for (CombatType type : CombatType.values())
			{
				Color[] outline = SummaryPainter.moveOutline(type);
				BufferedImage image = new BufferedImage(60, 40, BufferedImage.TYPE_INT_ARGB);
				Graphics2D g = image.createGraphics();
				WindowStyle.prepare(g);
				style.chipBody(g, new Rectangle2D.Double(10.5, 10.5, 40, 20), outline);
				g.dispose();

				Color edge = WindowStyle.flatOutline(outline);
				assertEquals(theme + " " + type, edge.getRGB(), image.getRGB(30, 10));
				double contrast = WindowTheme.contrast(edge, theme.color(ThemeColor.PANEL_BOX));
				assertTrue(theme + " " + type + " reads on the box: " + contrast, contrast >= 3.0);
			}
		}
	}

	@Test
	public void movePillsAreOutlinedByHueForEachMeleeStyleAndRedGreenBlueByFamily()
	{
		assertArrayEquals(GlassTokens.OUTLINE_STAB, SummaryPainter.moveOutline(CombatType.STAB));
		assertArrayEquals(GlassTokens.OUTLINE_SLASH, SummaryPainter.moveOutline(CombatType.SLASH));
		assertArrayEquals(GlassTokens.OUTLINE_CRUSH, SummaryPainter.moveOutline(CombatType.CRUSH));
		assertArrayEquals(GlassTokens.OUTLINE_RANGED, SummaryPainter.moveOutline(CombatType.RANGED));
		assertArrayEquals(GlassTokens.OUTLINE_MAGIC, SummaryPainter.moveOutline(CombatType.MAGIC));
		float stab = hue(GlassTokens.OUTLINE_STAB[1]);
		float slash = hue(GlassTokens.OUTLINE_SLASH[1]);
		float crush = hue(GlassTokens.OUTLINE_CRUSH[1]);
		assertTrue("stab is orange-red " + stab, stab > 0.01 && stab < 0.07);
		assertTrue("slash is red " + slash, slash < 0.02 || slash > 0.98);
		assertTrue("crush is magenta-crimson " + crush, crush > 0.88 && crush < 0.97);
		assertTrue(GlassTokens.OUTLINE_RANGED[1].getGreen() > GlassTokens.OUTLINE_RANGED[1].getRed() + 40);
		assertTrue(GlassTokens.OUTLINE_MAGIC[1].getBlue() > GlassTokens.OUTLINE_MAGIC[1].getRed() + 80);
	}

	private static float hue(Color c)
	{
		return Color.RGBtoHSB(c.getRed(), c.getGreen(), c.getBlue(), null)[0];
	}

	@Test
	public void insetPanelsCardsAndFieldsWearAnInsetBorder()
	{
		for (int kind = 0; kind < 2; kind++)
		{
			BufferedImage canvas = WidgetKit.canvas(240, 140);
			Graphics2D g = WidgetKit.graphics(canvas);
			WindowStyle st = style(WindowTheme.RUNELITE_GLASS);
			if (kind == 0)
				st.panel(g, BOX);
			else
				st.card(g, st.outline(WindowStyle.Kind.CHIP, BOX));

			g.dispose();
			double[] edge = edgeLuminance(canvas, 120, true);
			assertTrue("kind " + kind + " found " + edge[0], edge[0] > 0);
			assertTrue("kind " + kind + " inset " + edge[0] + " " + edge[1], edge[0] < edge[1]);
		}
	}
}
