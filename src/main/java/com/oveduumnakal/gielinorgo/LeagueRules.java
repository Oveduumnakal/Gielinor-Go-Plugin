/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * How hard a league is. Every league may be taken on first, and each one gets harder with the number of other leagues
 * the player has won. The data files hold the levels of the first tier; the later tiers move them into a higher band.
 * No RuneLite types.
 */
final class LeagueRules
{
	/** The league that a save which cleared the one old Elite challenge is counted as having won. */
	static final String FIRST = "misthalin";

	/** The lowest and highest level of the City Champions in each tier. */
	private static final int[][] TOWNS = {{3, 56}, {45, 75}, {65, 85}};

	/** The lowest and highest level of an Elite challenge in each tier. */
	private static final int[][] ELITE = {{55, 75}, {70, 88}, {81, 96}};

	/** The lowest and highest level of the rematches in each tier. */
	private static final int[][] REMATCHES = {{54, 81}, {68, 90}, {80, 96}};

	private LeagueRules()
	{
	}

	/**
	 * Gives the tier a league is fought at: the first with no other league won, the second with one or two, the third
	 * with three or more.
	 *
	 * @param won the ids of the leagues the player has won
	 * @param leagueId the league being fought
	 * @return the tier, 0 to 2
	 */
	static int tier(Set<String> won, String leagueId)
	{
		int others = won.size() - (won.contains(leagueId) ? 1 : 0);
		if (others <= 0)
			return 0;

		return others <= 2 ? 1 : 2;
	}

	/**
	 * @param champion a City Champion as written in the data
	 * @param tier the tier, 0 to 2
	 * @return the champion with the levels of that tier
	 */
	static Champion town(Champion champion, int tier)
	{
		return scaled(champion, TOWNS, tier);
	}

	/**
	 * @param stage one team of an Elite challenge as written in the data
	 * @param tier the tier, 0 to 2
	 * @return the team with the levels of that tier
	 */
	static Champion elite(Champion stage, int tier)
	{
		return scaled(stage, ELITE, tier);
	}

	/**
	 * @param champion a City Champion carrying its rematch team as written in the data
	 * @param tier the tier, 0 to 2
	 * @return the champion with the levels of that tier
	 */
	static Champion rematch(Champion champion, int tier)
	{
		return scaled(champion, REMATCHES, tier);
	}

	private static Champion scaled(Champion champion, int[][] bands, int tier)
	{
		if (tier <= 0)
			return champion;

		int[] from = bands[0];
		int[] to = bands[Math.min(tier, bands.length - 1)];
		List<Champion.Member> team = new ArrayList<>();
		for (Champion.Member member : champion.team())
		{
			double along = (member.level() - from[0]) / (double) (from[1] - from[0]);
			int level = (int) Math.round(to[0] + along * (to[1] - to[0]));
			team.add(new Champion.Member(member.species(), Math.max(1, Math.min(XpRules.MAX_LEVEL, level))));
		}

		return champion.withTeam(team);
	}
}
