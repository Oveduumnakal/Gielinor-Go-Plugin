/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;

import com.google.gson.Gson;
import org.junit.Before;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/** Checks which research tasks a species gets and how the game fills them in and pays them. */
public class ResearchTest
{
	private static final Species CHICKEN = new Species("Chicken", 1, CombatType.STAB);
	private static final Species GHOST = new Species("Ghost", 19, CombatType.MAGIC, Trait.UNHOLY);
	private static final Species GOBLIN = new Species("Goblin", 2, CombatType.STAB);

	private final List<String> messages = new ArrayList<>();
	private GoGame game;

	@Before
	public void setUp()
	{
		SpeciesTable table = new SpeciesTable(Arrays.asList(CHICKEN, GHOST, GOBLIN));
		game = new GoGame(table, new Random(11), () -> 1_000_000L, notice -> messages.add(notice.text()));
		game.data().team.add(new Creature("goblin", 50, 1L));
		game.data().addJars(JarType.BRONZE, 200);
	}

	private static List<String> texts(List<ResearchTask> tasks)
	{
		List<String> texts = new ArrayList<>();
		for (ResearchTask task : tasks)
			texts.add(task.text());

		return texts;
	}

	@Test
	public void anOrdinarySpeciesAsksToCatchAndBeatIt()
	{
		List<String> tasks = texts(ResearchRules.tasks(CHICKEN, new ResearchRules.Facts(), 1, new ResearchRecord()));

		assertEquals(Arrays.asList("Catch 3 (1/3)", "Win 5 battles against it (0/5)"), tasks);
	}

	@Test
	public void theOtherTasksComeFromWhatTheSpeciesCanDo()
	{
		ResearchRules.Facts facts = new ResearchRules.Facts();
		facts.move = "Peck";
		facts.places = "Edgeville Dungeon";
		facts.evolves = true;

		List<String> tasks = texts(ResearchRules.tasks(CHICKEN, facts, 0, new ResearchRecord()));

		assertEquals(5, tasks.size());
		assertTrue(tasks.toString(), tasks.contains("See it use Peck"));
		assertTrue(tasks.toString(), tasks.contains("Catch one underground"));
		assertTrue(tasks.toString(), tasks.contains("Evolve one"));
	}

	@Test
	public void anUnholySpeciesIsCaughtAtNightInstead()
	{
		ResearchRules.Facts facts = new ResearchRules.Facts();
		facts.places = "Edgeville Dungeon";

		List<String> tasks = texts(ResearchRules.tasks(GHOST, facts, 0, new ResearchRecord()));

		assertTrue(tasks.toString(), tasks.contains("Catch one at night"));
		assertFalse(tasks.toString(), tasks.contains("Catch one underground"));
	}

	@Test
	public void aBossIsHatchedAndFoughtWith()
	{
		ResearchRules.Facts facts = new ResearchRules.Facts();
		facts.boss = true;
		facts.places = "A lair";

		List<String> tasks = texts(ResearchRules.tasks(CHICKEN, facts, 1, new ResearchRecord()));

		assertEquals(Arrays.asList("Hatch or own one (done)", "Win 5 wild battles with one (0/5)"), tasks);
	}

	@Test
	public void finishingEveryTaskPaysOnce()
	{
		game.data().caught.put("chicken", 2);
		ResearchRecord record = new ResearchRecord();
		record.wins = ResearchRules.WIN_TARGET;
		game.data().research.put("chicken", record);
		int jars = game.data().jarCount(JarType.BRONZE);
		long xp = game.data().trainerXp;

		while (game.data().caught.get("chicken") < ResearchRules.CATCH_TARGET)
			game.tryCatch(new WildEntry(1, CHICKEN, 2, 1));

		assertTrue(record.paid);
		assertEquals(1, game.researched());
		assertTrue(game.data().trainerXp >= xp + ResearchRules.REWARD_XP);
		assertTrue(messages.toString(), messages.stream().anyMatch(line -> line.startsWith("Research complete")));
		assertTrue(jars > 0);

		messages.clear();
		game.tryCatch(new WildEntry(1, CHICKEN, 2, 1));
		assertFalse(messages.stream().anyMatch(line -> line.startsWith("Research complete")));
	}

	@Test
	public void winningAWildBattleCountsTowardsTheSpeciesBeaten()
	{
		BattleSession session = game.startBattle(new WildEntry(1, CHICKEN, 2, 1));
		while (!session.over())
			game.act(session, BattleChoice.attack());

		ResearchRecord record = game.data().research.get("chicken");
		assertEquals(1, record.wins);
	}

	@Test
	public void fiftyFinishedSpeciesEarnTheTitle()
	{
		for (int i = 0; i < ResearchRules.TITLE_AT; i++)
		{
			ResearchRecord record = new ResearchRecord();
			record.paid = true;
			game.data().research.put("species" + i, record);
		}

		assertTrue(game.titles().contains(GoGame.TITLE_RESEARCHER));
		assertEquals("Researcher", BagText.titleName(GoGame.TITLE_RESEARCHER));
	}

	@Test
	public void aRecordSavesOnlyWhatItHoldsAndLoadsTheSame()
	{
		Gson gson = new Gson();
		ResearchRecord record = new ResearchRecord();
		assertEquals("{}", gson.toJson(record));

		record.wins = 3;
		record.night = true;
		String json = gson.toJson(record);
		assertEquals("{\"wins\":3,\"night\":true}", json);

		ResearchRecord loaded = gson.fromJson(json, ResearchRecord.class);
		assertEquals(3, loaded.wins);
		assertTrue(loaded.night);
		assertFalse(loaded.move || loaded.cave || loaded.evolved || loaded.paid);
	}

	@Test
	public void aRecordSavedWithEveryFieldStillLoads()
	{
		String old = "{\"wins\":0,\"move\":true,\"night\":false,\"cave\":false,\"evolved\":false,\"paid\":true}";

		ResearchRecord loaded = new Gson().fromJson(old, ResearchRecord.class);

		assertTrue(loaded.move);
		assertTrue(loaded.paid);
		assertFalse(loaded.night);
	}

	@Test
	public void aSaveFromBeforeResearchHasNone()
	{
		SaveData old = new SaveData();
		old.research = null;

		old.sanitized();

		assertTrue(old.research.isEmpty());
	}
}
