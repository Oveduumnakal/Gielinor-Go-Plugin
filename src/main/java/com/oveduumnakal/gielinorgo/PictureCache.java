/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import java.awt.image.BufferedImage;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * A least-recently-used cache of pictures, limited both by how many it holds and by how many bytes their pixels take
 * (#579). The newest picture is always kept, however large, so a surface larger than the limit is not painted again
 * on every frame. Not thread safe: each owner guards it with its own lock. Holds no RuneLite types.
 *
 * @param <K> what a picture is kept under
 */
final class PictureCache<K>
{
	private static final int BYTES_PER_PIXEL = 4;

	private final Map<K, BufferedImage> pictures = new LinkedHashMap<>(16, 0.75f, true);
	private final int capacity;
	private final long maxBytes;
	private long bytes;

	/**
	 * Makes an empty cache.
	 *
	 * @param capacity the most pictures it holds
	 * @param maxBytes the most bytes the pixels of its pictures take, unless the newest one alone takes more
	 */
	PictureCache(int capacity, long maxBytes)
	{
		this.capacity = capacity;
		this.maxBytes = maxBytes;
	}

	/**
	 * Gives a kept picture and marks it as used.
	 *
	 * @param key what it is kept under
	 * @return the picture, or null when none is kept
	 */
	BufferedImage get(K key)
	{
		return pictures.get(key);
	}

	/**
	 * Keeps a picture, forgetting the ones used longest ago until both limits are met.
	 *
	 * @param key what to keep it under
	 * @param image the picture
	 */
	void put(K key, BufferedImage image)
	{
		BufferedImage replaced = pictures.put(key, image);
		if (replaced != null)
			bytes -= size(replaced);

		bytes += size(image);
		Iterator<BufferedImage> eldest = pictures.values()
			.iterator();
		while (pictures.size() > 1 && (pictures.size() > capacity || bytes > maxBytes))
		{
			bytes -= size(eldest.next());
			eldest.remove();
		}
	}

	/** Forgets every picture. */
	void clear()
	{
		pictures.clear();
		bytes = 0;
	}

	/** @return how many pictures are kept */
	int count()
	{
		return pictures.size();
	}

	/** @return how many bytes the pixels of the kept pictures take */
	long bytes()
	{
		return bytes;
	}

	private static long size(BufferedImage image)
	{
		return (long) image.getWidth() * image.getHeight() * BYTES_PER_PIXEL;
	}
}
