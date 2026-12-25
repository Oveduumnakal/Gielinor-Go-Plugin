/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import java.awt.AlphaComposite;
import java.awt.Color;
import java.awt.Composite;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.Stroke;
import java.awt.geom.AffineTransform;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.DoubleSupplier;
import java.util.function.IntSupplier;
import java.util.function.LongSupplier;
import java.util.function.Supplier;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import net.runelite.client.ui.overlay.Overlay;
import net.runelite.client.ui.overlay.OverlayLayer;
import net.runelite.client.ui.overlay.OverlayPosition;

/**
 * The pinned party as a RuneLite overlay on the game screen: a small box with the team's portraits, names, levels and
 * health. Like the pinned tracker it sits top left and RuneLite owns its place, so it moves with RuneLite's drag key
 * and the place is remembered by RuneLite. It handles no mouse input itself: it tells {@link PartyBoxInput} where its
 * rows are while they may be dragged. It stays up during a Go battle, following the team's health, and hides only
 * while there is no team. What it shows is decided elsewhere: the plugin publishes the rows from
 * {@link PartyBoxModel} and this class only reads them.
 */
final class PartyBoxOverlay extends Overlay
{
	private static final Logger log = LoggerFactory.getLogger(PartyBoxOverlay.class);

	private final PartyBoxPainter painter;
	private final Supplier<WindowTheme> theme;
	private final DoubleSupplier fraction;
	private final IntSupplier canvasWidth;
	private final IntSupplier canvasHeight;
	private final BooleanSupplier enabled;
	private final BooleanSupplier loaded;
	private final LongSupplier clock;
	private volatile List<RowModel> frame = Collections.emptyList();
	private volatile List<Rectangle> draggable = Collections.emptyList();
	private volatile boolean drawn;
	private PinnedBuild build;
	private BooleanSupplier reorderable = () -> false;
	private PartyBoxInput input;

	/**
	 * Creates the box, showing nothing.
	 *
	 * @param pictures where creature pictures are
	 * @param theme the window's style
	 * @param fraction the window's share of the canvas width, which sets the scale
	 * @param canvasWidth the game canvas width
	 * @param canvasHeight the game canvas height
	 * @param enabled the "Pin Party to UI" setting
	 * @param loaded whether the save is loaded and live
	 * @param clock the time in milliseconds
	 */
	PartyBoxOverlay(PortraitCache pictures, Supplier<WindowTheme> theme, DoubleSupplier fraction,
		IntSupplier canvasWidth, IntSupplier canvasHeight, BooleanSupplier enabled, BooleanSupplier loaded,
		LongSupplier clock)
	{
		this.painter = new PartyBoxPainter(pictures, PageText.Sink.NONE);
		this.theme = theme;
		this.fraction = fraction;
		this.canvasWidth = canvasWidth;
		this.canvasHeight = canvasHeight;
		this.enabled = enabled;
		this.loaded = loaded;
		this.clock = clock;
		setPosition(OverlayPosition.TOP_LEFT);
		setLayer(OverlayLayer.ABOVE_WIDGETS);
		setMovable(true);
		setSnappable(true);
		setResizable(false);
		setPriority(Overlay.PRIORITY_LOW);
	}

	/**
	 * Hands the overlay the rows to draw. Call it from the game thread; the overlay only reads it. With fewer than two
	 * rows nothing stays draggable: after a logout the box is no longer rendered, so the rows it drew last would go on
	 * taking clicks.
	 *
	 * @param rows the rows, from {@link PartyBoxModel#rows}
	 */
	void publish(List<RowModel> rows)
	{
		frame = Collections.unmodifiableList(rows);
		if (rows.size() < 2)
			draggable = Collections.emptyList();
	}

	/**
	 * Puts each creature's home biome behind its portrait.
	 *
	 * @param stills the pictures, or null for plain portraits
	 */
	void scenery(BiomeStills stills)
	{
		painter.scenery(stills);
	}

	/**
	 * Lets the rows be dragged to reorder the party.
	 *
	 * @param allowed asked each frame, on the game thread, whether the party may be reordered now
	 * @param dragging the input whose drag the box shows
	 */
	void reorder(BooleanSupplier allowed, PartyBoxInput dragging)
	{
		this.reorderable = allowed;
		this.input = dragging;
	}

	/** @return the canvas boxes of the rows that may be dragged now, in team order; empty for none */
	List<Rectangle> draggableRows()
	{
		return draggable;
	}

	/**
	 * Lets the box build up from the screen edge when it comes into view, in Tessellation and Sketch.
	 *
	 * @param build times and paints the build
	 */
	void builds(PinnedBuild build)
	{
		this.build = build;
	}

	/** @return where the box was last drawn on the canvas, or an empty box while it is hidden */
	Rectangle drawnBounds()
	{
		Rectangle box = getBounds();
		return drawn && box != null ? new Rectangle(box) : new Rectangle();
	}

	@Override
	public Dimension render(Graphics2D graphics)
	{
		try
		{
			List<RowModel> rows = frame;
			boolean show = PartyBoxModel.visible(enabled.getAsBoolean(), loaded.getAsBoolean(), rows.size());
			drawn = show;
			if (!show)
			{
				if (build != null)
					build.hidden();

				draggable = Collections.emptyList();
				return null;
			}

			Dimension window = WindowFit.sizeFor(fraction.getAsDouble(), canvasWidth.getAsInt(),
				canvasHeight.getAsInt());
			WindowStyle style = WindowStyle.of(theme.get(), TrackerRules.scale(WindowFit.scale(window.width,
				window.height)));
			paint(graphics, style, rows);
			draggable = rowsOnCanvas(style, rows.size());
			return PartyBoxPainter.size(style, rows.size());
		}
		catch (RuntimeException | AssertionError e)
		{
			log.debug("Gielinor Go: could not draw the party box", e);
			draggable = Collections.emptyList();
			return null;
		}
	}

	private List<Rectangle> rowsOnCanvas(WindowStyle style, int rows)
	{
		if (rows < 2 || !reorderable.getAsBoolean())
			return Collections.emptyList();

		Rectangle box = getBounds();
		List<Rectangle> boxes = new ArrayList<>(rows);
		for (int i = 0; i < rows; i++)
		{
			Rectangle row = PartyBoxPainter.rowBounds(style, i);
			row.translate(box.x, box.y);
			boxes.add(row);
		}

		return Collections.unmodifiableList(boxes);
	}

	private void paint(Graphics2D g, WindowStyle style, List<RowModel> rows)
	{
		RenderingHints savedHints = g.getRenderingHints();
		Stroke savedStroke = g.getStroke();
		Color savedColor = g.getColor();
		Font savedFont = g.getFont();
		AffineTransform savedTransform = g.getTransform();
		Composite savedComposite = g.getComposite();
		WindowStyle.prepare(g);
		g.setComposite(AlphaComposite.SrcOver);
		try
		{
			long now = clock.getAsLong();
			if (build == null)
				painter.paint(g, style, rows, now);
			else
				build.paint(g, style, PartyBoxPainter.size(style, rows.size()), getBounds(), canvasWidth.getAsInt(),
					canvasHeight.getAsInt(), (layer, st) -> painter.paint(layer, st, rows, now));

			if (input != null)
				painter.paintDrag(g, style, rows.size(), input.from(), input.over());
		}
		finally
		{
			g.setTransform(savedTransform);
			g.setComposite(savedComposite);
			g.setRenderingHints(savedHints);
			g.setStroke(savedStroke);
			g.setColor(savedColor);
			g.setFont(savedFont);
		}
	}
}
