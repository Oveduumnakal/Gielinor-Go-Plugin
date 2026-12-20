/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import java.awt.Rectangle;
import java.awt.geom.Point2D;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/**
 * Checks the build-up looks: who gets them, how the window and the notice build up and fold away, where a pinned box
 * grows from, and that the intro offers all six looks.
 */
public class BuildUpLookTest
{
	@Test
	public void aPlayerWhoNeverChoseALookGetsTheNewDefault()
	{
		assertEquals(Collections.emptyMap(), LookRollout.writes(null, null, null));
	}

	@Test
	public void aLookChosenBeforeStaysAsItWas()
	{
		Map<String, Object> bronze = new LinkedHashMap<>();
		bronze.put(GielinorGoConfig.GLASS_BORDER, GlassBorder.BRONZE);
		bronze.put(GielinorGoConfig.WINDOW_BUILD_UP, false);
		assertEquals(bronze, LookRollout.writes("true", null, null));
		assertEquals(Collections.singletonMap(GielinorGoConfig.WINDOW_BUILD_UP, false),
			LookRollout.writes("true", "STEEL_BLUE", null));
		assertEquals(Collections.singletonMap(GielinorGoConfig.WINDOW_BUILD_UP, false),
			LookRollout.writes(null, "BRONZE", null));
	}

	@Test
	public void theRolloutRunsOnce()
	{
		assertEquals(Collections.emptyMap(), LookRollout.writes("false", "BRONZE", "false"));
		assertEquals(Collections.emptyMap(), LookRollout.writes(null, null, "true"));
	}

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
		assertEquals(0.75, ShellMotion.built(MotionMode.FULL, ShellMotion.Phase.CLOSE, 150, 600).built, 1e-9);
		ShellMotion.Frame closed = ShellMotion.built(MotionMode.FULL, ShellMotion.Phase.CLOSE, 600, 600);
		assertTrue(closed.done);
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
		assertTrue(IntroChoices.THEMES.contains(WindowTheme.RUNELITE_GLASS_STEEL_BUILD));
	}
}
