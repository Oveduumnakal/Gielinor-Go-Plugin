/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.event.MouseEvent;
import java.awt.geom.Point2D;
import java.awt.image.BufferedImage;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

/**
 * Checks the Tessellation looks: how the window and the notice build up and fold away, where a pinned box grows from,
 * and that the intro offers all six looks.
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
		rig.theme = WindowTheme.RUNELITE_DARK;
		rig.animation = WindowAnimation.SHARD;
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
		return WindowAnimation.SHARD.buildMs(layout.body.width, layout.body.height, layout.scale);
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
	public void aTabClickedWhileAPageIsStillBuildingFadesInWithNoEmptyFrame()
	{
		PartyRig rig = openOnParty();
		BufferedImage blank = blankPage(rig);
		rig.click(WindowTab.BAG.hitId());
		rig.now += 100;
		rig.paint();
		rig.click(WindowTab.PARTY.hitId());
		BufferedImage first = rig.paint();
		rig.now += WindowTimes.TAB;
		BufferedImage faded = rig.paint();
		int whole = pageChanges(rig, blank, faded);
		assertTrue("the page is there on the first frame", pageChanges(rig, blank, first) > whole / 2);
		assertTrue("and still fading", pageChanges(rig, first, faded) > whole / 2);
		rig.now += 700;
		BufferedImage settled = rig.paint();
		rig.now += 3_000;
		assertEquals("nothing is left to build", 0, farChanges(rig, settled, rig.paint()));
	}

	@Test
	public void quickClicksOnOneTabAfterAnotherNeverLeaveThePageEmpty()
	{
		PartyRig rig = openOnParty();
		BufferedImage blank = blankPage(rig);
		int least = pageChanges(rig, blank, rig.paint()) / 4;
		WindowTab[] clicks = {WindowTab.BAG, WindowTab.STORAGE, WindowTab.TASKS, WindowTab.PARTY, WindowTab.BAG};
		for (long gap : new long[] {10, 60, 200, 450})
		{
			for (WindowTab tab : clicks)
			{
				rig.click(tab.hitId());
				for (long at = 0; at < gap; at += 10)
				{
					int there = pageChanges(rig, blank, rig.paint());
					assertTrue(tab + " every " + gap + " ms, at " + at + ": " + there, there > least);
					rig.now += 10;
				}
			}

			rig.now += 3_000;
			rig.paint();
		}
	}

	@Test
	public void aTabClickedWhileTheWindowBuildsDoesNotBuildThePageAgain()
	{
		PartyRig rig = openOnParty();
		BufferedImage blank = blankPage(rig);
		rig.shell.close(rig.now, ShellMotion.Phase.CLOSE);
		rig.now += 3_000;
		rig.paint();
		rig.open();
		rig.now += 400;
		rig.paint();
		rig.click(WindowTab.BAG.hitId());
		rig.now += WindowAnimation.SHARD.slowestMs() - 400 - 10;
		rig.paint();
		rig.now += 20;
		BufferedImage built = rig.paint();
		rig.now += 3_000;
		assertEquals("the page stays whole once the window is", 0, farChanges(rig, built, rig.paint()));
		assertTrue(pageChanges(rig, blank, built) > 0);
	}

	@Test
	public void openingAWindowThatIsStillClosingCarriesOnFromWhereItIs()
	{
		PartyRig rig = openOnParty();
		rig.shell.close(rig.now, ShellMotion.Phase.CLOSE);
		rig.paint();
		rig.now += 150;
		BufferedImage closing = rig.paint();
		rig.shell.open(rig.now);
		BufferedImage again = rig.paint();
		assertTrue("no jump: " + changes(closing, again), changes(closing, again) < all(rig) / 50);
		int last = 0;
		for (int i = 0; i < 30; i++)
		{
			rig.now += 20;
			BufferedImage next = rig.paint();
			int shown = shown(next);
			assertTrue("only ever more of it", shown >= last - all(rig) / 100);
			last = shown;
		}

		assertTrue("whole again", shown(again) < last);
	}

	@Test
	public void closingAWindowThatIsStillBuildingFoldsWhatThereIs()
	{
		PartyRig rig = openOnParty();
		rig.shell.close(rig.now, ShellMotion.Phase.CLOSE);
		rig.now += 3_000;
		rig.paint();
		rig.open();
		rig.now += 200;
		BufferedImage building = rig.paint();
		rig.shell.close(rig.now, ShellMotion.Phase.CLOSE);
		BufferedImage folding = rig.paint();
		assertTrue("the same part of it is there: " + unmatched(building, folding),
			unmatched(building, folding) < all(rig) / 50);
		rig.now += Math.round(WindowAnimation.SHARD.slowestMs() * ShellMotion.FOLD_SHARE);
		assertEquals(0, shown(rig.paint()));
	}

	@Test
	public void combatClosingAHalfBuiltWindowDoesNotShowTheRestOfIt()
	{
		PartyRig rig = openOnParty();
		rig.shell.close(rig.now, ShellMotion.Phase.CLOSE);
		rig.now += 3_000;
		rig.paint();
		rig.open();
		rig.now += 200;
		BufferedImage building = rig.paint();
		rig.shell.close(rig.now, ShellMotion.Phase.COMBAT_CLOSE);
		BufferedImage fading = rig.paint();
		assertTrue("shown " + shown(building) + " then " + shown(fading),
			shown(fading) <= shown(building) + all(rig) / 50);
		rig.now += WindowTimes.COMBAT_CLOSE;
		assertEquals(0, shown(rig.paint()));
	}

	@Test
	public void aWindowThatBuildsUpPaintsItsPageAFewTimesAndNotOnEveryFrame()
	{
		PartyRig rig = openOnParty();
		rig.shell.close(rig.now, ShellMotion.Phase.CLOSE);
		rig.now += 3_000;
		rig.paint();
		rig.drawn.clear();
		rig.paint();
		rig.shell.open(rig.now);
		int painted = 0;
		for (int i = 0; i < 40; i++)
		{
			rig.now += 16;
			rig.drawn.clear();
			rig.paint();
			painted += rig.drawn.isEmpty() ? 0 : 1;
		}

		assertTrue("painted on " + painted + " of 40 frames", painted >= 1 && painted <= 3);
	}

	@Test
	public void aRehearsalLeavesTheWindowClosedAndTheNextOpeningAsItWas()
	{
		PartyRig plain = new PartyRig();
		PartyRig rehearsed = new PartyRig();
		for (PartyRig rig : new PartyRig[] {plain, rehearsed})
		{
			rig.theme = WindowTheme.RUNELITE_DARK;
			rig.animation = WindowAnimation.SHARD;
			rig.motion = MotionMode.FULL;
			rig.publish(PartyRig.state(PartyRig.team(6)), false);
			rig.shell.patterns().only(ShardPattern.CAIRO);
		}

		rehearsed.shell.rehearse(rehearsed.width, rehearsed.height, rehearsed.now);
		assertFalse(rehearsed.shell.isOpen());
		assertFalse(rehearsed.shell.isVisible());
		assertEquals("nothing is shown", 0, shown(rehearsed.paint()));
		for (PartyRig rig : new PartyRig[] {plain, rehearsed})
		{
			rig.now += 5_000;
			rig.shell.open(rig.now);
			rig.now += 300;
		}

		assertEquals("half built", 0, changes(plain.paint(), rehearsed.paint()));
		plain.now += 3_000;
		rehearsed.now += 3_000;
		assertEquals("whole", 0, changes(plain.paint(), rehearsed.paint()));
	}

	@Test
	public void everyOpeningAndTabSwitchComesInAnotherPattern()
	{
		PartyRig rig = openOnParty();
		for (int i = 0; i < 20; i++)
		{
			ShardPattern window = rig.shell.windowPattern();
			rig.shell.showTab(WindowTab.BAG, rig.now);
			ShardPattern bag = rig.shell.pagePattern();
			assertNotEquals("the first page differs from the window", window, bag);
			rig.now += 2_000;
			rig.shell.showTab(WindowTab.PARTY, rig.now);
			assertNotEquals("a page differs from the one before", bag, rig.shell.pagePattern());
			assertEquals("a tab switch leaves the window's pattern", window, rig.shell.windowPattern());
			ShardPattern page = rig.shell.pagePattern();
			rig.now += 2_000;
			rig.shell.close(rig.now, ShellMotion.Phase.CLOSE);
			rig.now += 100;
			rig.paint();
			assertEquals("closing keeps it", window, rig.shell.windowPattern());
			rig.shell.open(rig.now);
			assertEquals("opening again part way through keeps it", window, rig.shell.windowPattern());
			rig.now += 2_000;
			rig.paint();
			rig.shell.close(rig.now, ShellMotion.Phase.CLOSE);
			rig.now += 2_000;
			rig.paint();
			rig.shell.open(rig.now);
			assertNotEquals("the next opening differs from the last page", page, rig.shell.windowPattern());
			rig.now += 2_000;
			rig.paint();
		}
	}

	/** Paints some frames 10 ms apart and counts those the page itself was painted on. */
	private static int pagePaints(PartyRig rig, int frames)
	{
		int painted = 0;
		for (int i = 0; i < frames; i++)
		{
			rig.now += 10;
			rig.drawn.clear();
			rig.paint();
			painted += rig.drawn.isEmpty() ? 0 : 1;
		}

		return painted;
	}

	@Test
	public void aWindowAtRestIsShownFromItsPictureUntilSomethingHappens()
	{
		PartyRig rig = openOnParty();
		assertEquals("a shell that keeps no pictures", 20, pagePaints(rig, 20));
		rig.shell.keepPictures();
		rig.now += WindowShell.LIVE_MS;
		assertEquals("one paint every 50 ms", 200 / WindowShell.KEEP_MS, pagePaints(rig, 20), 1);

		rig.shell.onPressed(2, rig.height / 2, MouseEvent.BUTTON1, 0, rig.now);
		rig.shell.onReleased(2, rig.height / 2, MouseEvent.BUTTON1, rig.now);
		assertEquals("live after a press", 20, pagePaints(rig, 20));
		rig.now += WindowShell.LIVE_MS;
		assertTrue("at rest again", pagePaints(rig, 20) <= 5);

		rig.now += WindowShell.KEEP_MS - rig.now % WindowShell.KEEP_MS;
		rig.paint();
		rig.publish(PartyRig.state(PartyRig.team(3)), false);
		rig.drawn.clear();
		rig.paint();
		assertFalse("a new state shows at once", rig.drawn.isEmpty());
	}

	@Test
	public void theKeptPictureLooksLikeTheWindowItself()
	{
		PartyRig rig = openOnParty();
		BufferedImage itself = rig.paint();
		rig.shell.keepPictures();
		rig.paint();
		BufferedImage kept = rig.paint();
		for (int y = 0; y < rig.height; y++)
		{
			for (int x = 0; x < rig.width; x++)
			{
				Color a = new Color(itself.getRGB(x, y), true);
				Color b = new Color(kept.getRGB(x, y), true);
				if (a.getAlpha() < 250)
					continue;

				int apart = Math.max(Math.abs(a.getRed() - b.getRed()),
					Math.max(Math.abs(a.getGreen() - b.getGreen()), Math.abs(a.getBlue() - b.getBlue())));
				assertTrue("at " + x + "," + y + ": " + a + " and " + b, apart <= 3);
			}
		}
	}

	/** Paints the window as it is with nothing on its page. */
	private static BufferedImage blankPage(PartyRig rig)
	{
		rig.shell.pages(new BlankPages());
		BufferedImage blank = rig.paint();
		rig.shell.pages(rig.pages);
		rig.paint();
		return blank;
	}

	private static int all(PartyRig rig)
	{
		return rig.width * rig.height;
	}

	private static int changes(BufferedImage before, BufferedImage after)
	{
		int changed = 0;
		for (int y = 0; y < before.getHeight(); y++)
		{
			for (int x = 0; x < before.getWidth(); x++)
				changed += before.getRGB(x, y) == after.getRGB(x, y) ? 0 : 1;
		}

		return changed;
	}

	/** Counts the pixels painted on in one picture and not in the other, whatever their colour. */
	private static int unmatched(BufferedImage before, BufferedImage after)
	{
		int changed = 0;
		for (int y = 0; y < before.getHeight(); y++)
		{
			for (int x = 0; x < before.getWidth(); x++)
				changed += (before.getRGB(x, y) >>> 24 == 0) == (after.getRGB(x, y) >>> 24 == 0) ? 0 : 1;
		}

		return changed;
	}

	/** Counts the pixels anything is painted on. */
	private static int shown(BufferedImage image)
	{
		return changes(image, new BufferedImage(image.getWidth(), image.getHeight(), BufferedImage.TYPE_INT_ARGB));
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
	public void theIntroOffersEveryThemeAndEveryAnimation()
	{
		assertEquals(Arrays.asList("RuneLite dark", "Glass silver", "Field journal", "Smooth", "Tessellation",
			"Sketch"),
			IntroChoices.lookLabels());
	}

	/** A page that paints nothing at all, to tell an empty page from a painted one. */
	private static final class BlankPages implements WindowShell.PageActions
	{
		@Override
		public List<Hit> hits(WindowTab tab, Rectangle body)
		{
			return Collections.emptyList();
		}

		@Override
		public void press(Hit hit)
		{
			return;
		}

		@Override
		public void menu(Hit hit, int x, int y, boolean keyboard)
		{
			return;
		}

		@Override
		public void wheel(int x, int y, int rotation)
		{
			return;
		}

		@Override
		public boolean paint(Graphics2D g, WindowTab tab, PageContext ctx)
		{
			return true;
		}

		@Override
		public int depth()
		{
			return 0;
		}

		@Override
		public void back()
		{
			return;
		}
	}
}
