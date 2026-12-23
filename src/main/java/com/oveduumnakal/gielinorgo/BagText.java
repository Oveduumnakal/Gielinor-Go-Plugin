/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** The words of the Bag page: what each jar, item and egg does and where it is found. Holds no RuneLite types. */
final class BagText
{
	/** The tooltip of the button that switches the automatic choice of jar. */
	static final String AUTO_TIP = "Each throw takes your cheapest jar with at least " + JarSuggest.ENOUGH_PCT
		+ "% odds, or the best odds you have.\nPick a jar yourself to switch this off.";

	private BagText()
	{
	}

	/**
	 * @param on whether the jar is chosen for the player
	 * @return the words on the button that switches it
	 */
	static String autoLabel(boolean on)
	{
		return on ? "Choose for me: On" : "Choose for me: Off";
	}

	/**
	 * Words what an item does.
	 *
	 * @param type the item
	 * @return one sentence
	 */
	static String effect(ItemType type)
	{
		if (type.revives())
			return "Lifts a creature that is too tired to battle to " + Math.round(ItemRules.REVIVE_TO * 100)
				+ "% health";

		if (type.cures())
			return "Cures poison, venom and burn in battle";

		return "Restores " + Math.round(type.heal() * 100) + "% health";
	}

	/**
	 * Words where an item is found.
	 *
	 * @param type the item
	 * @return one sentence
	 */
	static String found(ItemType type)
	{
		switch (type)
		{
			case SMALL_SALVE:
				return "Found training Herblore and Cooking, and after battles";
			case LARGE_SALVE:
			case REVIVE:
				return "Found after battles and beating a City Champion";
			default:
				return "Found training Herblore";
		}
	}

	/**
	 * @param type the item
	 * @param count how many the player owns
	 * @return the item's tooltip, three lines
	 */
	static String itemTip(ItemType type, int count)
	{
		return type.label() + "  x" + count + "\n" + effect(type) + "\n" + found(type);
	}

	/**
	 * @param type the jar
	 * @param count how many the player owns
	 * @return the jar's tooltip: its name and count, its catch chance and where it is found
	 */
	static String jarTip(JarType type, int count)
	{
		return type.label() + " jar  x" + count + "\n" + odds(type);
	}

	private static String odds(JarType type)
	{
		if (!type.specialty())
			return "x" + String.format(Locale.ROOT, "%.1f", type.bonus()) + " catch chance\n"
				+ "Drops from battles at trainer level " + type.trainerLevel();

		List<String> skills = new ArrayList<>();
		for (String skill : type.skills())
			skills.add(skill.substring(0, 1) + skill.substring(1).toLowerCase(Locale.ROOT));

		return "x" + String.format(Locale.ROOT, "%.2f", type.traitBonus()) + " catch chance on "
			+ type.trait().label() + "\nx" + String.format(Locale.ROOT, "%.1f", type.bonus()) + " on anything else\n"
			+ "Found while training " + String.join(", ", skills);
	}

	/**
	 * @param count how many steps
	 * @return the count and its word, such as {@code 1 step} or {@code 780 steps}
	 */
	static String steps(int count)
	{
		return count + (count == 1 ? " step" : " steps");
	}

	/**
	 * @param level the trainer level
	 * @param progress how far through the level the trainer is, from 0 to 1
	 * @return the tooltip of the trainer level bar
	 */
	static String trainerTip(int level, double progress)
	{
		return level >= XpRules.MAX_LEVEL ? "Highest trainer level"
			: Math.round(progress * 100) + "% to the next trainer level";
	}

	/**
	 * @param egg the egg
	 * @return the egg's tooltip: its name and how far it has to go
	 */
	static String eggTip(EggView egg)
	{
		return egg.label() + (egg.tilesLeft() <= 0 ? ": ready, waiting for room"
			: ": " + steps(egg.tilesLeft()) + " to go");
	}

	/**
	 * @param item a held item
	 * @param count how many the Bag holds
	 * @return the tooltip of its cell
	 */
	static String heldTip(HeldItem item, int count)
	{
		return item.label() + "  x" + count + "\n" + item.effect() + "\nRight-click a creature to give it";
	}

	/**
	 * @param shown the title the player shows, or null
	 * @return {@code Grand Champion}, {@code Master Collector}, {@code Researcher} or {@code Trainer}
	 */
	static String titleName(String shown)
	{
		if (GoGame.TITLE_GRAND_CHAMPION.equals(shown))
			return "Grand Champion";

		if (GoGame.TITLE_RESEARCHER.equals(shown))
			return "Researcher";

		return GoGame.TITLE_MASTER_COLLECTOR.equals(shown) ? "Master Collector" : "Trainer";
	}

	/**
	 * @param progress the walk towards the next jar, in tiles
	 * @return the tooltip of the next-jar strip
	 */
	static String stepsTip(int progress)
	{
		int left = GoGame.TILES_PER_JAR - progress;
		return "Walk " + left + " more " + (left == 1 ? "tile" : "tiles") + " to find a Bronze jar";
	}

	/**
	 * @param state the panel state
	 * @return the jars the page shows: every tier jar, and a specialty jar the player owns or has selected
	 */
	static List<JarType> jarsShown(PanelState state)
	{
		List<JarType> shown = new ArrayList<>();
		for (JarType type : JarType.values())
		{
			Integer owned = state.jars().get(type);
			if (!type.specialty() || owned != null && owned > 0 || type == state.selectedJar())
				shown.add(type);
		}

		return shown;
	}
}
