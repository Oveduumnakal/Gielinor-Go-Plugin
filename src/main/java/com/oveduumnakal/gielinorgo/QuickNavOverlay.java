/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Supplier;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import net.runelite.api.Client;
import net.runelite.client.input.MouseListener;
import net.runelite.client.ui.overlay.Overlay;
import net.runelite.client.ui.overlay.OverlayLayer;
import net.runelite.client.ui.overlay.OverlayPosition;

/**
 * Puts the quick-nav bubbles on the game screen, round the jar that opens the painted window, and takes the clicks on
 * them. It paints on the game thread and publishes where the bubbles are for the mouse listener on the UI thread; only
 * a press on a bubble is taken, and with RuneLite's drag key held even that passes through. A press on a bubble asks
 * for the window on that page. While the pointer rests on the jar and something is waiting, a tip clear of the bubbles
 * says what.
 */
final class QuickNavOverlay extends Overlay implements MouseListener
{
	private static final Logger log = LoggerFactory.getLogger(QuickNavOverlay.class);

	private final Client client;
	private final QuickNav model;
	private final QuickNavPainter painter;
	private final Supplier<WindowStyle> style;
	private final Supplier<MotionMode> motion;
	private final Supplier<Rectangle> jar;
	private final BooleanSupplier allowed;
	private final BooleanSupplier storage;
	private final BooleanSupplier dragHeld;
	private final Consumer<WindowTab> chosen;
	private final Runnable broke;
	private final Supplier<String> jarTip;
	private final Tooltip tooltip = new Tooltip();
	private volatile List<QuickNav.Dot> shown = Collections.emptyList();
	private boolean taken;
	private BooleanSupplier gameMenu = () -> false;

	/**
	 * Creates the overlay.
	 *
	 * @param client the game client
	 * @param model the bubbles
	 * @param painter paints them
	 * @param style the window's look now
	 * @param motion the "Window animations" setting
	 * @param jar where the jar is on the canvas, or null while it is not shown
	 * @param allowed whether the bubbles may show: false while the window cannot open
	 * @param storage whether Storage can be chosen
	 * @param dragHeld whether RuneLite's drag key is down for a mouse event
	 * @param chosen told which page was chosen, on the UI thread
	 * @param broke told once when painting threw
	 * @param jarTip what is waiting, to say over the jar; an empty text when nothing is
	 */
	QuickNavOverlay(Client client, QuickNav model, QuickNavPainter painter, Supplier<WindowStyle> style,
		Supplier<MotionMode> motion, Supplier<Rectangle> jar, BooleanSupplier allowed, BooleanSupplier storage,
		BooleanSupplier dragHeld, Consumer<WindowTab> chosen, Runnable broke, Supplier<String> jarTip)
	{
		this.jarTip = jarTip;
		this.client = client;
		this.model = model;
		this.painter = painter;
		this.style = style;
		this.motion = motion;
		this.jar = jar;
		this.allowed = allowed;
		this.storage = storage;
		this.dragHeld = dragHeld;
		this.chosen = chosen;
		this.broke = broke;
		setPosition(OverlayPosition.DYNAMIC);
		setLayer(OverlayLayer.ABOVE_WIDGETS);
	}

	/**
	 * @param x across
	 * @param y down
	 * @return whether a painted bubble is there; safe from any thread
	 */
	boolean covers(double x, double y)
	{
		return shown.stream().anyMatch(dot -> dot.contains(x, y));
	}

	/** Puts the bubbles away and forgets what was painted, so nothing is clickable. */
	void clear()
	{
		shown = Collections.emptyList();
		tooltip.clear();
		model.hide();
	}

	@Override
	public Dimension render(Graphics2D graphics)
	{
		try
		{
			long now = System.currentTimeMillis();
			net.runelite.api.Point mouse = client.getMouseCanvasPosition();
			double[] pointer = mouse == null || mouse.getX() < 0 || mouse.getY() < 0
				? null
				: new double[] {mouse.getX(), mouse.getY()};
			Rectangle view = new Rectangle(0, 0, client.getCanvasWidth(), client.getCanvasHeight());
			Rectangle icon = jar.get();
			boolean dragging = dragHeld.getAsBoolean();
			model.tick(now, motion.get(), icon, pointer, view, allowed.getAsBoolean() && !dragging,
				storage.getAsBoolean());
			List<QuickNav.Dot> dots = model.frames(now);
			shown = new ArrayList<>(model.reachable());
			if (!dots.isEmpty())
				painter.paint(graphics, dots, style.get());

			QuickNav.Dot under = pointer == null ? null : model.at(pointer[0], pointer[1]);
			boolean onJar = !dragging && pointer != null && icon != null && icon.contains(pointer[0], pointer[1]);
			String waiting = onJar ? jarTip.get() : "";
			if (under != null)
			{
				tooltip.hover(under.tab(), QuickNav.tip(under), (int) pointer[0], (int) pointer[1], now);
			}
			else if (!waiting.isEmpty())
			{
				tooltip.hoverClearOf("jar", waiting, QuickNav.area(icon, view), now);
			}
			else
			{
				tooltip.clear();
				return null;
			}

			Graphics2D copy = (Graphics2D) graphics.create();
			WindowStyle.prepare(copy);
			tooltip.paint(copy, style.get(), view, now);
			copy.dispose();
		}
		catch (RuntimeException | AssertionError e)
		{
			log.debug("Gielinor Go: could not draw the quick-nav bubbles", e);
			clear();
			broke.run();
		}

		return null;
	}

	/**
	 * Says when the game's own right-click menu is open. A press then belongs to that menu, also where it
	 * covers a bubble (#600).
	 *
	 * @param open asked on the UI thread for each event
	 */
	void gameMenu(BooleanSupplier open)
	{
		this.gameMenu = open;
	}

	@Override
	public MouseEvent mousePressed(MouseEvent event)
	{
		taken = false;
		int button = event.getButton();
		if (dragHeld.getAsBoolean() || gameMenu.getAsBoolean()
			|| button != MouseEvent.BUTTON1 && button != MouseEvent.BUTTON3 || !covers(event.getX(), event.getY()))
			return event;

		taken = true;
		event.consume();
		QuickNav.Dot hit = null;
		for (QuickNav.Dot dot : shown)
		{
			if (dot.contains(event.getX(), event.getY()))
				hit = dot;
		}

		if (button == MouseEvent.BUTTON1 && hit != null && hit.enabled())
			chosen.accept(hit.tab());

		return event;
	}

	@Override
	public MouseEvent mouseReleased(MouseEvent event)
	{
		if (taken)
			event.consume();

		return event;
	}

	@Override
	public MouseEvent mouseClicked(MouseEvent event)
	{
		if (taken)
			event.consume();

		return event;
	}

	@Override
	public MouseEvent mouseDragged(MouseEvent event)
	{
		if (taken)
			event.consume();

		return event;
	}

	@Override
	public MouseEvent mouseMoved(MouseEvent event)
	{
		return event;
	}

	@Override
	public MouseEvent mouseEntered(MouseEvent event)
	{
		return event;
	}

	@Override
	public MouseEvent mouseExited(MouseEvent event)
	{
		return event;
	}
}
