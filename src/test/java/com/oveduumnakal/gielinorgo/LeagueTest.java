/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import java.io.StringReader;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;

import com.google.gson.Gson;
import org.junit.Before;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

/**
 * Plays two regional leagues: their levels rise with the other leagues won, each has its own Elite challenge, an old
 * save keeps what it earned and the Battle tab folds the leagues away.
 */
public class LeagueTest
{
	private final List<String> messages = new ArrayList<>();
	private GoGame game;
	private long now = 1_000_000L;

	private static String league(String id, String name, String town, int x)
	{
		StringBuilder stages = new StringBuilder();
		for (int i = 1; i <= 5; i++)
		{
			stages.append(i > 1 ? "," : "")
				.append("{\"id\":\"" + id + i + "\",\"city\":\"" + name + " " + i)
				.append("\",\"team\":[{\"species\":\"Mite\",\"level\":55}]}");
		}

		return "{\"id\":\"" + id + "\",\"name\":\"" + name + "\",\"towns\":[\"" + town + "\"],\"elite\":{"
			+ "\"place\":\"the hall of " + name + "\",\"minX\":" + x + ",\"minY\":10,\"maxX\":" + (x + 5)
			+ ",\"maxY\":15,\"firstDragonJars\":10,\"firstSpecialtyJars\":3,\"firstEgg\":\"LEGENDARY\","
			+ "\"laterDragonJars\":2,\"stages\":[" + stages + "]}}";
	}

	private static Champion champion(String id, String city, int x)
	{
		return new Champion(id, city, x, 100, x + 5, 105,
			Arrays.asList(new Champion.Member("Mite", 3), new Champion.Member("Mite", 56)), JarType.IRON, 2);
	}

	@Before
	public void setUp()
	{
		SpeciesTable species = new SpeciesTable(Arrays.asList(new Species("Mite", 1, CombatType.STAB),
			new Species("Titan", 400, CombatType.STAB)));
		ChampionTable champions = new ChampionTable(Arrays.asList(champion("east", "Eastby", 100),
			champion("west", "Westby", 200)), species);
		game = new GoGame(species, EvolutionTable.empty(), champions, new Random(3), () -> now,
			notice -> messages.add(notice.text()));
		game.leagues(LeagueTable.load(new Gson(), new StringReader(
			"[" + league("east", "East", "east", 10) + "," + league("west", "West", "west", 30) + "]"), species));
		for (int i = 0; i < SaveData.TEAM_SIZE; i++)
			game.data().team.add(new Creature("titan", 99, now));
	}

	private LeagueView view(int index)
	{
		List<LeagueView> leagues = game.snapshot()
			.leagues();
		return leagues.get(index);
	}

	private String teamOf(int index)
	{
		List<ChampionView> champions = view(index)
			.champions();
		ChampionView card = champions.get(0);
		return card.team();
	}

	private EliteView.Mode eliteOf(int index)
	{
		EliteView elite = view(index)
			.elite();
		return elite.mode();
	}

	private static int level(Champion champion, int member)
	{
		List<Champion.Member> team = champion.team();
		Champion.Member found = team.get(member);
		return found.level();
	}

	private void winElite(int x)
	{
		game.moveTo(x, 12, 0);
		for (int i = 0; i < EliteTable.STAGES; i++)
		{
			for (Creature creature : game.data().team)
				creature.hpFraction = 1.0;

			TeamBattleResult fought = game.eliteChallenge();
			assertNotNull(fought);
			assertTrue(fought.won());
		}
	}

	@Test
	public void theTierCountsTheOtherLeaguesWon()
	{
		LinkedHashSet<String> won = new LinkedHashSet<>();
		assertEquals(0, LeagueRules.tier(won, "a"));
		won.add("a");
		assertEquals("winning a league does not make it harder", 0, LeagueRules.tier(won, "a"));
		assertEquals(1, LeagueRules.tier(won, "b"));
		won.add("b");
		assertEquals(1, LeagueRules.tier(won, "c"));
		won.add("c");
		assertEquals(2, LeagueRules.tier(won, "d"));
	}

	@Test
	public void aChampionsLevelsMoveIntoTheTiersBand()
	{
		Champion written = champion("east", "Eastby", 100);

		Champion second = LeagueRules.town(written, 1);
		Champion third = LeagueRules.town(written, 2);

		assertEquals(3, level(LeagueRules.town(written, 0), 0));
		assertEquals(45, level(second, 0));
		assertEquals(75, level(second, 1));
		assertEquals(65, level(third, 0));
		assertEquals(85, level(third, 1));
	}

	@Test
	public void winningOneLeagueMakesTheOtherHarder()
	{
		assertEquals("Mite 3, Mite 56", teamOf(1));
		game.data().sigils.add("east");

		winElite(12);

		assertTrue(game.data().leaguesWon.contains("east"));
		assertTrue(messages.contains("You are the Grand Champion of East!"));
		assertEquals("Mite 3, Mite 56", teamOf(0));
		assertEquals("Mite 45, Mite 75", teamOf(1));
	}

	@Test
	public void anAutomaticEliteBattleCountsTheStrongestAttackForResearch()
	{
		game.moves(MoveTable.load(new Gson(), new StringReader("{\"moves\":["
			+ "{\"id\":\"peck\",\"name\":\"Peck\",\"style\":\"STAB\",\"power\":1.2,\"accuracy\":1.0}],"
			+ "\"defaults\":{\"STAB\":\"all\"},"
			+ "\"pools\":{\"all\":{\"styles\":[\"STAB\"],\"learns\":[[\"peck\",1]]}},"
			+ "\"species\":{}}")));
		game.data().sigils.add("east");
		game.moveTo(12, 12, 0);

		assertNotNull(game.eliteChallenge());

		ResearchRecord record = game.data().research.get("titan");
		assertTrue(record.move);
	}

	@Test
	public void eachEliteNeedsOnlyItsOwnLeaguesSigils()
	{
		game.data().sigils.add("west");
		game.moveTo(12, 12, 0);

		assertNull(game.eliteChallenge());
		assertEquals("Earn all 1 sigils first (0 / 1)", messages.get(messages.size() - 1));
		assertEquals(EliteView.Mode.LOCKED, eliteOf(0));
		assertEquals(EliteView.Mode.AWAY, eliteOf(1));

		game.moveTo(32, 12, 0);

		assertEquals(EliteView.Mode.HERE, eliteOf(1));
		assertTrue(view(1).here());
		assertNotNull(game.eliteChallenge());
		assertEquals(EliteView.Mode.RUNNING, eliteOf(1));
		EliteView shown = game.snapshot()
			.elite();
		assertEquals(EliteView.Mode.RUNNING, shown.mode());
	}

	@Test
	public void eachLeaguePaysItsBigRewardOnce()
	{
		game.data().sigils.add("east");
		game.data().sigils.add("west");

		winElite(12);
		winElite(32);

		assertEquals(20, game.data().jarCount(JarType.DRAGON));
		assertEquals(2, game.data().eliteClears);

		winElite(32);

		assertEquals(22, game.data().jarCount(JarType.DRAGON));
	}

	@Test
	public void anOldSaveThatClearedTheEliteHasWonTheFirstLeagueAndKeepsItsRematches()
	{
		SaveData old = new Gson().fromJson("{\"sigils\":[\"lumbridge\",\"yanille\"],\"eliteClears\":2}",
			SaveData.class).sanitized();
		SaveData unbeaten = new Gson().fromJson("{\"sigils\":[\"lumbridge\"]}", SaveData.class).sanitized();

		assertEquals(Collections.singleton(LeagueRules.FIRST), old.leaguesWon);
		assertEquals(old.sigils, old.openRematches);
		assertTrue(unbeaten.leaguesWon.isEmpty());
		assertTrue(unbeaten.openRematches.isEmpty());
	}

	@Test
	public void aSaveFromAfterTheLeaguesIsLeftAlone()
	{
		SaveData saved = new Gson().fromJson("{\"sigils\":[\"yanille\"],\"eliteClears\":1,"
			+ "\"leaguesWon\":[\"kandarin\"]}", SaveData.class).sanitized();

		assertEquals(Collections.singleton("kandarin"), saved.leaguesWon);
		assertTrue(saved.openRematches.isEmpty());
	}

	@Test
	public void onlyTheLeagueThePlayerIsInIsOpenOnTheBattleTab()
	{
		game.moveTo(202, 102, 0);
		PanelState panel = game.snapshot();
		Map<String, Boolean> choices = new HashMap<>();

		assertFalse(BattleModel.leagueOpen(panel.leagues().get(0), panel, choices));
		assertTrue(BattleModel.leagueOpen(panel.leagues().get(1), panel, choices));

		choices.put("east", true);
		choices.put("west", false);

		assertTrue(BattleModel.leagueOpen(panel.leagues().get(0), panel, choices));
		assertFalse(BattleModel.leagueOpen(panel.leagues().get(1), panel, choices));
	}

	@Test
	public void theBattleTabListsALeagueCardForEveryLeague()
	{
		game.moveTo(102, 102, 0);

		List<BattleBlock> blocks = BattleModel.build(game.snapshot(), FriendsState.none());

		List<String> titles = new ArrayList<>();
		for (BattleBlock block : blocks)
		{
			if (block.kind() == BattleBlock.Kind.CARD)
				titles.add(block.text());
		}

		assertTrue(titles.containsAll(Arrays.asList("East", "West", "Eastby")));
		assertFalse("a closed league hides its champions", titles.contains("Westby"));
	}
}
