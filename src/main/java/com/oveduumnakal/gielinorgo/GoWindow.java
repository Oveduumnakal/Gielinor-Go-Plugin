/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.geom.Point2D;
import java.util.function.IntSupplier;
import java.util.function.LongSupplier;
import java.util.function.Supplier;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import net.runelite.client.config.ConfigManager;
import net.runelite.client.ui.overlay.Overlay;
import net.runelite.client.ui.overlay.OverlayLayer;
import net.runelite.client.ui.overlay.OverlayManager;
import net.runelite.client.ui.overlay.OverlayPosition;
import net.runelite.client.util.LinkBrowser;

/**
 * The painted window as a RuneLite overlay: movable and resizable through RuneLite's own overlay mechanics (hold the
 * drag key, which is read from RuneLite's settings and never assumed to be Alt), above the game's widgets. RuneLite
 * owns the position. The size is stored only as a fraction of the canvas width: after a drag-resize the new width
 * becomes the new fraction, and every frame the overlay's preferred size is set from the fraction, so the window
 * follows the game window and snaps back to its 800:520 shape. The first time it opens it is centred. Everything it
 * shows and does is in {@link WindowShell}; this class is the RuneLite plumbing around it: size, place, the published
 * {@link WindowView} and the settings the shell asks for. The game thread paints it, as for every overlay.
 */
final class GoWindow extends Overlay
{
	private static final Logger log = LoggerFactory.getLogger(GoWindow.class);

	/** How long the size must stay still after a drag-resize before it is written to the settings, in milliseconds. */
	private static final long SAVE_DELAY_MS = 400;

	private final GielinorGoConfig config;
	private final ConfigManager configManager;
	private final OverlayManager overlayManager;
	private final LongSupplier clock;
	private final IntSupplier canvasWidth;
	private final IntSupplier canvasHeight;
	private final WindowShell shell;
	private final String version = Changelog.load().currentVersion();
	private volatile WindowView view = WindowView.CLOSED;
	private Dimension lastSize;
	private double fraction = -1;
	private volatile double requestedFraction = -1;
	private volatile int dragWidth = -1;
	private volatile boolean recenter;
	private boolean placed;
	private boolean rehearsed;
	private boolean unsaved;
	private long resizedMs;
	private boolean introBig;
	private Point introReturn;
	private Point introOffset = new Point();
	private volatile Supplier<Rectangle> jar;

	/**
	 * Creates the window, closed.
	 *
	 * @param config the plugin's settings
	 * @param configManager stores the window's width share
	 * @param overlayManager saves the window's place after a reset
	 * @param clock the time in milliseconds
	 * @param canvasWidth the game canvas width
	 * @param canvasHeight the game canvas height
	 * @param notice shows a pop-up notice at a point on the canvas
	 */
	@SuppressWarnings("deprecation")
	GoWindow(GielinorGoConfig config, ConfigManager configManager, OverlayManager overlayManager, LongSupplier clock,
		IntSupplier canvasWidth, IntSupplier canvasHeight, NoticeSink notice)
	{
		this.config = config;
		this.configManager = configManager;
		this.overlayManager = overlayManager;
		this.clock = clock;
		this.canvasWidth = canvasWidth;
		this.canvasHeight = canvasHeight;
		this.shell = new WindowShell(new WindowShell.Host()
		{
			@Override
			public WindowTheme theme()
			{
				return WindowTheme.of(config.theme());
			}

			@Override
			public WindowAnimation animation()
			{
				return config.animation();
			}

			@Override
			public MotionMode motion()
			{
				return config.windowAnimations();
			}

			@Override
			public boolean keyboard()
			{
				return config.windowKeyboard();
			}

			@Override
			public void resetWindow()
			{
				configManager.setConfiguration(GielinorGoConfig.GROUP, GielinorGoConfig.WINDOW_SIZE,
					WindowSizePreset.SMALL);
				applyFraction(WindowFit.DEFAULT_FRACTION);
			}

			@Override
			public void resizeWindow(int width)
			{
				dragWidth = width;
			}

			@Override
			public boolean partyPinned()
			{
				return config.pinParty();
			}

			@Override
			public void togglePartyPin()
			{
				configManager.setConfiguration(GielinorGoConfig.GROUP, GielinorGoConfig.PIN_PARTY,
					!config.pinParty());
			}

			@Override
			public void notice(NoticeMessage message)
			{
				Rectangle b = getBounds();
				notice.show(message, b.x + b.width / 2, b.y + b.height / 2);
			}

			@Override
			public boolean whatsNew()
			{
				return WhatsNew.shouldShow(config.lastSeenVersion(), version, config.whatsNewDismissed());
			}

			@Override
			public void whatsNewSeen()
			{
				if (version == null)
					return;

				configManager.setConfiguration(GielinorGoConfig.GROUP, GielinorGoConfig.LAST_SEEN_VERSION, version);
				configManager.setConfiguration(GielinorGoConfig.GROUP, GielinorGoConfig.WHATS_NEW_DISMISSED, true);
			}

			@Override
			public void openLink(String url)
			{
				LinkBrowser.browse(url);
			}

			@Override
			public Point2D opener()
			{
				Supplier<Rectangle> source = jar;
				Rectangle button = source == null ? null : source.get();
				Rectangle at = getBounds();
				if (button == null || button.isEmpty() || at == null)
					return null;

				return new Point2D.Double(button.getCenterX() - at.x, button.getCenterY() - at.y);
			}
		});
		shell.keepPictures();
		setPosition(OverlayPosition.DETACHED);
		setLayer(OverlayLayer.ABOVE_WIDGETS);
		setMovable(true);
		setResizable(true);
		setMinimumSize((int) Math.round(WindowFit.DESIGN_H * WindowFit.MIN_SCALE));
	}

	/** Where a notice goes: the plugin shows it and also writes it to chat when that setting is on. */
	interface NoticeSink
	{
		/**
		 * Shows a notice.
		 *
		 * @param message what to say
		 * @param centerX the centre x on the canvas
		 * @param centerY the centre y on the canvas
		 */
		void show(NoticeMessage message, int centerX, int centerY);
	}

	/** @return the shell, which holds the window's state and takes its input on the game thread */
	WindowShell shell()
	{
		return shell;
	}

	/** @return what the UI thread may know about the window; safe from any thread */
	WindowView view()
	{
		return view;
	}

	/**
	 * Takes the published view back, so nothing is clickable or takes keys. RuneLite draws no overlay on the login
	 * screen, so the view of the last frame would otherwise stay in force there (#576).
	 */
	void hidden()
	{
		view = WindowView.CLOSED;
	}

	/**
	 * Says where the jar button is, which the window opens from and closes into in Tessellation and Sketch.
	 *
	 * @param button the button's bounds on the canvas, or null while it is not shown
	 */
	void opener(Supplier<Rectangle> button)
	{
		this.jar = button;
	}

	/** @return where the window is on the canvas, or an empty rectangle before it was first drawn */
	Rectangle screenBounds()
	{
		Rectangle b = getBounds();
		return b == null ? new Rectangle() : new Rectangle(b);
	}

	/**
	 * Sets the window to a share of the canvas width and centres it again. The size is stored and applied on the next
	 * frame, when the canvas size is known.
	 *
	 * @param share the share of the canvas width
	 */
	void applyFraction(double share)
	{
		requestedFraction = share;
		recenter = true;
	}

	/**
	 * Applies a size preset: its share of the canvas width, centred.
	 *
	 * @param preset the preset
	 */
	void applyPreset(WindowSizePreset preset)
	{
		applyFraction(preset.fraction());
	}

	@Override
	public Dimension render(Graphics2D graphics)
	{
		try
		{
			if (!shell.isVisible())
			{
				view = WindowView.CLOSED;
				rehearse();
				return null;
			}

			int cw = canvasWidth.getAsInt();
			int ch = canvasHeight.getAsInt();
			Dimension size = followSize(cw, ch);
			if (!shell.paint(graphics, size.width, size.height, clock.getAsLong()))
			{
				view = WindowView.CLOSED;
				return null;
			}

			view = shell.view(screenBounds());
			return size;
		}
		catch (RuntimeException | AssertionError e)
		{
			log.debug("Gielinor Go: could not draw the window", e);
			view = WindowView.CLOSED;
			return null;
		}
	}

	/** Paints the window once out of sight as soon as there is a save to show, so the first real opening is smooth. */
	private void rehearse()
	{
		WindowSnapshot snapshot = shell.snapshot();
		if (rehearsed || !snapshot.loaded() || snapshot.firstRun())
			return;

		rehearsed = true;
		double share = fraction < 0 ? config.windowFraction() : fraction;
		Dimension size = WindowFit.sizeFor(share, canvasWidth.getAsInt(), canvasHeight.getAsInt());
		shell.rehearse(size.width, size.height, clock.getAsLong());
	}

	private Dimension followSize(int cw, int ch)
	{
		if (fraction < 0)
			fraction = config.windowFraction();

		Dimension preferred = getPreferredSize();
		int dragged = dragWidth;
		if (requestedFraction >= 0)
		{
			store(requestedFraction);
			requestedFraction = -1;
			dragWidth = -1;
		}
		else if (dragged >= 0)
		{
			dragWidth = -1;
			fraction = WindowFit.fractionOf(fitToCanvas(dragged, cw, ch), cw);
			resizedMs = clock.getAsLong();
			unsaved = true;
		}
		else if (lastSize != null && preferred != null && !preferred.equals(lastSize))
		{
			fraction = WindowFit.fractionAfterResize(preferred.width, preferred.height, cw, ch);
			resizedMs = clock.getAsLong();
			unsaved = true;
		}

		if (unsaved && clock.getAsLong() - resizedMs >= SAVE_DELAY_MS)
		{
			store(fraction);
			unsaved = false;
		}

		Dimension size = introSize(WindowFit.sizeFor(fraction, cw, ch), cw, ch);
		setPreferredSize(size);
		lastSize = size;
		if (recenter || !placed && getPreferredLocation() == null)
		{
			setPreferredLocation(WindowFit.centered(size, cw, ch));
			if (recenter)
				overlayManager.saveOverlay(this);

			recenter = false;
		}

		placed = true;
		return size;
	}

	/**
	 * Grows the window while the intro is on screen, centred, so its pictures and the battle demo can be read; a
	 * window the player made bigger already keeps its size. The player's own size never changes, since it is the
	 * stored fraction, and their place comes back when the intro ends.
	 *
	 * @param own the size the player chose
	 * @param cw the canvas width
	 * @param ch the canvas height
	 * @return the size to draw at
	 */
	private Dimension introSize(Dimension own, int cw, int ch)
	{
		boolean intro = shell.introPage() != null;
		if (intro && !introBig)
		{
			introBig = true;
			introReturn = getPreferredLocation();
			introOffset = anchorOffset();
		}
		else if (!intro && introBig)
		{
			introBig = false;
			setPreferredLocation(introReturn);
			recenter = introReturn == null;
			introReturn = null;
		}

		if (!intro)
			return own;

		shell.introPage()
			.chromeScale(WindowFit.scale(own.width, own.height));
		Dimension big = WindowFit.sizeFor(WindowFit.introFraction(cw, ch), cw, ch);
		Dimension size = big.width > own.width ? big : own;
		Point centre = WindowFit.centered(size, cw, ch);
		setPreferredLocation(new Point(centre.x - introOffset.x, centre.y - introOffset.y));
		return size;
	}

	/**
	 * Measures how far RuneLite moves the window from its stored place. Once the window has been dragged, RuneLite
	 * keeps the place relative to an anchor it picks, such as the middle of the canvas, and gives no way to read the
	 * anchor; the gap between where the window is drawn and the stored place is that anchor.
	 *
	 * @return the gap, or none when the window has no stored place or has not been drawn yet
	 */
	private Point anchorOffset()
	{
		Point stored = getPreferredLocation();
		Rectangle drawn = getBounds();
		if (stored == null || drawn == null || drawn.width <= 0)
			return new Point();

		return new Point(drawn.x - stored.x, drawn.y - stored.y);
	}

	private int fitToCanvas(int width, int cw, int ch)
	{
		Rectangle b = getBounds();
		if (b == null)
			return width;

		int roomW = Math.max(0, cw - b.x);
		int roomH = (int) ((long) Math.max(0, ch - b.y) * WindowFit.DESIGN_W / WindowFit.DESIGN_H);
		return Math.min(width, Math.min(roomW, roomH));
	}

	private void store(double share)
	{
		fraction = share;
		configManager.setConfiguration(GielinorGoConfig.GROUP, GielinorGoConfig.WINDOW_FRACTION, share);
	}
}
