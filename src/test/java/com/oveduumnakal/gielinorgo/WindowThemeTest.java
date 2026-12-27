/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import java.awt.Color;
import java.awt.image.BufferedImage;
import java.util.EnumSet;
import java.util.Set;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

/** Checks both window styles: every colour is filled, text is readable, and the layout is the same in both. */
public class WindowThemeTest
{
	/** The colours that follow the metal: orange in the solid look, silver in glass. */
	private static final Set<ThemeColor> ACCENTS = EnumSet.of(ThemeColor.ACCENT, ThemeColor.XP_FILL,
		ThemeColor.CHIP_ACCENT, ThemeColor.CHIP_ACCENT_TEXT, ThemeColor.LEAD_ROW, ThemeColor.LEAD_BORDER,
		ThemeColor.LEAD_TEXT, ThemeColor.SELECTION);

	private static final double READABLE = 4.5;

	private static final ThemeColor[][] TEXT_ON =
	{
		{ThemeColor.TEXT, ThemeColor.PANEL_BOX},
		{ThemeColor.SUBTEXT, ThemeColor.PANEL_BOX},
		{ThemeColor.ROW_TEXT, ThemeColor.ROW},
		{ThemeColor.SUBTEXT, ThemeColor.ROW},
		{ThemeColor.LEAD_TEXT, ThemeColor.LEAD_ROW},
		{ThemeColor.TAB_TEXT, ThemeColor.TAB},
		{ThemeColor.TAB_ACTIVE_TEXT, ThemeColor.TAB_ACTIVE},
		{ThemeColor.TOOLTIP_TEXT, ThemeColor.TOOLTIP},
		{ThemeColor.NOTICE_TEXT, ThemeColor.NOTICE},
		{ThemeColor.CHIP_TEXT, ThemeColor.CHIP},
		{ThemeColor.CHIP_ACCENT_TEXT, ThemeColor.CHIP_ACCENT},
		{ThemeColor.TEXT, ThemeColor.PORTRAIT_BACKDROP},
		{ThemeColor.TEXT, ThemeColor.INPUT}
	};

	@Test
	public void everyThemeFillsEveryColour()
	{
		for (WindowTheme theme : WindowTheme.values())
		{
			for (ThemeColor name : ThemeColor.values())
				assertNotNull(theme + " " + name, theme.color(name));
		}
	}

	@Test
	public void everyLookHasTheSameWhiteRingWithADarkEdge()
	{
		for (WindowTheme theme : WindowTheme.values())
		{
			assertEquals(theme.toString(), 0xFFFFFFFF, theme.color(ThemeColor.FOCUS_RING).getRGB());
			assertEquals(theme.toString(), 0xFF101010, theme.color(ThemeColor.FOCUS_RING_EDGE).getRGB());
		}
	}

	@Test
	public void theJarBarAndTheTrainerBarDifferInHueAndLightness()
	{
		for (WindowTheme theme : WindowTheme.values())
		{
			Color jar = theme.color(ThemeColor.JAR_FILL);
			Color xp = theme.color(ThemeColor.XP_FILL);
			float[] a = Color.RGBtoHSB(jar.getRed(), jar.getGreen(), jar.getBlue(), null);
			float[] b = Color.RGBtoHSB(xp.getRed(), xp.getGreen(), xp.getBlue(), null);
			float hue = Math.abs(a[0] - b[0]);
			assertTrue(theme + " hue " + hue, Math.min(hue, 1 - hue) >= 0.15);
			double lighter = Math.max(WindowTheme.contrast(jar, xp), WindowTheme.contrast(xp, jar));
			assertTrue(theme + " lightness " + lighter, lighter >= 1.3);
			Color track = WindowTheme.over(theme.color(ThemeColor.XP_TRACK), Color.BLACK);
			assertTrue(theme + " on track", WindowTheme.contrast(jar, track) >= 3.0);
		}
	}

	@Test
	public void thereIsOneStyleForEachTheme()
	{
		assertEquals(3, WindowTheme.values().length);
		assertEquals(3, WindowLook.values().length);
		for (WindowLook look : WindowLook.values())
		{
			WindowTheme theme = WindowTheme.of(look);
			assertEquals(look, theme.look());
			assertEquals(look.toString(), theme.toString());
			assertEquals(look == WindowLook.GLASS_SILVER, theme.glass());
			assertEquals(look == WindowLook.FIELD_JOURNAL, theme.paper());
		}

		assertEquals(WindowTheme.RUNELITE_DARK, WindowTheme.of(null));
	}

	@Test
	public void aNewPlayerStartsWithGlassSilver()
	{
		GielinorGoConfig defaults = new GielinorGoConfig()
		{
		};
		assertEquals(WindowTheme.RUNELITE_GLASS, WindowTheme.of(defaults.theme()));
	}

	@Test
	public void eachThemeHasItsOwnAnimation()
	{
		assertEquals(WindowAnimation.SMOOTH, WindowTheme.RUNELITE_DARK.animation());
		assertEquals(WindowAnimation.SHARD, WindowTheme.RUNELITE_GLASS.animation());
		assertEquals(WindowAnimation.SKETCH, WindowTheme.FIELD_JOURNAL.animation());
	}

	@Test
	public void sketchedLinesReadOnTheSheetTheyAreDrawnOnInEveryTheme()
	{
		for (WindowTheme theme : WindowTheme.values())
		{
			Color sheet = WindowTheme.over(theme.sheet(), theme.color(ThemeColor.WINDOW));
			assertTrue(theme.toString(), WindowTheme.contrast(theme.pencil(), sheet) >= 7.0);
		}
	}

	@Test
	public void theGlassStyleHasTheSamePaletteAsTheSolidOneButForItsAccents()
	{
		for (ThemeColor name : ThemeColor.values())
		{
			boolean same = WindowTheme.RUNELITE_DARK.color(name)
				.equals(WindowTheme.RUNELITE_GLASS.color(name));
			assertEquals(name.toString(), !ACCENTS.contains(name), same);
		}

		assertEquals(0xDC8A00, WindowTheme.RUNELITE_DARK.color(ThemeColor.ACCENT).getRGB() & 0xFFFFFF);
	}

	@Test
	public void coloursMeantForDarkWindowsAreDarkenedUntilTheyReadOnPaper()
	{
		WindowStyle paper = WindowStyle.of(WindowTheme.FIELD_JOURNAL, 1.0);
		Color darkest = paper.color(ThemeColor.PORTRAIT_BACKDROP);
		for (Rarity rarity : Rarity.values())
		{
			double ratio = WindowTheme.contrast(paper.textColor(rarity.color()), darkest);
			assertTrue(rarity + ": " + ratio, ratio >= READABLE);
		}

		for (ThemeColor name : new ThemeColor[] {ThemeColor.TEXT, ThemeColor.SUBTEXT, ThemeColor.ACCENT,
			ThemeColor.GOLD, ThemeColor.HP_FILL, ThemeColor.HP_WARNING, ThemeColor.HP_DANGER, ThemeColor.XP_FILL})
		{
			double ratio = WindowTheme.contrast(paper.textColor(name), darkest);
			assertTrue(name + ": " + ratio, ratio >= READABLE);
		}

		for (Gender gender : new Gender[] {Gender.MALE, Gender.FEMALE})
		{
			assertTrue(WindowTheme.contrast(GenderColors.of(gender, paper.brightUnder(false)),
				darkest) >= READABLE);
			assertTrue(WindowTheme.contrast(GenderColors.of(gender, paper.brightUnder(true)),
				paper.color(ThemeColor.LEAD_ROW)) >= 3.0);
		}
	}

	@Test
	public void onlyPaperChangesAPlainColourThatIsTooWeakThere()
	{
		Color yellow = new Color(0xFFD23F);
		assertEquals(yellow, WindowStyle.of(WindowTheme.RUNELITE_DARK, 1.0).inked(yellow));
		assertEquals(yellow, WindowStyle.of(WindowTheme.RUNELITE_GLASS, 1.0).inked(yellow));
		assertTrue(!yellow.equals(WindowStyle.of(WindowTheme.FIELD_JOURNAL, 1.0).inked(yellow)));
	}

	@Test
	public void textSubtextAndLeadTextReachFourPointFiveToOne()
	{
		for (WindowTheme theme : WindowTheme.values())
		{
			for (ThemeColor[] pair : TEXT_ON)
			{
				Color text = theme.color(pair[0]);
				Color under = WindowTheme.over(theme.color(pair[1]), Color.BLACK);
				double ratio = WindowTheme.contrast(text, under);
				assertTrue(theme + " " + pair[0] + " on " + pair[1] + ": " + ratio, ratio >= READABLE);
			}
		}
	}

	@Test
	public void textOnTheWindowIsReadableOverAnyGameScene()
	{
		for (WindowTheme theme : WindowTheme.values())
		{
			for (Color scene : new Color[] {Color.BLACK, Color.WHITE})
			{
				Color window = WindowTheme.over(theme.color(ThemeColor.WINDOW), scene);
				for (ThemeColor name : new ThemeColor[] {ThemeColor.TEXT, ThemeColor.SUBTEXT})
				{
					double ratio = WindowTheme.contrast(theme.color(name), window);
					assertTrue(theme + " " + name + " over " + scene + ": " + ratio, ratio >= READABLE);
				}
			}
		}
	}

	@Test
	public void healthColoursCanBeToldApartFromTheirTrack()
	{
		for (WindowTheme theme : WindowTheme.values())
		{
			Color track = theme.color(ThemeColor.HP_TRACK);
			for (ThemeColor name : new ThemeColor[] {ThemeColor.HP_FILL, ThemeColor.HP_WARNING, ThemeColor.HP_DANGER})
			{
				double ratio = WindowTheme.contrast(theme.color(name), track);
				assertTrue(theme + " " + name + ": " + ratio, ratio >= 3.0);
			}
		}
	}

	/** Gives how high a line of the bold font is, which the handwriting has to keep. */
	private static int line(WindowStyle style)
	{
		return new BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB).createGraphics()
			.getFontMetrics(style.font(WindowFonts.Face.BOLD, 32))
			.getHeight();
	}

	@Test
	public void everyThemeGivesTheSameLayoutNumbers()
	{
		for (double scale : new double[] {0.6667, 0.67, 1.0, 1.5, 2.0})
		{
			WindowStyle dark = WindowStyle.of(WindowTheme.RUNELITE_DARK, scale);
			for (WindowTheme theme : WindowTheme.values())
			{
				WindowStyle other = WindowStyle.of(theme, scale);
				String where = theme + " at " + scale;
				assertEquals(where, dark.metrics(), other.metrics());
				assertEquals(where, dark.px(40), other.px(40));
				if (theme.paper())
					assertEquals(where, line(dark), line(other));
				else
					assertEquals(where, dark.font(WindowFonts.Face.BOLD, 32), other.font(WindowFonts.Face.BOLD, 32));
			}
		}
	}

	@Test
	public void glassStandsTheLargeShapesAndPicturesUprightAndPaperStandsEverythingUpright()
	{
		for (double scale : new double[] {0.6667, 1.0, 2.0})
		{
			WindowStyle dark = WindowStyle.of(WindowTheme.RUNELITE_DARK, scale);
			for (WindowTheme theme : WindowTheme.values())
			{
				WindowStyle style = WindowStyle.of(theme, scale);
				for (WindowStyle.Kind kind : WindowStyle.Kind.values())
				{
					boolean large = kind == WindowStyle.Kind.BODY || kind == WindowStyle.Kind.PANEL
						|| kind == WindowStyle.Kind.CELL;
					boolean upright = theme.paper() || theme.glass() && large;
					assertEquals(theme + " " + kind, upright ? 0 : dark.skew(kind), style.skew(kind));
					assertEquals(theme + " " + kind, kind != WindowStyle.Kind.FRAME && !upright,
						style.skew(kind) > 0);
				}

				assertEquals(theme + " picture", theme.glass() || theme.paper() ? 0.0 : dark.metrics().slant / 2.0,
					style.pictureSkew(), 0.0);
			}
		}
	}

	@Test
	public void mixFadeAndOverDoTheColourMaths()
	{
		Color mid = WindowTheme.mix(Color.BLACK, Color.WHITE, 0.5);
		assertEquals(128, mid.getRed());
		assertEquals(Color.BLACK, WindowTheme.mix(Color.BLACK, Color.WHITE, -3));
		assertEquals(Color.WHITE, WindowTheme.mix(Color.BLACK, Color.WHITE, 9));
		assertEquals(64, WindowTheme.fade(new Color(1, 2, 3, 128), 0.5).getAlpha());
		assertEquals(new Color(128, 128, 128), WindowTheme.over(new Color(255, 255, 255, 128), Color.BLACK));
		assertEquals(21.0, WindowTheme.contrast(Color.BLACK, Color.WHITE), 1e-9);
		assertEquals(1.0, WindowTheme.contrast(Color.WHITE, Color.WHITE), 1e-9);
	}
}
