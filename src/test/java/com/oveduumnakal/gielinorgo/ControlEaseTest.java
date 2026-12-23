/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import java.awt.Rectangle;
import java.awt.image.BufferedImage;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

/** Checks that buttons and tabs ease under the mouse in Full, change at once otherwise, and click at once. */
public class ControlEaseTest
{
	private static final long HALF = WindowTimes.PRESS / 2;

	@Test
	public void inFullTheMouseOverEasesInAndBackOut()
	{
		ControlEase ease = new ControlEase();
		assertEquals(0.0, ease.hover("a", false, MotionMode.FULL, 0), 0.0);
		assertEquals("from where it was", 0.0, ease.hover("a", true, MotionMode.FULL, 20), 0.0);
		double half = ease.hover("a", true, MotionMode.FULL, 20 + HALF);
		assertTrue("on the way " + half, half > 0.1 && half < 0.99);
		assertEquals(1.0, ease.hover("a", true, MotionMode.FULL, 20 + WindowTimes.PRESS), 0.0);
		assertEquals(1.0, ease.hover("a", false, MotionMode.FULL, 120), 0.0);
		double back = ease.hover("a", false, MotionMode.FULL, 120 + HALF);
		assertTrue("on the way back " + back, back > 0.01 && back < 0.9);
		assertEquals(0.0, ease.hover("a", false, MotionMode.FULL, 120 + WindowTimes.PRESS), 0.0);
	}

	@Test
	public void aPressReleasedEarlyEasesBackFromWhereItGot()
	{
		ControlEase ease = new ControlEase();
		ease.press("a", false, MotionMode.FULL, 0);
		ease.press("a", true, MotionMode.FULL, 10);
		double got = ease.press("a", true, MotionMode.FULL, 30);
		assertTrue(got > 0.0 && got < 1.0);
		assertEquals(got, ease.press("a", false, MotionMode.FULL, 30), 1e-9);
		assertTrue(ease.press("a", false, MotionMode.FULL, 30 + HALF) < got);
		assertEquals("the hover of the same control is its own", 0.0,
			ease.hover("a", false, MotionMode.FULL, 40), 0.0);
	}

	@Test
	public void reducedAndOffChangeAtOnce()
	{
		for (MotionMode mode : new MotionMode[] {MotionMode.REDUCED, MotionMode.OFF})
		{
			ControlEase ease = new ControlEase();
			assertEquals(0.0, ease.hover("a", false, mode, 0), 0.0);
			assertEquals(1.0, ease.hover("a", true, mode, 20), 0.0);
			assertEquals(1.0, ease.press("a", true, mode, 20), 0.0);
			assertEquals(0.0, ease.hover("a", false, mode, 40), 0.0);
		}
	}

	@Test
	public void aControlThatWasNotDrawnForAWhileStartsAsItIs()
	{
		ControlEase ease = new ControlEase();
		ease.hover("a", true, MotionMode.FULL, 0);
		assertEquals(0.0, ease.hover("a", false, MotionMode.FULL, ControlEase.GONE_MS + 1), 0.0);
		ease.hover("a", true, MotionMode.FULL, ControlEase.GONE_MS + 20);
		ease.clear();
		assertEquals(0.0, ease.hover("a", false, MotionMode.FULL, ControlEase.GONE_MS + 30), 0.0);
	}

	@Test
	public void aTabEasesUnderTheMouseAndStillSwitchesAtOnce()
	{
		for (WindowTheme theme : new WindowTheme[] {WindowTheme.RUNELITE_DARK, WindowTheme.RUNELITE_GLASS})
		{
			PartyRig rig = open(theme);
			Rectangle tab = rig.hit(WindowTab.BAG.hitId()).bounds();
			BufferedImage still = rig.paint();
			rig.shell.onMoved(tab.x + tab.width / 2, tab.y + tab.height / 2, rig.now);
			rig.paint();
			rig.now += HALF / 2;
			BufferedImage partWay = rig.paint();
			rig.now += WindowTimes.PRESS;
			BufferedImage lit = rig.paint();
			assertTrue(theme + " eases", changes(still, partWay, tab) > 0);
			assertTrue(theme + " goes on", changes(partWay, lit, tab) > 0);
			rig.click(WindowTab.BAG.hitId());
			assertEquals(theme + " the click acts at once", WindowTab.BAG, rig.shell.tab());
		}
	}

	private static PartyRig open(WindowTheme theme)
	{
		PartyRig rig = new PartyRig();
		rig.theme = theme;
		rig.motion = MotionMode.FULL;
		rig.publish(PartyRig.state(PartyRig.team(3)), false);
		rig.open();
		rig.now += 5_000;
		rig.paint();
		return rig;
	}

	private static int changes(BufferedImage before, BufferedImage after, Rectangle box)
	{
		int changed = 0;
		for (int y = box.y; y < box.y + box.height; y++)
		{
			for (int x = box.x; x < box.x + box.width; x++)
				changed += before.getRGB(x, y) == after.getRGB(x, y) ? 0 : 1;
		}

		return changed;
	}
}
