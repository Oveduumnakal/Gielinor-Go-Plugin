/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * The things a creature can hold into battle, one each. Five boost one combat style, two help for a whole battle, and
 * the berries act once and are then used up. Held items are found, never bought, and cannot be traded. Saves keep
 * them by {@link #name()}, so a constant must never be renamed.
 */
enum HeldItem
{
	HONING_STEEL("Honing steel", "Stab moves hit 10% harder", "CRAFTING", CombatType.STAB),
	WHETSTONE("Whetstone", "Slash moves hit 10% harder", "SMITHING", CombatType.SLASH),
	MAUL_WEIGHT("Maul weight", "Crush moves hit 10% harder", "MINING", CombatType.CRUSH),
	FLETCHING_KIT("Fletching kit", "Ranged moves hit 10% harder", "FLETCHING", CombatType.RANGED),
	RUNE_POUCH("Rune pouch", "Magic moves hit 10% harder", "RUNECRAFT", CombatType.MAGIC),
	COOKED_MEAL("Cooked meal", "Heals 1/16 of full health after each round", "COOKING", (CombatType) null),
	ANTIPOISON_CHARM("Antipoison charm", "Cannot be poisoned or envenomed", "HERBLORE", (CombatType) null),
	REDBERRIES("Redberries", "Below half health: heals 25%, once", BerryShapes.Berry.RED, 10),
	CADAVA_BERRIES("Cadava berries", "Below half health: attack +25% until it leaves", BerryShapes.Berry.CADAVA, 22),
	DWELLBERRIES("Dwellberries", "Below half health: defence +25% until it leaves", BerryShapes.Berry.DWELL, 36),
	JANGERBERRIES("Jangerberries", "Cures the first status it gets", BerryShapes.Berry.JANGER, 48),
	WHITE_BERRIES("White berries", "At full health, survives a knockout blow with 1 HP, once",
		BerryShapes.Berry.WHITE, 59),
	POISON_IVY_BERRIES("Poison ivy berries", "Poisons the first creature that hits it", BerryShapes.Berry.POISON_IVY,
		70);

	private static final String FARMING = "FARMING";

	private final String label;
	private final String effect;
	private final String skill;
	private final CombatType style;
	private final BerryShapes.Berry berry;
	private final int farmingLevel;

	HeldItem(String label, String effect, String skill, CombatType style)
	{
		this.label = label;
		this.effect = effect;
		this.skill = skill;
		this.style = style;
		this.berry = null;
		this.farmingLevel = 0;
	}

	HeldItem(String label, String effect, BerryShapes.Berry berry, int farmingLevel)
	{
		this.label = label;
		this.effect = effect;
		this.skill = "FARMING";
		this.style = null;
		this.berry = berry;
		this.farmingLevel = farmingLevel;
	}

	/** @return the name shown to the player */
	String label()
	{
		return label;
	}

	/** @return what it does, in words */
	String effect()
	{
		return effect;
	}

	/** @return the skill whose XP drops can turn it up, as a {@code Skill} enum name */
	String skill()
	{
		return skill;
	}

	/** @return the combat style whose moves it boosts, or null for none */
	CombatType style()
	{
		return style;
	}

	/** @return how the berry looks, or null when it is not a berry */
	BerryShapes.Berry berry()
	{
		return berry;
	}

	/** @return whether it is used up the first time it acts, which every berry is */
	boolean oneUse()
	{
		return berry != null;
	}

	/** @return the Farming level needed to find it, 0 for an item that is not a berry */
	int farmingLevel()
	{
		return farmingLevel;
	}

	/**
	 * Finds an item by its saved name.
	 *
	 * @param name the {@link #name()}, or null
	 * @return the item, or null for none or an unknown name
	 */
	static HeldItem named(String name)
	{
		if (name == null)
			return null;

		for (HeldItem item : values())
		{
			if (item.name().equals(name))
				return item;
		}

		return null;
	}

	/**
	 * Lists what a skill's XP drops can turn up.
	 *
	 * @param skill the skill's enum name, in any letter case
	 * @param farming the player's Farming level, which holds back the better berries
	 * @return the items in enum order; empty when training that skill finds none
	 */
	static List<HeldItem> forSkill(String skill, int farming)
	{
		List<HeldItem> found = new ArrayList<>();
		if (skill == null)
			return found;

		String wanted = skill.toUpperCase(Locale.ROOT);
		for (HeldItem item : values())
		{
			if (item.skill.equals(wanted) && (!FARMING.equals(wanted) || farming >= item.farmingLevel))
				found.add(item);
		}

		return found;
	}

	/**
	 * @param farming the player's Farming level
	 * @return everything a battle win can drop: every item but the berries the player cannot find yet
	 */
	static List<HeldItem> droppable(int farming)
	{
		List<HeldItem> found = new ArrayList<>();
		for (HeldItem item : values())
		{
			if (farming >= item.farmingLevel)
				found.add(item);
		}

		return found;
	}
}
