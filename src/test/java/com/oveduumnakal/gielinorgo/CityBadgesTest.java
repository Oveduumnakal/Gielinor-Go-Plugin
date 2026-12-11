/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

/** Checks that every champion's city has a badge of its own, and that its three looks can be told apart. */
public class CityBadgesTest
{
	private static final int SIDE = 40;

	private static List<List<String>> leagues() throws IOException
	{
		List<List<String>> out = new ArrayList<>();
		try (InputStream in = CityBadges.class.getResourceAsStream(LeagueTable.RESOURCE);
			Reader reader = new InputStreamReader(in, StandardCharsets.UTF_8))
		{
			JsonArray leagues = new JsonParser().parse(reader).getAsJsonArray();
			for (JsonElement one : leagues)
			{
				JsonObject league = one.getAsJsonObject();
				List<String> towns = new ArrayList<>();
				for (JsonElement town : league.getAsJsonArray("towns"))
					towns.add(town.getAsString());

				out.add(towns);
			}
		}

		return out;
	}

	private static int[] pixels(String city, BattleBlock.Sigil look)
	{
		BufferedImage image = BadgeIcons.source(city, look, SIDE);
		assertNotNull(city, image);
		return image.getRGB(0, 0, SIDE, SIDE, null, 0, SIDE);
	}

	@Test
	public void everyTownOfEveryLeagueHasABadge() throws IOException
	{
		Set<String> towns = new HashSet<>();
		for (List<String> league : leagues())
			towns.addAll(league);

		assertEquals(48, towns.size());
		assertEquals(towns, CityBadges.ids());
	}

	@Test
	public void noTwoCitiesOfALeagueShareAnOutlineOrAColour() throws IOException
	{
		for (List<String> league : leagues())
		{
			Set<CityBadges.Frame> frames = new HashSet<>();
			Set<Integer> colors = new HashSet<>();
			for (String town : league)
			{
				assertTrue(town + " outline", frames.add(CityBadges.of(town).frame()));
				assertTrue(town + " colour", colors.add(CityBadges.of(town).color().getRGB()));
			}
		}
	}

	@Test
	public void everyBadgeDrawsAndItsThreeLooksDiffer()
	{
		for (String city : CityBadges.ids())
		{
			int[] locked = pixels(city, BattleBlock.Sigil.LOCKED);
			int[] earned = pixels(city, BattleBlock.Sigil.NORMAL);
			int[] gold = pixels(city, BattleBlock.Sigil.GOLD);
			assertTrue(city, (earned[SIDE * SIDE / 2 + SIDE / 2] >>> 24) > 200);
			assertEquals(city, 0, earned[0] >>> 24);
			assertFalse(city, Arrays.equals(locked, earned));
			assertFalse(city, Arrays.equals(earned, gold));
			assertFalse(city, Arrays.equals(locked, gold));
		}
	}

	@Test
	public void aTownWithNoBadgeGivesNoPicture()
	{
		assertNull(BadgeIcons.source("nowhere", BattleBlock.Sigil.NORMAL, SIDE));
		assertNull(BadgeIcons.source("lumbridge", BattleBlock.Sigil.NONE, SIDE));
	}

	@Test
	public void aChampionCardCarriesItsCitysBadge()
	{
		ChampionView view = new ChampionView("varrock", "Varrock", "Goblin 4", "3 jars", false, false);

		assertEquals("varrock", BattleModel.champion(view).city());
	}
}
