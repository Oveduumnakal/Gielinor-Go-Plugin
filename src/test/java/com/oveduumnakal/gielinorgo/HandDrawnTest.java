/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

/** The Field journal's drawing: its hands, its lettering, the pictures it keeps and its pencil. */
public class HandDrawnTest
{
	private static final Rectangle2D BOX = new Rectangle2D.Double(12, 9, 180, 60);

	@Before
	@After
	public void letGo()
	{
		Hand.only(null);
		PaperPrints.frameDone();
		PaperPrints.clear();
	}

	/** Paints a row with a name on it, moved down by some pixels with the point its hand measures from. */
	private static int[] row(Hand hand, WindowTheme theme, int down)
	{
		BufferedImage image = new BufferedImage(210, 120, BufferedImage.TYPE_INT_ARGB_PRE);
		Graphics2D g = image.createGraphics();
		WindowStyle.prepare(g);
		hand.from(0, down);
		WindowStyle style = WindowStyle.of(theme, 1.0)
			.drawnBy(hand);
		style.button(g, new Rectangle2D.Double(BOX.getX(), BOX.getY() + down, BOX.getWidth(), BOX.getHeight()),
			"Dark wizard", false, false, 0, 0);
		g.dispose();
		return image.getRGB(0, down, 210, 80, null, 0, 210);
	}

	@Test
	public void oneHandDrawsTheSameTwiceAndAnotherDrawsItDifferently()
	{
		int[] first = row(new Hand(0.9, 5), WindowTheme.FIELD_JOURNAL, 0);
		PaperPrints.clear();

		assertTrue("drawn again", Arrays.equals(first, row(new Hand(0.9, 5), WindowTheme.FIELD_JOURNAL, 0)));
		assertTrue("copied", Arrays.equals(first, row(new Hand(0.9, 5), WindowTheme.FIELD_JOURNAL, 0)));
		assertFalse("another hand", Arrays.equals(first, row(new Hand(0.9, 6), WindowTheme.FIELD_JOURNAL, 0)));
	}

	@Test
	public void aRowThatScrollsKeepsItsDrawing()
	{
		assertTrue(Arrays.equals(row(new Hand(1.1, 5), WindowTheme.FIELD_JOURNAL, 0),
			row(new Hand(1.1, 5), WindowTheme.FIELD_JOURNAL, 17)));
	}

	@Test
	public void theOtherThemesAreNotDrawnByHand()
	{
		for (WindowTheme theme : new WindowTheme[] {WindowTheme.RUNELITE_DARK, WindowTheme.RUNELITE_GLASS})
			assertTrue(theme.toString(),
				Arrays.equals(row(new Hand(0.7, 1), theme, 0), row(new Hand(1.2, 2), theme, 0)));

		assertEquals("nothing is kept for them", 0, PaperPrints.size());
	}

	@Test
	public void handsAreBetweenSlightAndMedium()
	{
		double least = 9;
		double most = 0;
		for (int i = 0; i < 400; i++)
		{
			double loose = Hand.next().loose;
			least = Math.min(least, loose);
			most = Math.max(most, loose);
		}

		assertTrue(least + " to " + most, least >= 0.7 && least < 0.75 && most <= 1.2 && most > 1.15);
	}

	@Test
	public void linesOfWritingAreAsHighAsTheGamesFont()
	{
		Graphics2D g = new BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB).createGraphics();
		for (WindowFonts.Face face : WindowFonts.Face.values())
		{
			for (int step = 1; step <= 4; step++)
			{
				FontMetrics game = g.getFontMetrics(WindowFonts.ofStep(face, step));
				FontMetrics hand = g.getFontMetrics(HandLetters.ofStep(face, step));
				String at = face + " " + step;
				assertNotEquals(at, WindowFonts.ofStep(face, step), HandLetters.ofStep(face, step));
				assertEquals(at + " above", game.getAscent(), hand.getAscent(), step - 1);
				assertEquals(at + " in all", game.getHeight(), hand.getHeight(), step - 1);
			}
		}
	}

	@Test
	public void aLetterTheFontLacksIsStillWritten()
	{
		Font font = HandLetters.ofStep(WindowFonts.Face.REGULAR, 1);
		for (String text : new String[] {"\u2192", "\u2713"})
		{
			assertFalse(text, font.canDisplay(text.charAt(0)));
			BufferedImage image = new BufferedImage(40, 40, BufferedImage.TYPE_INT_ARGB);
			Graphics2D g = image.createGraphics();
			g.setColor(Color.BLACK);
			HandLetters.draw(g, text, 10, 25, font, Hand.steady());
			g.dispose();
			int inked = 0;
			for (int argb : image.getRGB(0, 0, 40, 40, null, 0, 40))
				inked += argb >>> 24 > 128 ? 1 : 0;

			assertTrue(text + " " + inked, inked > 5);
		}
	}

	@Test
	public void theFontsLicenceShipsWithIt() throws IOException
	{
		try (InputStream in = HandLetters.class.getResourceAsStream("fonts/OFL.txt"))
		{
			String text = new String(in.readAllBytes(), StandardCharsets.UTF_8);
			assertTrue(text.contains("Copyright (c) 2024 by Excalidraw"));
			assertTrue(text.contains("SIL OPEN FONT LICENSE Version 1.1"));
		}
	}

	@Test
	public void aFrameOfTheWindowDrawsAShareAndTheNextOnesTheRest()
	{
		BufferedImage image = new BufferedImage(600, 600, BufferedImage.TYPE_INT_ARGB_PRE);
		Graphics2D g = image.createGraphics();
		WindowStyle style = WindowStyle.of(WindowTheme.FIELD_JOURNAL, 1.0);
		int frames = 0;
		long before = -1;
		while (PaperPrints.roughs() > before && frames < 50)
		{
			before = PaperPrints.roughs();
			PaperPrints.frame();
			for (int i = 0; i < 40; i++)
				style.button(g, new Rectangle(10, 10 + 14 * i, 500, 60), "Button " + i, false, false, 0, 0);

			PaperPrints.frameDone();
			frames++;
		}

		assertTrue("took " + frames, frames > 2 && frames < 20);
		assertEquals("a box and a text each", 80, PaperPrints.size());
	}

	@Test
	public void picturesAreDrawnOneByOneOffTheThreadThatAsks()
	{
		List<Runnable> jobs = new ArrayList<>();
		PencilBox box = new PencilBox(jobs::add, jobs::add, null);
		BufferedImage creature = new BufferedImage(20, 20, BufferedImage.TYPE_INT_ARGB);
		Graphics2D g = creature.createGraphics();
		g.setColor(new Color(0x406030));
		g.fillOval(3, 3, 14, 14);
		g.dispose();
		PencilBox.Drawing drawing = box.creature("frog", Arrays.asList(creature, creature, creature), 30);
		assertEquals("nothing yet", 0, drawing.size());
		assertEquals("so the picture itself shows", 0.0, drawing.shown(1_000), 0);
		for (int i = 0; i < 3; i++)
		{
			assertEquals("one at a time", i + 1, jobs.size());
			jobs.get(i).run();
			assertEquals(i + 1, drawing.size());
		}

		assertEquals("fades in from when it was missed", 0.5, drawing.shown(1_000 + PencilBox.FADE_MS / 2), 0.01);
		assertEquals(1.0, drawing.shown(1_000 + PencilBox.FADE_MS), 0);
		assertEquals("the same one", drawing, box.creature("frog", Arrays.asList(creature, creature, creature), 30));
		assertEquals(30, drawing.at(0).getWidth());
		assertEquals("still see-through round it", 0, drawing.at(0).getRGB(0, 0) >>> 24);
		assertTrue("and filled inside", drawing.at(0).getRGB(15, 15) >>> 24 > 200);

		box.sweep(5_000);
		box.sweep(50_000);
		assertEquals(1, box.size());
		box.sweep(70_000);
		assertEquals("let go when nobody looks", 0, box.size());
	}

	@Test
	public void aDrawingNobodyWantsAnyMoreIsNotMade()
	{
		List<Runnable> jobs = new ArrayList<>();
		PencilBox box = new PencilBox(jobs::add, jobs::add, null);
		BufferedImage scene = new BufferedImage(8, 8, BufferedImage.TYPE_INT_RGB);
		PencilBox.Drawing drawing = box.creature("frog", Arrays.asList(scene), 30);
		box.clear();
		jobs.get(0).run();
		assertEquals(0, drawing.size());
	}

	@Test
	public void eachPageIsDrawnByAnotherHandAndTheTabsKeepTheirs()
	{
		PartyRig rig = new PartyRig();
		Hand.only(null);
		rig.theme = WindowTheme.FIELD_JOURNAL;
		rig.publish(PartyRig.state(PartyRig.team(4)), true);
		rig.open();
		BufferedImage first = settled(rig);
		BufferedImage still = settled(rig);
		rig.click(WindowTab.STORAGE.hitId());
		settled(rig);
		rig.click(WindowTab.PARTY.hitId());
		BufferedImage again = settled(rig);

		int header = rig.height / 9;
		assertEquals("stays as it is while on screen", 0, differing(first, still, 0, rig.height));
		assertEquals("header and tabs stay", 0, differing(first, again, 0, header));
		assertTrue("the page is new", differing(first, again, header, rig.height) > 2_000);
	}

	private static BufferedImage settled(PartyRig rig)
	{
		for (int i = 0; i < 12; i++)
		{
			rig.now += 300;
			rig.paint();
		}

		return rig.paint();
	}

	private static int differing(BufferedImage a, BufferedImage b, int from, int to)
	{
		int count = 0;
		for (int y = from; y < to; y++)
		{
			for (int x = 0; x < a.getWidth(); x++)
				count += a.getRGB(x, y) == b.getRGB(x, y) ? 0 : 1;
		}

		return count;
	}
}
