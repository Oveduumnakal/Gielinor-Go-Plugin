/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import java.awt.Color;
import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

/** The lead row of the Party tab, which has the accent colour, is readable in every look (#722, #726). */
public class LeadRowTest
{
	/** How far handwriting's pixels may be from the colour it is written in and still count as its strokes. */
	private static final int SOFT = 90;

	private static final int[][] SIZES = {{535, 348}, {1344, 874}};

	/** A painted Party tab with a half-full experience bar on the lead, and where the lead row's parts are. */
	private static final class Painted
	{
		private final BufferedImage image;
		private final PartyLayout.Parts parts;

		/** The health number's box, on paper without the row's edge, which is about as pale as the number. */
		private final Rectangle number;

		private Painted(WindowTheme theme, int width, int height)
		{
			this(theme, width, height, Hand.steady());
		}

		private Painted(WindowTheme theme, int width, int height, Hand hand)
		{
			PartyRig rig = new PartyRig();
			Hand.only(hand);
			rig.theme = theme;
			rig.width = width;
			rig.height = height;
			rig.publish(PartyRig.state(Arrays.asList(PartyRig.creature("Goblin", 10, 0.5, 1.0, null),
				PartyRig.creature("Cow", 12, 0.5, 1.0, null))), true);
			rig.open();
			rig.now += 2_000;
			image = rig.paint();
			Rectangle row = rig.hit(WindowPages.rowId(0))
				.bounds();
			double scale = WindowFit.scale(width, height);
			parts = PartyLayout.of(row, WindowStyle.of(theme, scale).metrics(), scale)
				.parts(row);
			int edge = theme.paper() ? (int) Math.round(3 * scale) : 0;
			number = parts.hpText.intersection(new Rectangle(row.x, row.y, row.width, row.height - edge));
		}
	}

	/** Handwriting has soft edges, so few of its pixels are wholly the colour it is written in; a sign's are. */
	private static boolean near(int argb, int mark, int soft)
	{
		int apart = 0;
		for (int shift = 0; shift <= 16; shift += 8)
			apart += Math.abs((argb >> shift & 0xFF) - (mark >> shift & 0xFF));

		return apart <= soft;
	}

	/**
	 * The lowest contrast between a mark and the row behind it, over the lines of a box that hold some of the mark.
	 * The row is shaded from top to foot, so each line's own commonest colour but the mark's is what lies behind it.
	 * A mark with soft edges in a narrow box needs some of the row beside it too, or its own edges are commonest.
	 */
	private static double weakest(BufferedImage image, Rectangle box, Color mark, int soft, int beside)
	{
		double weakest = Double.MAX_VALUE;
		for (int y = box.y; y < box.y + box.height; y++)
		{
			Map<Integer, Integer> seen = new HashMap<>();
			boolean marked = false;
			for (int x = box.x - beside; x < box.x + box.width + beside; x++)
			{
				if (near(image.getRGB(x, y), mark.getRGB(), soft))
					marked |= box.contains(x, y);
				else
					seen.merge(image.getRGB(x, y), 1, Integer::sum);
			}

			if (marked)
			{
				int behind = Collections.max(seen.entrySet(), Map.Entry.comparingByValue())
					.getKey();
				weakest = Math.min(weakest, WindowTheme.contrast(mark, new Color(behind)));
			}
		}

		assertNotEquals("nothing drawn in " + box, Double.MAX_VALUE, weakest, 0.0);
		return weakest;
	}

	@Test
	public void theHealthNumberAndTheGenderSignReadDownToTheFootOfTheRow()
	{
		for (WindowTheme theme : WindowTheme.values())
		{
			for (int[] size : SIZES)
			{
				readsToTheFoot(theme, size[0], size[1], Hand.steady());
				for (int seed = 0; seed < 5 && theme.paper(); seed++)
					readsToTheFoot(theme, size[0], size[1], new Hand(seed % 2 == 0 ? 0.7 : 1.2, seed));
			}
		}
	}

	private static void readsToTheFoot(WindowTheme theme, int width, int height, Hand hand)
	{
		Painted party = new Painted(theme, width, height, hand);
		double number = weakest(party.image, party.number, theme.color(ThemeColor.LEAD_TEXT),
			theme.paper() ? SOFT : 0, 0);
		double sign = weakest(party.image, party.parts.gender, GenderColors.of(Gender.FEMALE,
			!theme.paper()), 0, theme.paper() ? party.parts.gender.width : 0);

		assertTrue(theme + " " + width + " number: " + number, number >= 4.5);
		assertTrue(theme + " " + width + " sign: " + sign, sign >= 3.0);
	}

	@Test
	public void bothSignsReadOnEveryMetalAndOnTheOrange()
	{
		for (Gender gender : new Gender[] {Gender.MALE, Gender.FEMALE})
		{
			Color sign = GenderColors.of(gender, true);
			double onSilver = WindowTheme.contrast(sign, GlassMetal.SILVER.accentMid());
			assertTrue(gender + " on silver " + onSilver, onSilver >= 3.0);

			Color orange = WindowTheme.RUNELITE_DARK.color(ThemeColor.LEAD_ROW);
			assertTrue(gender + " on the orange", WindowTheme.contrast(sign, orange) >= 3.0);
		}
	}

	private static Color at(BufferedImage image, double x, double y)
	{
		return new Color(image.getRGB((int) x, (int) y));
	}

	@Test
	public void theExperienceBarShowsHowFullItIs()
	{
		for (WindowTheme theme : WindowTheme.values())
		{
			for (int[] size : SIZES)
			{
				Painted party = new Painted(theme, size[0], size[1]);
				Rectangle xp = party.parts.xp;
				double middle = xp.getCenterY();
				Color full = at(party.image, xp.x + xp.width * 0.25, middle);
				Color empty = at(party.image, xp.x + xp.width * 0.75, middle);
				String where = theme + " " + size[0];

				assertEquals(where, theme.color(ThemeColor.LEAD_TEXT), full);
				assertTrue(where + " fill against empty: " + WindowTheme.contrast(full, empty),
					WindowTheme.contrast(full, empty) >= 2.0);
				assertTrue(where + " fill against the row: " + full,
					WindowTheme.contrast(full, at(party.image, xp.x + xp.width * 0.25, xp.y - 2)) >= 3.0);
			}
		}
	}
}
