/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferInt;
import java.io.IOException;
import java.util.concurrent.atomic.AtomicReferenceArray;

/**
 * A scene in coloured pencil that moves like a flip-book. The scene standing still is drawn once; each page after that
 * is only drawn, and only kept, where the scene is not as it is then. That makes a page several times as quick as a
 * whole drawing, and keeps every stroke where nothing moves from flickering. Pages fade into the still drawing at the
 * edge of what moved, so no stroke is cut off.
 *
 * <p>Every other page is drawn first, so the book can be opened when half of them are there. One thread draws while
 * another may look. Holds no RuneLite types.
 */
final class FlipBook
{
	/** How far a pixel strays from the still scene, summed over red, green and blue, before it starts to count... */
	private static final float STIRS = 24;

	/** ...and when it counts in full. Less than this is mostly the noise of the packed pictures. */
	private static final float MOVES = 44;

	/** How far round what moved a page reaches, on the scene's own pixels, and how quickly it is there in full. */
	private static final int EDGE = 2;
	private static final float EDGE_GAIN = 2;
	private static final int TILE = Pencil.TILE;

	/** How many pages are turned a second: enough to see it move, few enough to see it was drawn. */
	private static final double PAGES_A_SECOND = 4;

	private final BiomeLoop loop;
	private final long seed;
	private final int w;
	private final int h;
	private final int sceneW;
	private final int sceneH;
	private final int[] scene;
	private final int[] still;
	private final AtomicReferenceArray<Page> pages;
	private volatile int count;

	/** Only there while pages are being drawn. */
	private Pencil pencil;
	private BufferedImage large;
	private int[] drawn;
	private boolean[] last;

	/** The tiles of one page that are not as the still drawing is. */
	private static final class Page
	{
		private final int[] tiles;
		private final int[] pixels;

		private Page(int[] tiles, int[] pixels)
		{
			this.tiles = tiles;
			this.pixels = pixels;
		}
	}

	/**
	 * Draws the scene standing still.
	 *
	 * @param loop the scene as it moves
	 * @param w how wide it is shown
	 * @param h how high it is shown
	 * @param seed picks where the strokes lie
	 */
	FlipBook(BiomeLoop loop, int w, int h, long seed)
	{
		this.loop = loop;
		this.seed = seed;
		this.w = w;
		this.h = h;
		pages = new AtomicReferenceArray<>(Math.max(1, (int) Math.round(loop.frames() / loop.fps() * PAGES_A_SECOND)));
		BufferedImage picture = loop.still();
		sceneW = picture.getWidth();
		sceneH = picture.getHeight();
		scene = picture.getRGB(0, 0, sceneW, sceneH, null, 0, sceneW);
		still = begin(picture);
	}

	/** Takes up the pencil: draws the scene standing still, which the pages are drawn over. */
	private int[] begin(BufferedImage picture)
	{
		large = new BufferedImage(w * Pencil.FINE, h * Pencil.FINE, BufferedImage.TYPE_INT_ARGB);
		last = new boolean[Pencil.tiles(w) * Pencil.tiles(h)];
		enlarge(picture, null);
		pencil = Pencil.forScene(large, seed);
		int[] out = pixels(pencil.scene());
		drawn = out.clone();
		return out;
	}

	/** @return how many pages the book will have */
	int size()
	{
		return pages.length();
	}

	/** @return whether every page is drawn */
	boolean done()
	{
		return count == pages.length();
	}

	/** @return whether it has what it is drawn with at hand, which takes far more room than its pages */
	boolean atWork()
	{
		return pencil != null;
	}

	/** @return whether enough pages are drawn to turn them */
	boolean opens()
	{
		return count >= (pages.length() + 1) / 2;
	}

	/** @return how many pixels are kept, of all pages and the still drawing */
	long kept()
	{
		long sum = still.length;
		for (int i = 0; i < pages.length(); i++)
			sum += pages.get(i) == null ? 0 : pages.get(i).pixels.length;

		return sum;
	}

	/**
	 * Draws the next page, if there is one left to draw.
	 *
	 * @throws IOException when the scene cannot be read
	 */
	void drawNext() throws IOException
	{
		if (done())
			return;

		if (pencil == null)
			begin(loop.still());

		int even = (pages.length() + 1) / 2;
		int index = count < even ? count * 2 : (count - even) * 2 + 1;
		pages.set(index, drawn(loop.decode(index * loop.frames() / pages.length())));
		count++;
		if (done())
			rest();
	}

	private Page drawn(BufferedImage picture)
	{
		int[] now = picture.getRGB(0, 0, sceneW, sceneH, null, 0, sceneW);
		float[] moved = moved(now);
		BufferedImage steady = new BufferedImage(sceneW, sceneH, BufferedImage.TYPE_INT_ARGB);
		int[] to = pixels(steady);
		for (int i = 0; i < to.length; i++)
			to[i] = mix(scene[i], now[i], moved[i]);

		float[] edge = Blur.soft(moved, sceneW, sceneH, EDGE);
		boolean[] wanted = wanted(edge);
		boolean[] changed = new boolean[wanted.length];
		int tiles = 0;
		for (int i = 0; i < wanted.length; i++)
		{
			changed[i] = wanted[i] || last[i];
			tiles += wanted[i] ? 1 : 0;
		}

		last = wanted;
		enlarge(steady, changed);
		pencil.again(large, changed, wanted, drawn);
		return page(wanted, tiles, edge);
	}

	/** Puts the pencil down and lets go what only drawing needs, which is a lot. It is taken up again when needed. */
	void rest()
	{
		pencil = null;
		large = null;
		drawn = null;
		last = null;
	}

	/**
	 * Gives the page to show, by the clock, so the pages turn at their own speed at any frame rate. While only every
	 * other page is there, each stays open for two.
	 *
	 * @param nowMs the time in milliseconds
	 * @return the page's number, or -1 for the still drawing while the book does not open yet
	 */
	int pageAt(long nowMs)
	{
		if (!opens())
			return -1;

		double turns = pages.length() * loop.fps() / loop.frames();
		int index = BiomeLoop.frameAt(nowMs, turns, pages.length());
		return pages.get(index) == null ? index - 1 : index;
	}

	/**
	 * Opens the book.
	 *
	 * @param index which page, or -1 for the still drawing
	 * @param into a picture from an earlier call to write over, or null for a new one
	 * @return the scene on that page
	 */
	BufferedImage page(int index, BufferedImage into)
	{
		BufferedImage out = into != null ? into : new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
		int[] to = pixels(out);
		System.arraycopy(still, 0, to, 0, to.length);
		if (index < 0)
			return out;

		Page page = pages.get(index);
		int across = Pencil.tiles(w);
		for (int n = 0; n < page.tiles.length; n++)
		{
			int left = page.tiles[n] % across * TILE;
			int top = page.tiles[n] / across * TILE;
			int wide = Math.min(TILE, w - left);
			for (int y = 0; y < Math.min(TILE, h - top); y++)
				System.arraycopy(page.pixels, (n * TILE + y) * TILE, to, (top + y) * w + left, wide);
		}

		return out;
	}

	/** Gives how much of the change at each place counts: none of the noise, all of what really moves. */
	private float[] moved(int[] now)
	{
		float[] out = new float[scene.length];
		for (int i = 0; i < out.length; i++)
		{
			for (int shift = 0; shift <= 16; shift += 8)
				out[i] += Math.abs((now[i] >> shift & 0xFF) - (scene[i] >> shift & 0xFF));
		}

		out = Blur.soft(out, sceneW, sceneH, 1);
		for (int i = 0; i < out.length; i++)
		{
			float t = Math.max(0, Math.min(1, (out[i] - STIRS) / (MOVES - STIRS)));
			out[i] = t * t * (3 - 2 * t);
		}

		return out;
	}

	private boolean[] wanted(float[] edge)
	{
		int across = Pencil.tiles(w);
		boolean[] out = new boolean[last.length];
		for (int tile = 0; tile < out.length; tile++)
		{
			int left = tile % across * TILE * sceneW / w;
			int right = Math.min(sceneW - 1, (tile % across + 1) * TILE * sceneW / w + 1);
			int bottom = Math.min(sceneH - 1, (tile / across + 1) * TILE * sceneH / h + 1);
			for (int y = tile / across * TILE * sceneH / h; y <= bottom && !out[tile]; y++)
			{
				for (int x = left; x <= right && !out[tile]; x++)
					out[tile] = edge[y * sceneW + x] * EDGE_GAIN > 0.1f;
			}
		}

		return out;
	}

	private Page page(boolean[] wanted, int size, float[] edge)
	{
		int[] tiles = new int[size];
		int[] pixels = new int[size * TILE * TILE];
		int across = Pencil.tiles(w);
		int n = 0;
		for (int tile = 0; tile < wanted.length; tile++)
		{
			if (!wanted[tile])
				continue;

			for (int d = 0; d < TILE * TILE; d++)
			{
				int x = tile % across * TILE + d % TILE;
				int y = tile / across * TILE + d / TILE;
				if (x >= w || y >= h)
					continue;

				float share = Math.min(1, at(edge, x, y) * EDGE_GAIN);
				pixels[n * TILE * TILE + d] = mix(still[y * w + x], drawn[y * w + x], share);
			}

			tiles[n++] = tile;
		}

		return new Page(tiles, pixels);
	}

	/** Reads a table that is as large as the scene at a place on the drawing. */
	private float at(float[] table, int x, int y)
	{
		float ownX = Math.max(0, Math.min(sceneW - 1.01f, (x + 0.5f) * sceneW / w - 0.5f));
		float ownY = Math.max(0, Math.min(sceneH - 1.01f, (y + 0.5f) * sceneH / h - 0.5f));
		int at = (int) ownY * sceneW + (int) ownX;
		float right = ownX - (int) ownX;
		float down = ownY - (int) ownY;
		return (table[at] * (1 - right) + table[at + 1] * right) * (1 - down)
			+ (table[at + sceneW] * (1 - right) + table[at + sceneW + 1] * right) * down;
	}

	/** Brings a picture of the scene to the size it is drawn at, in the given tiles only or, for null, everywhere. */
	private void enlarge(BufferedImage picture, boolean[] tiles)
	{
		Graphics2D g = large.createGraphics();
		g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
		int side = TILE * Pencil.FINE;
		int across = Pencil.tiles(w);
		for (int from = 0; tiles != null && from < tiles.length; from++)
		{
			int to = from;
			while (to < tiles.length && tiles[to] && to / across == from / across)
				to++;

			if (to == from)
				continue;

			g.setClip(from % across * side, from / across * side, (to - from) * side, side);
			g.drawImage(picture, 0, 0, large.getWidth(), large.getHeight(), null);
			from = to - 1;
		}

		if (tiles == null)
			g.drawImage(picture, 0, 0, large.getWidth(), large.getHeight(), null);

		g.dispose();
	}

	private static int mix(int from, int to, float share)
	{
		int part = (int) (share * 256 + 0.5f);
		int out = 0xFF000000;
		for (int shift = 0; shift <= 16; shift += 8)
			out |= (from >> shift & 0xFF) * (256 - part) + (to >> shift & 0xFF) * part + 128 >> 8 << shift;

		return out;
	}

	private static int[] pixels(BufferedImage picture)
	{
		DataBufferInt data = (DataBufferInt) picture.getRaster()
			.getDataBuffer();
		return data.getData();
	}
}
