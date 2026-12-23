/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import java.awt.Color;
import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.util.Arrays;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

/** The lead row of the Party tab, which has the accent colour, is readable in every look (#722). */
public class LeadRowTest
{
	private static final int[][] SIZES = {{535, 348}, {1344, 874}};

	/** A painted Party tab with a half-full experience bar on the lead, and where the lead row's parts are. */
	private static final class Painted
	{
		private final BufferedImage image;
		private final PartyLayout.Parts parts;

		private Painted(WindowTheme theme, int width, int height)
		{
			PartyRig rig = new PartyRig();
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
