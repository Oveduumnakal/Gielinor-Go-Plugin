/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

/** The Creature Log's line that says where to get a species. It has no RuneLite types. */
final class FoundLine
{
	private FoundLine()
	{
	}

	/**
	 * Words how to get a species. A boss comes from its egg, and a species met only while skilling from its skill;
	 * any other gets its places, with the skill that can also bring it.
	 *
	 * @param species the species
	 * @param boss whether a boss egg can hold it
	 * @param places where it spawns, or null when unknown
	 * @param skill the skill that can bring it, as {@code Fishing level 10+}, or null for none
	 * @param skillOnly whether it is met no other way than by that skill
	 * @return the line, or null when there is nothing to say
	 */
	static String of(Species species, boolean boss, String places, String skill, boolean skillOnly)
	{
		if (species.questOnly())
			return null;

		if (boss)
			return "Egg from " + species.name() + " kills";

		if (skill != null && (skillOnly || places == null))
			return "Found by " + skill;

		if (places != null)
			return "Found near: " + places + (skill == null ? "" : ", or by " + skill);

		return species.hunter() ? "A Hunter creature, level " + species.level() : null;
	}
}
