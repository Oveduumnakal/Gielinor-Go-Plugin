/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/** One league as the Battle tab shows it. Immutable, so it can cross from the game thread to the UI. */
final class LeagueView
{
	private final String id;
	private final String name;
	private final List<ChampionView> champions;
	private final EliteView elite;
	private final boolean here;

	LeagueView(String id, String name, List<ChampionView> champions, EliteView elite, boolean here)
	{
		this.id = id;
		this.name = name;
		this.champions = Collections.unmodifiableList(new ArrayList<>(champions));
		this.elite = elite;
		this.here = here;
	}

	/** @return the league's id */
	String id()
	{
		return id;
	}

	/** @return the league's name */
	String name()
	{
		return name;
	}

	/** @return the league's City Champions, easiest first */
	List<ChampionView> champions()
	{
		return champions;
	}

	/** @return the league's Elite challenge card */
	EliteView elite()
	{
		return elite;
	}

	/** @return whether the player is standing in one of its cities or where its Elite challenge is held */
	boolean here()
	{
		return here;
	}

	@Override
	public boolean equals(Object other)
	{
		if (!(other instanceof LeagueView))
			return false;

		LeagueView that = (LeagueView) other;
		return here == that.here && id.equals(that.id) && name.equals(that.name) && champions.equals(that.champions)
			&& elite.equals(that.elite);
	}

	@Override
	public int hashCode()
	{
		return Objects.hash(id, name, champions, elite, here);
	}
}
