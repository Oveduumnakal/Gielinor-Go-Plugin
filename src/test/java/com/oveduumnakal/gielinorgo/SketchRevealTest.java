/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferInt;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotSame;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

/** Checks the Sketch animation: lines first, colours after, and never a wait for the lines (#795). */
public class SketchRevealTest
{
	private static final int W = 300;
	private static final int H = 200;
	private static final Color PAPER = new Color(0xEFE2BD);
	private static final Color FILL = new Color(0x8B2F23);

	private final List<Runnable> jobs = new ArrayList<>();
	private final WindowStyle style = WindowStyle.of(WindowTheme.FIELD_JOURNAL, WindowAnimation.SKETCH, 1.0);

	@Before
	public void drawAtOnce()
	{
		SketchBook.share(new SketchBook(Runnable::run));
	}

	@After
	public void closeTheBook()
	{
		SketchBook.share(null);
	}

	/** Paints a part with a filled box in it: an edge all round at x 100 to 200 and y 60 to 140. */
	private static void part(Graphics2D g)
	{
		g.setColor(PAPER);
		g.fillRect(0, 0, W, H);
		g.setColor(FILL);
		g.fillRect(100, 60, 100, 80);
	}

	private BufferedImage frame(UiReveal reveal, double progress)
	{
		BufferedImage image = new BufferedImage(W, H, BufferedImage.TYPE_INT_ARGB_PRE);
		Graphics2D g = image.createGraphics();
		reveal.paint(g, style, new Rectangle2D.Double(0, 0, W, H), new Point2D.Double(0, H), progress, "part",
			(layer, st) -> part(layer));
		g.dispose();
		return image;
	}

	private static int light(BufferedImage image, int x, int y)
	{
		return SketchLines.light(image.getRGB(x, y));
	}

	@Test
	public void theLinesAreDrawnBeforeTheColoursComeIn()
	{
		UiReveal reveal = new UiReveal();
		int sheet = WindowTheme.FIELD_JOURNAL.color(ThemeColor.WINDOW).getRGB();
		assertEquals("the far corner has no sheet yet", 0, frame(reveal, 0.05).getRGB(W - 4, 3) >>> 24);
		assertEquals("then a bare one", sheet, frame(reveal, 0.21).getRGB(W - 4, 3));

		BufferedImage lines = frame(reveal, 0.55);
		assertEquals("inside the box is still bare", sheet, lines.getRGB(150, 100));
		assertTrue("its edge is drawn", Math.min(light(lines, 100, 100), light(lines, 99, 100)) < 90);
		assertEquals("the finished part", PAPER.getRGB(), frame(reveal, 1.0).getRGB(W - 4, 3));
	}

	@Test
	public void aLineIsDrawnFromOneEndToTheOther()
	{
		UiReveal reveal = new UiReveal();
		int before = 0;
		for (double progress = 0.05; progress < 0.55; progress += 0.05)
		{
			BufferedImage frame = frame(reveal, progress);
			int dark = 0;
			for (int y = 0; y < H; y++)
			{
				for (int x = 0; x < W; x++)
					dark += frame.getRGB(x, y) >>> 24 > 240 && light(frame, x, y) < 90 ? 1 : 0;
			}

			assertTrue("never less of it", dark >= before);
			before = dark;
		}

		assertTrue("the whole edge: " + before, before > 300);
	}

	@Test
	public void closingShowsTheLinesAgainFromItsFirstFrame()
	{
		UiReveal reveal = new UiReveal();
		for (double progress = 0.05; progress <= 1.0; progress += 0.05)
			frame(reveal, progress);

		frame(reveal, 1.0);
		frame(reveal, 1.0 - UiReveal.HEAD_START);
		BufferedImage lines = frame(reveal, 0.55);
		assertTrue(Math.min(light(lines, 100, 100), light(lines, 99, 100)) < 90);
	}

	@Test
	public void aPartWhoseLinesAreLateGetsItsColoursInstead()
	{
		SketchBook.share(new SketchBook(jobs::add));
		UiReveal reveal = new UiReveal();
		int sheet = WindowTheme.FIELD_JOURNAL.color(ThemeColor.WINDOW).getRGB();
		frame(reveal, 0.02);
		assertEquals("not in the first frame, which has enough to do", 0, jobs.size());
		frame(reveal, 0.04);
		assertEquals("asked for once", 1, jobs.size());
		assertEquals(sheet, frame(reveal, 0.29).getRGB(150, 100));
		frame(reveal, SketchReveal.LATEST);
		jobs.get(0).run();
		BufferedImage coloured = frame(reveal, 0.7);
		assertEquals("no lines this time", 1, jobs.size());
		assertTrue("the colours are coming in", light(coloured, 110, 130) < light(frame(reveal, 0.31), 110, 130) - 30);
		assertEquals("and end the same", FILL.getRGB(), frame(reveal, 1.0).getRGB(150, 100));
	}

	@Test
	public void linesThatComeALittleLateAreStillDrawnInTime()
	{
		SketchBook.share(new SketchBook(jobs::add));
		UiReveal reveal = new UiReveal();
		frame(reveal, 0.02);
		BufferedImage bare = frame(reveal, 0.21);
		jobs.get(0).run();
		assertArrayEquals("nothing jumps in as they arrive", pixels(bare), pixels(frame(reveal, 0.21)));
		BufferedImage lines = frame(reveal, 0.67);
		assertTrue(Math.min(light(lines, 199, 65), light(lines, 200, 65)) < 120);
	}

	@Test
	public void withNoBookThePartStillComesIn()
	{
		SketchBook.share(null);
		UiReveal reveal = new UiReveal();
		frame(reveal, 0.1);
		assertEquals(FILL.getRGB(), frame(reveal, 0.999).getRGB(110, 130));
	}

	@Test
	public void anOldPageClearsFromTheTabOutward()
	{
		UiReveal reveal = new UiReveal();
		Rectangle2D area = new Rectangle2D.Double(0, 0, W, H);
		BufferedImage image = new BufferedImage(W, H, BufferedImage.TYPE_INT_ARGB_PRE);
		Graphics2D g = image.createGraphics();
		reveal.hold(g, style, area, (layer, st) -> part(layer));
		reveal.clear(g, area, new Point2D.Double(0, H), 0.15);
		g.dispose();
		assertEquals("gone at the source", 0, image.getRGB(3, H - 4) >>> 24);
		assertEquals("still there far away", PAPER.getRGB(), image.getRGB(W - 4, 3));
	}

	private static int[] pixels(BufferedImage image)
	{
		return ((DataBufferInt) image.getRaster()
			.getDataBuffer()).getData();
	}

	private static BufferedImage words(String text, WindowFonts.Face face, WindowTheme theme, double scale)
	{
		BufferedImage image = new BufferedImage((int) (150 * scale), (int) (30 * scale),
			BufferedImage.TYPE_INT_ARGB_PRE);
		Graphics2D g = image.createGraphics();
		WindowStyle.prepare(g);
		g.setColor(theme.color(ThemeColor.WINDOW));
		g.fillRect(0, 0, image.getWidth(), image.getHeight());
		WindowStyle drawn = WindowStyle.of(theme, scale);
		Font font = drawn.font(face, WindowFonts.BODY_UNITS);
		drawn.text(g, text, (int) (8 * scale), (int) (20 * scale), font, ThemeColor.TEXT);
		g.dispose();
		return image;
	}

	@Test
	public void lettersKeepEveryStrokeWhileTheyAreOnlyLines()
	{
		for (WindowTheme theme : WindowTheme.values())
		{
			for (double scale : new double[] {1.0, 1.5, 2.0})
			{
				for (String text : new String[] {"Bag Uncommon", "Exceptional", "wizard 838", "More xX kK"})
				{
					keepsItsStrokes(text, WindowFonts.Face.REGULAR, theme, scale);
					keepsItsStrokes(text, WindowFonts.Face.BOLD, theme, scale);
				}
			}
		}
	}

	/** Gives the colour of the letters: the one furthest from the ground, which soft edges only come near. */
	private static int darkest(BufferedImage image)
	{
		int ground = image.getRGB(0, 0);
		int best = ground;
		for (int argb : pixels(image))
			best = apart(argb, ground) > apart(best, ground) ? argb : best;

		return best;
	}

	private static double covered(int argb, int ground, int letter)
	{
		return apart(argb, ground) / (double) apart(letter, ground);
	}

	private static int apart(int a, int b)
	{
		return Math.abs((a >> 16 & 0xFF) - (b >> 16 & 0xFF)) + Math.abs((a >> 8 & 0xFF) - (b >> 8 & 0xFF))
			+ Math.abs((a & 0xFF) - (b & 0xFF));
	}

	private static void keepsItsStrokes(String text, WindowFonts.Face face, WindowTheme theme, double scale)
	{
		BufferedImage image = words(text, face, theme, scale);
		SketchSpread spread = new SketchSpread(image.getWidth(), image.getHeight(), 0, 0);
		SketchLines lines = SketchLines.trace(pixels(image), spread, scale, theme.paper());
		int letter = darkest(image);
		int ground = image.getRGB(0, 0);
		int all = 0;
		int kept = 0;
		int extra = 0;
		for (int i = 0; i < lines.ink.length; i++)
		{
			double covered = covered(image.getRGB(i % image.getWidth(), i / image.getWidth()), ground, letter);
			boolean own = covered > 0.75;
			boolean inked = (lines.ink[i] & 0xFF) > 128;
			all += own ? 1 : 0;
			kept += own && inked ? 1 : 0;
			extra += covered < 0.1 && inked ? 1 : 0;
		}

		String at = theme + " " + scale + " " + text + ": " + kept + " of " + all + ", " + extra + " more";
		assertTrue(at, all > 50 && kept >= 0.97 * all);
		assertTrue(at, extra <= 0.1 * all);
	}

	@Test
	public void aPartShownAgainUsesTheLinesItHas()
	{
		SketchBook book = new SketchBook(jobs::add);
		BufferedImage bag = words("Bag Uncommon", WindowFonts.Face.REGULAR, WindowTheme.FIELD_JOURNAL, 1.0);
		SketchSpread spread = book.spread(bag.getWidth(), bag.getHeight(), 0, 0);
		SketchBook.Sheet first = book.sheet(pixels(bag), bag.getWidth(), spread, style, null);
		assertNull("not found yet", first.lines());
		jobs.get(0).run();

		assertSame("the source barely moved", spread, book.spread(bag.getWidth(), bag.getHeight(), 1, 1));
		assertSame(first, book.sheet(pixels(bag), bag.getWidth(), spread, style, null));
		assertEquals(1, jobs.size());
		BufferedImage other = words("Exceptional", WindowFonts.Face.REGULAR, WindowTheme.FIELD_JOURNAL, 1.0);
		assertNotSame("other words, other lines", first,
			book.sheet(pixels(other), other.getWidth(), spread, style, null));
		assertNotSame("another source", spread, book.spread(bag.getWidth(), bag.getHeight(), 140, 0));
	}

	@Test
	public void picturesOfAnySizeCanBeTraced()
	{
		Random random = new Random(795);
		for (int w = 1; w <= 14; w++)
		{
			for (int h = 1; h <= 14; h++)
			{
				int[] picture = new int[w * h];
				for (int i = 0; i < picture.length; i++)
					picture[i] = 0xFF000000 | random.nextInt(0x1000000);

				SketchLines lines = SketchLines.trace(picture, new SketchSpread(w, h, -5, h + 5), 2.0, false);
				assertEquals(w * h, lines.ink.length);
			}
		}
	}

	@Test
	public void marksAtTheVeryBottomCanBeTracedInABigWindow()
	{
		Random random = new Random(803);
		for (double scale : new double[] {1.0, 1.5, 2.0, 3.0})
		{
			int[] picture = new int[60 * 60];
			for (int i = 0; i < picture.length; i++)
				picture[i] = random.nextInt(4) == 0 ? 0xFF000000 : 0xFFFFFFFF;

			SketchLines lines = SketchLines.trace(picture, new SketchSpread(60, 60, 0, 60), scale, true);
			assertEquals(picture.length, lines.ink.length);
		}
	}

	@Test
	public void aRehearsedWindowHasItsLinesTheFirstTimeItOpens()
	{
		SketchBook.share(new SketchBook(jobs::add));
		PartyRig rig = new PartyRig();
		rig.animation = WindowAnimation.SKETCH;
		rig.motion = MotionMode.FULL;
		rig.shell.patterns().only(new SketchMix(SketchOrder.PENS, SketchFill.SPREAD, 1));
		rig.publish(PartyRig.state(PartyRig.team(6)), false);
		rig.shell.rehearse(rig.width, rig.height, rig.now);
		assertEquals("one job for the whole window", 1, jobs.size());
		jobs.get(0).run();

		rig.now += 5_000;
		rig.shell.open(rig.now);
		for (int i = 0; i < 10; i++)
		{
			rig.now += 16;
			rig.paint();
		}

		assertEquals("nothing left to find", 1, jobs.size());
	}

	@Test
	public void theWindowTakesPointEightSecondsAndSmallerPartsLess()
	{
		assertEquals(800, WindowAnimation.SKETCH.buildMs(WindowFit.DESIGN_W, WindowFit.DESIGN_H, 1.0));
		long menu = WindowAnimation.SKETCH.buildMs(150, 100, 1.0);
		assertTrue("menu " + menu, menu >= WindowAnimation.SKETCH.fastestMs() && menu < 450);
		assertEquals("Smooth has nothing to build", 0, WindowAnimation.SMOOTH.buildMs(150, 100, 1.0));
	}
}
