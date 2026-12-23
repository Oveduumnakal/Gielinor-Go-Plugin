/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;

import org.junit.Test;

import static org.junit.Assert.assertTrue;

/** The dot in front of each egg on the Party tab has the colour of the egg's rarity (#725). */
public class PartyEggDotTest
{
	@Test
	public void eachEggsDotHasItsRarityColourInEveryLook()
	{
		List<EggView> eggs = new ArrayList<>();
		for (Rarity rarity : Rarity.values())
			eggs.add(new EggView(rarity, 100, 500));

		for (WindowTheme theme : WindowTheme.values())
		{
			PartyRig rig = new PartyRig();
			rig.theme = theme;
			rig.width = 1344;
			rig.height = 874;
			rig.publish(new PanelState(1, 0.0, 0, new EnumMap<>(JarType.class), JarType.BRONZE, 0,
				PartyRig.team(1), Collections.emptyList(), Collections.emptyList(), 0, 0, eggs,
				Collections.emptyList(), TodayView.NONE, TaskView.NONE), true);
			rig.open();
			rig.now += 2_000;
			BufferedImage image = rig.paint();
			Rectangle row = rig.hit(WindowPages.rowId(0))
				.bounds();
			for (Rarity rarity : Rarity.values())
				assertTrue(theme + " " + rarity, shows(image, row.x + row.width, rarity.color().getRGB()));
		}
	}

	private static boolean shows(BufferedImage image, int fromX, int rgb)
	{
		for (int x = fromX; x < image.getWidth(); x++)
			for (int y = 0; y < image.getHeight(); y++)
				if (image.getRGB(x, y) == rgb)
					return true;

		return false;
	}
}
