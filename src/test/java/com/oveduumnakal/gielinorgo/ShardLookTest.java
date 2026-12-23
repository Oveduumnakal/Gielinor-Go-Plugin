/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import java.awt.Rectangle;
import java.awt.geom.Point2D;
import java.awt.image.BufferedImage;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/**
 * Checks the Shard looks: how the window and the notice build up and fold away, where a pinned box grows from, and
 * that the intro offers all six looks.
 */
public class ShardLookTest
{
	@Test
	public void theWindowBuildsUpAtFullSizeAndFoldsBackWhenClosed()
	{
		ShellMotion.Frame start = ShellMotion.built(MotionMode.FULL, ShellMotion.Phase.OPEN, 0, 600);
		assertEquals(0.0, start.built, 1e-9);
		assertEquals(1.0, start.scale, 1e-9);
		assertEquals(1.0, start.alpha, 1e-9);
		assertEquals(0.5, ShellMotion.built(MotionMode.FULL, ShellMotion.Phase.OPEN, 300, 600).built, 1e-9);
		ShellMotion.Frame open = ShellMotion.built(MotionMode.FULL, ShellMotion.Phase.OPEN, 600, 600);
		assertTrue(open.done);
		assertEquals(1.0, open.built, 1e-9);
	}

	@Test
	public void closingStartsAtOnceAndIsQuickerThanOpening()
	{
		double start = ShellMotion.built(MotionMode.FULL, ShellMotion.Phase.CLOSE, 0, 600).built;
		assertEquals("part of it is gone on the first frame", 1.0 - UiReveal.HEAD_START, start, 1e-9);
		double half = ShellMotion.built(MotionMode.FULL, ShellMotion.Phase.CLOSE, 195, 600).built;
		assertEquals(start / 2, half, 1e-9);
		assertFalse(ShellMotion.built(MotionMode.FULL, ShellMotion.Phase.CLOSE, 389, 600).done);
		ShellMotion.Frame closed = ShellMotion.built(MotionMode.FULL, ShellMotion.Phase.CLOSE, 390, 600);
		assertTrue(closed.done);
		assertEquals(0.0, closed.built, 1e-9);
		assertEquals(0.0, closed.alpha, 1e-9);
	}

	@Test
	public void reducedMotionAndCombatStillFade()
	{
		ShellMotion.Frame reduced = ShellMotion.built(MotionMode.REDUCED, ShellMotion.Phase.OPEN, 40, 600);
		assertEquals(1.0, reduced.built, 1e-9);
		assertTrue(reduced.alpha < 1.0);
		ShellMotion.Frame combat = ShellMotion.built(MotionMode.FULL, ShellMotion.Phase.COMBAT_CLOSE, 10, 600);
		assertEquals(1.0, combat.built, 1e-9);
		assertTrue(combat.alpha < 1.0);
	}

	@Test
	public void theNoticeBuildsUpHoldsAndFoldsAwayInTheSameTime()
	{
		long total = NoticeClock.totalMs(MotionMode.FULL);
		assertEquals(0.5, NoticeClock.at(MotionMode.FULL, 100, 200).built, 1e-9);
		NoticeClock.Frame hold = NoticeClock.at(MotionMode.FULL, 1_000, 200);
		assertEquals(1.0, hold.built, 1e-9);
		assertEquals(1.0, hold.alpha, 1e-9);
		double folding = NoticeClock.at(MotionMode.FULL, total - WindowTimes.NOTICE_FADE / 2, 200).built;
		assertEquals(0.5, folding, 1e-9);
		assertFalse(NoticeClock.at(MotionMode.FULL, total, 200).visible);
		assertEquals(1.0, NoticeClock.at(MotionMode.REDUCED, 10, 200).built, 1e-9);
	}

	private static PartyRig openOnParty()
	{
		PartyRig rig = new PartyRig();
		rig.theme = WindowTheme.RUNELITE_DARK_SHARD;
		rig.motion = MotionMode.FULL;
		rig.publish(PartyRig.state(PartyRig.team(6)), false);
		rig.open();
		rig.now += 5_000;
		rig.paint();
		return rig;
	}

	/** Counts the pixels of the far half of the page, away from the tabs on the left, that differ. */
	private static int farChanges(PartyRig rig, BufferedImage before, BufferedImage after)
	{
		Rectangle body = WindowLayout.of(rig.width, rig.height).body;
		int changed = 0;
		for (int y = body.y + body.height / 2; y < body.y + body.height; y++)
		{
			for (int x = body.x + body.width / 2; x < body.x + body.width; x++)
				changed += before.getRGB(x, y) == after.getRGB(x, y) ? 0 : 1;
		}

		return changed;
	}

	private static int pageChanges(PartyRig rig, BufferedImage before, BufferedImage after)
	{
		Rectangle body = WindowLayout.of(rig.width, rig.height).body;
		int changed = 0;
		for (int y = body.y; y < body.y + body.height; y++)
		{
			for (int x = body.x; x < body.x + body.width; x++)
				changed += before.getRGB(x, y) == after.getRGB(x, y) ? 0 : 1;
		}

		return changed;
	}

	private static long pageMs(PartyRig rig)
	{
		WindowLayout layout = WindowLayout.of(rig.width, rig.height);
		return UiReveal.durationMs(layout.body.width, layout.body.height, layout.scale);
	}

	@Test
	public void aTabSwitchShowsAtOnceAndIsOverInTwoThirdsOfASecond()
	{
		PartyRig rig = openOnParty();
		BufferedImage party = rig.paint();
		rig.click(WindowTab.BAG.hitId());
		rig.now += 50;
		assertTrue("the page has started to change", pageChanges(rig, party, rig.paint()) > 200);
		rig.now += 620;
		BufferedImage done = rig.paint();
		rig.now += 3_000;
		assertEquals("the new page is whole", 0, pageChanges(rig, done, rig.paint()));
	}

	@Test
	public void theOldPageFoldsAwayFromTheClickedTabAheadOfTheNewOne()
	{
		PartyRig rig = openOnParty();
		BufferedImage party = rig.paint();
		rig.click(WindowTab.BAG.hitId());
		rig.now += 40;
		BufferedImage start = rig.paint();
		int all = farChanges(rig, party, new BufferedImage(rig.width, rig.height, BufferedImage.TYPE_INT_ARGB));
		assertTrue("the far side still shows the old page", farChanges(rig, party, start) < all / 50);

		rig.now += Math.round(pageMs(rig) * (1.0 + WindowShell.PAGE_LAG));
		BufferedImage done = rig.paint();
		rig.now += 3_000;
		assertEquals("the new page is whole", 0, farChanges(rig, done, rig.paint()));
		assertTrue(farChanges(rig, party, done) > 0);
	}

	@Test
	public void aPageStillBuildingGoesAtOnceWhenAnotherTabIsClicked()
	{
		PartyRig rig = openOnParty();
		BufferedImage party = rig.paint();
		rig.click(WindowTab.BAG.hitId());
		rig.now += 100;
		rig.paint();
		rig.click(WindowTab.PARTY.hitId());
		rig.now += 1;
		int left = farChanges(rig, party, rig.paint());
		assertTrue("neither page is left on the far side: " + left, left > 1_000);
		rig.now += pageMs(rig);
		BufferedImage done = rig.paint();
		rig.now += 3_000;
		assertEquals("and the next page builds without waiting", 0, farChanges(rig, done, rig.paint()));
	}

	@Test
	public void aLongNoticeBuildsUpSlowerThanAShortOneButStaysAsLong()
	{
		long shorter = NoticeClock.buildMs(176);
		long longer = NoticeClock.buildMs(320);
		assertEquals("the shards spread at one speed", 320.0 / 176.0, (double) longer / shorter, 0.01);
		assertEquals("a short notice", 291, NoticeClock.buildMs(176));
		assertEquals("a long one", 529, NoticeClock.buildMs(320));
		assertEquals(1.0, NoticeClock.at(MotionMode.FULL, shorter, shorter).built, 1e-9);
		assertTrue(NoticeClock.at(MotionMode.FULL, shorter, longer).built < 0.6);
		long last = NoticeClock.totalMs(MotionMode.FULL) - 1;
		for (long build : new long[] {shorter, longer})
		{
			assertTrue(NoticeClock.at(MotionMode.FULL, last, build).visible);
			assertFalse(NoticeClock.at(MotionMode.FULL, last + 1, build).visible);
		}
	}

	@Test
	public void aPinnedBoxGrowsFromTheSideFacingTheNearestScreenEdge()
	{
		assertEquals(new Point2D.Double(0, 50), PinnedBuild.source(new Rectangle(5, 300, 200, 100), 1000, 800));
		assertEquals(new Point2D.Double(200, 50), PinnedBuild.source(new Rectangle(790, 300, 200, 100), 1000,
			800));
		assertEquals(new Point2D.Double(100, 0), PinnedBuild.source(new Rectangle(400, 2, 200, 100), 1000, 800));
		assertEquals(new Point2D.Double(100, 100), PinnedBuild.source(new Rectangle(400, 695, 200, 100), 1000,
			800));
	}

	@Test
	public void theIntroOffersEveryLook()
	{
		assertEquals(WindowTheme.values().length, IntroChoices.THEMES.size());
		assertEquals(IntroChoices.THEMES.size(), IntroChoices.labels(IntroScript.Kind.THEME).size());
		assertTrue(IntroChoices.THEMES.contains(WindowTheme.RUNELITE_GLASS_STEEL_SHARD));
	}
}
