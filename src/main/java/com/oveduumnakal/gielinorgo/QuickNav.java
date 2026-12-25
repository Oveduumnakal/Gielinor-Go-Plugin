/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import java.awt.Rectangle;
import java.awt.geom.Point2D;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * The quick-nav bubbles round the jar that opens the painted window: one for each page but Party, which the jar itself
 * stands for. They come out when the pointer rests on the jar, stay while it is on the jar or the bubbles, and go back
 * a moment after it leaves. They pop out one after another along a curve from the jar, as the bubbles over the
 * follower do ({@link #frames(long)}), in the order Bag, Collection, Tasks, Battle, Storage, and go back the same way.
 *
 * <p>The bubbles fill a grid two bubbles wide and three tall that has the jar in one of its cells. Normally the jar is
 * the middle of the right column, so Bag is north of it, Collection north west, Tasks west, Battle south west and
 * Storage south. Near the left edge of the screen the grid flips to the jar's other side, and near the top or bottom
 * the jar moves to the top or bottom cell of the grid, so that every bubble is on screen. Times are milliseconds and
 * places are canvas pixels. Holds no RuneLite types.
 */
final class QuickNav
{
	/** How long the pointer rests on the jar before the bubbles come out; short, so passing over it opens none. */
	static final long OPEN_MS = 200;

	/** How long the pointer may stay away before the bubbles go back. */
	static final long CLOSE_MS = 400;

	/** The radius of a bubble: that of the bubbles over a wild creature. */
	static final int RADIUS = BubbleLayout.MAIN_RADIUS;

	/** The distance between the centres of neighbouring cells of the grid. */
	static final int STEP = 36;

	/** The clear space between the jar's icon and the nearest bubble. */
	static final int JAR_GAP = 6;

	/** The distance from the jar's centre to the centre of the bubbles next to it, so they clear the icon. */
	static final double NEAR = WindowToggle.SIZE / 2.0 + JAR_GAP + RADIUS;

	/** How much room is kept between a bubble and the edge of the screen. */
	static final int EDGE = 4;

	/** The order the bubbles pop out in, which is also the order of their {@link #rank}. */
	private static final WindowTab[] ORDER = {
		WindowTab.BAG, WindowTab.COLLECTION, WindowTab.TASKS, WindowTab.BATTLE, WindowTab.STORAGE};

	/** The pages in the order the cells of the grid are read, left to right and top to bottom, jar left out. */
	private static final WindowTab[] CELLS = {
		WindowTab.COLLECTION, WindowTab.BAG, WindowTab.TASKS, WindowTab.BATTLE, WindowTab.STORAGE};

	/** How many columns and rows the grid has. */
	private static final int COLUMNS = 2;
	private static final int ROWS = 3;

	/** One bubble where it is drawn now. */
	static final class Dot
	{
		private final WindowTab tab;
		private final double x;
		private final double y;
		private final double restX;
		private final double restY;
		private final boolean enabled;
		private final double scale;
		private final double alpha;
		private final double hover;
		private final BubbleFlight flight;

		private Dot(WindowTab tab, double restX, double restY, boolean enabled)
		{
			this(tab, restX, restY, restX, restY, enabled, 1.0, 1.0, 0.0, null);
		}

		private Dot(WindowTab tab, double x, double y, double restX, double restY, boolean enabled, double scale,
			double alpha, double hover, BubbleFlight flight)
		{
			this.tab = tab;
			this.x = x;
			this.y = y;
			this.restX = restX;
			this.restY = restY;
			this.enabled = enabled;
			this.scale = scale;
			this.alpha = alpha;
			this.hover = hover;
			this.flight = flight;
		}

		/** @return how far it has come on its way out or back, or null when it is out */
		BubbleFlight flight()
		{
			return flight;
		}

		/** @return the page the bubble opens */
		WindowTab tab()
		{
			return tab;
		}

		/** @return its centre across, where it is drawn now */
		double x()
		{
			return x;
		}

		/** @return its centre down, where it is drawn now */
		double y()
		{
			return y;
		}

		/** @return where it comes to rest across, which is where a press on it lands */
		double restX()
		{
			return restX;
		}

		/** @return where it comes to rest down */
		double restY()
		{
			return restY;
		}

		/** @return whether a left click does anything: Storage is greyed away from a city or a bank */
		boolean enabled()
		{
			return enabled;
		}

		/** @return the size as a multiple of the radius: small while it pops out, 1 once it is out */
		double scale()
		{
			return scale;
		}

		/** @return how opaque it is, from 0 to 1 */
		double alpha()
		{
			return alpha;
		}

		/** @return how hovered the bubble is, from 0 to 1: it grows and lifts, and gets a ring */
		double hover()
		{
			return hover;
		}

		/** @return its radius */
		int radius()
		{
			return RADIUS;
		}

		/**
		 * @param px a point across
		 * @param py a point down
		 * @return whether the point is on the bubble's resting place or a little outside it
		 */
		boolean contains(double px, double py)
		{
			return Math.hypot(px - restX, py - restY) <= RADIUS + BubbleHits.HIT_SLOP;
		}

		private Dot moved(double nx, double ny, double nscale, double nalpha, double nhover, BubbleFlight nflight)
		{
			return new Dot(tab, nx, ny, restX, restY, enabled, nscale, nalpha, nhover, nflight);
		}
	}

	private boolean open;
	private boolean closing;
	private boolean storage;
	private double anchorX;
	private double anchorY;
	private Rectangle viewport = new Rectangle();
	private long overSince = -1;
	private long awaySince = -1;
	private long lastNow;
	private MotionMode mode = MotionMode.OFF;
	private final ShardPicker picker = new ShardPicker();
	private volatile ShardPattern pattern = ShardPattern.TRIANGLES;
	private volatile Tween[] pop = new Tween[0];
	private final Map<WindowTab, Smoothed> hovering = new EnumMap<>(WindowTab.class);

	/**
	 * Gives the place of a page in the order the bubbles pop out in.
	 *
	 * @param tab the page
	 * @return 0 for Bag up to 4 for Storage; -1 for Party, which has no bubble
	 */
	static int rank(WindowTab tab)
	{
		for (int i = 0; i < ORDER.length; i++)
		{
			if (ORDER[i] == tab)
				return i;
		}

		return -1;
	}

	/**
	 * Works out where the bubbles rest, for a jar at a place on a screen.
	 *
	 * @param jarX the jar's centre across
	 * @param jarY the jar's centre down
	 * @param view the screen's rectangle
	 * @return the centre of each bubble as x and y, in the order of {@link #ORDER}: Bag, Collection, Tasks, Battle,
	 *     Storage
	 */
	static double[][] cells(double jarX, double jarY, Rectangle view)
	{
		boolean mirrored = mirrored(jarX, view);
		int jarRow = jarRow(jarY, view);
		double[][] at = new double[ORDER.length][];
		int read = 0;
		for (int row = 0; row < ROWS; row++)
		{
			for (int column = 0; column < COLUMNS; column++)
			{
				if (column == COLUMNS - 1 && row == jarRow)
					continue;

				double dx = column == COLUMNS - 1 ? 0 : -NEAR * (mirrored ? -1 : 1);
				double dy = offset(row - jarRow);
				at[rank(CELLS[read++])] = new double[] {jarX + dx, jarY + dy};
			}
		}

		return at;
	}

	/** How far a row is from the jar's row: none for its own, {@link #NEAR} for the next, then a step more each. */
	private static double offset(int rows)
	{
		if (rows == 0)
			return 0;

		return Math.signum(rows) * (NEAR + (Math.abs(rows) - 1) * STEP);
	}

	/** Whether the grid goes to the right of the jar: only when it does not fit on the left and does on the right. */
	private static boolean mirrored(double jarX, Rectangle view)
	{
		if (view.width <= 0)
			return false;

		double reach = NEAR + RADIUS + EDGE;
		boolean fitsLeft = jarX - reach >= view.x;
		boolean fitsRight = jarX + reach <= view.x + view.width;
		return !fitsLeft && fitsRight;
	}

	/**
	 * Which row of the grid the jar is in: the middle one when the grid fits, else the top or the bottom one, or the
	 * one that leaves the least of the grid off the screen when none fits.
	 */
	private static int jarRow(double jarY, Rectangle view)
	{
		if (view.height <= 0)
			return 1;

		int[] prefer = {1, 0, 2};
		double reach = RADIUS + EDGE;
		int best = 1;
		double least = Double.MAX_VALUE;
		for (int row : prefer)
		{
			double above = Math.max(0, view.y + reach - (jarY + offset(-row)));
			double below = Math.max(0, jarY + offset(ROWS - 1 - row) + reach - (view.y + view.height));
			if (above + below < least)
			{
				least = above + below;
				best = row;
			}
		}

		return best;
	}

	/**
	 * Gives the room the jar and its bubbles take when they are out, for anything that must not cover them.
	 *
	 * @param jar where the jar is on the canvas
	 * @param view the screen's rectangle
	 * @return the smallest rectangle round the jar and every bubble at rest
	 */
	static Rectangle area(Rectangle jar, Rectangle view)
	{
		Rectangle area = new Rectangle(jar);
		for (double[] at : cells(jar.getCenterX(), jar.getCenterY(), view))
			area.add(new Rectangle((int) at[0] - RADIUS, (int) at[1] - RADIUS, RADIUS * 2, RADIUS * 2));

		return area;
	}

	/** @return whether the bubbles are out */
	boolean open()
	{
		return open;
	}

	/** Puts the bubbles away at once. */
	void hide()
	{
		open = false;
		closing = false;
		overSince = -1;
		awaySince = -1;
		pop = new Tween[0];
		hovering.clear();
	}

	/**
	 * Moves the model on.
	 *
	 * @param now the time
	 * @param motion the "Window animations" setting
	 * @param jar where the jar is on the canvas, or null while it is not shown
	 * @param pointer the pointer as x and y, or null while it is off the game screen
	 * @param view the game's viewport
	 * @param allowed whether the bubbles may show: not while the window cannot open or RuneLite's drag key is down
	 * @param storageHere whether Storage can be chosen
	 */
	void tick(long now, MotionMode motion, Rectangle jar, double[] pointer, Rectangle view, boolean allowed,
		boolean storageHere)
	{
		mode = motion == null ? MotionMode.OFF : motion;
		if (!allowed || jar == null || jar.isEmpty())
		{
			hide();
			return;
		}

		lastNow = now;
		viewport = view;
		storage = storageHere;
		boolean onJar = pointer != null && jar.contains(pointer[0], pointer[1]);
		if (!open)
		{
			anchorX = jar.getCenterX();
			anchorY = jar.getCenterY();
			overSince = onJar ? overSince < 0 ? now : overSince : -1;
			open = onJar && now - overSince >= OPEN_MS;
			awaySince = -1;
			if (open)
			{
				pattern = picker.next();
				popOut(now, new Tween[0]);
			}

			return;
		}

		anchorX = jar.getCenterX();
		anchorY = jar.getCenterY();
		boolean wanted = onJar || pointer != null && near(pointer[0], pointer[1]);
		if (closing)
		{
			if (wanted)
				reopen(now);
			else if (finished(now))
				hide();

			return;
		}

		if (wanted)
		{
			awaySince = -1;
			hoverOn(now, pointer);
			return;
		}

		hoverOn(now, null);

		awaySince = awaySince < 0 ? now : awaySince;
		if (now - awaySince >= CLOSE_MS)
			goBack(now);
	}

	/** Points the hover of each bubble at 1 for the one under the pointer and 0 for the others. */
	private void hoverOn(long now, double[] pointer)
	{
		Dot under = pointer == null ? null : at(pointer[0], pointer[1]);
		for (WindowTab tab : ORDER)
			hoverOf(tab).set(under != null && under.tab == tab ? 1.0 : 0.0, now, mode);
	}

	private Smoothed hoverOf(WindowTab tab)
	{
		return hovering.computeIfAbsent(tab, t -> new Smoothed(0, BubbleMotion.HOVER_MS));
	}

	/** Sends the bubbles out one after another, from where they are now (nothing, for a first time). */
	private void popOut(long now, Tween[] from)
	{
		Tween[] out = new Tween[ORDER.length];
		for (int i = 0; i < out.length; i++)
		{
			double at = i < from.length && from[i] != null ? BubbleMotion.clamp(from[i].value(now)) : 0.0;
			out[i] = BubbleMotion.quickNavAppear(at, now, i, mode).continuing(i < from.length ? from[i] : null, now);
		}

		pop = out;
	}

	/** Starts the bubbles going back to the jar, the last to come out going first; they are put away on arriving. */
	private void goBack(long now)
	{
		if (!mode.moves() && mode.fadeMs(BubbleMotion.RETRACT_MS) <= 0)
		{
			hide();
			return;
		}

		Tween[] shown = pop;
		Tween[] back = new Tween[shown.length];
		for (int i = 0; i < back.length; i++)
			back[i] = BubbleMotion.clusterRetract(BubbleMotion.clamp(shown[i].value(now)), now,
				back.length - 1 - i, mode).continuing(shown[i], now);

		pop = back;
		closing = true;
	}

	/** The pointer came back while the bubbles were going back, so they come out again from where they are. */
	private void reopen(long now)
	{
		closing = false;
		awaySince = -1;
		popOut(now, pop);
	}

	private boolean finished(long now)
	{
		for (Tween one : pop)
		{
			if (!one.done(now))
				return false;
		}

		return true;
	}

	/** @return whether a point is within a bubble's width of the jar and the bubbles, so crossing the gaps is fine */
	private boolean near(double px, double py)
	{
		double reach = RADIUS * 2.0;
		double left = anchorX - RADIUS - reach;
		double right = anchorX + RADIUS + reach;
		double top = anchorY - RADIUS - reach;
		double bottom = anchorY + RADIUS + reach;
		for (double[] at : cells(anchorX, anchorY, viewport))
		{
			left = Math.min(left, at[0] - reach);
			right = Math.max(right, at[0] + reach);
			top = Math.min(top, at[1] - reach);
			bottom = Math.max(bottom, at[1] + reach);
		}

		return px >= left && px <= right && py >= top && py <= bottom;
	}

	private List<Dot> dots()
	{
		if (!open)
			return Collections.emptyList();

		double[][] at = cells(anchorX, anchorY, viewport);
		List<Dot> dots = new ArrayList<>();
		for (int i = 0; i < ORDER.length; i++)
			dots.add(new Dot(ORDER[i], at[i][0], at[i][1], !ORDER[i].gated() || storage));

		return dots;
	}

	/**
	 * Gives every bubble where it is drawn at a moment: popping out along its curve and growing, or going back, and
	 * still where it rests once it is out. Each has {@link Dot#restX()} and {@link Dot#restY()} to tell which is which.
	 *
	 * @param now the time
	 * @return the bubbles in pop-out order; none while they are away
	 */
	List<Dot> frames(long now)
	{
		List<Dot> rest = dots();
		Tween[] out = pop;
		Point2D.Double home = new Point2D.Double(anchorX, anchorY);
		List<Dot> drawn = new ArrayList<>();
		for (int i = 0; i < rest.size(); i++)
		{
			Dot dot = rest.get(i);
			double t = i < out.length ? out[i].value(now) : 1.0;
			double h = hoverOf(dot.tab).value(now);
			Point2D.Double resting = new Point2D.Double(dot.restX, dot.restY);
			double bend = -1.4 * RADIUS;
			Point2D.Double at = BubbleMotion.position(home, resting, bend, t, mode);
			BubbleFlight flight = i < out.length
				? BubbleFlight.of(home, resting, bend, out[i], now, mode, pattern) : null;
			drawn.add(dot.moved(at.x, at.y - BubbleMotion.hoverLift(h, mode),
				BubbleMotion.scale(t, mode) * BubbleMotion.hoverScale(h, mode), BubbleMotion.alpha(t, mode), h,
				flight));
		}

		return drawn;
	}

	/**
	 * Gives the bubbles a press or the pointer can reach: the ones that have come far enough out, and none while
	 * they are going back.
	 *
	 * @return the bubbles where they rest
	 */
	List<Dot> reachable()
	{
		if (closing)
			return Collections.emptyList();

		List<Dot> rest = dots();
		Tween[] out = pop;
		List<Dot> reach = new ArrayList<>();
		for (int i = 0; i < rest.size(); i++)
		{
			double t = i < out.length ? out[i].value(lastNow) : 1.0;
			if (t >= WildBubbles.CLICKABLE_AT)
				reach.add(rest.get(i));
		}

		return reach;
	}

	/**
	 * Finds the bubble under a point.
	 *
	 * @param x across
	 * @param y down
	 * @return the bubble there, or null
	 */
	Dot at(double x, double y)
	{
		for (Dot dot : reachable())
		{
			if (dot.contains(x, y))
				return dot;
		}

		return null;
	}

	/**
	 * Gives the tip shown over a bubble.
	 *
	 * @param dot the bubble
	 * @return the page's name, with why it is greyed when it is
	 */
	static String tip(Dot dot)
	{
		return dot.enabled() ? dot.tab().label() : dot.tab().label() + ": only in a city or beside a bank";
	}
}
