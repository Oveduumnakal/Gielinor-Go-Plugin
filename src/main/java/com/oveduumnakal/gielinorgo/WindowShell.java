/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import java.awt.AlphaComposite;
import java.awt.Color;
import java.awt.Composite;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.Stroke;
import java.awt.event.KeyEvent;
import java.awt.event.MouseEvent;
import java.awt.geom.AffineTransform;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.function.BiConsumer;

/**
 * The state, input handling and painting of the painted window's shell, with no RuneLite types so it paints into a
 * {@code BufferedImage} in a test. It owns whether the window is open, the active tab, the hover, the key focus and
 * the {@link Animations} table, and lays out the six tab headers, the Close button, a placeholder page per tab and the
 * page area. The pages themselves come later and plug
 * in through {@link PageActions}. The game thread owns it: painting reads one immutable {@link WindowSnapshot}, and
 * the mouse and key events arrive here already carried over from the UI thread. Hit rectangles are the final ones;
 * only a sliding row refuses clicks, and no page has one yet.
 *
 * <p>Closing keeps a text box's text as a draft and runs nothing half-finished: a modal that is open when the window
 * closes is shut without calling back.
 */
final class WindowShell
{
	/** The id of the Close button's hit. */
	static final String ID_CLOSE = "btn:close";

	/** The first focus order a page's hits may use; the tabs and the Close button come before it. */
	static final int PAGE_ORDER = 10;

	private static final int CLOSE_ORDER = 6;

	/** How soon after a click another one on the same spot counts as the second of a double-click. */
	private static final long DOUBLE_CLICK_MS = 500;

	/** How far apart, in window pixels, the two clicks of a double-click may be. */
	private static final double DOUBLE_CLICK_PX = 8;

	/** How far behind the old page the new one builds after a tab switch, as a share of a page's build time. */
	static final double PAGE_LAG = 0.1;

	/** How long the old page takes to clear away after a tab switch, as a share of a page's build time. */
	static final double LEAVE_SHARE = 0.7;

	/**
	 * How far into its fade a page starts when it takes the place of one that was not whole yet, in milliseconds, so
	 * that no frame shows an empty page.
	 */
	private static final long FADE_HEAD_START = 20;

	/**
	 * How long the small movements on a page that has just opened take at most, such as the highlight easing in, in
	 * milliseconds. The picture of a part that builds up is taken again after this, so it shows them at rest.
	 */
	private static final long SETTLE_MS = 200;

	/** How long ago a rehearsed window was opened, in milliseconds: longer than any opening takes. */
	private static final long REHEARSED_MS = 1_000;

	/** How long a window that is at rest shows one picture of itself, in milliseconds, when it keeps pictures. */
	static final long KEEP_MS = 50;

	/**
	 * How long the window is painted on every frame after the player did something in it, in milliseconds: long
	 * enough for a menu or a dialog to build up and for whatever a press set moving to come to rest.
	 */
	static final long LIVE_MS = 700;

	/** The same after the highlight moved, whose easing is shorter. */
	private static final long LIT_LIVE_MS = 300;

	private static final String TAB_BAR = "tabBar";
	private static final String PREVIEW_NOTE = "This window is a preview: the pages come soon.";

	private final Host host;
	private final WindowFocus focus = new WindowFocus();
	private final Animations animations = new Animations();
	private final ContextMenu menu = new ContextMenu();
	private final Tooltip tooltip = new Tooltip();
	private final ControlEase eases = new ControlEase();
	private final StillLayers layers = new StillLayers();

	/** The hand the page on screen is drawn by in the Field journal, and the page it was picked for. */
	private Hand pageHand = Hand.steady();
	private Hand leavingHand = pageHand;
	private Object handedTo;

	/** Picks the patterns of the window and of its pages, so a page never comes in the one just seen. */
	private final ShardPicker picker = new ShardPicker();
	private final UiReveal shellReveal = new UiReveal(picker);
	private final UiReveal pageReveal = new UiReveal(picker);
	private final UiReveal leavingReveal = new UiReveal();

	/** The page that is still making way after a tab switch in Tessellation and Sketch, or null. */
	private WindowTab leaving;

	/** Whether the leaving page's picture has been taken. */
	private boolean leavingHeld;

	/** Whether the page on screen fades in instead of building up, because what it replaced was not whole. */
	private boolean pageFades;
	private boolean shellBuilding;

	/** How long the window took to build on the last paint, in milliseconds; 0 in a look that does not build up. */
	private long shellMs;

	/** The most a window closed for combat shows of itself: what was built when it closed. */
	private double closedBuilt = 1.0;
	private volatile WindowSnapshot snapshot = WindowSnapshot.EMPTY;
	private PageActions pages = PageActions.NONE;
	private boolean open;
	private boolean visible;
	private ShellMotion.Phase phase = ShellMotion.Phase.OPEN;
	private long phaseMs;
	private WindowTab tab = WindowTab.PARTY;
	private long tabMs;
	private List<Hit> hits = Collections.emptyList();
	private WindowLayout layout;
	private WindowStyle style;
	private String pressedId;

	/** Where the last left click that pressed something was, or null before the first. */
	private Point clickedAt;

	/** When that click was, in milliseconds. */
	private long clickedMs;
	private String litId;
	private long litMs;
	private String lockedId;
	private WindowLayout.ResizeZone resizing = WindowLayout.ResizeZone.NONE;
	private String shakeId = "";
	private long shakeMs;
	private Modal modal;
	private ChangelogPage changelog;
	private IntroPage intro;
	private boolean introShown;
	private TextBox field;
	private String draft = "";
	private String draftSubject = "";
	private int seenDoneTasks;

	/** How many times the player pressed, dragged, typed or turned the wheel, which may change what a page shows. */
	private int inputs;

	/** Whether the window at rest is shown from a picture that is painted again every {@link #KEEP_MS}. */
	private boolean keeps;
	private int liveInputs;
	private String liveHighlight;
	private long liveUntilMs;

	/** What the shell asks of the plugin: the settings it reads and the things its footer buttons do. */
	interface Host
	{
		/** @return the style to paint in */
		WindowTheme theme();

		/** @return how the window and its parts come and go: as the theme says */
		default WindowAnimation animation()
		{
			return theme().animation();
		}

		/** @return how much the window moves */
		MotionMode motion();

		/** @return whether the window's keyboard is on */
		boolean keyboard();

		/** @return whether the party is pinned to the game screen */
		default boolean partyPinned()
		{
			return false;
		}

		/** Pins the party to the game screen, or unpins it, and saves the choice. */
		default void togglePartyPin()
		{
			return;
		}

		/** Puts the window back to its default size and place. */
		void resetWindow();

		/**
		 * Resizes the window while the player drags its edge or corner. The window keeps its shape and the host keeps
		 * it between the smallest size and the game screen.
		 *
		 * @param width the width the pointer asks for, in window pixels
		 */
		void resizeWindow(int width);

		/**
		 * Shows a pop-up notice.
		 *
		 * @param message what to say
		 */
		void notice(NoticeMessage message);

		/** @return whether the Change log button reads What's New and stands out, until the player opens it */
		default boolean whatsNew()
		{
			return false;
		}

		/** Records that the player opened the change log, so the What's New mark goes away. */
		default void whatsNewSeen()
		{
			return;
		}

		/**
		 * Opens an address in the player's browser.
		 *
		 * @param url the address
		 */
		default void openLink(String url)
		{
			return;
		}

		/**
		 * @return where the window opens from and closes into, such as the jar button, in window pixels; null for its
		 *     top-left corner
		 */
		default Point2D opener()
		{
			return null;
		}
	}

	/** What the pages do for the shell, set by the page code that arrives with the Party and Storage pages. */
	interface PageActions
	{
		/** Pages that do nothing, for a window that only has its shell. */
		PageActions NONE = new PageActions()
		{
			@Override
			public List<Hit> hits(WindowTab tab, Rectangle body)
			{
				return Collections.emptyList();
			}

			@Override
			public void press(Hit hit)
			{
				return;
			}

			@Override
			public void menu(Hit hit, int x, int y, boolean keyboard)
			{
				return;
			}

			@Override
			public void wheel(int x, int y, int rotation)
			{
				return;
			}

			@Override
			public int depth()
			{
				return 0;
			}

			@Override
			public void back()
			{
				return;
			}
		};

		/**
		 * Declares what the page on a tab has to hit, in paint order.
		 *
		 * @param tab the tab shown
		 * @param body the page area in window pixels
		 * @return the page's hits, with focus orders from {@link #PAGE_ORDER} up
		 */
		List<Hit> hits(WindowTab tab, Rectangle body);

		/**
		 * A hit of the page was pressed: a left click, or Enter on a button.
		 *
		 * @param hit the hit
		 */
		void press(Hit hit);

		/**
		 * A row's menu was asked for.
		 *
		 * @param hit the row
		 * @param x where to open it, in window pixels
		 * @param y where to open it, in window pixels
		 * @param keyboard whether a key asked, so the first item is highlighted
		 */
		void menu(Hit hit, int x, int y, boolean keyboard);

		/**
		 * The wheel turned over the window.
		 *
		 * @param x the pointer's x in window pixels
		 * @param y the pointer's y in window pixels
		 * @param rotation the wheel's clicks
		 */
		void wheel(int x, int y, int rotation);

		/**
		 * A button went down on the page with no menu or dialog open, so a scroll list can take the press.
		 *
		 * @param x the pointer's x in window pixels
		 * @param y the pointer's y in window pixels
		 * @return whether the press landed on a list's scroll bar, so it is not a click on what lies under it
		 */
		default boolean pointerPressed(int x, int y)
		{
			return false;
		}

		/**
		 * The pointer moved with a button down that went down on the page.
		 *
		 * @param x the pointer's x in window pixels
		 * @param y the pointer's y in window pixels
		 */
		default void pointerDragged(int x, int y)
		{
			return;
		}

		/**
		 * The button that went down on the page came up.
		 *
		 * @param x the pointer's x in window pixels
		 * @param y the pointer's y in window pixels
		 * @return whether the press became a scroll, so the release is not a click
		 */
		default boolean pointerReleased(int x, int y)
		{
			return false;
		}

		/** @return where creature pictures are, or null when there are none */
		default PortraitCache portraits()
		{
			return null;
		}

		/** @return what hears the strings drawn on a page */
		default PageText.Sink textSink()
		{
			return PageText.Sink.NONE;
		}

		/** @return how many pages deep the window is, 0 on a tab's own page */
		int depth();

		/** @return how many pages are open over the tab's own, which changes exactly when another page is shown */
		default int level()
		{
			return depth();
		}

		/** Goes back one page. */
		void back();

		/**
		 * Called at the start of every paint, before the page declares its hits, with what the page lays itself out
		 * by.
		 *
		 * @param style the style, which has the window scale
		 * @param mode the motion mode
		 * @param nowMs the time in milliseconds
		 */
		default void frame(WindowStyle style, MotionMode mode, long nowMs)
		{
			return;
		}

		/**
		 * Called when the window opens.
		 *
		 * @param nowMs the time in milliseconds
		 */
		default void opened(long nowMs)
		{
			return;
		}

		/** Called when the window closes, so the pages forget what they were showing. */
		default void closed()
		{
			return;
		}

		/**
		 * Paints the page of a tab. When the page paints nothing, the shell paints its placeholder.
		 *
		 * @param g the graphics, with (0, 0) at the window's corner
		 * @param tab the tab shown
		 * @param ctx what the frame needs
		 * @return whether the page painted itself
		 */
		default boolean paint(Graphics2D g, WindowTab tab, PageContext ctx)
		{
			return false;
		}

		/**
		 * Offers a key to the page before the shell uses it, when no menu or dialog is open.
		 *
		 * @param keyCode the key, as {@link KeyEvent#getKeyCode}
		 * @param modifiers the modifiers
		 * @param nowMs the time in milliseconds
		 * @return whether the page used the key
		 */
		default boolean key(int keyCode, int modifiers, long nowMs)
		{
			return false;
		}

		/** @return whether a text box on the page has the keys, so typing goes to it */
		default boolean fieldFocused()
		{
			return false;
		}

		/**
		 * Hands a typed character to the page's text box, when no menu or dialog is open.
		 *
		 * @param c the character
		 * @param modifiers the modifiers
		 * @param nowMs the time in milliseconds
		 */
		default void typed(char c, int modifiers, long nowMs)
		{
			return;
		}

		/**
		 * Tells whether a left click on a hit takes a creature out of the list it is in, so the rows below move up
		 * into its place.
		 *
		 * @param hit the hit
		 * @return true when a double-click must not press the hit a second time
		 */
		default boolean movesCreature(Hit hit)
		{
			return false;
		}

		/**
		 * Takes the keys away from the page's text box, which keeps its text.
		 *
		 * @param nowMs the time in milliseconds
		 */
		default void blur(long nowMs)
		{
			return;
		}
	}

	/**
	 * Creates the shell, closed.
	 *
	 * @param host the settings and footer actions
	 */
	WindowShell(Host host)
	{
		this.host = host;
	}

	/** @return the style the window paints with this frame, as the host's settings give it */
	WindowTheme theme()
	{
		return host.theme();
	}

	/**
	 * Sets the page actions.
	 *
	 * @param actions what the pages do
	 */
	void pages(PageActions actions)
	{
		pages = actions == null ? PageActions.NONE : actions;
	}

	/**
	 * Hands over a new snapshot to paint from. The game thread builds one when the panel's state changes and calls
	 * this. Tasks that were already done when the save was read, or that a daily reset took back, are not news, so
	 * they never count as completed since the player last looked.
	 *
	 * @param next the snapshot
	 */
	void publish(WindowSnapshot next)
	{
		seenDoneTasks = snapshot.loaded() ? Math.min(seenDoneTasks, next.doneTasks()) : next.doneTasks();
		snapshot = next;
	}

	/** @return the snapshot the next paint reads */
	WindowSnapshot snapshot()
	{
		return snapshot;
	}

	/** @return whether the party is pinned to the game screen */
	boolean partyPinned()
	{
		return host.partyPinned();
	}

	/** Pins the party to the game screen, or unpins it. */
	void togglePartyPin()
	{
		host.togglePartyPin();
	}

	/** @return whether the window is open and takes input; a window fading out is not */
	boolean isOpen()
	{
		return open;
	}

	/** @return whether the window is still painted, which includes the fade out */
	boolean isVisible()
	{
		return visible;
	}

	/** @return the tab shown */
	WindowTab tab()
	{
		return tab;
	}

	/** @return the change log page while it is open, else null */
	ChangelogPage changelogPage()
	{
		return changelog;
	}

	/** @return the intro while it is on screen, else null */
	IntroPage introPage()
	{
		return introShown ? intro : null;
	}

	/**
	 * Shows the intro over the page. The first run goes on at the line it was left on. A replay always starts from its
	 * first line, so it shows the settings as they are now (#604). A new intro is also started when none is held, or
	 * the held one is a replay.
	 *
	 * @param replay whether this is a replay
	 * @param cast who plays it
	 * @param nowMs the time in milliseconds
	 */
	void openIntro(boolean replay, IntroPage.Cast cast, long nowMs)
	{
		if (!open)
			return;

		if (intro == null || replay || intro.flow().replay())
		{
			IntroFlow flow = cast.start(replay, nowMs);
			intro = flow == null ? null : new IntroPage(flow, cast);
			if (flow != null)
				flow.hold(nowMs + host.motion().fadeMs(IntroStage.ENTER_MS));
		}

		introShown = intro != null;
		changelog = null;
		focus.highlightKey(null);
	}

	/** @return whether an intro is held, on screen or left for later */
	boolean holdsIntro()
	{
		return intro != null;
	}

	/** Forgets the intro, so the next one starts from its first line: for logout and a reset. */
	void forgetIntro()
	{
		intro = null;
		introShown = false;
	}

	/** @return the key focus and the shared highlight */
	WindowFocus focus()
	{
		return focus;
	}

	/** @return the table of running animations */
	Animations animations()
	{
		return animations;
	}

	/** @return the hits as laid out by the last paint, in paint order, at their final places */
	List<Hit> hits()
	{
		return hits;
	}

	/** @return the text typed into a text box when the window last closed with one open, empty for none */
	String draft()
	{
		return draft;
	}

	/**
	 * Takes the draft for a new text box, and forgets it so the next one starts clean.
	 *
	 * @param subject what the new box is about, see {@link TextBox#subject()}
	 * @return the draft when it was typed about the same thing, else an empty text
	 */
	String takeDraft(String subject)
	{
		String kept = draftSubject.equals(subject) ? draft : "";
		draft = "";
		draftSubject = "";
		return kept;
	}

	/**
	 * Opens the window with key focus, on the tab it was last on. The plugin checks {@link WindowRules#mayOpen}
	 * first.
	 *
	 * @param nowMs the time in milliseconds
	 */
	void open(long nowMs)
	{
		if (open)
			return;

		boolean resumes = visible && phase == ShellMotion.Phase.CLOSE && shellMs > 0 && host.motion().moves();
		open = true;
		visible = true;
		phaseMs = resumes ? nowMs - ShellMotion.resumeMs(ShellMotion.Phase.OPEN, builtAt(nowMs), shellMs) : nowMs;
		phase = ShellMotion.Phase.OPEN;
		tabMs = resumes ? nowMs - WindowTimes.TAB : nowMs;
		pageFades = resumes;
		closedBuilt = 1.0;
		dropLeaving();
		focus.focus(true);
		if (tab.gated() && !snapshot.storageEnabled())
			tab = WindowTab.PARTY;

		focus.highlightKey(tab.hitId());
		seenDoneTasks = snapshot.doneTasks();
		if (resumes)
			return;

		shellReveal.renew();
		handedTo = null;
		pages.opened(nowMs);
	}

	/** Has another page, or a page opened from the one that was there, drawn by another hand. */
	private void handPage()
	{
		Object page = Arrays.asList(tab, changelog, introShown, pages.level());
		if (page.equals(handedTo))
			return;

		handedTo = page;
		pageHand = Hand.next();
	}

	/** @return what picks the patterns the window and its pages are cut in */
	ShardPicker patterns()
	{
		return picker;
	}

	/** @return the pattern the window opened in */
	ShardPattern windowPattern()
	{
		return shellReveal.pattern();
	}

	/** @return how the window is drawn in Sketch since it opened */
	SketchMix windowMix()
	{
		return shellReveal.mix();
	}

	/** @return how the page of the last tab switch is drawn in Sketch */
	SketchMix pageMix()
	{
		return pageReveal.mix();
	}

	/** @return the pattern of the last tab switch, for the page that came and the one that made way */
	ShardPattern pagePattern()
	{
		return pageReveal.pattern();
	}

	/**
	 * Shows a tab, as a click on its header does. A greyed tab cannot be shown.
	 *
	 * @param next the tab
	 * @param nowMs the time in milliseconds
	 */
	void showTab(WindowTab next, long nowMs)
	{
		if (!open || next.gated() && !snapshot.storageEnabled())
			return;

		selectTab(next, nowMs);
		focus.highlightKey(tab.hitId());
	}

	/**
	 * Closes the window. A menu is closed and a dialog is shut without calling back; the text in its box is kept as
	 * the draft.
	 *
	 * @param nowMs the time in milliseconds
	 * @param how how it closes: by the player, or by combat or a battle, which is a quick fade
	 */
	void close(long nowMs, ShellMotion.Phase how)
	{
		if (!open)
			return;

		double built = shellMs > 0 && host.motion().moves() ? builtAt(nowMs) : 1.0;
		open = false;
		phase = how;
		phaseMs = built < 1.0 && how == ShellMotion.Phase.CLOSE
			? nowMs - ShellMotion.resumeMs(how, built, shellMs) : nowMs;
		closedBuilt = how == ShellMotion.Phase.COMBAT_CLOSE ? built : 1.0;
		menu.close();
		if (modalOpen())
		{
			draft = field == null ? "" : field.text();
			draftSubject = field == null ? "" : field.subject();
			modal.close();
		}

		modal = null;
		field = null;
		changelog = null;
		introShown = false;
		tooltip.clear();
		pressedId = null;
		focus.focus(false);
		focus.hover(null);
		animations.clear();
		pages.closed();
	}

	/**
	 * Opens the right-click menu of a row.
	 *
	 * @param items the items, Summary first
	 * @param x where to open it, in window pixels
	 * @param y where to open it, in window pixels
	 * @param keyboard whether a key asked, so the first enabled item is highlighted
	 * @param nowMs the time in milliseconds
	 */
	void openMenu(List<ContextMenu.Item> items, int x, int y, boolean keyboard, long nowMs)
	{
		if (!open || style == null)
			return;

		FontMetrics fm = metrics(ContextMenu.font(style));
		menu.open(items, x, y, layout.window, style, fm, keyboard, nowMs);
	}

	/**
	 * Opens a dialog over the window, such as the Rename box or the Release confirmation.
	 *
	 * @param dialog the dialog
	 * @param box its text box, or null when it has none; its text is kept as the draft if the window closes
	 * @param nowMs the time in milliseconds
	 */
	void openModal(Modal dialog, TextBox box, long nowMs)
	{
		if (!open)
			return;

		menu.close();
		modal = dialog;
		field = box;
		dialog.open(nowMs);
	}

	/** @return which part of the window has the keys, ignoring whether the window has focus */
	WindowKeyRules.KeyMode keyMode()
	{
		if (!open)
			return WindowKeyRules.KeyMode.NONE;

		if (modalOpen())
		{
			if (field == null)
				return WindowKeyRules.KeyMode.MODAL;

			return field.focused() ? WindowKeyRules.KeyMode.FIELD : WindowKeyRules.KeyMode.NONE;
		}

		if (menu.isOpen())
			return WindowKeyRules.KeyMode.MENU;

		return !covered() && pages.fieldFocused() ? WindowKeyRules.KeyMode.FIELD
			: WindowKeyRules.KeyMode.WINDOW;
	}

	/**
	 * Builds the view the UI thread reads.
	 *
	 * @param bounds where the window is on the canvas
	 * @return the view
	 */
	WindowView view(Rectangle bounds)
	{
		return new WindowView(open, bounds, hits, keyMode(), focus.focused());
	}

	/**
	 * @return what waits for the player, the most pressing first; nothing is waiting while the window is open
	 */
	List<JarNews> news()
	{
		return open ? Collections.emptyList() : snapshot.news(seenDoneTasks);
	}

	/** @return whether something waits for the player, which the toggle shows as a pulsing dot */
	boolean waiting()
	{
		return !news().isEmpty();
	}

	/**
	 * Handles a key going down. The key listener has already decided the window takes it.
	 *
	 * @param keyCode the key, as {@link KeyEvent#getKeyCode}
	 * @param modifiers the modifiers, as {@link KeyEvent#getModifiersEx}
	 * @param nowMs the time in milliseconds
	 */
	void onKey(int keyCode, int modifiers, long nowMs)
	{
		inputs++;
		if (!open)
			return;

		if (modalOpen())
		{
			modal.onKeyPressed(keyCode, modifiers, nowMs);
			return;
		}

		if (menu.isOpen())
		{
			menu.onKeyPressed(keyCode);
			return;
		}

		if (introShown ? introKey(keyCode, nowMs) : pages.key(keyCode, modifiers, nowMs))
			return;

		switch (keyCode)
		{
			case KeyEvent.VK_LEFT:
				stepTab(-1, nowMs);
				break;
			case KeyEvent.VK_RIGHT:
				stepTab(1, nowMs);
				break;
			case KeyEvent.VK_UP:
				focus.move(-1);
				break;
			case KeyEvent.VK_DOWN:
				focus.move(1);
				break;
			case KeyEvent.VK_ENTER:
			case KeyEvent.VK_SPACE:
				activate(nowMs);
				break;
			case KeyEvent.VK_ESCAPE:
				back(true, nowMs);
				break;
			case KeyEvent.VK_BACK_SPACE:
				back(false, nowMs);
				break;
			default:
				break;
		}
	}

	/**
	 * Space and Enter move the intro on and Backspace goes back, unless one of its buttons has the highlight. Left and
	 * Right move the highlight between the cards, so they never change the tab under the intro (#585).
	 */
	private boolean introKey(int keyCode, long nowMs)
	{
		if (keyCode == KeyEvent.VK_LEFT || keyCode == KeyEvent.VK_RIGHT)
		{
			focus.move(keyCode == KeyEvent.VK_LEFT ? -1 : 1);
			return true;
		}

		if (keyCode == KeyEvent.VK_BACK_SPACE)
		{
			intro.back(nowMs);
			return true;
		}

		if (keyCode != KeyEvent.VK_ENTER && keyCode != KeyEvent.VK_SPACE)
			return false;

		Hit highlighted = focus.keyboardLed() ? focus.highlighted() : null;
		if (highlighted != null && !IntroPage.ID_NEXT.equals(highlighted.id()))
			return false;

		after(intro.key(nowMs, host.motion()), nowMs);
		return true;
	}

	/** Leaves the intro once it is over; the first time through, the window closes so the follower is seen. */
	private void after(IntroFlow.Step step, long nowMs)
	{
		if (step != IntroFlow.Step.END)
			return;

		boolean replay = intro.flow().replay();
		forgetIntro();
		if (!replay)
			close(nowMs, ShellMotion.Phase.CLOSE);
	}

	/** @return whether a shell-level page lies over the tab's own page */
	private boolean covered()
	{
		return changelog != null || introShown;
	}

	/**
	 * Handles a character typed into a text box.
	 *
	 * @param c the character
	 * @param modifiers the modifiers
	 * @param nowMs the time in milliseconds
	 */
	void onTyped(char c, int modifiers, long nowMs)
	{
		inputs++;
		if (open && modalOpen())
			modal.onKeyTyped(c, modifiers, nowMs);
		else if (open && !menu.isOpen() && !covered())
			pages.typed(c, modifiers, nowMs);
	}

	/** Where the pointer was last seen over the window, or null once it left. */
	private Point pointer;

	/**
	 * The pointer moved over the window.
	 *
	 * @param x the pointer's x in window pixels
	 * @param y the pointer's y in window pixels
	 * @param nowMs the time in milliseconds
	 */
	void onMoved(int x, int y, long nowMs)
	{
		pointer = new Point(x, y);
		if (!open)
			return;

		if (modalOpen())
		{
			tooltip.clear();
			modal.onMouseMoved(x, y);
			return;
		}

		if (menu.onMouseMoved(x, y))
		{
			tooltip.clear();
			return;
		}

		Hit hit = hitAt(x, y);
		focus.hover(hit);
		if (hit == null)
			tooltip.clear();
		else
			tooltip.hover(hit.id(), hit.tip(), x, y, nowMs);
	}

	/** The pointer left the window, so nothing it was over is hovered any more. */
	void onLeft()
	{
		pointer = null;
		tooltip.clear();
		if (!open)
			return;

		if (modalOpen())
			modal.onMouseMoved(-1, -1);

		if (!focus.keyboardLed())
			focus.hover(null);
	}

	/**
	 * A mouse button went down inside the window. A click inside gives the window key focus. Only the left button
	 * starts a page's scroll or drag (#599).
	 *
	 * @param x the pointer's x in window pixels
	 * @param y the pointer's y in window pixels
	 * @param button the button, as {@link MouseEvent#getButton}
	 * @param modifiers the modifiers
	 * @param nowMs the time in milliseconds
	 */
	void onPressed(int x, int y, int button, int modifiers, long nowMs)
	{
		inputs++;
		if (!open)
			return;

		focus.focus(true);
		tooltip.clear();
		lockedId = null;
		if (modalOpen())
		{
			if (field != null && !field.focused())
				field.focus(true, nowMs);

			modal.onMousePressed(x, y, button, modifiers, nowMs);
			return;
		}

		if (menu.isOpen())
		{
			menu.onMousePressed(x, y, button);
			return;
		}

		WindowLayout.ResizeZone zone = button == MouseEvent.BUTTON1 ? layout.resizeZoneAt(x, y)
			: WindowLayout.ResizeZone.NONE;
		if (zone != WindowLayout.ResizeZone.NONE)
		{
			resizing = zone;
			pressedId = null;
			return;
		}

		boolean left = button == MouseEvent.BUTTON1;
		if (left && (changelog != null ? changelog.pressed(x, y) : !introShown && pages.pointerPressed(x, y)))
		{
			pressedId = null;
			return;
		}

		Hit hit = hitAt(x, y);
		pressedId = hit != null && hit.enabled() ? hit.id() : null;
		lockedId = hit != null && !hit.enabled() ? hit.id() : null;
	}

	/** Alt and a right click on the window asks for it to go back to its normal size and place. */
	void onResetRequested()
	{
		host.resetWindow();
	}

	/**
	 * A button that went down inside the window came up. A left click on a hit presses it; a right click on a row
	 * opens its menu; a click on a disabled tab shakes it and says why.
	 *
	 * @param x the pointer's x in window pixels
	 * @param y the pointer's y in window pixels
	 * @param button the button
	 * @param nowMs the time in milliseconds
	 */
	void onReleased(int x, int y, int button, long nowMs)
	{
		inputs++;
		String down = pressedId;
		String locked = lockedId;
		pressedId = null;
		lockedId = null;
		if (resizing != WindowLayout.ResizeZone.NONE)
		{
			resizing = WindowLayout.ResizeZone.NONE;
			return;
		}

		if (!open)
			return;

		if (modalOpen())
		{
			modal.onMouseReleased(x, y);
			return;
		}

		if (button == MouseEvent.BUTTON1 && (changelog != null ? changelog.released(x, y, host::openLink)
			: !introShown && pages.pointerReleased(x, y)))
			return;

		Hit hit = hitAt(x, y);
		if (hit == null)
			return;

		if (!hit.enabled())
		{
			if (hit.id().equals(locked))
				lockedClick(hit, nowMs);

			return;
		}

		if (!hit.id().equals(down))
			return;

		if (button == MouseEvent.BUTTON1)
			click(hit, x, y, nowMs);
		else if (button == MouseEvent.BUTTON3 && hit.kind() == Hit.Kind.ROW)
			pages.menu(hit, x, y, false);
	}

	/**
	 * The pointer moved with a button down that went down inside the window.
	 *
	 * @param x the pointer's x in window pixels
	 * @param y the pointer's y in window pixels
	 */
	void onDragged(int x, int y)
	{
		inputs++;
		if (!open)
			return;

		if (resizing != WindowLayout.ResizeZone.NONE)
		{
			resizeTo(x, y);
			return;
		}

		if (modalOpen())
			modal.onMouseDragged(x);
		else if (!menu.isOpen() && changelog != null)
			changelog.dragged(x, y);
		else if (!menu.isOpen() && !introShown)
			pages.pointerDragged(x, y);
	}

	private void resizeTo(int x, int y)
	{
		int byHeight = (int) Math.round(y * (double) WindowFit.DESIGN_W / WindowFit.DESIGN_H);
		switch (resizing)
		{
			case RIGHT:
				host.resizeWindow(x);
				break;
			case BOTTOM:
				host.resizeWindow(byHeight);
				break;
			default:
				host.resizeWindow(Math.max(x, byHeight));
				break;
		}
	}

	/**
	 * The wheel turned over the window.
	 *
	 * @param x the pointer's x in window pixels
	 * @param y the pointer's y in window pixels
	 * @param rotation the wheel's clicks
	 */
	void onWheel(int x, int y, int rotation)
	{
		inputs++;
		if (open && !modalOpen() && !menu.isOpen() && changelog != null)
			changelog.wheel(x, y, rotation);
		else if (open && !modalOpen() && !menu.isOpen() && !introShown)
			pages.wheel(x, y, rotation);
	}

	/**
	 * Takes the keyboard away from the window, as a click in the world, chat typing or leaving the game does. A text
	 * box keeps its text.
	 *
	 * @param nowMs the time in milliseconds
	 */
	void focusLost(long nowMs)
	{
		focus.focus(false);
		if (field != null)
			field.focus(false, nowMs);

		pages.blur(nowMs);
	}

	/**
	 * Paints the window. Nothing is painted, and false is returned, when it is closed and has finished fading out.
	 *
	 * @param g the graphics, with (0, 0) at the window's top-left corner
	 * @param width the window width in pixels
	 * @param height the window height in pixels
	 * @param nowMs the time in milliseconds
	 * @return whether anything was painted
	 */
	boolean paint(Graphics2D g, int width, int height, long nowMs)
	{
		if (!visible)
			return false;

		PaperPrints.frame();
		try
		{
			return paintOpen(g, width, height, nowMs);
		}
		finally
		{
			PaperPrints.frameDone();
		}
	}

	private boolean paintOpen(Graphics2D g, int width, int height, long nowMs)
	{
		MotionMode mode = host.motion();
		long buildMs = host.animation().buildMs(width, height, width / (double) WindowFit.DESIGN_W);
		ShellMotion.Frame frame = ShellMotion.built(mode, phase, nowMs - phaseMs, buildMs);
		double builtNow = Math.min(frame.built, closedBuilt);
		shellMs = buildMs;
		shellBuilding = builtNow < 1.0;
		if (!open && frame.done)
		{
			visible = false;
			layers.clear();
			PaperPrints.clear();
			return false;
		}

		if (introShown && intro.gone(nowMs))
			after(IntroFlow.Step.END, nowMs);

		layout = introShown ? WindowLayout.bare(width, height) : WindowLayout.of(width, height);
		WindowTheme preview = introShown ? intro.preview() : null;
		style = WindowStyle.of(preview != null ? preview : host.theme(),
			preview != null ? preview.animation() : host.animation(), layout.scale)
			.drawnBy(shellReveal.hand());
		WindowSnapshot shown = snapshot;
		if (tab.gated() && !shown.storageEnabled())
			selectTab(WindowTab.PARTY, nowMs);

		if (open)
			seenDoneTasks = shown.doneTasks();

		handPage();
		pages.frame(style, mode, nowMs);
		publishHits(shown);
		RenderingHints savedHints = g.getRenderingHints();
		Stroke savedStroke = g.getStroke();
		Color savedColor = g.getColor();
		Font savedFont = g.getFont();
		WindowStyle.prepare(g);
		AffineTransform savedTransform = g.getTransform();
		Composite savedComposite = g.getComposite();
		g.translate(width / 2.0, height / 2.0);
		g.scale(frame.scale, frame.scale);
		g.translate(-width / 2.0, -height / 2.0);
		g.setComposite(AlphaComposite.SrcOver.derive((float) Math.max(0.0, Math.min(1.0, frame.alpha))));
		WindowStyle plain = style;
		try
		{
			int pad = style.bodyPad();
			Point2D opener = host.opener();
			boolean washed = style.washFor(g, "window", rect(layout.window)) != null;
			Rectangle2D area = new Rectangle2D.Double(-pad, -pad, width + 2.0 * pad, height + 2.0 * pad);
			BiConsumer<Graphics2D, WindowStyle> painter = (layer, st) ->
			{
				style = st;
				paintFrame(layer, shown, mode, nowMs);
				Rectangle canvas = layout.window;
				menu.paint(layer, style, canvas, mode, nowMs);
				if (modal != null)
					modal.paint(layer, style, canvas, mode, nowMs);

				tooltip.paint(layer, style, canvas, nowMs);
			};
			if (shellBuilding)
				shellReveal.paint(g, style, area, opener != null ? opener : new Point2D.Double(0, 0), builtNow,
					content(shown, phaseMs, washed, nowMs), painter);
			else
				shellReveal.whole(g, style, area, resting(frame, shown, washed, nowMs), painter);
		}
		finally
		{
			style = plain;
			g.setTransform(savedTransform);
			g.setComposite(savedComposite);
			g.setRenderingHints(savedHints);
			g.setStroke(savedStroke);
			g.setColor(savedColor);
			g.setFont(savedFont);
		}

		animations.prune(nowMs);
		return true;
	}

	/**
	 * Opens, paints and closes the window once where nobody sees it. The first paint of a session loads the window's
	 * classes and draws its shadows, which takes long enough to freeze the game for a moment; doing it before the
	 * player opens the window leaves that click smooth. The Bag, the slowest page to paint the first time, is painted
	 * too. Nothing happens while the window is on screen.
	 *
	 * @param width the window width in pixels
	 * @param height the window height in pixels
	 * @param nowMs the time in milliseconds
	 */
	void rehearse(int width, int height, long nowMs)
	{
		if (visible || width <= 0 || height <= 0)
			return;

		int seen = seenDoneTasks;
		WindowTab before = tab;
		BufferedImage unseen = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB_PRE);
		Graphics2D g = unseen.createGraphics();
		try
		{
			open(nowMs - REHEARSED_MS / 2);
			paint(g, width, height, nowMs);
			phaseMs = nowMs - REHEARSED_MS;
			tabMs = phaseMs;
			paint(g, width, height, nowMs);
			tab = WindowTab.BAG;
			paint(g, width, height, nowMs);
		}
		finally
		{
			g.dispose();
			tab = before;
			close(nowMs, ShellMotion.Phase.CLOSE);
			visible = false;
			layers.clear();
			PaperPrints.clear();
			seenDoneTasks = seen;
		}
	}

	/**
	 * Tells what a part that builds up shows now from what it showed on the frame before, so that its picture is
	 * painted again only when that changed.
	 *
	 * @param shown the snapshot being painted
	 * @param sinceMs when the part started to build
	 * @param washed whether the scene behind the glass has arrived
	 * @param nowMs the time in milliseconds
	 * @return what is shown, or null while something on it moves all the time: the intro, a menu or a dialog
	 */
	private Object content(WindowSnapshot shown, long sinceMs, boolean washed, long nowMs)
	{
		if (introShown || menu.isOpen() || modal != null)
			return null;

		return Arrays.asList(shown, style.theme(), style.animation(), tab, changelog, phase, sinceMs,
			nowMs - sinceMs >= SETTLE_MS, washed, focus.highlight(), focus.focused(), pressedId, inputs, pageHand);
	}

	/**
	 * Has the window at rest shown from a picture of itself, which is painted again when something in it changes and
	 * otherwise every {@link #KEEP_MS}, so moving creatures and clocks go on. Painting all of it on every frame took
	 * a good part of the time the game has for one.
	 */
	void keepPictures()
	{
		keeps = true;
	}

	/**
	 * Tells what the window at rest shows, so that its picture serves until that changes.
	 *
	 * @param frame how the shell looks now
	 * @param shown the snapshot being painted
	 * @param washed whether the scene behind the glass has arrived
	 * @param nowMs the time in milliseconds
	 * @return what is shown, or null while the window moves: it or its page is coming or going, the intro is on, or
	 *     the player has just done something in it
	 */
	private Object resting(ShellMotion.Frame frame, WindowSnapshot shown, boolean washed, long nowMs)
	{
		String lit = focus.highlight();
		if (inputs != liveInputs)
			liveUntilMs = nowMs + LIVE_MS;
		else if (!Objects.equals(lit, liveHighlight))
			liveUntilMs = Math.max(liveUntilMs, nowMs + LIT_LIVE_MS);

		liveInputs = inputs;
		liveHighlight = lit;
		boolean moves = !open || !frame.done || introShown || leaving != null || !pageWhole(nowMs)
			|| resizing != WindowLayout.ResizeZone.NONE || nowMs < liveUntilMs;
		if (!keeps || moves)
			return null;

		return Arrays.asList(shown, style.theme(), style.animation(), tab, changelog, modal, menu.isOpen(), washed, lit,
			focus.focused(), phaseMs, pageHand, nowMs / KEEP_MS);
	}

	/** Gives how far the window is built up at a moment, from 0 to 1. */
	private double builtAt(long nowMs)
	{
		return Math.min(ShellMotion.built(host.motion(), phase, nowMs - phaseMs, shellMs).built, closedBuilt);
	}

	private void paintFrame(Graphics2D g, WindowSnapshot shown, MotionMode mode, long nowMs)
	{
		WindowLayout lay = layout;
		WindowStyle st = style;
		int pad = st.bodyPad();
		BufferedImage wash = st.washFor(g, "window", rect(lay.window));
		st.washUnder(g, lay.window, wash);
		boolean bare = introShown;
		String key = (bare ? "frame:bare" : "frame") + (st.hand().inkOnly ? ":ink" : "");
		layers.draw(g, -pad, -pad, key, lay.window.width + 2 * pad, lay.window.height + 2 * pad, lay.scale,
			st.theme(), st.theme().paper() ? st.hand().seed : wash != null ? 1 : 0, layer ->
			{
				WindowStyle.prepare(layer);
				layer.translate(pad, pad);
				st.windowStill(layer, lay.window, wash != null);
				if (bare)
					return;

				Shape saved = layer.getClip();
				layer.clip(st.outline(WindowStyle.Kind.FRAME, rect(lay.window)));
				st.header(layer, rect(lay.header));
				layer.setClip(saved);
				st.rim(layer, rect(lay.window));
			});
		if (!bare)
			paintTabs(g, shown, mode, nowMs);

		paintPage(g, shown, mode, nowMs);
		style.grip(g, rect(layout.grip), resizing != WindowLayout.ResizeZone.NONE ? 1.0 : 0.0);
	}

	private void paintTabs(Graphics2D g, WindowSnapshot shown, MotionMode mode, long nowMs)
	{
		WindowTab[] all = WindowTab.values();
		for (int i = 0; i < all.length; i++)
		{
			WindowTab t = all[i];
			boolean disabled = t.gated() && !shown.storageEnabled();
			double shake = t.hitId().equals(shakeId)
				? ShellMotion.shake(mode, nowMs - shakeMs, style.px(WindowTimes.SHAKE_UNITS)) : 0.0;
			Rectangle2D box = rect(layout.tabs[i]);
			box.setRect(box.getX() + shake, box.getY(), box.getWidth(), box.getHeight());
			style.hand().from(shake, 0);
			style.tab(g, box, t.label(), t == tab, disabled, hoverOf(t.hitId(), mode, nowMs));
			ringIf(g, t.hitId(), style.outline(WindowStyle.Kind.TAB, box));
		}

		style.hand().from(0, 0);

		Rectangle active = layout.tabs[tab.ordinal()];
		double barX = animations.value(TAB_BAR, nowMs, active.x);
		int barH = Math.max(2, style.px(3));
		int barW = active.width - (int) Math.min(style.metrics().tabSlant, active.width / 2.0);
		style.fillAccent(g, style.slant(new Rectangle2D.Double(Math.round(barX), active.y + active.height + barH / 2,
			barW, barH), style.metrics().tabSlant * (double) barH / active.height));
		Rectangle2D close = rect(layout.close);
		style.closeButton(g, close, hoverOf(ID_CLOSE, mode, nowMs), pressOf(ID_CLOSE, mode, nowMs));
		ringIf(g, ID_CLOSE, style.outline(WindowStyle.Kind.BUTTON, close));
	}

	private void paintPage(Graphics2D g, WindowSnapshot shown, MotionMode mode, long nowMs)
	{
		Rectangle body = layout.body;
		boolean builds = style.animation().builds() && mode.moves();
		if (builds && !shellBuilding && !pageFades)
		{
			if (introShown || changelog != null)
				dropLeaving();

			long buildMs = pageBuildMs();
			long lagMs = leaving != null ? Math.round(PAGE_LAG * buildMs) : 0;
			double built = Math.max(0.0, Math.min(1.0, (double) (nowMs - tabMs - lagMs) / buildMs));
			Rectangle from = introShown || changelog != null ? null : layout.tabs[tab.ordinal()];
			Point2D source = from == null ? new Point2D.Double(body.getCenterX(), body.y)
				: new Point2D.Double(from.getCenterX(), from.getMaxY());
			if (built >= 1.0)
			{
				dropLeaving();
			}
			else if (leaving != null)
			{
				double gone = (nowMs - tabMs) / (LEAVE_SHARE * buildMs);
				paintLeaving(g, shown, mode, nowMs, source, UiReveal.HEAD_START + (1.0 - UiReveal.HEAD_START) * gone);
			}

			WindowStyle plain = style;
			Object content = content(shown, tabMs, false, nowMs);
			pageReveal.paint(g, style, rect(body), source, built, content, (layer, st) ->
			{
				style = st;
				paintPageNow(layer, tab, shown, mode, nowMs, 0, pageHand);
			});
			style = plain;
			return;
		}

		dropLeaving();
		long fadeMs = builds && !pageFades ? 0 : mode.fadeMs(WindowTimes.TAB);
		long early = pageFades ? FADE_HEAD_START : 0;
		double t = fadeMs <= 0 ? 1.0 : Math.max(0.0, Math.min(1.0, (double) (nowMs - tabMs + early) / fadeMs));
		double eased = Easing.OUT_CUBIC.apply(t);
		int lift = mode.moves() && !builds ? (int) Math.round(style.px(WindowTimes.PAGE_MOVE_UNITS) * (1.0 - eased))
			: 0;
		Composite saved = g.getComposite();
		float own = ((AlphaComposite) saved).getAlpha();
		g.setComposite(AlphaComposite.SrcOver.derive((float) (own * eased)));
		paintPageNow(g, tab, shown, mode, nowMs, lift, pageHand);
		g.setComposite(saved);
	}

	/**
	 * Paints what is left of the old page after a tab switch, clearing from the clicked tab outward ahead of the new
	 * page. The old page is painted once, on the first frame after the switch, and only its picture is shown from then
	 * on.
	 */
	private void paintLeaving(Graphics2D g, WindowSnapshot shown, MotionMode mode, long nowMs, Point2D source,
		double gone)
	{
		Rectangle2D body = rect(layout.body);
		if (!leavingHeld)
		{
			WindowTab old = leaving;
			WindowStyle plain = style;
			leavingReveal.hold(g, style, body, (layer, st) ->
			{
				style = st;
				paintPageNow(layer, old, shown, mode, nowMs, 0, leavingHand);
			});
			style = plain;
			leavingHeld = true;
		}

		leavingReveal.clear(g, body, source, gone);
	}

	private void dropLeaving()
	{
		if (leaving == null)
			return;

		leaving = null;
		leavingHeld = false;
		leavingReveal.release();
	}

	private long pageBuildMs()
	{
		return Math.max(WindowTimes.TAB, style.animation()
			.buildMs(layout.body.width, layout.body.height, layout.scale));
	}

	/**
	 * Tells whether the page on screen is there in full: it is not building up with the window or by itself, no old
	 * page is still clearing, and its fade is over.
	 */
	private boolean pageWhole(long nowMs)
	{
		if (shellBuilding || leaving != null)
			return false;

		return nowMs - tabMs >= (pageFades ? WindowTimes.TAB - FADE_HEAD_START : pageBuildMs());
	}

	private void paintPageNow(Graphics2D g, WindowTab page, WindowSnapshot shown, MotionMode mode, long nowMs,
		int lift, Hand hand)
	{
		Rectangle body = layout.body;
		WindowStyle st = style.drawnBy(hand);
		AffineTransform savedTransform = g.getTransform();
		g.translate(0, lift);
		String highlight = focus.highlight();
		if (!Objects.equals(highlight, litId))
		{
			litId = highlight;
			litMs = nowMs;
		}

		PageContext ctx = new PageContext(st, mode, nowMs, shown, body, highlight, focus.focused(), pressedId)
			.pointer(pointer)
			.highlightedAt(litMs)
			.keyed(focus.keyboardLed())
			.eased(eases);
		if (changelog != null)
		{
			changelog.paint(g, ctx);
		}
		else if (introShown)
		{
			intro.paint(g, ctx, pages.textSink(), pages.portraits());
		}
		else if (!pages.paint(g, page, ctx))
		{
			g.setTransform(savedTransform);
			layers.draw(g, body.x, body.y + lift, "page:" + page.name(), body.width, body.height, layout.scale,
				st.theme(), shown.version() ^ hand.seed, layer -> paintPlaceholder(layer, st, page, shown,
					body.width, body.height));
		}

		g.setTransform(savedTransform);
	}

	private static void paintPlaceholder(Graphics2D g, WindowStyle st, WindowTab page, WindowSnapshot shown, int w,
		int h)
	{
		WindowStyle.prepare(g);
		st.panel(g, new Rectangle2D.Double(0, 0, w, h));
		int pad = st.metrics().pad;
		Font title = st.font(WindowFonts.Face.BOLD, WindowFonts.TITLE_UNITS);
		FontMetrics tm = g.getFontMetrics(title);
		int y = pad;
		st.text(g, page.label(), pad, y + tm.getAscent(), title, ThemeColor.TEXT);
		y += tm.getHeight() + pad;
		Font regular = st.font(WindowFonts.Face.REGULAR, WindowFonts.BODY_UNITS);
		FontMetrics rm = g.getFontMetrics(regular);
		String text = page.placeholder() + "\n" + info(page, shown) + "\n" + PREVIEW_NOTE;
		int room = Math.max(rm.getHeight(), w - 2 * pad);
		TextLayout.plain(text, rm, room, 0).paint(g, st, pad, y, ThemeColor.SUBTEXT);
	}

	private static String info(WindowTab page, WindowSnapshot shown)
	{
		switch (page)
		{
			case PARTY:
				return "On your team now: " + shown.teamSize() + " of 6.";
			case STORAGE:
				return "In storage now: " + shown.storedCount() + ".";
			case TASKS:
				return "Tasks done today: " + shown.doneTasks() + ".";
			default:
				return "";
		}
	}

	private void publishHits(WindowSnapshot shown)
	{
		List<Hit> list = new ArrayList<>();
		WindowTab[] all = WindowTab.values();
		for (int i = 0; i < all.length && !introShown; i++)
		{
			boolean enabled = !all[i].gated() || shown.storageEnabled();
			list.add(new Hit(all[i].hitId(), Hit.Kind.TAB, layout.tabs[i], i, enabled,
				enabled ? "" : TeamSwapRule.REFUSAL));
		}

		if (!introShown)
			list.add(new Hit(ID_CLOSE, Hit.Kind.BUTTON, layout.close, CLOSE_ORDER, true, "Close the window (Esc)"));

		if (changelog != null)
			list.addAll(changelog.hits(style, layout.body));
		else if (introShown)
			list.addAll(intro.hits(style, layout.body, shown.state()));
		else
			list.addAll(pages.hits(tab, layout.body));

		hits = Collections.unmodifiableList(list);
		focus.setHits(hits);
	}

	private double hoverOf(String id, MotionMode mode, long nowMs)
	{
		return eases.hover(id, id.equals(focus.highlight()), mode, nowMs);
	}

	private double pressOf(String id, MotionMode mode, long nowMs)
	{
		return eases.press(id, id.equals(pressedId), mode, nowMs);
	}

	private void ringIf(Graphics2D g, String id, Shape shape)
	{
		if (focus.focused() && id.equals(focus.highlight()))
			style.focusRing(g, shape);
	}

	private void stepTab(int delta, long nowMs)
	{
		WindowTab[] all = WindowTab.values();
		boolean[] enabled = new boolean[all.length];
		for (int i = 0; i < all.length; i++)
			enabled[i] = !all[i].gated() || snapshot.storageEnabled();

		int to = WindowFocus.nextTab(enabled, tab.ordinal(), delta);
		selectTab(all[to], nowMs);
		focus.highlightKey(tab.hitId());
	}

	private void selectTab(WindowTab next, long nowMs)
	{
		boolean covered = changelog != null || introShown;
		changelog = null;
		introShown = false;
		if (next == tab)
			return;

		MotionMode mode = host.motion();
		if (layout != null)
		{
			double from = layout.tabs[tab.ordinal()].x;
			double to = layout.tabs[next.ordinal()].x;
			long ms = mode.moveMs(WindowTimes.TAB);
			if (ms > 0)
				animations.start(TAB_BAR, Tween.of(from, to, nowMs, ms, Easing.OUT_CUBIC), false);
		}

		boolean shards = layout != null && host.animation().builds() && mode.moves();
		boolean whole = shards && pageWhole(nowMs);
		boolean folds = open && !covered && whole;
		pageFades = shards && !whole;
		dropLeaving();
		if (folds)
			leaving = tab;

		leavingHand = pageHand;

		tab = next;
		tabMs = nowMs;
		pageReveal.renew();
		leavingReveal.cutIn(pageReveal.pattern());
	}

	private void activate(long nowMs)
	{
		Hit hit = focus.highlighted();
		switch (focus.activate())
		{
			case PRESS:
				perform(hit, nowMs);
				break;
			case MENU:
				Rectangle b = hit.bounds();
				pages.menu(hit, b.x + b.width / 2, b.y + b.height / 2, true);
				break;
			default:
				break;
		}
	}

	private void back(boolean closes, long nowMs)
	{
		int depth = pages.depth() + (covered() ? 1 : 0);
		switch (WindowFocus.back(menu.isOpen(), depth, closes))
		{
			case MENU:
				menu.close();
				break;
			case PAGE:
				if (covered())
				{
					changelog = null;
					introShown = false;
				}
				else
				{
					pages.back();
				}

				break;
			case CLOSE:
				close(nowMs, ShellMotion.Phase.CLOSE);
				break;
			default:
				break;
		}
	}

	/**
	 * Presses a hit that was left clicked. The second click of a double-click is dropped where it would move a
	 * creature: the first has just opened a stored creature's Summary, and its To team button may now be under the
	 * pointer (#598).
	 */
	private void click(Hit hit, int x, int y, long nowMs)
	{
		boolean again = clickedAt != null && nowMs - clickedMs < DOUBLE_CLICK_MS
			&& clickedAt.distance(x, y) <= DOUBLE_CLICK_PX;
		if (again && pages.movesCreature(hit))
			return;

		clickedAt = new Point(x, y);
		clickedMs = nowMs;
		perform(hit, nowMs);
	}

	private void perform(Hit hit, long nowMs)
	{
		WindowTab chosen = WindowTab.fromHitId(hit.id());
		if (chosen != null)
		{
			selectTab(chosen, nowMs);
			if (chosen == WindowTab.PARTY && pages.depth() > 0)
				pages.back();

			return;
		}

		if (introShown && intro.owns(hit.id()))
		{
			after(intro.press(hit.id(), snapshot.state(), nowMs, host.motion()), nowMs);
			return;
		}

		switch (hit.id())
		{
			case ID_CLOSE:
				close(nowMs, ShellMotion.Phase.CLOSE);
				break;
			case ChangelogPage.ID_BACK:
				changelog = null;
				break;
			case IntroPage.ID_LEAVE:
				introShown = false;
				break;
			default:
				pages.press(hit);
				break;
		}
	}

	/** Opens the change log over the page and marks this version as seen. */
	void openChangelog()
	{
		host.whatsNewSeen();
		introShown = false;
		changelog = new ChangelogPage(Changelog.load());
	}

	/** @return the Feedback menu's items: Report a bug and Request a feature */
	List<ContextMenu.Item> feedbackItems()
	{
		return FeedbackLinks.menu(host::openLink, Changelog.load().currentVersion());
	}

	/** @return whether this version's change log has not been seen yet */
	boolean whatsNew()
	{
		return host.whatsNew();
	}

	private void lockedClick(Hit hit, long nowMs)
	{
		WindowTab locked = WindowTab.fromHitId(hit.id());
		if (locked == null || !locked.gated())
			return;

		shakeId = hit.id();
		shakeMs = nowMs;
		host.notice(NoticeMessage.STORAGE_LOCKED);
	}

	private Hit hitAt(int x, int y)
	{
		for (int i = hits.size() - 1; i >= 0; i--)
			if (hits.get(i).contains(x, y))
				return hits.get(i);

		return null;
	}

	private boolean modalOpen()
	{
		if (modal != null && !modal.isOpen())
		{
			modal = null;
			field = null;
		}

		return modal != null;
	}

	private static Rectangle2D rect(Rectangle r)
	{
		return new Rectangle2D.Double(r.x, r.y, r.width, r.height);
	}

	private static FontMetrics metrics(Font font)
	{
		Graphics2D g = new BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB).createGraphics();
		try
		{
			return g.getFontMetrics(font);
		}
		finally
		{
			g.dispose();
		}
	}
}
