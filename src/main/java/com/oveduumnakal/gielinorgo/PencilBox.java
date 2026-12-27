/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Executor;
import java.util.function.UnaryOperator;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Has pictures drawn in coloured pencil ({@link Pencil}), scenes made into stained glass ({@link StainedGlass}) and
 * creatures cut in crystal ({@link CrystalCreature}) on a thread of its own, and keeps the last few.
 * Painting asks and never waits: until a drawing is there the picture itself is shown, and the drawing then fades in
 * over it. The pictures of a creature that moves are drawn one after another; the first can be shown at once, and it
 * moves when all are done. A scene moves as a {@link FlipBook}, whose pages are drawn on another thread, so neither has
 * to wait for the other. Holds no RuneLite types.
 */
final class PencilBox
{
	/** How long a drawing that was not there yet takes to fade in, in milliseconds. */
	static final long FADE_MS = 300;

	/** How many pixels all drawings have together at most: the last few creatures and their backgrounds. */
	private static final long KEPT_PIXELS = 12_000_000;

	/** How long drawings are kept that nobody asks for, in milliseconds. */
	private static final long IDLE_MS = 60_000;

	/** Picks where strokes lie; the same for everything, so a drawing that is made again comes out the same. */
	static final long SEED = 802;

	/** Tells what is made in glass from what is drawn of the same thing. */
	private static final String GLASS = "glass";

	/** How many pictures' room a pane takes: the two it swaps, and what is kept of its glass. */
	private static final int PANE_PICTURES = 8;

	/** How many pictures' room a flip-book takes: far fewer than it has pages, as those only hold what moved. */
	private static final int BOOK_PICTURES = 16;

	/** How often the light on a crystal moves, in milliseconds. */
	private static final long LIT_MS = 40;

	private static final Logger log = LoggerFactory.getLogger(PencilBox.class);

	/** Makes the glass of a scene. */
	interface Glazier
	{
		/**
		 * @param biome the scene's folder name
		 * @param width how wide it is shown
		 * @param height how high it is shown
		 * @return its window
		 * @throws IOException when it cannot be read
		 */
		StainedGlass glaze(String biome, int width, int height) throws IOException;
	}

	private final Executor executor;
	private final Executor pages;
	private final BiomePlayer.Loader loops;
	private final Glazier glazier;
	private final Map<Object, Drawing> drawings = new LinkedHashMap<>(16, 0.75f, true);
	private boolean asked;
	private long askedAt;

	/** Whether a flip-book was asked for since the last sweep. */
	private boolean leafed;

	/**
	 * The one flip-book that is being drawn. What it is drawn with takes far more room than its finished pages, and is
	 * not counted, so no second one may have it too. Only the thread that draws the pages changes this.
	 */
	private volatile WeakReference<FlipBook> onDesk = new WeakReference<>(null);

	/**
	 * @param executor where pictures are drawn; not the game thread
	 * @param pages where the pages of flip-books are drawn; not the game thread either
	 * @param loops reads a scene as it moves
	 */
	PencilBox(Executor executor, Executor pages, BiomePlayer.Loader loops)
	{
		this(executor, pages, loops, StainedGlass::load);
	}

	/**
	 * @param executor where pictures are drawn
	 * @param pages where the pages of flip-books are drawn
	 * @param loops reads a scene as it moves
	 * @param glazier makes the glass of a scene
	 */
	PencilBox(Executor executor, Executor pages, BiomePlayer.Loader loops, Glazier glazier)
	{
		this.executor = executor;
		this.pages = pages;
		this.loops = loops;
		this.glazier = glazier;
	}

	/**
	 * Lets the drawings go when nobody has asked for one lately, and puts a flip-book that is not looked at any more
	 * aside with the pages it has.
	 *
	 * @param nowMs the time in milliseconds
	 */
	synchronized void sweep(long nowMs)
	{
		if (asked)
			askedAt = nowMs;

		asked = false;
		if (!leafed && onDesk.get() != null)
			pages.execute(() -> onDesk(null));

		leafed = false;
		if (nowMs - askedAt > IDLE_MS)
			clear();
	}

	/** @return how many flip-books have what they are drawn with at hand, for tests */
	synchronized int atWork()
	{
		int count = 0;
		for (Drawing drawing : drawings.values())
			count += drawing.book != null && drawing.book.atWork() ? 1 : 0;

		return count;
	}

	/** Takes up a flip-book to draw in, or none, and puts the one before it aside. */
	private void onDesk(FlipBook book)
	{
		FlipBook before = onDesk.get();
		if (before == book)
			return;

		if (before != null)
			before.rest();

		onDesk = new WeakReference<>(book);
	}

	/** Lets every drawing go, for when the plugin stops. */
	synchronized void clear()
	{
		for (Drawing drawing : drawings.values())
			drawing.dropped = true;

		drawings.clear();
	}

	/** @return how many drawings are kept, for tests */
	synchronized int size()
	{
		return drawings.size();
	}

	/** One picture, or the pictures of one creature that moves, drawn at one size. */
	static final class Drawing
	{
		private final int width;
		private final int height;
		private final long pixels;
		private volatile List<BufferedImage> done = Collections.emptyList();
		private volatile boolean dropped;
		private boolean asked;
		private long since;

		/** The glass its scene is shown through; only the drawing thread touches it. */
		private StainedGlass glass;

		/** A scene's flip-book, and the page that is open; only the painting thread turns the pages. */
		private volatile FlipBook book;
		private BufferedImage page;
		private int opened = -1;

		/** The crystal its creature is cut in, which only the drawing thread touches, and how it was last asked for. */
		private CrystalCreature crystal;
		private PortraitPainter.Mesh cutFrom;
		private int poses;
		private int pose;
		private long lit;

		/** For a pane: the picture it was last asked to show, the one not on screen, and whether it is at work. */
		private volatile BufferedImage behind;
		private BufferedImage spare;
		private volatile boolean busy;

		private Drawing(int width, int height, int count)
		{
			pixels = (long) width * height * count;
			this.width = width;
			this.height = height;
		}

		/** @return how many of its pictures are drawn */
		int size()
		{
			return done.size();
		}

		/**
		 * @param index which picture
		 * @return the drawing of it
		 */
		BufferedImage at(int index)
		{
			return done.get(index);
		}

		/**
		 * Gives the picture to show now: the open page of a flip-book, or the only picture of anything else.
		 *
		 * @param nowMs the time in milliseconds
		 * @param moving whether pages are turned; when not, the drawing of the scene standing still is shown
		 * @return the picture
		 */
		BufferedImage now(long nowMs, boolean moving)
		{
			FlipBook flips = book;
			int wanted = flips == null || !moving ? -1 : flips.pageAt(nowMs);
			if (wanted < 0)
				return done.get(0);

			if (wanted != opened)
				page = flips.page(wanted, page);

			opened = wanted;
			return page;
		}

		/**
		 * Gives how far the drawing has faded in: at once when it was there the first time it was wanted.
		 *
		 * @param nowMs the time in milliseconds
		 * @return from 0 to 1
		 */
		double shown(long nowMs)
		{
			if (!asked)
				since = done.isEmpty() ? nowMs : nowMs - FADE_MS;

			asked = true;
			if (done.isEmpty())
				since = nowMs;

			return Math.max(0.0, Math.min(1.0, (nowMs - since) / (double) FADE_MS));
		}

		/**
		 * Has the drawing fade in again from now, for when something else is shown in its place.
		 *
		 * @param nowMs the time in milliseconds
		 */
		void hide(long nowMs)
		{
			asked = true;
			since = nowMs;
		}
	}

	/**
	 * Gives the drawing of a scene, and has it made when there is none. The scene standing still is drawn first. Then,
	 * as long as this is asked for and the scene moves, its pages are drawn one by one. A scene that cannot be read
	 * has no picture, and is not tried again while it is kept.
	 *
	 * @param biome the scene's folder name
	 * @param width how wide it is shown
	 * @param height how high it is shown
	 * @param moving whether it moves
	 * @return the drawing, which may have no picture yet; see {@link Drawing#now}
	 */
	synchronized Drawing book(String biome, int width, int height, boolean moving)
	{
		leafed = true;
		Drawing have = kept(biome, BOOK_PICTURES, width, height);
		if (!have.busy && (have.book == null || moving && !have.book.done()))
		{
			have.busy = true;
			pages.execute(() -> drawPage(have, biome, moving));
		}

		return have;
	}

	private void drawPage(Drawing drawing, String biome, boolean moving)
	{
		if (drawing.dropped)
			return;

		try
		{
			FlipBook book = drawing.book;
			if (book == null)
			{
				onDesk(null);
				book = new FlipBook(loops.load(biome), drawing.width, drawing.height, SEED);
				drawing.done = Collections.singletonList(book.page(-1, null));
				drawing.book = book;
				onDesk(book);
			}
			else
			{
				onDesk(book);
				book.drawNext();
			}

			if (!moving)
				book.rest();

			drawing.busy = false;
		}
		catch (IOException | RuntimeException e)
		{
			log.debug("Gielinor Go: could not draw {}", biome, e);
		}
	}

	/**
	 * Gives the drawing of a creature, and has it made when there is none.
	 *
	 * @param key tells the creature from others, and standing from moving
	 * @param pictures its pictures, square, in order
	 * @param side how large they are shown
	 * @return the drawing, which may not have all pictures yet
	 */
	Drawing creature(Object key, List<BufferedImage> pictures, int side)
	{
		return drawing(key, pictures, side, side, large -> Pencil.creature(large, SEED));
	}

	/**
	 * Gives a scene as stained glass, and has it made when there is none. Unlike a drawing it moves: when another
	 * picture is given, the light behind the same glass follows a moment later. Glass that cannot be made has no
	 * picture, and is not tried again while it is kept.
	 *
	 * @param biome the scene's folder name
	 * @param picture the scene as it is now
	 * @param width how wide it is shown
	 * @param height how high it is shown
	 * @param sunMs the time in milliseconds, for where the sunlight is
	 * @return the pane, which may have no picture yet
	 */
	synchronized Drawing pane(String biome, BufferedImage picture, int width, int height, long sunMs)
	{
		Drawing pane = kept(Arrays.asList(GLASS, biome), PANE_PICTURES, width, height);
		if (pane.behind != picture && !pane.busy)
		{
			pane.behind = picture;
			pane.busy = true;
			executor.execute(() -> look(pane, biome, sunMs));
		}

		return pane;
	}

	/**
	 * Shows the newest picture through a pane. It is made in the picture that is not on screen, and the next one is
	 * only asked for once this one has been handed in, so nobody is painting the one being written.
	 */
	private void look(Drawing pane, String biome, long sunMs)
	{
		if (pane.dropped)
			return;

		try
		{
			if (pane.glass == null)
				pane.glass = glazier.glaze(biome, pane.width, pane.height);

			BufferedImage shown = pane.done.isEmpty() ? null : pane.done.get(0);
			BufferedImage next = pane.glass.show(pane.behind, sunMs, pane.spare);
			pane.spare = shown;
			pane.done = Collections.singletonList(next);
			pane.busy = false;
		}
		catch (IOException | RuntimeException e)
		{
			log.debug("Gielinor Go: could not make the glass of {}", biome, e);
		}
	}

	/**
	 * Gives a creature cut in crystal, and has it made when there is none. When another pose or time is given, its
	 * picture follows a moment later. While it is cut anew, at another size or once it starts to move, the picture it
	 * had is kept. A creature that cannot be cut has no picture, and is not tried again while it is kept.
	 *
	 * @param key tells the creature from others
	 * @param shapes the creature in each pose, at least one
	 * @param side how large its picture is shown
	 * @param pose which pose it is in now
	 * @param lightMs the time in milliseconds, for where the light is
	 * @param grey whether it is shown without its colours
	 * @return the crystal, which may have no picture yet
	 */
	synchronized Drawing crystal(Object key, List<PortraitPainter.Mesh> shapes, int side, int pose, long lightMs,
		boolean grey)
	{
		Drawing before = drawings.get(key);
		Drawing have = kept(key, CrystalCreature.pictures(side, shapes.get(0)), side, side);
		if (before != null && before != have)
		{
			have.done = before.done;
			have.asked = before.asked;
			have.since = before.since;
		}

		long lit = lightMs / LIT_MS;
		boolean other = have.cutFrom != shapes.get(0) || have.poses != shapes.size();
		if (!have.busy && (other || have.pose != pose || have.lit != lit))
		{
			have.cutFrom = shapes.get(0);
			have.poses = shapes.size();
			have.pose = pose;
			have.lit = lit;
			have.busy = true;
			executor.execute(() -> polish(have, other ? shapes : null, grey));
		}

		return have;
	}

	/**
	 * Shows a crystal as it was last asked for, cutting it first when shapes are given; see {@link #look}. A crystal
	 * only writes where its own creature reaches, so pictures of the one before it are not written over.
	 */
	private void polish(Drawing drawing, List<PortraitPainter.Mesh> shapes, boolean grey)
	{
		if (drawing.dropped)
			return;

		try
		{
			boolean cutAnew = shapes != null;
			if (cutAnew)
			{
				drawing.crystal = new CrystalCreature(shapes, drawing.width, grey);
				drawing.spare = null;
			}

			BufferedImage shown = drawing.done.isEmpty() ? null : drawing.done.get(0);
			BufferedImage next = drawing.crystal.show(drawing.pose, drawing.lit * LIT_MS, drawing.spare);
			drawing.spare = cutAnew ? null : shown;
			drawing.done = Collections.singletonList(next);
			drawing.busy = false;
		}
		catch (RuntimeException e)
		{
			log.debug("Gielinor Go: could not cut a crystal", e);
		}
	}

	private synchronized Drawing drawing(Object key, List<BufferedImage> pictures, int width, int height,
		UnaryOperator<BufferedImage> pencil)
	{
		Drawing have = kept(key, pictures.size(), width, height);
		if (!have.busy && have.done.isEmpty())
		{
			have.busy = true;
			draw(have, new ArrayList<>(pictures), pencil);
		}

		return have;
	}

	/** Gives the drawing kept under a key at a size, or a new one with no picture yet in the place of another size. */
	private Drawing kept(Object key, int count, int width, int height)
	{
		asked = true;
		int w = Math.max(1, width);
		int h = Math.max(1, height);
		Drawing have = drawings.get(key);
		if (have != null && have.width == w && have.height == h)
			return have;

		if (have != null)
			have.dropped = true;

		Drawing next = new Drawing(w, h, count);
		drawings.put(key, next);
		trim();
		return next;
	}

	/** Lets the drawings go that were not asked for longest, while there are too many. */
	private void trim()
	{
		long pixels = 0;
		for (Drawing drawing : drawings.values())
			pixels += drawing.pixels;

		Iterator<Drawing> oldest = drawings.values()
			.iterator();
		while (pixels > KEPT_PIXELS && drawings.size() > 2)
		{
			Drawing gone = oldest.next();
			pixels -= gone.pixels;
			gone.dropped = true;
			oldest.remove();
		}
	}

	/** Draws the next picture and hands in the one after it, so other work on the thread gets its turn between. */
	private void draw(Drawing drawing, List<BufferedImage> pictures, UnaryOperator<BufferedImage> pencil)
	{
		executor.execute(() ->
		{
			if (drawing.dropped)
				return;

			List<BufferedImage> done = new ArrayList<>(drawing.done);
			BufferedImage picture = pictures.get(done.size());
			done.add(pencil.apply(large(picture, drawing.width * Pencil.FINE, drawing.height * Pencil.FINE)));
			drawing.done = done;
			if (done.size() < pictures.size())
				draw(drawing, pictures, pencil);
		});
	}

	private static BufferedImage large(BufferedImage picture, int width, int height)
	{
		BufferedImage out = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
		Graphics2D g = out.createGraphics();
		g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
		g.drawImage(picture, 0, 0, width, height, null);
		g.dispose();
		return out;
	}
}
