/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferInt;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

/** Checks the drawing orders and colours of the Sketch animation, and that each opening keeps its own (#803). */
public class SketchMixTest
{
	private static final int W = 320;
	private static final int H = 220;
	private static final Color PAPER = new Color(0xEFE2BD);
	private static final Color FILL = new Color(0x8B2F23);

	private final List<Runnable> jobs = new ArrayList<>();
	private WindowTheme theme = WindowTheme.FIELD_JOURNAL;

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

	private static List<SketchMix> all()
	{
		List<SketchMix> out = new ArrayList<>();
		for (SketchOrder order : SketchOrder.values())
		{
			for (SketchFill fill : SketchFill.values())
				out.add(new SketchMix(order, fill, 7));
		}

		return out;
	}

	private static UiReveal drawnIn(SketchMix mix)
	{
		ShardPicker picker = new ShardPicker();
		picker.only(mix);
		UiReveal reveal = new UiReveal(picker);
		reveal.renew();
		return reveal;
	}

	private static void part(Graphics2D g, int width, int height)
	{
		g.setColor(PAPER);
		g.fillRect(0, 0, width, height);
		g.setColor(FILL);
		g.fillRect(width / 3, height / 4, width / 3, height / 2);
		g.setColor(Color.BLACK);
		g.fillRect(20, 20, 8, 1);
	}

	private BufferedImage frame(UiReveal reveal, double progress, int width)
	{
		WindowStyle style = WindowStyle.of(theme, WindowAnimation.SKETCH, 1.0);
		BufferedImage image = new BufferedImage(width, H, BufferedImage.TYPE_INT_ARGB_PRE);
		Graphics2D g = image.createGraphics();
		reveal.paint(g, style, new Rectangle2D.Double(0, 0, width, H), new Point2D.Double(0, H), progress, width,
			(layer, st) -> part(layer, width, H));
		g.dispose();
		return image;
	}

	private BufferedImage frame(UiReveal reveal, double progress)
	{
		return frame(reveal, progress, W);
	}

	private static int[] pixels(BufferedImage image)
	{
		return ((DataBufferInt) image.getRaster()
			.getDataBuffer()).getData();
	}

	/** Gives how far apart two pictures are on average, out of 255. */
	private static double apart(BufferedImage a, BufferedImage b)
	{
		int[] one = pixels(a);
		int[] two = pixels(b);
		long sum = 0;
		for (int i = 0; i < one.length; i++)
			sum += Math.abs(SketchLines.light(one[i]) - SketchLines.light(two[i]));

		return sum / (double) one.length;
	}

	@Test
	public void neitherTheOrderNorTheColoursComeTwiceInARowAndEveryPairComes()
	{
		ShardPicker picker = new ShardPicker(new Random(803));
		Set<String> seen = new HashSet<>();
		SketchMix last = null;
		for (int i = 0; i < 2_000; i++)
		{
			SketchMix next = picker.nextMix();
			if (last != null)
			{
				assertNotEquals(last.order, next.order);
				assertNotEquals(last.fill, next.fill);
			}

			seen.add(next.order + " " + next.fill);
			last = next;
		}

		assertEquals(16, seen.size());
	}

	@Test
	public void everyMixEndsAsTheFinishedPartInEveryTheme()
	{
		for (WindowTheme each : WindowTheme.values())
		{
			theme = each;
			for (SketchMix mix : all())
			{
				UiReveal reveal = drawnIn(mix);
				for (double progress = 0.05; progress < 0.95; progress += 0.05)
					frame(reveal, progress);

				BufferedImage last = frame(reveal, 0.98);
				BufferedImage whole = frame(reveal, 1.0);
				assertTrue(each + " " + mix + " jumps by " + apart(last, whole), apart(last, whole) < 6);
				assertArrayEquals(each + " " + mix, pixels(whole), pixels(frame(drawnIn(mix), 0.99999)));
			}
		}
	}

	@Test
	public void theMixesLookDifferentPartWay()
	{
		List<BufferedImage> lines = new ArrayList<>();
		for (SketchOrder order : SketchOrder.values())
			lines.add(frameAt(new SketchMix(order, SketchFill.SPREAD, 7), 0.3));

		List<BufferedImage> colours = new ArrayList<>();
		for (SketchFill fill : SketchFill.values())
			colours.add(frameAt(new SketchMix(SketchOrder.OUTWARD, fill, 7), 0.75));

		for (int a = 0; a < 4; a++)
		{
			for (int b = 0; b < a; b++)
			{
				assertTrue(a + " and " + b + " as lines", apart(lines.get(a), lines.get(b)) > 0.2);
				assertTrue(a + " and " + b + " as colours", apart(colours.get(a), colours.get(b)) > 3);
			}
		}
	}

	private BufferedImage frameAt(SketchMix mix, double progress)
	{
		UiReveal reveal = drawnIn(mix);
		frame(reveal, 0.01);
		return frame(reveal, progress);
	}

	@Test
	public void theColoursOnlyEverComeIn()
	{
		for (SketchFill fill : SketchFill.values())
		{
			UiReveal reveal = drawnIn(new SketchMix(SketchOrder.OUTWARD, fill, 7));
			double before = Double.MAX_VALUE;
			BufferedImage whole = frame(drawnIn(SketchMix.PLAIN), 1.0);
			frame(reveal, 0.01);
			for (double progress = 0.6; progress < 1; progress += 0.04)
			{
				double left = apart(frame(reveal, progress), whole);
				assertTrue(fill + " at " + progress, left <= before + 0.01);
				before = left;
			}

			assertTrue(fill + " leaves " + before, before < 5);
		}
	}

	@Test
	public void aPartClosesTheWayItOpened()
	{
		for (SketchMix mix : all())
		{
			UiReveal reveal = drawnIn(mix);
			frame(reveal, 0.01);
			BufferedImage opening = frame(reveal, 0.75);
			frame(reveal, 1.0);
			frame(reveal, 0.88);
			assertArrayEquals(mix.toString(), pixels(opening), pixels(frame(reveal, 0.75)));
			assertSame(mix, reveal.mix());
		}
	}

	@Test
	public void coloursThatAreLateSpreadInsteadAndStayThatWayUntilTheNextOpening()
	{
		SketchBook.share(new SketchBook(jobs::add));
		UiReveal plain = drawnIn(SketchMix.PLAIN);
		frame(plain, 0.01);
		frame(plain, 0.01);
		jobs.remove(0).run();
		frame(plain, 0.01);
		BufferedImage spread = frame(plain, 0.75);

		UiReveal reveal = drawnIn(new SketchMix(SketchOrder.OUTWARD, SketchFill.PENCIL, 7));
		frame(reveal, 0.01);
		assertEquals("the lines are known, the colours are asked for", 1, jobs.size());
		BufferedImage late = frame(reveal, 0.75);
		assertArrayEquals(pixels(spread), pixels(late));
		jobs.remove(0).run();
		assertArrayEquals("no change part way", pixels(late), pixels(frame(reveal, 0.75)));
		frame(reveal, 1.0);
		frame(reveal, 0.88);
		assertArrayEquals("nor when it closes", pixels(late), pixels(frame(reveal, 0.75)));
	}

	@Test
	public void aPartWhoseSizeChangedWhileItWasOpenStillClosesInItsColours()
	{
		SketchBook.share(new SketchBook(jobs::add));
		UiReveal reveal = drawnIn(new SketchMix(SketchOrder.OUTWARD, SketchFill.HATCHING, 7));
		frame(reveal, 0.01);
		frame(reveal, 0.01);
		frame(reveal, 1.0, W + 40);
		assertEquals("one at a time", 2, jobs.size());
		jobs.remove(0).run();
		jobs.remove(0).run();
		frame(reveal, 1.0, W + 40);
		frame(reveal, 1.0, W + 40);
		assertEquals("asked for the new size once", 1, jobs.size());
		jobs.remove(0).run();
		frame(reveal, 0.75, W + 40);
		BufferedImage closing = frame(reveal, 0.75, W + 40);
		UiReveal spreads = drawnIn(SketchMix.PLAIN);
		assertFalse(Arrays.equals(pixels(closing), pixels(frame(spreads, 0.75, W + 40))));
		assertEquals("only the lines were left to find", 1, jobs.size());
	}

	@Test
	public void coloursCanBeWorkedOutForPartsOfAnySize()
	{
		for (SketchFill fill : SketchFill.values())
		{
			for (int size = 1; size <= 40; size += 3)
			{
				SketchMix mix = new SketchMix(SketchOrder.PENS, fill, size);
				assertEquals(size * 9, SketchWash.turns(mix, size, 9, -5, 12, 2.0).length);
				assertEquals(size * 300, SketchWash.turns(mix, 300, size, 400, -9, 0.6).length);
			}
		}
	}

	@Test
	public void everyOpeningAndTabSwitchIsDrawnAnotherWayAndClosingKeepsIt()
	{
		PartyRig rig = new PartyRig();
		rig.animation = WindowAnimation.SKETCH;
		rig.motion = MotionMode.FULL;
		rig.publish(PartyRig.state(PartyRig.team(6)), false);
		rig.open();
		rig.now += 5_000;
		rig.paint();
		SketchMix last = rig.shell.windowMix();
		for (int i = 0; i < 20; i++)
		{
			SketchMix window = rig.shell.windowMix();
			rig.shell.showTab(i % 2 == 0 ? WindowTab.BAG : WindowTab.PARTY, rig.now);
			SketchMix page = rig.shell.pageMix();
			assertNotEquals(last.order, page.order);
			assertNotEquals(last.fill, page.fill);
			rig.now += 100;
			rig.paint();
			assertSame("part way", page, rig.shell.pageMix());
			rig.now += 2_000;
			rig.paint();
			rig.shell.close(rig.now, ShellMotion.Phase.CLOSE);
			rig.now += 100;
			rig.paint();
			assertSame("closing", window, rig.shell.windowMix());
			rig.shell.open(rig.now);
			rig.paint();
			assertSame("opened again part way", window, rig.shell.windowMix());
			rig.now += 2_000;
			rig.paint();
			rig.shell.close(rig.now, ShellMotion.Phase.CLOSE);
			rig.now += 2_000;
			rig.paint();
			rig.shell.open(rig.now);
			assertNotEquals("the next opening", page.order, rig.shell.windowMix().order);
			assertNotEquals("the next opening", page.fill, rig.shell.windowMix().fill);
			last = rig.shell.windowMix();
			rig.now += 2_000;
			rig.paint();
		}
	}
}
