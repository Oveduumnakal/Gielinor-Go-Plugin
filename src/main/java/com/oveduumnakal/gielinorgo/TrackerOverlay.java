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
import java.util.Collections;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.DoubleSupplier;
import java.util.function.IntSupplier;
import java.util.function.Supplier;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import net.runelite.api.MenuAction;
import net.runelite.client.ui.overlay.Overlay;
import net.runelite.client.ui.overlay.OverlayLayer;
import net.runelite.client.ui.overlay.OverlayPosition;

/**
 * One of the two pinned boxes as a RuneLite overlay on the game screen: a small box with the tasks, or the eggs, the
 * player pinned and their live progress. The tasks box sits top left under the jar button and the eggs box just below
 * it. RuneLite owns each one's place, so it moves with RuneLite's drag key and the place is remembered by RuneLite,
 * not by this plugin. It takes no mouse input of its own: RuneLite overlays only catch the mouse while the drag key is
 * held, so every other click goes through to the game. It stays up during a Go battle and hides only while there is
 * nothing to show. What it shows is decided elsewhere: the plugin publishes the lines from {@link TrackerModel} and
 * this class only reads them, so painting never touches the game thread's state.
 */
final class TrackerOverlay extends Overlay
{
	private static final Logger log = LoggerFactory.getLogger(TrackerOverlay.class);
	private static final String CLEAR_OPTION = "Clear pins";
	private static final String TASKS_TARGET = "Pinned tasks";
	private static final String EGGS_TARGET = "Pinned eggs";
	private static final String TASKS_NAME = "TrackerOverlay";
	private static final String EGGS_NAME = "EggTrackerOverlay";
	private static final float EGGS_PRIORITY = Overlay.PRIORITY_LOW - 0.01f;

	private final TrackerPainter painter = new TrackerPainter(PageText.Sink.NONE);
	private final TrackerView.Kind kind;
	private final Supplier<WindowTheme> theme;
	private final DoubleSupplier fraction;
	private final IntSupplier canvasWidth;
	private final IntSupplier canvasHeight;
	private final BooleanSupplier enabled;
	private final BooleanSupplier loaded;
	private volatile List<TrackerView.Line> frame = Collections.emptyList();
	private volatile boolean drawn;
	private PinnedBuild build;

	/**
	 * Creates a box, showing nothing.
	 *
	 * @param kind whether the box holds tasks or eggs
	 * @param theme the window's style
	 * @param fraction the window's share of the canvas width, which sets the scale
	 * @param canvasWidth the game canvas width
	 * @param canvasHeight the game canvas height
	 * @param enabled the "Pinned tracker" setting
	 * @param loaded whether the save is loaded and live
	 * @param clear what the "Clear pins" entry of the right-click menu does
	 */
	TrackerOverlay(TrackerView.Kind kind, Supplier<WindowTheme> theme, DoubleSupplier fraction,
		IntSupplier canvasWidth, IntSupplier canvasHeight, BooleanSupplier enabled, BooleanSupplier loaded,
		Runnable clear)
	{
		this.kind = kind;
		this.theme = theme;
		this.fraction = fraction;
		this.canvasWidth = canvasWidth;
		this.canvasHeight = canvasHeight;
		this.enabled = enabled;
		this.loaded = loaded;
		setPosition(OverlayPosition.TOP_LEFT);
		setLayer(OverlayLayer.ABOVE_WIDGETS);
		setMovable(true);
		setSnappable(true);
		setResizable(false);
		boolean eggs = kind == TrackerView.Kind.EGG;
		setPriority(eggs ? EGGS_PRIORITY : Overlay.PRIORITY_LOW);
		addMenuEntry(MenuAction.RUNELITE_OVERLAY, CLEAR_OPTION, eggs ? EGGS_TARGET : TASKS_TARGET,
			entry -> clear.run());
	}

	/**
	 * RuneLite saves an overlay's place under this name, so the two boxes need their own. The tasks box keeps the
	 * name the single tracker had, and with it the place the player gave it.
	 */
	@Override
	public String getName()
	{
		return kind == TrackerView.Kind.EGG ? EGGS_NAME : TASKS_NAME;
	}

	/**
	 * Hands the overlay the lines to draw. Call it from the game thread; the overlay only reads it.
	 *
	 * @param lines the lines of both kinds, from {@link TrackerModel#frame}; the box keeps its own
	 */
	void publish(List<TrackerView.Line> lines)
	{
		frame = Collections.unmodifiableList(TrackerView.only(lines, kind));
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

	/** @return where the tracker was last drawn on the canvas, or an empty box while it is hidden */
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
			List<TrackerView.Line> lines = frame;
			boolean show = TrackerRules.visible(enabled.getAsBoolean(), loaded.getAsBoolean(), lines.size());
			drawn = show;
			if (!show)
			{
				if (build != null)
					build.hidden();

				return null;
			}

			Dimension window = WindowFit.sizeFor(fraction.getAsDouble(), canvasWidth.getAsInt(),
				canvasHeight.getAsInt());
			WindowStyle style = WindowStyle.of(theme.get(), TrackerRules.scale(WindowFit.scale(window.width,
				window.height)));
			paint(graphics, style, lines);
			return TrackerPainter.size(style, lines.size());
		}
		catch (RuntimeException | AssertionError e)
		{
			log.debug("Gielinor Go: could not draw the tracker", e);
			return null;
		}
	}

	private void paint(Graphics2D g, WindowStyle style, List<TrackerView.Line> lines)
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
			if (build == null)
				painter.paint(g, style, lines);
			else
				build.paint(g, style, TrackerPainter.size(style, lines.size()), getBounds(), canvasWidth.getAsInt(),
					canvasHeight.getAsInt(), (layer, st) -> painter.paint(layer, st, lines));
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
