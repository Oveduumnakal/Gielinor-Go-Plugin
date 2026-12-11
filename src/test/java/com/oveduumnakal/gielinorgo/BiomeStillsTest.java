/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.concurrent.Executor;

import com.google.gson.Gson;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;

/** The biome pictures behind the party and Storage portraits: when there is one, and where it is painted. */
public class BiomeStillsTest
{
	private static final Executor NOW = Runnable::run;

	private final BiomeTable biomes = BiomeTable.bundled(new Gson());
	private final List<String> read = new ArrayList<>();

	private BiomeStills red(boolean enabled)
	{
		return new BiomeStills(biomes, NOW, biome ->
		{
			read.add(biome);
			BufferedImage picture = new BufferedImage(480, 264, BufferedImage.TYPE_INT_RGB);
			Graphics2D g = picture.createGraphics();
			g.setColor(Color.RED);
			g.fillRect(0, 0, 480, 264);
			g.dispose();
			return picture;
		}, () -> enabled);
	}

	@Test
	public void aKnownSpeciesGetsASquareThatIsReadOnce()
	{
		BiomeStills stills = red(true);

		BufferedImage first = stills.of("Goblin");
		assertNotNull(first);
		assertEquals(BiomeStills.SIDE, first.getWidth());
		assertEquals(BiomeStills.SIDE, first.getHeight());
		assertEquals(first, stills.of("Goblin"));
		assertEquals(1, read.size());
	}

	@Test
	public void theSettingOffOrAnUnknownSpeciesReadsNothing()
	{
		assertNull(red(false).of("Goblin"));
		assertNull(red(true).of("No such creature"));
		assertNull(red(true).of(null));
		assertEquals(Collections.emptyList(), read);
	}

	@Test
	public void thereIsNoPictureUntilItHasBeenRead()
	{
		List<Runnable> queued = new ArrayList<>();
		BiomeStills stills = new BiomeStills(biomes, queued::add,
			biome -> new BufferedImage(480, 264, BufferedImage.TYPE_INT_RGB), () -> true);

		assertNull(stills.of("Goblin"));
		assertNull(stills.of("Goblin"));
		assertEquals(1, queued.size());
		queued.get(0).run();
		assertNotNull(stills.of("Goblin"));
	}

	@Test
	public void aPictureThatCannotBeReadIsNotAskedForAgain()
	{
		BiomeStills stills = new BiomeStills(biomes, NOW, biome ->
		{
			read.add(biome);
			throw new IOException("broken");
		}, () -> true);

		assertNull(stills.of("Goblin"));
		assertNull(stills.of("Goblin"));
		assertEquals(1, read.size());
	}

	@Test
	public void theBundledPictureOfASpeciesLoads()
	{
		assertNotNull(BiomeStills.bundled(biomes, NOW, () -> true).of("Goblin"));
	}

	@Test
	public void thePinnedBoxPaintsItBehindThePortraitOnly()
	{
		WindowStyle style = WindowStyle.of(WindowTheme.RUNELITE_DARK, 1.0);
		List<RowModel> rows = PartyBoxModel.rows(Collections.singletonList(new CreatureView("Goblin", 10, 0.5, 1.0,
			Rarity.COMMON, CombatType.CRUSH, false, null)));
		BufferedImage plain = box(style, rows, null);
		BufferedImage scenic = box(style, rows, red(true));
		Rectangle row = PartyBoxPainter.rowBounds(style, 0);
		int x = row.x + row.height / 2;
		int y = row.y + row.height / 2;

		assertNotEquals(plain.getRGB(x, y), scenic.getRGB(x, y));
		for (int right = row.x + row.height + style.metrics().slant; right < plain.getWidth(); right++)
			assertEquals(plain.getRGB(right, y), scenic.getRGB(right, y));
	}

	@Test
	public void storagePaintsItInTheListAndTheBox()
	{
		for (StorageMode mode : new StorageMode[] {StorageMode.LIST, StorageMode.BOX})
		{
			read.clear();
			storage(mode, red(true));
			assertFalse(mode.toString(), read.isEmpty());
		}
	}

	private static void storage(StorageMode mode, BiomeStills stills)
	{
		PartyRig rig = new PartyRig();
		rig.width = 765;
		rig.height = 497;
		List<CreatureView> stored = Collections.singletonList(PartyRig.creature("Goblin", 3, 0.9, null));
		rig.publish(new PanelState(7, 0.2, 4, new EnumMap<>(JarType.class), JarType.BRONZE, 0,
			Collections.emptyList(), stored, Collections.emptyList(), 0, 0, Collections.emptyList(),
			Collections.emptyList(), TodayView.NONE, TaskView.NONE), true);
		rig.open();
		rig.pages.portraitScenery(stills);
		rig.pages.storagePage().setMode(mode);
		rig.shell.showTab(WindowTab.STORAGE, rig.now);
		rig.paint();
	}

	private static BufferedImage box(WindowStyle style, List<RowModel> rows, BiomeStills stills)
	{
		Dimension size = PartyBoxPainter.size(style, rows.size());
		BufferedImage image = new BufferedImage(size.width, size.height, BufferedImage.TYPE_INT_ARGB);
		Graphics2D g = image.createGraphics();
		WindowStyle.prepare(g);
		PartyBoxPainter painter = new PartyBoxPainter(new PortraitCache((name, onReady) ->
		{
		}, () -> 0L), PageText.Sink.NONE);
		painter.scenery(stills);
		painter.paint(g, style, rows, 0L);
		g.dispose();
		return image;
	}
}
