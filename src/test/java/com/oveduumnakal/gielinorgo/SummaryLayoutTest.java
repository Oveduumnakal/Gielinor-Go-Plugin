/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import java.awt.Rectangle;

import org.junit.Test;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/** Checks the Summary layout's action buttons: the team and the Storage sets take the same rectangles. */
public class SummaryLayoutTest
{
	private static SummaryLayout layout(String[] labels)
	{
		WindowStyle style = WidgetKit.style(1.0);
		return SummaryLayout.of(new Rectangle(10, 40, 520, 300), style, 16, 12, labels);
	}

	@Test
	public void theFourArgumentFormUsesTheTeamButtons()
	{
		WindowStyle style = WidgetKit.style(1.0);
		SummaryLayout old = SummaryLayout.of(new Rectangle(10, 40, 520, 300), style, 16, 12);

		assertArrayEquals(SummaryLayout.BUTTONS, old.labels());
	}

	@Test
	public void theStorageButtonsAreBackRenameMovesToTeamReleaseUseItem()
	{
		assertArrayEquals(new String[] {"Back", "Rename", "Moves", "To team", "Release", "Use item"},
			SummaryLayout.STORED_BUTTONS);
		assertEquals(SummaryLayout.BUTTONS.length, SummaryLayout.STORED_BUTTONS.length);
	}

	@Test
	public void theStorageButtonsSitWhereTheTeamButtonsSit()
	{
		SummaryLayout team = layout(SummaryLayout.BUTTONS);
		SummaryLayout stored = layout(SummaryLayout.STORED_BUTTONS);

		assertArrayEquals(team.buttons, stored.buttons);
		assertEquals(team.stats, stored.stats);
		assertEquals(team.moves, stored.moves);
		assertEquals(team.left, stored.left);
		assertArrayEquals(SummaryLayout.STORED_BUTTONS, stored.labels());
	}

	private static SummaryLayout at(double scale, int width, int height)
	{
		return at(WidgetKit.style(scale), scale, width, height);
	}

	private static SummaryLayout at(WindowStyle style, double scale, int width, int height)
	{
		int line = (int) Math.round(24 * scale * 1.25);
		int small = (int) Math.round(20 * scale * 1.25);
		return SummaryLayout.of(new Rectangle(8, 40, width, height), style, line, small);
	}

	@Test
	public void boxesAreHalfAPadApartSoEachOneReadsAsItsOwnCard()
	{
		SummaryLayout l = at(1.0, 760, 400);

		assertEquals(6, l.gap);
		assertEquals(l.gap, l.right.x - (l.left.x + l.left.width));
		assertEquals(l.gap, l.moves.y - (l.stats.y + l.stats.height));
		assertEquals(l.gap, l.nature.x - (l.stats.x + l.stats.width));
	}

	@Test
	public void theTwoColumnsHoldTheirBoxesAtSeveralSizes()
	{
		int[][] sizes = {{380, 210, 50}, {560, 300, 75}, {760, 400, 100}, {1100, 600, 150}, {1500, 800, 200}};
		for (int[] size : sizes)
		{
			SummaryLayout l = at(size[2] / 100.0, size[0], size[1]);
			Rectangle body = new Rectangle(8, 40, size[0], size[1]);
			String where = size[0] + "x" + size[1];

			assertTrue(where, l.left.x + l.left.width < l.right.x);
			for (Rectangle r : new Rectangle[] {l.header, l.portrait, l.stats, l.nature, l.bond, l.moves})
				assertTrue(where + " " + r, body.contains(r) && r.width > 0 && r.height > 0);

			assertTrue(where, l.left.contains(l.header) && l.left.contains(l.portrait));
			assertTrue(where, l.right.contains(l.stats) && l.right.contains(l.nature) && l.right.contains(l.moves));
			assertFalse(where, l.stats.intersects(l.nature));
			assertFalse(where, l.stats.intersects(l.moves));
			assertFalse(where, l.nature.intersects(l.bond));
			assertFalse(where, l.bond.intersects(l.moves));
			assertFalse(where, l.header.intersects(l.portrait));
			assertTrue(where, l.chips.isEmpty() || l.portrait.contains(l.chips));
			assertTrue(where, l.chips.y == l.portrait.y + l.gap && l.chips.x == l.portrait.x + l.gap);
			assertTrue(where, l.nature.x >= l.stats.x + l.stats.width);
			assertTrue(where, l.nature.y == l.stats.y);
			assertTrue(where, l.bond.y > l.nature.y && l.bond.x == l.nature.x);
			assertTrue(where, l.moves.y >= l.stats.y + l.stats.height);
			if (l.description.height > 0)
			{
				assertTrue(where, l.left.contains(l.description));
				assertFalse(where, l.portrait.intersects(l.description));
				assertTrue(where, l.description.y >= l.portrait.y + l.portrait.height);
			}
		}
	}

	@Test
	public void aBiggerWindowGivesTheDescriptionRoomAndTheStatRowsStayInsideTheBox()
	{
		SummaryLayout big = at(1.5, 1100, 600);

		assertTrue(big.description.height > 0);
		for (int i = 0; i < SummaryLayout.BAR_ROWS; i++)
		{
			assertTrue(big.stats.contains(big.statRow(i)));
			assertTrue(big.descriptionText().height > 0);
		}

		for (int i = 0; i < SummaryContent.MAX_MOVES; i++)
			assertTrue(big.moves.contains(big.movePill(i)));

		assertTrue(big.description.contains(big.growsLine()));
	}

	/** Asserts a point stands at least a distance inside the leaning sides of a panel. */
	private static void clear(String where, Rectangle box, double lean, double x, double y, double by)
	{
		assertTrue(where + " left " + x + "," + y + " " + box, x >= Slant.leftAt(y, box, lean) + by);
		assertTrue(where + " right " + x + "," + y + " " + box, x <= Slant.rightAt(y, box, lean) - by);
	}

	private static void clear(String where, Rectangle box, double lean, Rectangle inner, double by)
	{
		for (int y : new int[] {inner.y, inner.y + inner.height})
		{
			clear(where, box, lean, inner.x, y, by);
			clear(where, box, lean, inner.x + inner.width, y, by);
		}
	}

	@Test
	public void whatIsInsideAPanelStandsClearOfItsLeaningSidesAtEverySize()
	{
		for (int width : new int[] {533, 640, 800, 960, 1300})
		{
			int height = (int) Math.round(width * 520.0 / 800);
			double scale = WindowFit.scale(width, height);
			WindowStyle style = WidgetKit.style(scale);
			SummaryLayout l = at(scale, width - 16, height - 60);
			double lean = style.skew(WindowStyle.Kind.PANEL);
			double chip = style.skew(WindowStyle.Kind.CHIP);
			String where = "width " + width;

			for (int i = 0; i < SummaryLayout.BAR_ROWS; i++)
				clear(where + " stat " + i, l.stats, lean, l.statRow(i), l.pad);

			clear(where + " description", l.description, lean, l.descriptionText(), l.pad);
			clear(where + " grows", l.description, lean, l.growsLine(), l.pad);
			for (Rectangle box : new Rectangle[] {l.stats, l.nature, l.moves, l.description})
			{
				Rectangle rule = l.inside(box, box.y + l.headingH, 1);
				clear(where + " rule", box, lean, rule, l.pad);
				Rectangle line = l.inside(box, box.y + l.headingH + l.pad, 12);
				clear(where + " line", box, lean, line, l.pad);
			}

			for (int i = 0; i < SummaryContent.MAX_MOVES; i++)
			{
				Rectangle pill = l.movePill(i);
				clear(where + " pill top left", l.moves, lean, pill.x + chip, pill.y, l.pad);
				clear(where + " pill top right", l.moves, lean, pill.x + pill.width, pill.y, l.pad);
				clear(where + " pill bottom right", l.moves, lean, pill.x + pill.width - chip, pill.y + pill.height,
					l.pad);
				clear(where + " pill bottom left", l.moves, lean, pill.x, pill.y + pill.height, l.pad);
			}
		}
	}

	@Test
	public void theLinesOfAGlassPanelStartAndEndBelowEachOther()
	{
		for (double scale : new double[] {0.6667, 1.0, 1.6})
		{
			WindowStyle style = WindowStyle.of(WindowTheme.RUNELITE_GLASS, WindowAnimation.SHARD, scale);
			SummaryLayout l = at(style, scale, 760, 400);
			Rectangle first = l.statRow(0);
			for (int i = 1; i < SummaryLayout.BAR_ROWS; i++)
			{
				assertEquals(first.x, l.statRow(i).x);
				assertEquals(first.width, l.statRow(i).width);
			}

			Rectangle words = l.descriptionText();
			Rectangle grows = l.growsLine();
			Rectangle top = l.movePill(0);
			Rectangle under = l.movePill(2);
			assertEquals(words.x, grows.x);
			assertEquals(top.x, under.x);
		}
	}

	@Test
	public void theButtonsStandInTwoRowsOfThreeWithBackAtTheBottomRight()
	{
		SummaryLayout l = at(1.0, 760, 400);
		Rectangle back = l.buttons[0];
		assertEquals("Back", l.labels()[0]);
		for (int i = 1; i < l.buttons.length; i++)
		{
			assertTrue(l.buttons[i].y < back.y == i < 4);
			assertFalse(l.buttons[i].intersects(back));
		}

		assertTrue(l.buttons[1].x < l.buttons[2].x && l.buttons[2].x < l.buttons[3].x);
		assertTrue(l.buttons[4].x < l.buttons[5].x && l.buttons[5].x < back.x);
		assertEquals(l.buttons[3].x, back.x);
		assertEquals(40 + 400, back.y + back.height);
		assertTrue(l.moves.y + l.moves.height <= l.buttons[1].y);
	}
}
