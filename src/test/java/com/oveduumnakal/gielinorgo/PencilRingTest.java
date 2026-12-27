/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;

import org.junit.After;
import org.junit.Test;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotSame;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

/** Checks the Field journal's bubbles: that no other theme has them, and how their drawings are made and kept. */
public class PencilRingTest
{
	private static final int SIDE = 60;

	@After
	public void drawAtOnceAgain()
	{
		PencilIcons.drawOn(Runnable::run);
		PencilRing.clear();
	}

	private static int[] battle(WindowTheme theme)
	{
		BufferedImage image = new BufferedImage(SIDE, SIDE, BufferedImage.TYPE_INT_ARGB);
		Graphics2D g = image.createGraphics();
		WindowStyle.prepare(g);
		new BubblePainter().navBubble(g, WindowStyle.of(theme, 1), WindowTab.BATTLE, 30, 30, 15, 1, 0, false);
		g.dispose();
		return image.getRGB(0, 0, SIDE, SIDE, null, 0, SIDE);
	}

	private static int[] body()
	{
		BufferedImage image = new BufferedImage(SIDE, SIDE, BufferedImage.TYPE_INT_ARGB);
		Graphics2D g = image.createGraphics();
		PencilRing.body(g, 30, 30, 15, Color.RED);
		g.dispose();
		return image.getRGB(0, 0, SIDE, SIDE, null, 0, SIDE);
	}

	@Test
	public void onlyTheFieldJournalHasPaperBubbles()
	{
		int beside = 30 * SIDE + 20;
		for (WindowTheme theme : WindowTheme.values())
		{
			boolean paper = battle(theme)[beside] == PencilRing.PAPER.getRGB();
			assertEquals(theme.toString(), theme == WindowTheme.FIELD_JOURNAL, paper);
		}
	}

	@Test
	public void theHoverRingFadesWithItsBubble()
	{
		BufferedImage image = new BufferedImage(SIDE, SIDE, BufferedImage.TYPE_INT_ARGB);
		Graphics2D g = image.createGraphics();
		WindowStyle.prepare(g);
		new BubblePainter().navBubble(g, WindowStyle.of(WindowTheme.FIELD_JOURNAL, 1), WindowTab.BAG, 30, 30, 15, 0.2,
			1, false);
		g.dispose();
		for (int x = 0; x < SIDE; x++)
			assertTrue("at " + x, image.getRGB(x, 30) >>> 24 < 130);
	}

	@Test
	public void theOtherThemesAskForNoPencilPictures()
	{
		List<Runnable> jobs = new ArrayList<>();
		PencilIcons.drawOn(jobs::add);
		battle(WindowTheme.RUNELITE_DARK);
		battle(WindowTheme.RUNELITE_GLASS);
		assertEquals(0, jobs.size());
		battle(WindowTheme.FIELD_JOURNAL);
		assertEquals(1, jobs.size());
	}

	@Test
	public void aBubbleIsDrawnTheSameEveryTimeAndStaysInsideItsPicture()
	{
		int[] first = body();
		PencilRing.clear();
		int[] again = body();
		assertArrayEquals(first, again);
		assertEquals("paper in the middle", PencilRing.PAPER.getRGB(), first[30 * SIDE + 30]);
		for (int i = 0; i < SIDE; i++)
			assertEquals("nothing at the edge", 0, first[i * SIDE + 8] >>> 24);
	}

	@Test
	public void aPictureShowsUntilItsDrawingIsThere()
	{
		List<Runnable> jobs = new ArrayList<>();
		PencilIcons.drawOn(jobs::add);
		BufferedImage jar = JarIcons.source(JarType.STAB, 96);
		assertSame(jar, PencilIcons.of("jar", jar));
		assertSame(jar, PencilIcons.of("jar", jar));
		assertEquals("asked for once", 1, jobs.size());
		jobs.get(0).run();
		BufferedImage drawing = PencilIcons.of("jar", jar);
		assertNotSame(jar, drawing);
		assertEquals(PencilIcons.SIDE, drawing.getWidth());
		int glass = drawing.getRGB(16, 30);
		assertTrue("the glass stays pale", (glass >> 8 & 0xFF) > 150);
	}

	@Test
	public void aDrawingThatComesAfterAllWereForgottenIsDropped()
	{
		List<Runnable> jobs = new ArrayList<>();
		PencilIcons.drawOn(jobs::add);
		BufferedImage jar = JarIcons.source(JarType.RUNE, 96);
		PencilIcons.of("jar", jar);
		PencilIcons.clear();
		jobs.get(0).run();
		assertSame(jar, PencilIcons.of("jar", jar));
	}
}
