/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import java.awt.image.BufferedImage;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;

/** Tests the picture cache that is limited by count and by bytes (#579). */
public class PictureCacheTest
{
	private static BufferedImage square(int side)
	{
		return new BufferedImage(side, side, BufferedImage.TYPE_INT_ARGB);
	}

	@Test
	public void thePictureUsedLongestAgoGoesWhenTheBytesRunOut()
	{
		PictureCache<String> cache = new PictureCache<>(10, 3 * 400);
		cache.put("a", square(10));
		cache.put("b", square(10));
		cache.put("c", square(10));
		cache.get("a");
		cache.put("d", square(10));
		assertNull(cache.get("b"));
		assertNotNull(cache.get("a"));
		assertEquals(3, cache.count());
		assertEquals(3 * 400, cache.bytes());
	}

	@Test
	public void theCountIsLimitedToo()
	{
		PictureCache<Integer> cache = new PictureCache<>(2, 1_000_000);
		for (int i = 0; i < 5; i++)
			cache.put(i, square(4));

		assertEquals(2, cache.count());
		assertEquals(2 * 64, cache.bytes());
	}

	@Test
	public void theNewestPictureIsKeptEvenWhenItAloneIsOverTheLimit()
	{
		PictureCache<String> cache = new PictureCache<>(10, 500);
		cache.put("small", square(10));
		cache.put("huge", square(100));
		assertEquals(1, cache.count());
		assertNotNull(cache.get("huge"));
		assertEquals(40_000, cache.bytes());
	}

	@Test
	public void puttingAKeyAgainCountsOnlyTheNewPicture()
	{
		PictureCache<String> cache = new PictureCache<>(10, 1_000_000);
		cache.put("a", square(10));
		cache.put("a", square(5));
		assertEquals(100, cache.bytes());
		cache.clear();
		assertEquals(0, cache.bytes());
		assertEquals(0, cache.count());
	}
}
