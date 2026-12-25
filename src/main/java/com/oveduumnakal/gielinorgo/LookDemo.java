/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import java.awt.AlphaComposite;
import java.awt.Composite;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.Shape;
import java.awt.geom.AffineTransform;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import java.util.Arrays;
import java.util.function.BiConsumer;

/**
 * The example beside the theme and animation buttons of the intro: a small window that opens, rests and closes over
 * and over in the look picked, with the code and the timing of the real window. It starts over when another animation
 * is shown. When things may not move it just stands there. Holds no RuneLite types.
 */
final class LookDemo
{
	/** How long the example stays open, in milliseconds. */
	static final long REST_MS = 1_500;

	/** How long nothing shows between two openings, in milliseconds. */
	static final long GAP_MS = 400;

	private static final double WIDTH_UNITS = 300;
	private static final double HEIGHT_UNITS = 190;
	private static final double HEADER_UNITS = 30;
	private static final double TAB_UNITS = 74;
	private static final String[] NAMES = {"Imp", "Wizard", "Frog"};
	private static final double[] HEALTH = {1.0, 0.7, 0.35};

	private final UiReveal reveal = new UiReveal();
	private WindowAnimation shown;
	private long startMs;
	private long opening;

	/**
	 * Gives how the example looks some time after it started.
	 *
	 * @param mode the motion mode
	 * @param how the animation it shows
	 * @param elapsedMs the time since it started
	 * @return the look; whole when things may not move
	 */
	static ShellMotion.Frame at(MotionMode mode, WindowAnimation how, long elapsedMs)
	{
		if (!mode.loops())
			return new ShellMotion.Frame(1.0, 1.0, true);

		long buildMs = how.slowestMs();
		long opens = lasts(mode, ShellMotion.Phase.OPEN, buildMs);
		long now = Math.max(0, elapsedMs) % roundMs(mode, how);
		if (now < opens + REST_MS)
			return ShellMotion.built(mode, ShellMotion.Phase.OPEN, now, buildMs);

		return ShellMotion.built(mode, ShellMotion.Phase.CLOSE, now - opens - REST_MS, buildMs);
	}

	/**
	 * Gives which opening the example is at.
	 *
	 * @param mode the motion mode
	 * @param how the animation it shows
	 * @param elapsedMs the time since it started
	 * @return how many times it has opened and closed again before
	 */
	static long opening(MotionMode mode, WindowAnimation how, long elapsedMs)
	{
		return Math.max(0, elapsedMs) / roundMs(mode, how);
	}

	private static long roundMs(MotionMode mode, WindowAnimation how)
	{
		return lasts(mode, ShellMotion.Phase.OPEN, how.slowestMs()) + REST_MS
			+ lasts(mode, ShellMotion.Phase.CLOSE, how.slowestMs()) + GAP_MS;
	}

	private static long lasts(MotionMode mode, ShellMotion.Phase phase, long buildMs)
	{
		if (buildMs <= 0)
			return ShellMotion.durationMs(mode, phase);

		return phase == ShellMotion.Phase.OPEN ? buildMs : Math.round(ShellMotion.FOLD_SHARE * buildMs);
	}

	/**
	 * @param st the style
	 * @param room where the example may go
	 * @return the example window's bounds, in the middle of the room
	 */
	static Rectangle window(WindowStyle st, Rectangle room)
	{
		int edge = 2 * st.bodyPad();
		int width = Math.max(0, Math.min(st.px(WIDTH_UNITS), room.width - edge));
		int height = Math.max(0, Math.min(st.px(HEIGHT_UNITS), room.height - edge));
		return new Rectangle(room.x + (room.width - width) / 2, room.y + (room.height - height) / 2, width, height);
	}

	/**
	 * Paints the example.
	 *
	 * @param g the graphics
	 * @param ctx what the frame needs
	 * @param room where the example may go
	 * @param how the animation to show
	 */
	void paint(Graphics2D g, PageContext ctx, Rectangle room, WindowAnimation how)
	{
		if (how != shown)
		{
			shown = how;
			startMs = ctx.now;
			opening = -1;
		}

		long now = opening(ctx.mode, how, ctx.now - startMs);
		if (now != opening)
			reveal.renew();

		opening = now;

		WindowStyle st = ctx.style.animated(how)
			.drawnBy(reveal.hand());
		Rectangle box = window(st, room);
		ShellMotion.Frame frame = at(ctx.mode, how, ctx.now - startMs);
		if (box.isEmpty() || frame.alpha <= 0)
			return;

		int pad = st.bodyPad();
		Rectangle2D area = new Rectangle2D.Double(box.x - pad, box.y - pad, box.width + 2.0 * pad,
			box.height + 2.0 * pad);
		BiConsumer<Graphics2D, WindowStyle> painter = (layer, style) -> small(layer, style, box);
		AffineTransform savedTransform = g.getTransform();
		Composite saved = g.getComposite();
		g.translate(box.getCenterX(), box.getCenterY());
		g.scale(frame.scale, frame.scale);
		g.translate(-box.getCenterX(), -box.getCenterY());
		g.setComposite(AlphaComposite.SrcOver.derive((float) (((AlphaComposite) saved).getAlpha() * frame.alpha)));
		Point2D corner = new Point2D.Double(box.x, box.y + box.height);
		reveal.paint(g, st, area, corner, frame.built, Arrays.asList(st.theme(), st.scale(), box, reveal.hand()),
			painter);
		g.setTransform(savedTransform);
		g.setComposite(saved);
	}

	/** Paints a small window with a tab, a close button and three creatures. */
	private static void small(Graphics2D g, WindowStyle st, Rectangle box)
	{
		WindowStyle.prepare(g);
		st.windowStill(g, box, false);
		int pad = st.metrics().pad;
		int head = Math.min(st.px(HEADER_UNITS), box.height / 4);
		Rectangle2D header = new Rectangle2D.Double(box.x, box.y, box.width, head);
		Shape clip = g.getClip();
		g.clip(st.outline(WindowStyle.Kind.FRAME, box));
		st.header(g, header);
		g.setClip(clip);
		st.rim(g, box);
		int inset = Math.max(2, pad / 3);
		int side = head - 2 * inset;
		st.tab(g, new Rectangle2D.Double(box.x + pad, box.y + inset, st.px(TAB_UNITS), side), "Party", true, false, 0);
		st.closeButton(g, new Rectangle2D.Double(box.x + box.width - pad - side * 1.4, box.y + inset, side * 1.4,
			side), 0, 0);

		int top = box.y + head + pad / 2;
		int gap = Math.max(2, pad / 3);
		int height = (box.y + box.height - pad / 2 - top - 2 * gap) / NAMES.length;
		for (int i = 0; i < NAMES.length && height > 0; i++)
			row(g, st, new Rectangle(box.x + pad, top + i * (height + gap), box.width - 2 * pad, height), i);
	}

	private static void row(Graphics2D g, WindowStyle st, Rectangle row, int i)
	{
		st.plate(g, row, i == 0, 0, 0);
		Font font = st.font(WindowFonts.Face.BOLD, WindowFonts.BODY_UNITS);
		FontMetrics fm = g.getFontMetrics(font);
		int left = row.x + st.metrics().pad + st.metrics().slant / 2;
		int middle = row.y + (row.height - fm.getHeight()) / 2 + fm.getAscent();
		st.text(g, NAMES[i], left, middle, font, WindowStyle.rowText(i == 0));
		int width = row.width / 3;
		int bar = Math.max(4, st.px(7));
		st.hpBar(g, new Rectangle2D.Double(row.x + row.width - width - st.metrics().pad - st.metrics().slant,
			row.y + (row.height - bar) / 2.0, width, bar), HEALTH[i]);
	}
}
