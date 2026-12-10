/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import java.util.ArrayList;
import java.util.List;

/**
 * What a move that deals no damage does (issue 520): heal, raise the user's stats, pray, lower the foe's stats, put a
 * status on the foe or taunt it. It is read from the {@code support} field of a move in {@code moves.json}, and a
 * move that has one never deals damage. The numbers are shares: an attack of 0.25 is +25%, -0.2 is -20%.
 */
final class Support
{
	/** How much less damage a protection prayer lets through from its style. */
	static final double GUARD_CUT = 0.6;

	/** What a non-damaging move does. */
	enum Kind
	{
		/** Heals the user at once, a limited number of times a battle. */
		HEAL(true),

		/** Heals the user a little at the end of every round, for some rounds. */
		REGEN(true),

		/** Cures the user's status and keeps new ones off for some rounds. */
		PURIFY(true),

		/** Raises the user's stats for some rounds. */
		RAISE(true),

		/** Cuts the damage of one style on the user for some rounds. */
		PRAY(true),

		/** Lowers the foe's stats for some rounds. */
		LOWER(false),

		/** Puts a status on the foe. */
		AFFLICT(false),

		/** Makes the foe use only a plain attack for some rounds. */
		TAUNT(false);

		private final boolean onSelf;

		Kind(boolean onSelf)
		{
			this.onSelf = onSelf;
		}

		/** @return whether the move works on its user, so it cannot miss */
		boolean onSelf()
		{
			return onSelf;
		}
	}

	/** The group of styles a protection prayer guards against. */
	enum Guard
	{
		/** Stab, slash and crush. */
		MELEE,

		/** Ranged. */
		RANGED,

		/** Magic. */
		MAGIC;

		/**
		 * @param style the style of a hit
		 * @return whether this prayer guards against it
		 */
		boolean covers(CombatType style)
		{
			if (style == null)
				return false;

			if (this == MELEE)
				return style.melee();

			return this == RANGED ? style == CombatType.RANGED : style == CombatType.MAGIC;
		}
	}

	private Kind kind;
	private double heal;
	private int uses;
	private int turns;
	private double attack;
	private double defence;
	private double speed;
	private double accuracy;
	private Guard guard;
	private String status;

	/** Used by Gson. */
	Support()
	{
	}

	/**
	 * Makes a support, for tests and for building moves in code.
	 *
	 * @param kind what it does
	 * @param turns the rounds it lasts, for the kinds that last
	 * @return the support, to be filled in with the other setters
	 */
	static Support of(Kind kind, int turns)
	{
		Support made = new Support();
		made.kind = kind;
		made.turns = turns;
		return made;
	}

	/**
	 * Sets how much it heals, for tests.
	 *
	 * @param share the share of full health
	 * @param limit the uses a battle, 0 for no limit
	 * @return this support
	 */
	Support healing(double share, int limit)
	{
		this.heal = share;
		this.uses = limit;
		return this;
	}

	/**
	 * Sets the stat changes, for tests.
	 *
	 * @param attackShare the change to attack
	 * @param defenceShare the change to defence
	 * @param speedShare the change to speed
	 * @param accuracyShare the change to accuracy
	 * @return this support
	 */
	Support changing(double attackShare, double defenceShare, double speedShare, double accuracyShare)
	{
		this.attack = attackShare;
		this.defence = defenceShare;
		this.speed = speedShare;
		this.accuracy = accuracyShare;
		return this;
	}

	/**
	 * Sets the prayer's guard, for tests.
	 *
	 * @param guarded the styles it guards against
	 * @return this support
	 */
	Support guarding(Guard guarded)
	{
		this.guard = guarded;
		return this;
	}

	/**
	 * Sets the status it puts on the foe, for tests.
	 *
	 * @param name the status name
	 * @return this support
	 */
	Support afflicting(String name)
	{
		this.status = name;
		return this;
	}

	/** @return what it does, or null when the data names an unknown kind */
	Kind kind()
	{
		return kind;
	}

	/** @return the share of full health it heals, at once or each round */
	double heal()
	{
		return Math.max(0.0, Math.min(1.0, heal));
	}

	/** @return how many times a battle it can be used, 0 for no limit */
	int uses()
	{
		return Math.max(0, uses);
	}

	/** @return the rounds it lasts, at least 1 */
	int turns()
	{
		return Math.max(1, turns);
	}

	/** @return the change to attack */
	double attack()
	{
		return attack;
	}

	/** @return the change to defence */
	double defence()
	{
		return defence;
	}

	/** @return the change to speed */
	double speed()
	{
		return speed;
	}

	/** @return the change to accuracy */
	double accuracy()
	{
		return accuracy;
	}

	/** @return the styles a prayer guards against, or null */
	Guard guard()
	{
		return guard;
	}

	/** @return the status it puts on the foe, or null */
	Status status()
	{
		return Status.named(status);
	}

	/**
	 * Tells which effect this is, so the same effect is never on a creature twice. Two moves with the same changes
	 * share a key: Intimidate and Weaken both lower attack, so one fails while the other is on.
	 *
	 * @return the key
	 */
	String key()
	{
		if (kind == Kind.PRAY)
			return "PRAY:" + guard;

		if (kind == Kind.RAISE || kind == Kind.LOWER)
			return kind.name() + ":" + sign(attack) + sign(defence) + sign(speed) + sign(accuracy);

		return kind == null ? "" : kind.name();
	}

	private static String sign(double change)
	{
		return change > 0 ? "+" : change < 0 ? "-" : "0";
	}

	/**
	 * The short tags the battle box shows beside a creature's name while the effect is on.
	 *
	 * @return the tags, such as ATK+ or PRAY
	 */
	List<String> tags()
	{
		List<String> tags = new ArrayList<>();
		if (kind == Kind.RAISE || kind == Kind.LOWER)
		{
			addTag(tags, "ATK", attack);
			addTag(tags, "DEF", defence);
			addTag(tags, "SPD", speed);
			addTag(tags, "ACC", accuracy);
		}
		else if (kind == Kind.PRAY)
		{
			tags.add("PRAY");
		}
		else if (kind == Kind.REGEN)
		{
			tags.add("LEECH");
		}
		else if (kind == Kind.PURIFY)
		{
			tags.add("WARD");
		}
		else if (kind == Kind.TAUNT)
		{
			tags.add("TAUNT");
		}

		return tags;
	}

	private static void addTag(List<String> tags, String stat, double change)
	{
		if (change != 0)
			tags.add(stat + (change > 0 ? "+" : "-"));
	}

	/**
	 * Describes the effect for a tooltip.
	 *
	 * @return what it does, in a few words
	 */
	String describe()
	{
		if (kind == null)
			return "does nothing";

		switch (kind)
		{
			case HEAL:
				return "heals " + percent(heal()) + " of full health" + (uses() > 0 ? ", " + uses() + " uses" : "");

			case REGEN:
				return "heals " + percent(heal()) + " of full health each round for " + turns() + " rounds";

			case PURIFY:
				return "cures your status, no new status for " + turns() + " rounds";

			case RAISE:
				return "your " + changes() + " for " + turns() + " rounds";

			case PRAY:
				return percent(GUARD_CUT) + " less " + guardName() + " damage for " + turns() + " rounds";

			case LOWER:
				return "foe's " + changes() + " for " + turns() + " rounds";

			case AFFLICT:
				Status what = status();
				return what == null ? "does nothing" : "puts " + what.noun() + " on the foe";

			default:
				return "foe can only use a plain attack for " + turns() + " rounds";
		}
	}

	/**
	 * Words the stat changes for a battle line.
	 *
	 * @return such as "attack up" or "attack and defence down"
	 */
	String shortChanges()
	{
		List<String> stats = new ArrayList<>();
		addStat(stats, "attack", attack);
		addStat(stats, "defence", defence);
		addStat(stats, "speed", speed);
		addStat(stats, "accuracy", accuracy);
		double sum = attack + defence + speed + accuracy;
		return String.join(" and ", stats) + (sum >= 0 ? " up" : " down");
	}

	private static void addStat(List<String> stats, String stat, double change)
	{
		if (change != 0)
			stats.add(stat);
	}

	private String guardName()
	{
		if (guard == null)
			return "";

		return guard == Guard.MELEE ? "melee" : guard == Guard.RANGED ? "ranged" : "magic";
	}

	private String changes()
	{
		List<String> parts = new ArrayList<>();
		addChange(parts, "attack", attack);
		addChange(parts, "defence", defence);
		addChange(parts, "speed", speed);
		addChange(parts, "accuracy", accuracy);
		return String.join(" and ", parts);
	}

	private static void addChange(List<String> parts, String stat, double change)
	{
		if (change != 0)
			parts.add(stat + " " + (change > 0 ? "+" : "-") + percent(Math.abs(change)));
	}

	private static String percent(double share)
	{
		return Math.round(share * 100) + "%";
	}
}
