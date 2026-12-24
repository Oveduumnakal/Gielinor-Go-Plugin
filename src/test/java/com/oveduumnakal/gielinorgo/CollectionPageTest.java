/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import java.awt.Color;
import java.awt.Rectangle;
import java.awt.event.KeyEvent;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

/** The Collection page: the Creature Log list, its record, today's spawns, the filter and the wiki menu. */
public class CollectionPageTest
{
	private static final int SPECIES = 1254;

	private static List<LogEntry> log(int size)
	{
		List<LogEntry> log = new ArrayList<>();
		for (int i = 0; i < size; i++)
		{
			String name = i == 0 ? "Goblin" : i == 1 ? "Imp" : i == 2 ? "Rat" : "Species number " + i;
			List<LogEntry.Stage> line = i == 1 ? Arrays.asList(new LogEntry.Stage("Imp", true),
				new LogEntry.Stage("Lesser demon", true), new LogEntry.Stage("Greater demon", false))
				: Collections.emptyList();
			if (i % 5 == 0)
				log.add(new LogEntry(name, 2 + i % 300, Rarity.values()[i % 5], CombatType.STAB, 1 + i % 9, true,
					i % 10 == 0, i == 5, "A short examine text for " + name + ".", line));
			else if (i % 5 == 1)
				log.add(new LogEntry(name, 2 + i % 300, Rarity.values()[i % 5], CombatType.SLASH, 0, true, false,
					false, "Seen once, quite a long examine text that goes on and on and on and on for a while "
					+ "and may not fit in the details strip of the Collection page.", line));
			else
				log.add(new LogEntry(name, 2 + i % 300, Rarity.values()[i % 5], CombatType.CRUSH, 0, false, false));
		}

		return log;
	}

	private static PanelState state(List<LogEntry> log, boolean today)
	{
		int caught = 0;
		int seen = 0;
		for (LogEntry entry : log)
		{
			caught += entry.caught() && !entry.retired() ? 1 : 0;
			seen += entry.seen() ? 1 : 0;
		}

		TodayView view = today ? new TodayView(Arrays.asList(new TodayView.Pick("Rat", Rarity.COMMON),
			new TodayView.Pick("Goblin", Rarity.UNCOMMON), new TodayView.Pick("Species number 5", Rarity.RARE),
			new TodayView.Pick("Species number 10", Rarity.EPIC),
			new TodayView.Pick("Species number 15", Rarity.LEGENDARY)),
			"Dragon weekend: x2 wild, x2 gilded", true, 312, true) : TodayView.NONE;
		List<MilestoneView.Row> rows = Arrays.asList(new MilestoneView.Row("Log 25 species", 25, 25, "3 Iron jars",
			true, false), new MilestoneView.Row("100 species", 80, 100, "5 Rune jars", false, false));
		MilestoneView milestones = new MilestoneView("Next: 100 species", 80, 100, rows);
		return new PanelState(7, 0.2, 4, new EnumMap<>(JarType.class), JarType.BRONZE, 0, Collections.emptyList(),
			Collections.emptyList(), log, caught, seen, Collections.emptyList(), Collections.emptyList(), view,
			TaskView.NONE, new EnumMap<>(ItemType.class)).withGoals(milestones, EliteView.NONE);
	}

	private static PartyRig page(PanelState state, int width, int height)
	{
		PartyRig rig = new PartyRig();
		rig.width = width;
		rig.height = height;
		rig.publish(state, true);
		rig.open();
		rig.shell.showTab(WindowTab.COLLECTION, rig.now);
		rig.paint();
		return rig;
	}

	private static List<String> words(PartyRig rig)
	{
		rig.drawn.clear();
		rig.paint();
		List<String> words = new ArrayList<>();
		for (PartyRig.Drawn d : rig.drawn)
			words.add(d.text);

		return words;
	}

	@Test
	public void theHeaderShowsTheRecordTheRewardAndTodaysSpawns()
	{
		List<LogEntry> log = log(SPECIES);
		PanelState state = state(log, true);
		PartyRig rig = page(state, 1344, 874);
		List<String> words = words(rig);

		assertTrue(words.toString(), words.contains("Caught " + Milestones.count(state.caughtSpecies()) + " / "
			+ Milestones.count(state.totalSpecies())));
		assertTrue(words.toString(), words.contains("Seen " + Milestones.count(state.seenSpecies())));
		assertTrue(words.toString(), words.contains("At 100: 5 Rune jars"));
		assertTrue(words.toString(), words.contains("Today · resets in 5h 12m"));
		assertTrue(words.toString(), words.contains("Goblin"));
		assertTrue(words.toString(), words.contains("Uncommon"));
		assertTrue(words.toString(), words.contains("Dragon weekend: x2 wild, x2 gilded"));
		assertTrue(words.toString(), words.contains("Night: undead and demons x2 wild"));
	}

	@Test
	public void theSelectedRowsTextReadsInEveryLook()
	{
		for (WindowTheme theme : WindowTheme.values())
		{
			for (int row : new int[] {0, 1, 2})
			{
				PartyRig rig = new PartyRig();
				rig.theme = theme;
				rig.width = 765;
				rig.height = 497;
				rig.publish(state(log(SPECIES), false), true);
				rig.open();
				rig.shell.showTab(WindowTab.COLLECTION, rig.now);
				rig.paint();
				rig.click(CollectionPage.rowId(row));
				rig.now += 2_000;
				rig.drawn.clear();
				BufferedImage image = rig.paint();
				Rectangle bounds = rig.hit(CollectionPage.rowId(row))
					.bounds();
				int lines = 0;
				for (PartyRig.Drawn drawn : rig.drawn)
				{
					if (!bounds.contains(drawn.box))
						continue;

					double ratio = inkContrast(image, drawn.box, theme.paper());
					assertTrue(theme + ", row " + row + ", " + drawn.text + ": " + ratio, ratio >= 4.5);
					lines++;
				}

				assertEquals(theme + ", row " + row, 2, lines);
			}
		}
	}

	/** The contrast of the ink on a lead-coloured row with what is behind it. The ink is dark but on red wax. */
	private static double inkContrast(BufferedImage image, Rectangle box, boolean brightInk)
	{
		List<Color> pixels = new ArrayList<>();
		for (int y = box.y; y < box.y + box.height; y++)
		{
			for (int x = box.x; x < box.x + box.width; x++)
				pixels.add(new Color(image.getRGB(x, y)));
		}

		pixels.sort(Comparator.comparingDouble(pixel -> WindowTheme.contrast(pixel, Color.BLACK)));
		Color ink = pixels.get(brightInk ? pixels.size() - 1 : 0);
		return WindowTheme.contrast(ink, pixels.get(pixels.size() / 2));
	}

	@Test
	public void theRaritySquareHasADarkEdgeOnTheChosenRowOnly()
	{
		List<LogEntry> log = new ArrayList<>();
		for (Rarity rarity : Rarity.values())
			log.add(new LogEntry("Species " + rarity.label(), 2, rarity, CombatType.CRUSH, 1, true, false));

		for (WindowTheme theme : WindowTheme.values())
		{
			for (int[] canvas : new int[][] {{535, 348}, {765, 497}})
			{
				PartyRig rig = new PartyRig();
				rig.theme = theme;
				rig.width = canvas[0];
				rig.height = canvas[1];
				rig.publish(state(log, false), true);
				rig.open();
				rig.shell.showTab(WindowTab.COLLECTION, rig.now);
				rig.paint();
				for (Rarity rarity : Rarity.values())
				{
					rig.click(CollectionPage.rowId(rarity.ordinal()));
					rig.now += 2_000;
					BufferedImage image = rig.paint();
					for (Rarity each : Rarity.values())
					{
						Rectangle row = rig.hit(CollectionPage.rowId(each.ordinal()))
							.bounds();
						String where = theme + " " + canvas[0] + ", " + each + " with " + rarity + " chosen";
						assertEquals(where, each == rarity, hasDarkEdge(where, image, row, each.color()));
					}
				}
			}
		}
	}

	private static boolean hasDarkEdge(String where, BufferedImage image, Rectangle row, Color fill)
	{
		for (int y = row.y; y < row.y + row.height; y++)
		{
			for (int x = row.x; x < row.x + row.width / 4; x++)
			{
				if (image.getRGB(x, y) != fill.getRGB())
					continue;

				int size = 0;
				while (image.getRGB(x + size, y) == fill.getRGB())
					size++;

				int mid = size / 2;
				return dark(image, x - 1, y + mid) && dark(image, x + size, y + mid) && dark(image, x + mid, y - 1)
					&& dark(image, x + mid, y + size);
			}
		}

		throw new AssertionError(where + ": no square in " + row);
	}

	private static boolean dark(BufferedImage image, int x, int y)
	{
		return image.getRGB(x, y) == 0xFF101010;
	}

	@Test
	public void theSpeciesMilestoneListIsNotOnThisPage()
	{
		PartyRig rig = page(state(log(SPECIES), true), 1344, 874);
		for (String word : words(rig))
			assertFalse(word, word.equals("Species milestones"));
	}

	@Test
	public void aKnownRowsTooltipHasLevelStyleAndRarityAndAnUnseenRowsIsEmpty()
	{
		PartyRig rig = page(state(log(SPECIES), false), 765, 497);

		assertEquals("Lv 2 · Stab · Common · gilded owned", rig.hit(CollectionPage.rowId(0)).tip());
		assertEquals("", rig.hit(CollectionPage.rowId(2)).tip());
		assertTrue(CollectionPage.tip(log(SPECIES).get(5))
			.contains("quest only, no longer catchable"));
	}

	@Test
	public void theLongestRecordIsWrittenInFullInTheSmallestWindow()
	{
		List<LogEntry> log = Collections.singletonList(new LogEntry("Thermonuclear smoke devil", 301,
			Rarity.LEGENDARY, CombatType.MAGIC, 12, true, true));
		PartyRig rig = page(state(log, false), 535, 348);
		rig.click(CollectionPage.rowId(0));

		assertTrue(words(rig).toString(), words(rig)
			.contains("Legendary. Caught 12 · gilded owned"));
	}

	@Test
	public void theDetailStripWritesTheRecordTheExamineAndTheEvolutionLine()
	{
		PartyRig rig = page(state(log(SPECIES), false), 1344, 874);
		rig.click(CollectionPage.rowId(0));
		assertTrue(words(rig).contains("Common. Caught 1 · gilded owned"));

		rig.click(CollectionPage.rowId(1));
		List<String> words = words(rig);
		assertTrue(words.toString(), words.contains("Uncommon. Seen, not caught yet"));
		assertTrue(words.toString(), words.contains("Imp → Lesser demon → ???"));
		assertTrue(rig.hit(CollectionPage.ID_DETAIL).tip()
			.contains("Imp → Lesser demon → ???"));
	}

	@Test
	public void aSpeciesNeverMetStillSaysWhereToFindIt()
	{
		List<LogEntry> log = log(SPECIES);
		log.set(2, log.get(2).withFound("Found near: Lumbridge Swamp"));
		PartyRig rig = page(state(log, false), 1344, 874);

		rig.click(CollectionPage.rowId(2));
		List<String> words = words(rig);

		assertTrue(words.toString(), words.contains("Found near: Lumbridge Swamp"));
		assertTrue(words.toString(), words.contains("Not met yet"));
		assertEquals("???\nFound near: Lumbridge Swamp", rig.hit(CollectionPage.ID_DETAIL).tip());
	}

	@Test
	public void theFilterButtonCyclesThroughTheFiltersAndCountsTheRows()
	{
		List<LogEntry> log = log(SPECIES);
		PartyRig rig = page(state(log, true), 765, 497);
		CollectionPage collection = rig.pages.collectionPage();
		assertEquals(SPECIES, collection.shownCount());

		rig.click(CollectionPage.ID_FILTER);
		assertEquals(CollectionFilter.CAUGHT, collection.filter());
		assertEquals(count(log, CollectionFilter.CAUGHT), collection.shownCount());
		rig.click(CollectionPage.ID_FILTER);
		assertEquals(count(log, CollectionFilter.SEEN_ONLY), collection.shownCount());
		rig.click(CollectionPage.ID_FILTER);
		assertEquals(count(log, CollectionFilter.NOT_SEEN), collection.shownCount());
		rig.click(CollectionPage.ID_FILTER);
		assertEquals(CollectionFilter.FEATURED, collection.filter());
		assertTrue(collection.shownCount() > 0 && collection.shownCount() <= 5);
		assertTrue(words(rig).contains("Show: Featured"));
		rig.click(CollectionPage.ID_FILTER);
		assertEquals(CollectionFilter.ALL, collection.filter());
	}

	private static int count(List<LogEntry> log, CollectionFilter filter)
	{
		int total = 0;
		for (LogEntry entry : log)
			total += filter.matches(entry, Collections.emptySet()) ? 1 : 0;

		return total;
	}

	@Test
	public void onlyTheVisibleRowsAreDeclaredAndPainted()
	{
		PartyRig rig = page(state(log(SPECIES), false), 535, 348);
		int rows = 0;
		for (String id : rig.ids())
			rows += CollectionPage.rowIndex(id) >= 0 ? 1 : 0;

		assertTrue("rows: " + rows, rows > 0 && rows < 20);
		assertTrue(rig.pages.collectionPage().list()
			.scrollable());
	}

	private static String highlightedId(PartyRig rig)
	{
		return rig.shell.focus()
			.highlight();
	}

	@Test
	public void upFromTheFirstRowReachesTheButtonsAndDownComesBack()
	{
		PartyRig rig = page(state(log(SPECIES), false), 535, 348);
		rig.key(KeyEvent.VK_HOME);

		rig.key(KeyEvent.VK_UP);
		assertEquals(CollectionPage.ID_SEARCH, highlightedId(rig));
		rig.key(KeyEvent.VK_UP);
		assertEquals(CollectionPage.ID_FILTER, highlightedId(rig));
		rig.key(KeyEvent.VK_DOWN);
		assertEquals(CollectionPage.ID_SEARCH, highlightedId(rig));
		rig.key(KeyEvent.VK_DOWN);
		assertNull("Down from the last button goes back to the list", highlightedId(rig));

		rig.key(KeyEvent.VK_DOWN);
		CollectionPage collection = rig.pages.collectionPage();
		assertNotNull(collection.selectedEntry());
	}

	@Test
	public void theListScrollsWithTheWheelTheBarAndTheKeys()
	{
		PartyRig rig = page(state(log(SPECIES), false), 535, 348);
		ScrollList list = rig.pages.collectionPage().list();
		Rectangle view = list.viewport();
		rig.shell.onWheel(view.x + 5, view.y + 5, 2);
		assertTrue("the wheel scrolls", list.offset() > 0);

		Rectangle thumb = list.thumbBounds();
		int before = list.offset();
		rig.shell.onPressed(thumb.x + 1, thumb.y + 1, MouseEvent.BUTTON1, 0, rig.now);
		rig.shell.onDragged(thumb.x + 1, thumb.y + 21);
		rig.shell.onReleased(thumb.x + 1, thumb.y + 21, MouseEvent.BUTTON1, rig.now);
		assertTrue("the bar scrolls", list.offset() > before);

		rig.key(KeyEvent.VK_END);
		assertEquals(list.maxOffset(), list.offset());
		assertEquals(SPECIES - 1, rig.pages.collectionPage().list()
			.lastVisible());
		rig.key(KeyEvent.VK_HOME);
		assertEquals(0, list.offset());
		rig.key(KeyEvent.VK_DOWN);
		rig.key(KeyEvent.VK_DOWN);
		assertEquals("Rat", rig.pages.collectionPage().selectedEntry()
			.name());
		rig.key(KeyEvent.VK_PAGE_DOWN);
		rig.key(KeyEvent.VK_PAGE_DOWN);
		assertTrue("the keys scroll the list along", list.offset() > 0);
		int chosen = rig.pages.collectionPage().list()
			.firstVisible();
		assertTrue(chosen >= 0);
		rig.key(KeyEvent.VK_PAGE_UP);
		rig.key(KeyEvent.VK_UP);
		assertNotNull(rig.pages.collectionPage().selectedEntry());
	}

	@Test
	public void aClickOnTheBarsGrooveDoesNotChooseTheRowUnderIt()
	{
		PartyRig rig = page(state(log(SPECIES), false), 535, 348);
		ScrollList list = rig.pages.collectionPage().list();
		Rectangle track = list.trackBounds();

		rig.shell.onPressed(track.x + 1, track.y + track.height - 2, MouseEvent.BUTTON1, 0, rig.now);
		rig.shell.onReleased(track.x + 1, track.y + track.height - 2, MouseEvent.BUTTON1, rig.now);

		assertTrue(list.offset() > 0);
		assertEquals(null, rig.pages.collectionPage().selectedEntry());
	}

	@Test
	public void theClickedRowStaysInViewAboveTheDetailsStrip()
	{
		List<LogEntry> found = log(SPECIES);
		found.replaceAll(entry -> entry.withFound("Found near: Lumbridge"));
		for (int[] canvas : new int[][] {{535, 348}, {765, 497}})
		{
			for (int kind : new int[] {0, 1, 2})
			{
				PartyRig rig = page(state(found, false), canvas[0], canvas[1]);
				ScrollList list = rig.pages.collectionPage().list();
				list.setOffset(100 * list.rowHeight());
				rig.paint();
				int index = list.lastVisible();
				while (index % 5 != kind)
					index--;

				rig.click(CollectionPage.rowId(index));
				rig.paint();

				assertWholeRow(canvas[0] + ", row " + index, list, index);
				assertTrue(rig.ids().contains(CollectionPage.ID_DETAIL));
			}
		}
	}

	@Test
	public void theRowTheKeysChooseStaysInViewWhenTheDetailsStripGrows()
	{
		for (int[] canvas : new int[][] {{535, 348}, {765, 497}})
		{
			PartyRig rig = page(state(log(SPECIES), false), canvas[0], canvas[1]);
			CollectionPage collection = rig.pages.collectionPage();
			ScrollList list = collection.list();
			for (int i = 0; i < 30; i++)
			{
				rig.key(KeyEvent.VK_DOWN);
				rig.paint();
				assertWholeRow(canvas[0] + ", down " + i, list, i);
			}

			for (int i = 28; i >= 20; i--)
			{
				rig.key(KeyEvent.VK_UP);
				rig.paint();
				assertWholeRow(canvas[0] + ", up to " + i, list, i);
			}

			rig.key(KeyEvent.VK_END);
			rig.paint();
			assertWholeRow(canvas[0] + ", end", list, SPECIES - 1);
		}
	}

	@Test
	public void theListStaysWhereThePlayerScrollsItAfterAClick()
	{
		PartyRig rig = page(state(log(SPECIES), false), 535, 348);
		ScrollList list = rig.pages.collectionPage().list();
		rig.click(CollectionPage.rowId(list.lastVisible() - 1));
		rig.paint();
		Rectangle view = list.viewport();

		rig.shell.onWheel(view.x + 5, view.y + 5, 4);
		rig.paint();
		int wheeled = list.offset();
		rig.paint();
		assertEquals("the wheel", wheeled, list.offset());

		Rectangle thumb = list.thumbBounds();
		rig.shell.onPressed(thumb.x + 1, thumb.y + 1, MouseEvent.BUTTON1, 0, rig.now);
		rig.shell.onDragged(thumb.x + 1, thumb.y + 21);
		rig.shell.onReleased(thumb.x + 1, thumb.y + 21, MouseEvent.BUTTON1, rig.now);
		rig.paint();
		int barred = list.offset();
		assertTrue("the bar scrolls", barred > wheeled);
		rig.paint();
		assertEquals("the bar", barred, list.offset());

		rig.shell.onPressed(view.x + 5, view.y + 5, MouseEvent.BUTTON1, 0, rig.now);
		rig.shell.onDragged(view.x + 5, view.y + 35);
		rig.shell.onReleased(view.x + 5, view.y + 35, MouseEvent.BUTTON1, rig.now);
		rig.paint();
		int dragged = list.offset();
		assertTrue("a drag on the rows scrolls", dragged < barred);
		rig.paint();
		assertEquals("the drag", dragged, list.offset());
	}

	@Test
	public void aStripThatGrowsLaterFollowsTheRowOnlyWhileItIsInView()
	{
		List<LogEntry> unmet = log(SPECIES);
		unmet.set(100, new LogEntry("Cow", 2, Rarity.COMMON, CombatType.CRUSH, 0, false, false));
		List<LogEntry> met = new ArrayList<>(unmet);
		met.set(100, new LogEntry("Cow", 2, Rarity.COMMON, CombatType.CRUSH, 1, true, false, false,
			"Converts grass to beef.", Collections.emptyList()));
		for (boolean away : new boolean[] {false, true})
		{
			PartyRig rig = page(state(unmet, false), 765, 497);
			ScrollList list = rig.pages.collectionPage().list();
			list.setOffset(100 * list.rowHeight() - list.viewport().height + list.rowHeight());
			rig.paint();
			rig.click(CollectionPage.rowId(100));
			rig.paint();
			if (away)
				list.setOffset(0);

			rig.publish(state(met, false), true);
			rig.paint();

			if (away)
				assertEquals(0, list.offset());
			else
				assertWholeRow("met", list, 100);
		}
	}

	private static void assertWholeRow(String when, ScrollList list, int index)
	{
		Rectangle row = list.rowBounds(index);
		assertNotNull(when + ": the chosen row is out of view", row);
		assertEquals(when + ": the chosen row is cut", list.rowHeight(), row.height);
	}

	@Test
	public void rightClickOnAKnownRowOpensOpenWikiAndAnUnseenRowHasNoMenu()
	{
		PartyRig rig = page(state(log(SPECIES), false), 765, 497);

		rig.click(CollectionPage.rowId(2), MouseEvent.BUTTON3);
		assertEquals(WindowKeyRules.KeyMode.WINDOW, rig.shell.keyMode());

		rig.click(CollectionPage.rowId(0), MouseEvent.BUTTON3);
		assertEquals(WindowKeyRules.KeyMode.MENU, rig.shell.keyMode());
		rig.key(KeyEvent.VK_DOWN);
		rig.key(KeyEvent.VK_ENTER);
		assertEquals(Collections.singletonList("openWiki Goblin"), rig.calls);
		assertEquals(WindowKeyRules.KeyMode.WINDOW, rig.shell.keyMode());
	}

	@Test
	public void enterOnTheChosenRowOpensTheMenuFromTheKeyboard()
	{
		PartyRig rig = page(state(log(SPECIES), false), 765, 497);
		rig.click(CollectionPage.rowId(0));
		rig.key(KeyEvent.VK_ENTER);

		assertEquals(WindowKeyRules.KeyMode.MENU, rig.shell.keyMode());
		rig.key(KeyEvent.VK_ENTER);
		assertEquals(Collections.singletonList("openWiki Goblin"), rig.calls);
	}

	@Test
	public void theMenuOfAnUnseenSpeciesIsEmptyAndTheWikiAddressEncodesTheName()
	{
		List<LogEntry> log = log(SPECIES);
		assertTrue(CollectionPage.menuItems(log.get(2), name ->
		{
		}).isEmpty());
		assertEquals(1, CollectionPage.menuItems(log.get(0), name ->
		{
		}).size());
		assertEquals("https://oldschool.runescape.wiki/w/Bruise_Blamish_Snail",
			WikiLinks.urlFor("Bruise Blamish Snail"));
	}

	@Test
	public void anEmptyLogStillPaints()
	{
		PartyRig rig = page(state(Collections.emptyList(), false), 535, 348);
		assertEquals(0, rig.pages.collectionPage().shownCount());
		rig.key(KeyEvent.VK_DOWN);
		assertTrue(words(rig).contains("0 species"));
	}

	@Test
	public void everyStringStaysInsideItsBoxAtEverySizeWithTheFullList()
	{
		StringBuilder problems = new StringBuilder();
		for (int[] canvas : new int[][] {{535, 348}, {765, 497}, {1344, 874}})
			for (boolean today : new boolean[] {false, true})
				for (int pick : new int[] {-1, 0, 1})
				{
					PartyRig rig = page(state(log(SPECIES), today), canvas[0], canvas[1]);
					if (pick >= 0)
						rig.click(CollectionPage.rowId(pick));

					rig.pages.collectionPage().list()
						.setOffset(pick > 0 ? 40 : 0);
					rig.drawn.clear();
					rig.paint();
					Rectangle body = WindowLayout.of(rig.width, rig.height).body;
					assertFalse(rig.drawn.isEmpty());
					for (PartyRig.Drawn d : rig.drawn)
					{
						if (d.width > d.box.width || d.height > d.box.height + 1 || !body.contains(d.box))
							problems.append(canvas[0] + " " + d + "\n");
					}

					for (Hit hit : rig.shell.hits())
					{
						if (!body.contains(hit.bounds()) && hit.kind() != Hit.Kind.TAB && hit.order() < 0)
							problems.append(canvas[0] + " hit " + hit.id() + " " + hit.bounds() + "\n");
					}
				}

		assertEquals(problems.toString(), "", problems.toString());
	}

	@Test
	public void theWholePageFadesTogetherWhenTheWindowCloses()
	{
		PartyRig rig = new PartyRig();
		rig.width = 765;
		rig.height = 497;
		rig.motion = MotionMode.FULL;
		rig.publish(state(log(SPECIES), true), true);
		rig.open();
		rig.shell.showTab(WindowTab.COLLECTION, rig.now);
		rig.paint();

		assertNothingOutlastsTheFade(rig);
	}

	/**
	 * Closes the window and paints it when it is nearly gone, where nothing may still be clearly drawn.
	 *
	 * @param rig an open rig with animations on
	 */
	static void assertNothingOutlastsTheFade(PartyRig rig)
	{
		rig.now += 5000;
		rig.paint();
		long close = ShellMotion.durationMs(rig.motion, ShellMotion.Phase.CLOSE);
		rig.shell.close(rig.now, ShellMotion.Phase.CLOSE);
		rig.now += close * 93 / 100;
		BufferedImage image = rig.paint();

		int strongest = 0;
		for (int y = 0; y < image.getHeight(); y++)
			for (int x = 0; x < image.getWidth(); x++)
				strongest = Math.max(strongest, image.getRGB(x, y) >>> 24);

		assertTrue("the window is still being drawn", strongest > 0);
		assertTrue("something did not fade with the page, alpha " + strongest, strongest < 80);
	}
}
