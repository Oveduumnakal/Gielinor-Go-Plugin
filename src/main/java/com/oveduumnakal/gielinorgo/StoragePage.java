/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import java.awt.BasicStroke;
import java.awt.Composite;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.Shape;
import java.awt.event.KeyEvent;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.TreeSet;

/**
 * The Storage page: the stored creatures that pass the filters, in the chosen order, shown in the view the View
 * button picks: a list with a row for every creature, a Box grid of portraits, or a list grouped under species
 * headings. A Select button turns the rows or cells into tick boxes, with a Tick all shown button and a Release
 * selected button for the ticked ones. A click on a creature, or Enter, opens its Summary; a right click opens its
 * menu. The Sort, Filter and View buttons and the filter chips come from {@link StorageControls}; the arranged list
 * comes from {@link StorageView}; the grid from {@link StorageGrid}; the groups from {@link StorageGroups}. A row
 * keeps its real place in storage whatever its position on screen, so ids, ticks and picks never change. The page
 * only lays out, paints and declares hits; what a click does lives in
 * {@link StoragePageFlow}. Holds no RuneLite types.
 */
final class StoragePage
{
	/** The id of the Select (or Done) button. */
	static final String ID_SELECT = "storage:select";

	/** The id of the Release selected button. */
	static final String ID_RELEASE = "storage:release";

	/** The id of the Sort button. */
	static final String ID_SORT = "storage:sort";

	/** The id of the Filter button. */
	static final String ID_FILTER = "storage:filter";

	/** The id of the View button, which switches between List, Box and By species. */
	static final String ID_VIEW = "storage:view";

	/** The id of the Tick all shown button. */
	static final String ID_TICK_ALL = "storage:tickall";

	/** The id of the Clear chip, which removes every filter. */
	static final String ID_CLEAR = "storage:clear";

	/** The start of the id of a filter chip's label; its place in the query follows. */
	static final String CHIP_PREFIX = "storage:chip:";

	/** The start of the id of a filter chip's cross; its place in the query follows. */
	static final String CHIPX_PREFIX = "storage:chipx:";

	/** The start of the id of a stored creature's row or cell; its place in storage follows. */
	static final String ROW_PREFIX = "storage:row:";

	/** The start of the id of a species heading; its place in the grouped list follows. */
	static final String GROUP_PREFIX = "storage:group:";

	/** The start of the id of an empty Box cell; its place in the grid follows. */
	static final String SLOT_PREFIX = "storage:slot:";

	/** The text shown while nothing is stored. */
	static final String EMPTY_TEXT = "Storage is empty. Creatures go here when your team is full.";

	/** The text shown while filters hide every stored creature. */
	static final String NO_MATCH_TEXT = "No stored creature matches. Clear the filters to see them all.";

	/** The hint over the list while rows are clicked to move. */
	static final String HINT = "Click a creature to see its Summary. Right-click for more.";

	/** The hint over the list while rows are ticked. */
	static final String SELECT_HINT = "Tick the creatures to release, then press Release selected.";

	/** What the Box says when a drag is refused because a sort or filter is on. */
	static final String REFUSE_SORT = "Clear the sort and filter to rearrange";

	/** What the Box says when a drag is refused because Select mode is on. */
	static final String REFUSE_SELECT = "Press Done to rearrange";

	/** What the Box says while the keys carry a creature; the name goes in. */
	static final String CARRY_HINT = "Carrying %s: arrows pick a place, Enter puts it there, Esc cancels.";

	private static final double ROW_UNITS = StorageGroups.ROW_UNITS;
	private static final double AUTO_SCROLL_EDGE_UNITS = 16;
	private static final double AUTO_SCROLL_UNITS = 4;
	private static final String FILTER_TIP = "Show only some creatures. Click a filter chip to show or hide it.";
	private static final String VIEW_TIP = "Change how creatures are shown: List, Box or By species.";
	private static final String SORT_TIP = "Sort the list. Box order keeps the order the creatures were stored in.";
	private static final int NOT_ON_TEAM = -1;

	private final PageText.Sink sink;
	private final PortraitCache pictures;
	private BiomeStills scenery;
	private final ScrollList list = new ScrollList();
	private final TreeSet<Integer> ticked = new TreeSet<>();
	private boolean selecting;
	private StorageMode mode = StorageMode.LIST;
	private StorageMode laidOut = StorageMode.LIST;
	private StorageGroups groups = StorageGroups.of(new ArrayList<>());
	private List<StorageView.Entry> grouped;
	private StorageGrid grid;
	private Rectangle card = new Rectangle();
	private int cells;
	private StorageDrag drag = new StorageDrag(4);
	private int dragThreshold = 4;
	private String refused;
	private int carrying = NOT_ON_TEAM;
	private int[] move;
	private CreatureView carried;
	private CreatureView grabbed;
	private List<CreatureView> shown;
	private StorageQuery query = StorageQuery.NONE;
	private List<StorageView.Entry> entries = new ArrayList<>();
	private List<CreatureView> source;
	private StorageQuery arranged;
	private StorageControls.Layout controls;
	private Font chipFont;
	private FontMetrics chipMetrics;
	private Rectangle panel = new Rectangle();

	/**
	 * Creates the page.
	 *
	 * @param pictures where creature pictures are
	 * @param sink hears what text is drawn, for tests
	 */
	StoragePage(PortraitCache pictures, PageText.Sink sink)
	{
		this.pictures = pictures;
		this.sink = sink;
	}

	/**
	 * Puts each stored creature's home biome behind its portrait.
	 *
	 * @param stills the pictures, or null for plain portraits
	 */
	void scenery(BiomeStills stills)
	{
		this.scenery = stills;
	}

	/** @return the creature list, whose offset and bar the tests drive */
	ScrollList list()
	{
		return list;
	}

	/** @return whether the rows are tick boxes */
	boolean selecting()
	{
		return selecting;
	}

	/** @return the sort and filters; they outlive the window closing, so they last until RuneLite restarts */
	StorageQuery query()
	{
		return query;
	}

	/** @return the view the page shows the creatures in */
	StorageMode mode()
	{
		return mode;
	}

	/**
	 * Switches the view. The list goes back to the top; the ticks and the query stay.
	 *
	 * @param next the view to show
	 */
	void setMode(StorageMode next)
	{
		mode = next;
		list.setOffset(0);
		carrying = NOT_ON_TEAM;
		refused = null;
		drag.cancel();
	}

	/** @return the places in storage of the creatures shown, in display order */
	int[] shownPlaces()
	{
		return StorageView.places(entries);
	}

	/**
	 * @return the creatures shown, in the order the current view shows them and Up and Down visit them: the arranged
	 *         list, or in the By species view each species group in turn
	 */
	List<StorageView.Entry> displayEntries()
	{
		if (mode != StorageMode.SPECIES)
			return Collections.unmodifiableList(entries);

		List<StorageView.Entry> shownList = new ArrayList<>();
		for (StorageGroups.Item item : groups.items())
		{
			if (!item.heading())
				shownList.add(item.entry());
		}

		return shownList;
	}

	/** @return the Sort button's box, for opening its menu below it */
	Rectangle sortBounds()
	{
		return controls == null ? new Rectangle() : controls.sort();
	}

	/** @return the Filter button's box, for opening its menu below it */
	Rectangle filterBounds()
	{
		return controls == null ? new Rectangle() : controls.filter();
	}

	/** @return the ticked places in storage, lowest first */
	TreeSet<Integer> ticked()
	{
		return ticked;
	}

	/**
	 * Turns Select mode on or off. Either way the ticks are cleared.
	 *
	 * @param on whether the rows become tick boxes
	 */
	void select(boolean on)
	{
		selecting = on;
		ticked.clear();
		carrying = NOT_ON_TEAM;
		refused = null;
	}

	/**
	 * Ticks or unticks a place. A locked creature cannot be ticked.
	 *
	 * @param place the place in storage
	 */
	void toggle(int place)
	{
		if (!ticked.remove(place) && !locked(place))
			ticked.add(place);
	}

	/**
	 * Ticks every creature that is shown now, which a filter may have cut down. Locked creatures are skipped.
	 */
	void tickAllShown()
	{
		for (StorageView.Entry entry : entries)
		{
			if (!entry.view().locked())
				ticked.add(entry.place());
		}
	}

	private boolean locked(int place)
	{
		return source != null && place >= 0 && place < source.size() && source.get(place).locked();
	}

	private List<Integer> tickable(StorageGroups.Item heading)
	{
		List<Integer> places = new ArrayList<>(heading.places());
		places.removeIf(this::locked);
		return places;
	}

	/**
	 * Sets the sort and filters, scrolls back to the top and drops the ticks of creatures that are no longer shown.
	 *
	 * @param next the new query
	 * @param storage the stored creatures now
	 */
	void setQuery(StorageQuery next, List<CreatureView> storage)
	{
		query = next;
		list.setOffset(0);
		carrying = NOT_ON_TEAM;
		refused = null;
		arrange(storage);
	}

	/** Forgets Select mode and the ticks, as when the window closes. The sort and filters stay. */
	void reset()
	{
		selecting = false;
		ticked.clear();
		shown = null;
		source = null;
		carrying = NOT_ON_TEAM;
		refused = null;
		move = null;
		drag.cancel();
	}

	/**
	 * @return whether dragging a cell rearranges storage: only in the Box, outside Select mode, with the creatures in
	 *         box order and no filter, so a cell's slot is the creature's real place
	 */
	boolean arrangeAllowed()
	{
		return mode == StorageMode.BOX && !selecting && query.sort() == StorageQuery.Sort.BOX_ORDER
			&& !query.active();
	}

	/** @return the words for why a drag does not rearrange now, or for what a drag does when it does */
	String dragHint()
	{
		if (arrangeAllowed())
			return "Drag to rearrange.";

		return selecting ? REFUSE_SELECT + "." : REFUSE_SORT + ".";
	}

	/** @return the place of the creature being carried by the keys, or -1 */
	int carrying()
	{
		return carrying;
	}

	/**
	 * Starts carrying a creature, so the arrow keys pick its new place and Enter puts it there.
	 *
	 * @param place the creature's place in storage
	 * @param view the creature as it was listed there
	 */
	void carry(int place, CreatureView view)
	{
		carrying = place;
		carried = view;
	}

	/** @return the creature the keys are carrying, as it was when picked up; meaningful while carrying */
	CreatureView carried()
	{
		return carried;
	}

	/** @return the creature the last drag took, as it was when the button went down */
	CreatureView movedView()
	{
		return grabbed;
	}

	/** Stops carrying; the creature stays where it is. */
	void stopCarrying()
	{
		carrying = NOT_ON_TEAM;
	}

	/**
	 * @return the move the last drop asked for as {@code {from, onto}} places, where onto is -1 for an empty cell
	 *         (put last), or null when there is none; asking clears it
	 */
	int[] takeMove()
	{
		int[] taken = move;
		move = null;
		return taken;
	}

	/**
	 * @param id a hit's id
	 * @return the place in the query a filter chip's label id names, or -1
	 */
	static int chip(String id)
	{
		return indexAfter(id, CHIP_PREFIX);
	}

	/**
	 * @param id a hit's id
	 * @return the place in the query a filter chip's cross id names, or -1
	 */
	static int chipRemove(String id)
	{
		return indexAfter(id, CHIPX_PREFIX);
	}

	private static int indexAfter(String id, String prefix)
	{
		if (id == null || !id.startsWith(prefix))
			return NOT_ON_TEAM;

		try
		{
			return Integer.parseInt(id.substring(prefix.length()));
		}
		catch (NumberFormatException e)
		{
			return NOT_ON_TEAM;
		}
	}

	/**
	 * @param id a hit's id
	 * @return the place in storage a row's id names, or -1 when it is not a row's id
	 */
	static int place(String id)
	{
		return indexAfter(id, ROW_PREFIX);
	}

	/**
	 * @param id a hit's id
	 * @return the place in the grouped list a species heading's id names, or -1
	 */
	static int group(String id)
	{
		return indexAfter(id, GROUP_PREFIX);
	}

	/**
	 * Ticks every creature of a species, or unticks them when they are all ticked already.
	 *
	 * @param index the heading's place in the grouped list
	 */
	void toggleGroup(int index)
	{
		List<StorageGroups.Item> items = groups.items();
		if (index < 0 || index >= items.size() || !items.get(index).heading())
			return;

		List<Integer> places = tickable(items.get(index));
		if (ticked.containsAll(places))
			ticked.removeAll(places);
		else
			ticked.addAll(places);
	}

	/**
	 * @param place a place in storage
	 * @return the id of that row's hit
	 */
	static String rowId(int place)
	{
		return ROW_PREFIX + place;
	}

	/**
	 * Works out where everything sits and drops ticks whose creature changed. Call it each frame before painting and
	 * before the hits are asked for.
	 *
	 * @param body the page area
	 * @param style the style
	 * @param storage the stored creatures
	 */
	void layout(Rectangle body, WindowStyle style, List<CreatureView> storage)
	{
		if (!storage.equals(shown))
		{
			ticked.retainAll(StorageTicks.kept(shown, storage, ticked));
			shown = storage;
		}

		if (source != storage || arranged != query)
			arrange(storage);

		WindowStyle.Metrics m = style.metrics();
		panel = new Rectangle(body);
		controls = StorageControls.layout(body, style, chipMetrics(style), selecting, true, query);
		int top = controls.listTop();
		Rectangle viewport = new Rectangle(body.x + m.pad / 2, top, body.width - m.pad,
			Math.max(0, body.y + body.height - top - m.pad / 2));
		if (mode != laidOut)
		{
			laidOut = mode;
			list.setOffset(0);
		}

		card = new Rectangle();
		int threshold = StorageDrag.threshold(style);
		if (threshold != dragThreshold && !drag.pressed())
		{
			drag = new StorageDrag(threshold);
			dragThreshold = threshold;
		}

		if (mode == StorageMode.BOX)
			layoutBox(viewport, style);
		else if (mode == StorageMode.SPECIES)
			layoutGroups(viewport, style);
		else
			layoutList(viewport, style);
	}

	private void layoutList(Rectangle viewport, WindowStyle style)
	{
		list.setRowDragScrolls(true);
		list.layout(viewport, style.px(ROW_UNITS), entries.size(), style);
	}

	private void layoutGroups(Rectangle viewport, WindowStyle style)
	{
		if (grouped != entries)
		{
			groups = StorageGroups.of(entries);
			grouped = entries;
		}

		list.setRowDragScrolls(true);
		list.layoutRows(viewport, groups.heights(style), style);
	}

	private void layoutBox(Rectangle viewport, WindowStyle style)
	{
		grid = new StorageGrid(style);
		cells = StorageGrid.cells(entries.size());
		int width = Math.min(viewport.width, grid.areaWidth());
		Rectangle area = new Rectangle(viewport.x, viewport.y, width, viewport.height);
		card = grid.detail(viewport, style.metrics().pad);
		list.setRowDragScrolls(false);
		list.layout(area, grid.stride(), StorageGrid.rows(cells), style);
		if (drag.dragging() && arrangeAllowed())
		{
			int near = style.px(AUTO_SCROLL_EDGE_UNITS);
			if (drag.pointerY() < viewport.y + near)
				list.scrollBy(-style.px(AUTO_SCROLL_UNITS));
			else if (drag.pointerY() > viewport.y + viewport.height - near)
				list.scrollBy(style.px(AUTO_SCROLL_UNITS));
		}
	}

	private FontMetrics chipMetrics(WindowStyle style)
	{
		Font font = style.font(WindowFonts.Face.BOLD, WindowFonts.BODY_UNITS);
		if (chipMetrics == null || !font.equals(chipFont))
		{
			chipMetrics = WindowPages.metrics(font);
			chipFont = font;
		}

		return chipMetrics;
	}

	private void arrange(List<CreatureView> storage)
	{
		entries = StorageView.arrange(storage, query);
		source = storage;
		arranged = query;
		List<Integer> places = new ArrayList<>();
		for (int place : StorageView.places(entries))
			places.add(place);

		ticked.retainAll(places);
	}

	/**
	 * Lists the page's hits: the buttons and chips, then every row in view.
	 *
	 * @param firstOrder the focus order of the first hit
	 * @return the hits
	 */
	List<Hit> hits(int firstOrder)
	{
		int order = firstOrder;
		List<Hit> hits = new ArrayList<>();
		String selectTip = selecting ? "Stop selecting and go back to moving creatures"
			: "Tick several creatures to release them together";
		hits.add(new Hit(ID_SELECT, Hit.Kind.BUTTON, controls.select(), order++, true, selectTip));
		hits.add(new Hit(ID_FILTER, Hit.Kind.BUTTON, controls.filter(), order++, true, FILTER_TIP));
		hits.add(new Hit(ID_SORT, Hit.Kind.BUTTON, controls.sort(), order++, true, sortTip()));
		hits.add(new Hit(ID_VIEW, Hit.Kind.BUTTON, controls.view(), order++, true, viewTip()));
		if (selecting)
		{
			String tickTip = entries.isEmpty() ? "No creature is shown to tick"
				: "Tick every creature you can see. Creatures a filter hides stay unticked.";
			hits.add(new Hit(ID_TICK_ALL, Hit.Kind.BUTTON, controls.tickAll(), order++, !entries.isEmpty(), tickTip));
			String releaseTip = ticked.isEmpty() ? "Tick the creatures to release first"
				: "Release the ticked creatures. You are asked first.";
			hits.add(new Hit(ID_RELEASE, Hit.Kind.BUTTON, controls.release(), order++, !ticked.isEmpty(),
				releaseTip));
		}

		for (StorageControls.Chip chip : controls.chips())
		{
			List<StorageQuery.Criterion> criteria = query.criteria();
			boolean hidden = criteria.get(chip.index()).hidden();
			String tip = hidden ? "Hiding creatures that match. Click to show only them."
				: "Showing only creatures that match. Click to hide them instead.";
			hits.add(new Hit(CHIP_PREFIX + chip.index(), Hit.Kind.BUTTON, chip.label(), order++, true, tip));
			hits.add(new Hit(CHIPX_PREFIX + chip.index(), Hit.Kind.BUTTON, chip.remove(), order++, true,
				"Remove this filter"));
		}

		if (!controls.clear().isEmpty())
			hits.add(new Hit(ID_CLEAR, Hit.Kind.BUTTON, controls.clear(), order++, true, "Remove every filter"));

		if (mode == StorageMode.BOX)
			return boxHits(hits, order);

		if (mode == StorageMode.SPECIES)
			return groupHits(hits, order);

		for (int i = list.firstVisible(); i <= list.lastVisible() && i < entries.size(); i++)
		{
			Rectangle box = list.rowBounds(i);
			StorageView.Entry entry = entries.get(i);
			if (box != null)
				hits.add(new Hit(rowId(entry.place()), Hit.Kind.ROW, box, order++, true,
					tooltip(entry.view(), selecting)));
		}

		return hits;
	}

	private List<Hit> groupHits(List<Hit> hits, int firstOrder)
	{
		int order = firstOrder;
		List<StorageGroups.Item> items = groups.items();
		for (int i = list.firstVisible(); i <= list.lastVisible() && i < items.size(); i++)
		{
			Rectangle box = list.rowBounds(i);
			if (box == null)
				continue;

			StorageGroups.Item item = items.get(i);
			if (!item.heading())
			{
				StorageView.Entry entry = item.entry();
				hits.add(new Hit(rowId(entry.place()), Hit.Kind.ROW, box, order++, true,
					tooltip(entry.view(), selecting)));
			}
			else if (selecting)
			{
				hits.add(new Hit(GROUP_PREFIX + i, Hit.Kind.BUTTON, box, order++, true, headingTip(item, true)));
			}
			else
			{
				hits.add(new Hit(GROUP_PREFIX + i, Hit.Kind.AREA, box, -1, true, headingTip(item, false)));
			}
		}

		return hits;
	}

	private List<Hit> boxHits(List<Hit> hits, int firstOrder)
	{
		int order = firstOrder;
		Rectangle seen = list.viewport();
		seen.width = list.contentWidth();
		int last = Math.min(StorageGrid.rows(cells) - 1, list.lastVisible());
		for (int row = list.firstVisible(); row <= last; row++)
		{
			for (int column = 0; column < StorageGrid.COLUMNS; column++)
			{
				int slot = row * StorageGrid.COLUMNS + column;
				if (slot >= cells)
					break;

				Rectangle box = cellBox(slot).intersection(seen);
				if (box.isEmpty())
					continue;

				if (slot < entries.size())
				{
					StorageView.Entry entry = entries.get(slot);
					hits.add(new Hit(rowId(entry.place()), Hit.Kind.ROW, box, order++, true,
						tooltip(entry.view(), selecting)));
				}
				else
				{
					hits.add(new Hit(SLOT_PREFIX + slot, Hit.Kind.AREA, box, -1, true, ""));
				}
			}
		}

		return hits;
	}

	/**
	 * @param slot a cell's place in the Box grid
	 * @return where the cell is on screen now, which may reach past the list's edges
	 */
	private Rectangle cellBox(int slot)
	{
		Rectangle in = grid.cell(slot);
		Rectangle view = list.viewport();
		return new Rectangle(view.x + in.x, view.y - list.offset() + in.y, in.width, in.height);
	}

	private String viewTip()
	{
		return VIEW_TIP + "\nNow: " + mode.label() + ".";
	}

	private static String headingTip(StorageGroups.Item item, boolean selecting)
	{
		String line = item.species() + ": " + item.count() + " stored, best Lv " + item.bestLevel();
		return selecting ? line + "\nClick to tick or untick all of them" : line;
	}

	private String sortTip()
	{
		StorageQuery.Sort sort = query.sort();
		String words = sort.directionWords(query.descending());
		return SORT_TIP + (words.isEmpty() ? "" : "\nNow: " + sort.label() + ", " + words + ".");
	}

	/**
	 * @param selecting whether Select mode is on
	 * @return what a left click on a stored creature does, for its tooltip and the Box view's card
	 */
	static String clickLine(boolean selecting)
	{
		return selecting ? "Click to tick" : "Click to see its Summary";
	}

	/**
	 * @param selecting whether Select mode is on
	 * @param view the creature, or null for none
	 * @return the click line for that creature: a locked one cannot be ticked
	 */
	static String clickLine(boolean selecting, CreatureView view)
	{
		return selecting && view != null && view.locked() ? "Locked: cannot be ticked" : clickLine(selecting);
	}

	/**
	 * Words a stored creature's tooltip.
	 *
	 * @param view the creature
	 * @param selecting whether Select mode is on, where a click ticks the creature
	 * @return the lines
	 */
	static String tooltip(CreatureView view, boolean selecting)
	{
		RowModel row = RowModel.of(view, NOT_ON_TEAM);
		StringBuilder text = new StringBuilder(row.name());
		if (row.nicknamed())
			text.append(" (")
				.append(row.species())
				.append(')');

		text.append('\n')
			.append(view.type().label())
			.append(" - ")
			.append(view.rarity().label());
		if (view.gilded())
			text.append(" - Gilded");

		text.append('\n').append(view.rating().label()).append(" · ").append(view.temperamentLabel())
			.append(": ").append(view.temperamentEffect());
		text.append('\n').append(view.rollsLine());
		if (view.fainted())
			text.append("\nFainted. A Revive draught revives it anywhere");

		text.append('\n').append(clickLine(selecting, view));
		if (view.locked())
		{
			text.append("\nLocked: it cannot be released or traded");
			return text.append("\nRight-click to rename or unlock").toString();
		}

		text.append("\nReleasing pays ")
			.append(ReleaseRules.xp(view))
			.append(" XP to your lead");
		return text.append("\nRight-click to rename or release").toString();
	}

	/**
	 * Paints the page.
	 *
	 * @param g the graphics, with (0, 0) at the window's corner
	 * @param ctx what the frame needs
	 * @param storage the stored creatures
	 */
	void paint(Graphics2D g, PageContext ctx, List<CreatureView> storage)
	{
		WindowStyle st = ctx.style;
		PageText text = new PageText(st, sink);
		Font regular = st.font(WindowFonts.Face.REGULAR, WindowFonts.BODY_UNITS);
		Font small = st.font(WindowFonts.Face.SMALL, WindowFonts.SMALL_UNITS);
		st.panel(g, rect(panel));
		int total = storage.size();
		String title = query.active() ? "Showing " + entries.size() + " of " + total
			: "Stored  " + total + " / " + SaveData.STORAGE_SIZE;
		text.draw(g, title, controls.heading(), regular, ThemeColor.TEXT, PageText.Align.LEFT);
		st.button(g, rect(controls.select()), selecting ? "Done" : "Select", false, false, ctx.buttonHover(ID_SELECT),
			ctx.buttonPress(ID_SELECT));
		st.button(g, rect(controls.filter()), query.active() ? "Filter (" + query.criteria().size() + ")" : "Filter",
			query.active(), false, ctx.buttonHover(ID_FILTER), ctx.buttonPress(ID_FILTER));
		st.button(g, rect(controls.sort()), "Sort: " + query.sort().label(), false, false, ctx.buttonHover(ID_SORT),
			ctx.buttonPress(ID_SORT));
		st.button(g, rect(controls.view()), mode.label(), false, false, ctx.buttonHover(ID_VIEW),
			ctx.buttonPress(ID_VIEW));
		if (selecting)
			paintSelectButtons(g, ctx);

		boolean chips = query.active() && refused == null;
		if (chips)
			paintChips(g, ctx, text, small);

		if (storage.isEmpty())
		{
			text.drawWrapped(g, EMPTY_TEXT, list.viewport(), small, ThemeColor.SUBTEXT);
			return;
		}

		if (!chips)
			text.draw(g, stripText(storage), controls.strip(), small, ThemeColor.SUBTEXT, PageText.Align.LEFT);

		if (entries.isEmpty())
		{
			text.drawWrapped(g, NO_MATCH_TEXT, list.viewport(), small, ThemeColor.SUBTEXT);
			return;
		}

		if (mode == StorageMode.BOX)
			paintBox(g, ctx, text);
		else if (mode == StorageMode.SPECIES)
			list.paint(g, st, (gr, index, box) -> groupRow(gr, ctx, text, index, box, small));
		else
			list.paint(g, st, (gr, index, box) -> row(gr, ctx, text, entries.get(index).view(),
				entries.get(index).place(), box, small));
	}

	/**
	 * Paints the two buttons of Select mode. They share one font, picked for the most creatures that can be ticked,
	 * so it does not change while ticking.
	 */
	private void paintSelectButtons(Graphics2D g, PageContext ctx)
	{
		WindowStyle st = ctx.style;
		WindowFonts.Face face = st.buttonFace(g, controls.release().width, releaseLabel(SaveData.STORAGE_SIZE));
		String tickAll = "Tick all shown";
		st.button(g, rect(controls.tickAll()), tickAll, tickAll, face, false, entries.isEmpty(),
			ctx.buttonHover(ID_TICK_ALL), ctx.buttonPress(ID_TICK_ALL), WindowDepth.Pane.NONE);
		String release = releaseLabel(ticked.size());
		st.button(g, rect(controls.release()), release, release, face, true, ticked.isEmpty(),
			ctx.buttonHover(ID_RELEASE), ctx.buttonPress(ID_RELEASE), WindowDepth.Pane.NONE);
	}

	/**
	 * @param count how many creatures are ticked
	 * @return the words of the Release selected button
	 */
	static String releaseLabel(int count)
	{
		return "Release selected (" + count + ")";
	}

	private void groupRow(Graphics2D g, PageContext ctx, PageText text, int index, Rectangle box, Font small)
	{
		StorageGroups.Item item = groups.items().get(index);
		if (!item.heading())
		{
			StorageView.Entry entry = item.entry();
			row(g, ctx, text, entry.view(), entry.place(), box, small);
			return;
		}

		WindowStyle st = ctx.style;
		WindowStyle.Metrics m = st.metrics();
		String id = GROUP_PREFIX + index;
		int gap = Math.max(2, m.pad / 3);
		Rectangle inner = new Rectangle(box.x + m.pad / 2, box.y + gap / 2, box.width - m.pad, box.height - gap);
		Shape shape = st.outline(WindowStyle.Kind.PANEL, rect(inner));
		st.card(g, shape);
		if (selecting)
			st.shade(g, shape, ctx.hoverOf(id), ctx.pressOf(id));

		g.setColor(PortraitFrame.rarity(item.rarity()));
		Shape savedClip = g.getClip();
		g.clip(shape);
		g.fillRect(inner.x, inner.y, Math.max(2, st.px(PortraitFrame.STRIPE_UNITS)), inner.height);
		g.setClip(savedClip);
		int x = inner.x + st.px(PortraitFrame.STRIPE_UNITS) + m.pad;
		if (selecting)
		{
			int side = Math.max(8, inner.height / 2);
			List<Integer> open = tickable(item);
			boolean all = !open.isEmpty() && ticked.containsAll(open);
			tickBox(g, st, new Rectangle(x, inner.y + (inner.height - side) / 2, side, side), all);
			x += side + m.pad;
		}

		String count = "x" + item.count() + " · best Lv " + item.bestLevel();
		int right = inner.x + inner.width - m.pad;
		int countW = Math.min((right - x) / 2, g.getFontMetrics(small).stringWidth(count) + m.pad);
		Rectangle nameBox = new Rectangle(x, inner.y, Math.max(0, right - x - countW - m.pad / 2), inner.height);
		Rectangle countBox = new Rectangle(right - countW, inner.y, countW, inner.height);
		if (list.viewport().contains(nameBox))
			text.drawName(g, item.species(), nameBox, ThemeColor.TEXT);

		if (list.viewport().contains(countBox))
			text.draw(g, count, countBox, small, ThemeColor.SUBTEXT, PageText.Align.RIGHT);
	}

	private void paintBox(Graphics2D g, PageContext ctx, PageText text)
	{
		WindowStyle st = ctx.style;
		Rectangle clip = list.viewport();
		clip.width = list.contentWidth();
		boolean dragging = drag.dragging() && arrangeAllowed();
		int over = dragging ? cellAt(drag.pointerX(), drag.pointerY()) : NOT_ON_TEAM;
		list.paint(g, st, (gr, row, box) ->
		{
			for (int column = 0; column < StorageGrid.COLUMNS; column++)
			{
				int slot = row * StorageGrid.COLUMNS + column;
				if (slot >= cells)
					break;

				Rectangle at = cellBox(slot);
				if (slot >= entries.size())
				{
					StorageBoxPainter.empty(gr, st, at, dragging && slot == over);
					continue;
				}

				StorageView.Entry entry = entries.get(slot);
				String id = rowId(entry.place());
				boolean lifted = dragging && slot == drag.from() || entry.place() == carrying;
				StorageBoxPainter.Look look = new StorageBoxPainter.Look(selecting, ticked.contains(entry.place()),
					lifted, dragging && slot == over && slot != drag.from(), ctx.hoverOf(id), ctx.pressOf(id));
				StorageBoxPainter.cell(gr, ctx, pictures, behind(entry.view()), text, entry.view(), at, clip, look);
			}
		});
		if (!card.isEmpty())
			StorageBoxPainter.card(g, ctx, text, card, highlighted(ctx), clickLine(selecting, highlighted(ctx)),
				dragHint());

		if (dragging && drag.from() < entries.size())
			StorageBoxPainter.ghost(g, ctx, pictures, behind(entries.get(drag.from()).view()),
				entries.get(drag.from()).view(), grid.cellSize(),
				drag.pointerX(), drag.pointerY());
	}

	private BufferedImage behind(CreatureView view)
	{
		return scenery == null ? null : scenery.of(view.name());
	}

	private CreatureView highlighted(PageContext ctx)
	{
		int place = place(ctx.highlight);
		int at = displayIndex(place);
		return at < 0 ? null : entries.get(at).view();
	}

	private String stripText(List<CreatureView> storage)
	{
		if (carrying >= 0)
			return String.format(CARRY_HINT, carried.nickname() == null ? carried.name() : carried.nickname());

		if (refused != null)
			return refused;

		return selecting ? SELECT_HINT : HINT;
	}

	private void paintChips(Graphics2D g, PageContext ctx, PageText text, Font small)
	{
		WindowStyle st = ctx.style;
		for (StorageControls.Chip chip : controls.chips())
		{
			StorageQuery.Criterion each = query.criteria().get(chip.index());
			String labelId = CHIP_PREFIX + chip.index();
			String crossId = CHIPX_PREFIX + chip.index();
			st.button(g, rect(chip.label()), each.label(), !each.hidden(), false, ctx.buttonHover(labelId),
				ctx.buttonPress(labelId));
			st.button(g, rect(chip.remove()), "x", false, false, ctx.buttonHover(crossId), ctx.buttonPress(crossId));
		}

		if (controls.moreCount() > 0 && !controls.more().isEmpty())
			text.draw(g, StorageControls.moreText(controls.moreCount()), controls.more(), small,
				ThemeColor.SUBTEXT, PageText.Align.LEFT);

		if (!controls.clear().isEmpty())
			st.button(g, rect(controls.clear()), "Clear", false, false, ctx.buttonHover(ID_CLEAR),
				ctx.buttonPress(ID_CLEAR));
	}

	private void row(Graphics2D g, PageContext ctx, PageText text, CreatureView view, int place, Rectangle box,
		Font small)
	{
		WindowStyle st = ctx.style;
		WindowStyle.Metrics m = st.metrics();
		RowModel model = RowModel.of(view, NOT_ON_TEAM);
		String id = rowId(place);
		int gap = Math.max(2, m.pad / 3);
		Rectangle inner = new Rectangle(box.x + m.pad / 2, box.y + gap / 2, box.width - m.pad, box.height - gap);
		if (selecting && ticked.contains(place))
			st.plate(g, rect(inner), false, ctx.hoverOf(id), ctx.pressOf(id));
		else
			st.row(g, rect(inner), false, ctx.hoverOf(id), ctx.pressOf(id));

		int x = inner.x + m.slant;
		int right = inner.x + inner.width - m.slant;
		int face = inner.height - m.pad;
		if (selecting)
		{
			int side = Math.max(8, face / 2);
			if (!view.locked())
				tickBox(g, st, new Rectangle(x, inner.y + (inner.height - side) / 2, side, side),
					ticked.contains(place));

			x += side + m.pad;
		}

		Rectangle portrait = new Rectangle(x, inner.y + (inner.height - face) / 2, face, face);
		Composite solid = PageContext.fade(g, model.dim());
		PortraitFrame.paintOver(g, st, pictures, model, rect(portrait), st.pictureSkew(), 0, ctx.now, ctx.mode,
			behind(view));
		g.setComposite(solid);
		x += face + m.pad;
		Font regular = st.font(WindowFonts.Face.REGULAR, WindowFonts.BODY_UNITS);
		int nameH = g.getFontMetrics(regular).getHeight();
		int infoH = g.getFontMetrics(small).getHeight();
		int barH = Math.max(2, m.bar / 2);
		int top = inner.y + Math.max(0, (inner.height - nameH - infoH - barH - m.pad / 4) / 2);
		String level = model.levelText();
		int levelW = Math.min((right - x) / 3, g.getFontMetrics(small).stringWidth(level) + m.pad);
		int lockSide = view.locked() ? Math.max(8, g.getFontMetrics(small).getAscent()) : 0;
		int lockRoom = view.locked() ? lockSide + m.pad / 2 : 0;
		Rectangle nameBox = new Rectangle(x, top, Math.max(0, right - x - levelW - m.pad / 2 - lockRoom), nameH);
		Rectangle levelBox = new Rectangle(right - levelW, top, levelW, nameH);
		Rectangle info = new Rectangle(x, top + nameH, Math.max(0, right - x), infoH);
		ThemeColor ink = WindowStyle.rowText(false);
		String name = (view.gilded() ? "Gilded " : "") + model.name();
		String detail = view.rarity().label() + " · " + view.type().label() + tag(model);
		if (list.viewport().contains(nameBox))
		{
			text.drawName(g, name, nameBox, ink);
			text.draw(g, level, levelBox, small, ink, PageText.Align.RIGHT);
			if (view.locked())
			{
				g.setColor(st.color(ink));
				Icons.lock(g, levelBox.x - lockRoom, top + (nameH - lockSide) / 2.0, lockSide);
			}
		}

		if (list.viewport().contains(info))
			text.draw(g, detail, info, small, ThemeColor.SUBTEXT, PageText.Align.LEFT);

		st.hpBar(g, new Rectangle2D.Double(x, top + nameH + infoH + m.pad / 4.0, right - x, barH), model.hp());
	}

	private static String tag(RowModel model)
	{
		String word = PartyPainter.tag(model);
		return word.isEmpty() ? "" : " · " + word;
	}

	/**
	 * Draws a tick box.
	 *
	 * @param g the graphics
	 * @param st the style
	 * @param box the box
	 * @param on whether it is ticked
	 */
	static void tickBox(Graphics2D g, WindowStyle st, Rectangle box, boolean on)
	{
		g.setColor(st.color(ThemeColor.HP_TRACK));
		g.fill(box);
		g.setColor(st.color(ThemeColor.PANEL_BORDER));
		g.setStroke(new BasicStroke(Math.max(1f, st.metrics().border)));
		g.draw(box);
		if (!on)
			return;

		g.setColor(st.color(ThemeColor.GOLD));
		g.setStroke(new BasicStroke(Math.max(2f, st.metrics().border + 1f)));
		g.drawLine(box.x + box.width / 5, box.y + box.height / 2, box.x + box.width * 2 / 5,
			box.y + box.height * 4 / 5);
		g.drawLine(box.x + box.width * 2 / 5, box.y + box.height * 4 / 5, box.x + box.width * 4 / 5,
			box.y + box.height / 5);
	}

	/**
	 * A navigation key was pressed while a stored creature's row or cell is highlighted: finds the one to highlight
	 * next and scrolls it into view. In the lists, Up on the first creature and Down on the last are left to the
	 * window, which moves on to the buttons or wraps. In the Box, Up and Down move a grid row and Left and Right one
	 * cell; Left in the first column and Right in the last column are left to the window, which changes tab.
	 *
	 * @param keyCode the key
	 * @param highlightedId the id of the highlighted hit, or null
	 * @return the place in storage of the creature to highlight, or -1 when the page does not use the key
	 */
	int keyTarget(int keyCode, String highlightedId)
	{
		int[] order = displayOrder();
		int at = indexOf(order, place(highlightedId));
		if (at < 0)
			return NOT_ON_TEAM;

		int to = mode == StorageMode.BOX ? boxTarget(keyCode, at, order.length) : listTarget(keyCode, at,
			order.length);
		if (to < 0)
			return NOT_ON_TEAM;

		list.ensureVisible(rowOf(order[to], to));
		return order[to];
	}

	private int listTarget(int keyCode, int at, int size)
	{
		int last = size - 1;
		int page = Math.max(1, list.viewport().height / Math.max(1, list.rowHeight()) - 1);
		int to;
		switch (keyCode)
		{
			case KeyEvent.VK_UP:
				to = at - 1;
				break;
			case KeyEvent.VK_DOWN:
				to = at + 1;
				break;
			case KeyEvent.VK_PAGE_UP:
				to = at - page;
				break;
			case KeyEvent.VK_PAGE_DOWN:
				to = at + page;
				break;
			case KeyEvent.VK_HOME:
				to = 0;
				break;
			case KeyEvent.VK_END:
				to = last;
				break;
			default:
				return NOT_ON_TEAM;
		}

		boolean step = keyCode == KeyEvent.VK_UP || keyCode == KeyEvent.VK_DOWN;
		if (step && (to < 0 || to > last))
			return NOT_ON_TEAM;

		return Math.max(0, Math.min(last, to));
	}

	private int boxTarget(int keyCode, int at, int size)
	{
		int last = size - 1;
		int columns = StorageGrid.COLUMNS;
		int page = Math.max(1, list.viewport().height / Math.max(1, list.rowHeight()) - 1) * columns;
		switch (keyCode)
		{
			case KeyEvent.VK_LEFT:
				return at % columns == 0 ? NOT_ON_TEAM : at - 1;
			case KeyEvent.VK_RIGHT:
				if (at % columns == columns - 1)
					return NOT_ON_TEAM;

				return Math.min(last, at + 1);
			case KeyEvent.VK_UP:
				return at - columns < 0 ? NOT_ON_TEAM : at - columns;
			case KeyEvent.VK_DOWN:
				if (at + columns <= last)
					return at + columns;

				return at / columns < last / columns ? last : NOT_ON_TEAM;
			case KeyEvent.VK_PAGE_UP:
				return Math.max(0, at - page);
			case KeyEvent.VK_PAGE_DOWN:
				return Math.min(last, at + page);
			case KeyEvent.VK_HOME:
				return 0;
			case KeyEvent.VK_END:
				return last;
			default:
				return NOT_ON_TEAM;
		}
	}

	/** @return the places of the creatures in the order Up and Down visit them in the current view */
	private int[] displayOrder()
	{
		return StorageView.places(displayEntries());
	}

	private int rowOf(int place, int displayAt)
	{
		if (mode == StorageMode.BOX)
			return displayAt / StorageGrid.COLUMNS;

		if (mode == StorageMode.LIST)
			return displayAt;

		List<StorageGroups.Item> items = groups.items();
		for (int i = 0; i < items.size(); i++)
		{
			if (!items.get(i).heading() && items.get(i).entry().place() == place)
				return i;
		}

		return displayAt;
	}

	private static int indexOf(int[] order, int place)
	{
		if (place < 0)
			return NOT_ON_TEAM;

		for (int i = 0; i < order.length; i++)
		{
			if (order[i] == place)
				return i;
		}

		return NOT_ON_TEAM;
	}

	private int displayIndex(int place)
	{
		return indexOf(StorageView.places(entries), place);
	}

	/**
	 * The wheel turned over the page.
	 *
	 * @param x the pointer's x in window pixels
	 * @param y the pointer's y in window pixels
	 * @param rotation the wheel's clicks
	 */
	void wheel(int x, int y, int rotation)
	{
		list.onWheel(x, y, rotation);
	}

	/**
	 * @param x the pointer's x in window pixels
	 * @param y the pointer's y in window pixels
	 * @return whether the press landed on the list's scroll bar
	 */
	boolean pressed(int x, int y)
	{
		refused = null;
		boolean onBar = list.scrollable() && list.trackBounds().contains(x, y);
		boolean took = list.onPress(x, y);
		if (mode == StorageMode.BOX)
		{
			int slot = onBar ? NOT_ON_TEAM : cellAt(x, y);
			boolean onCreature = slot >= 0 && slot < entries.size();
			grabbed = onCreature ? entries.get(slot).view() : null;
			drag.press(onCreature ? slot : NOT_ON_TEAM, x, y);
		}

		return onBar && took;
	}

	/**
	 * @param x the pointer's x in window pixels
	 * @param y the pointer's y in window pixels
	 */
	void dragged(int x, int y)
	{
		list.onDrag(x, y);
		if (mode == StorageMode.BOX)
			drag.moved(x, y);
	}

	/**
	 * The button came up. A drop of one creature on another cell of the Box is left for {@link #takeMove}.
	 *
	 * @param x the pointer's x in window pixels
	 * @param y the pointer's y in window pixels
	 * @return whether the press became a scroll or a drag, so the release is not a click
	 */
	boolean released(int x, int y)
	{
		boolean scrolled = list.onRelease();
		if (mode != StorageMode.BOX)
			return scrolled;

		StorageDrag.Result result = drag.release(cellAt(x, y));
		if (scrolled)
			return true;

		if (result.kind() != StorageDrag.Kind.DROP && result.kind() != StorageDrag.Kind.CANCEL)
			return false;

		if (!arrangeAllowed())
			refused = selecting ? REFUSE_SELECT : REFUSE_SORT;
		else if (result.kind() == StorageDrag.Kind.DROP)
			move = new int[] {result.from(), result.to() < entries.size() ? result.to() : NOT_ON_TEAM};

		return true;
	}

	/**
	 * @param x a point's x in window pixels
	 * @param y a point's y in window pixels
	 * @return the Box cell under the point, empty cells included, or -1
	 */
	private int cellAt(int x, int y)
	{
		Rectangle view = list.viewport();
		if (mode != StorageMode.BOX || grid == null || !view.contains(x, y))
			return NOT_ON_TEAM;

		return grid.slotAt(x - view.x, y - view.y, list.offset(), cells);
	}

	private static Rectangle2D rect(Rectangle r)
	{
		return new Rectangle2D.Double(r.x, r.y, r.width, r.height);
	}
}
