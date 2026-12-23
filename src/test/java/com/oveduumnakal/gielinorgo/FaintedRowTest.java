/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import java.awt.Color;
import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/** Fainted and resting rows keep their text at full strength and say what a fainted creature needs (#707). */
public class FaintedRowTest
{
	private static final int[][] SIZES = {{535, 348}, {1344, 874}};

	private static PartyRig party(WindowTheme theme, int[] size)
	{
		PartyRig rig = new PartyRig();
		rig.theme = theme;
		rig.width = size[0];
		rig.height = size[1];
		rig.publish(PartyRig.state(Arrays.asList(PartyRig.creature("Goblin", 10, 0.5, 1.0, null),
			PartyRig.creature("Cow", 12, 0.5, 1.0, null)
				.withFainted(true),
			PartyRig.creature("Rat", 3, 0.5, 0.1, null))), true);
		rig.open();
		rig.now += 2_000;
		return rig;
	}

	private static boolean shows(BufferedImage image, Rectangle box, Color colour)
	{
		for (int y = box.y; y < box.y + box.height; y++)
			for (int x = box.x; x < box.x + box.width; x++)
				if (image.getRGB(x, y) == colour.getRGB())
					return true;

		return false;
	}

	@Test
	public void theTextOfFaintedAndRestingRowsIsAtFullStrength()
	{
		for (WindowTheme theme : WindowTheme.values())
		{
			for (int[] size : SIZES)
			{
				PartyRig rig = party(theme, size);
				BufferedImage image = rig.paint();
				for (int row = 1; row <= 2; row++)
				{
					Rectangle box = rig.hit(WindowPages.rowId(row))
						.bounds();
					assertTrue(theme + " " + size[0] + " row " + row,
						shows(image, box, theme.color(ThemeColor.ROW_TEXT)));
				}
			}
		}
	}

	@Test
	public void aFaintedRowSaysToReviveItAtABankInEveryWindowSize()
	{
		for (int[] size : SIZES)
		{
			PartyRig rig = party(WindowTheme.RUNELITE_DARK, size);
			rig.drawn.clear();
			rig.paint();
			List<String> words = new ArrayList<>();
			for (PartyRig.Drawn drawn : rig.drawn)
				words.add(drawn.text);

			assertTrue(words.toString(), words.contains(PartyPainter.REVIVE_HINT));
			assertFalse(words.toString(), words.contains("0%"));
		}
	}

	@Test
	public void theTooltipSaysWhatAFaintedOrRestingCreatureNeeds()
	{
		PartyRig rig = party(WindowTheme.RUNELITE_DARK, SIZES[0]);
		String fainted = rig.hit(WindowPages.rowId(1))
			.tip();
		String resting = rig.hit(WindowPages.rowId(2))
			.tip();

		assertTrue(fainted, fainted.contains("go to a bank or a city, or use a Revive draught"));
		assertTrue(resting, resting.contains("Its health comes back by itself"));
	}

	@Test
	public void duringAnEliteRunTheTooltipDoesNotSendThePlayerToABank()
	{
		RowModel fainted = RowModel.of(PartyRig.creature("Cow", 12, 1.0, null)
			.withFainted(true), 1);
		RowModel resting = RowModel.of(PartyRig.creature("Rat", 3, 0.1, null), 2);

		assertTrue(fainted.tooltip(true), fainted.tooltip(true)
			.contains("visit a bank after the Elite run"));
		assertFalse(resting.tooltip(true), resting.tooltip(true)
			.contains("comes back"));
	}

	@Test
	public void aStoredFaintedCreaturesTooltipNamesTheDraught()
	{
		String tip = StoragePage.tooltip(PartyRig.creature("Cow", 12, 1.0, null)
			.withFainted(true), false);

		assertTrue(tip, tip.contains("Fainted. A Revive draught revives it anywhere"));
		assertEquals(1, tip.split("Fainted", -1).length - 1);
	}
}
