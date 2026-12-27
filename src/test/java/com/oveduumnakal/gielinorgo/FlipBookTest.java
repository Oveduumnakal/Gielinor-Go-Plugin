/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import com.google.gson.Gson;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

/** Draws the coast as a flip-book: the waves move, strokes stay where nothing does, and the pages come in turn. */
public class FlipBookTest
{
	private static final int WIDTH = 240;
	private static final int HEIGHT = 132;

	private static BiomeLoop coast() throws IOException
	{
		return BiomeLoop.load(new Gson(), "coast-sea");
	}

	/** Counts the places where a page is not as the still drawing although the scene does not move near them. */
	private static int astray(BufferedImage still, BufferedImage page, BufferedImage scene, BufferedImage moment)
	{
		int count = 0;
		for (int i = 0; i < WIDTH * HEIGHT; i++)
		{
			if (still.getRGB(i % WIDTH, i / WIDTH) != page.getRGB(i % WIDTH, i / WIDTH)
				&& !movesNear(scene, moment, i % WIDTH * 2, i / WIDTH * 2))
				count++;
		}

		return count;
	}

	private static boolean movesNear(BufferedImage scene, BufferedImage moment, int nearX, int nearY)
	{
		for (int y = Math.max(0, nearY - 5); y < Math.min(scene.getHeight(), nearY + 7); y++)
		{
			for (int x = Math.max(0, nearX - 5); x < Math.min(scene.getWidth(), nearX + 7); x++)
			{
				int apart = 0;
				for (int shift = 0; shift <= 16; shift += 8)
					apart += Math.abs((scene.getRGB(x, y) >> shift & 0xFF) - (moment.getRGB(x, y) >> shift & 0xFF));

				if (apart > 20)
					return true;
			}
		}

		return false;
	}

	private static int differing(BufferedImage a, BufferedImage b, int fromY, int toY)
	{
		int count = 0;
		for (int y = fromY; y < toY; y++)
		{
			for (int x = 0; x < WIDTH; x++)
				count += a.getRGB(x, y) == b.getRGB(x, y) ? 0 : 1;
		}

		return count;
	}

	@Test
	public void onlyWhatMovesIsDrawnAnew() throws IOException
	{
		BiomeLoop loop = coast();
		FlipBook book = new FlipBook(loop, WIDTH, HEIGHT, 802);
		BufferedImage still = book.page(-1, null);
		while (!book.done())
			book.drawNext();

		int sea = 0;
		for (int i = 0; i < book.size(); i++)
		{
			BufferedImage page = book.page(i, null);
			BufferedImage moment = loop.decode(i * loop.frames() / book.size());
			assertEquals("strokes stay where nothing moves", 0, astray(still, page, loop.still(), moment));
			sea = Math.max(sea, differing(still, page, HEIGHT / 4, HEIGHT));
		}

		assertTrue("the waves roll: " + sea, sea > WIDTH * HEIGHT / 50);
		assertTrue("pages keep only what moved", book.kept() < (long) WIDTH * HEIGHT * book.size() / 2);
	}

	@Test
	public void aPageIsTheSameHoweverManyWereDrawnBefore() throws IOException
	{
		FlipBook whole = new FlipBook(coast(), WIDTH, HEIGHT, 802);
		FlipBook paused = new FlipBook(coast(), WIDTH, HEIGHT, 802);
		for (int i = 0; i < 3; i++)
		{
			whole.drawNext();
			paused.rest();
			paused.drawNext();
			int other = differing(whole.page(i * 2, null), paused.page(i * 2, null), 0, HEIGHT);
			assertTrue("but for how Java rounds a few pixels: " + other, other < 20);
		}
	}

	@Test
	public void theBookOpensWhenHalfItsPagesAreThere() throws IOException
	{
		FlipBook book = new FlipBook(coast(), 60, 33, 802);
		assertEquals("four pages a second", 16, book.size());
		for (int i = 0; i < 8; i++)
		{
			assertEquals("closed", -1, book.pageAt(5_000));
			book.drawNext();
		}

		assertFalse(book.done());
		assertEquals(0, book.pageAt(0));
		assertEquals("the one before stays open", 0, book.pageAt(260));
		assertEquals(2, book.pageAt(510));
		while (!book.done())
			book.drawNext();

		assertEquals(1, book.pageAt(260));
		assertEquals("and round again", 0, book.pageAt(Math.round(coast().frames() * 1000 / coast().fps()) + 10));
	}

	@Test
	public void theBoxDrawsOnePageAtATimeWhileTheSceneIsLookedAt()
	{
		List<Runnable> jobs = new ArrayList<>();
		PencilBox box = new PencilBox(null, jobs::add, biome -> coast());
		PencilBox.Drawing drawing = box.book("coast-sea", 60, 33, true);
		assertEquals("the scene itself shows until it is drawn", 0.0, drawing.shown(1_000), 0);
		box.book("coast-sea", 60, 33, true);
		assertEquals(1, jobs.size());
		jobs.get(0).run();
		BufferedImage still = drawing.now(0, true);
		assertSame("stands still at first", still, drawing.now(1_000, true));
		for (int i = 1; i <= 16; i++)
		{
			assertSame(drawing, box.book("coast-sea", 60, 33, true));
			assertEquals(i + 1, jobs.size());
			jobs.get(i).run();
		}

		box.book("coast-sea", 60, 33, true);
		assertEquals("all drawn", 17, jobs.size());
		assertNotEquals("the pages turn", still, drawing.now(1_000, true));
		assertSame("not with Window animations on Reduced or Off", still, drawing.now(1_000, false));
	}

	@Test
	public void onlyTheBookThatIsLookedAtKeepsWhatItIsDrawnWith()
	{
		PencilBox box = new PencilBox(null, Runnable::run, biome -> coast());
		for (String biome : new String[] {"one", "two", "three"})
		{
			PencilBox.Drawing left = box.book(biome, 60, 33, true);
			box.book(biome, 60, 33, true);
			assertEquals(biome, 1, box.atWork());
			assertEquals("its picture stays", 1, left.size());
		}

		box.sweep(1_000);
		assertEquals("still looked at", 1, box.atWork());
		box.sweep(1_600);
		assertEquals("the Summary was closed", 0, box.atWork());
		assertEquals("what is drawn is kept", 3, box.size());

		for (int i = 0; i < 16; i++)
			box.book("two", 60, 33, true);

		assertEquals("taken up again and finished", 0, box.atWork());
	}

	@Test
	public void aSceneThatStandsStillGetsNoPagesAndABrokenOneIsNotTriedAgain()
	{
		List<Runnable> jobs = new ArrayList<>();
		PencilBox box = new PencilBox(null, jobs::add, biome ->
		{
			if (biome.equals("broken"))
				throw new IOException("broken");

			return coast();
		});
		box.book("coast-sea", 60, 33, false);
		jobs.get(0).run();
		box.book("coast-sea", 60, 33, false);
		assertEquals(1, jobs.size());

		PencilBox.Drawing broken = box.book("broken", 60, 33, true);
		jobs.get(1).run();
		box.book("broken", 60, 33, true);
		assertEquals(2, jobs.size());
		assertEquals(0, broken.size());
	}
}
