/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/** One owned creature as the side panel shows it. Immutable, so it can cross from the game thread to the UI. */
final class CreatureView
{
	private final String name;
	private final int level;
	private final double xpProgress;
	private final double hpFraction;
	private final Rarity rarity;
	private final CombatType type;
	private final boolean gilded;
	private final String nickname;
	private HeldItem held;
	private final StatRolls rolls;
	private final int npcId;
	private final List<Move> moves;
	private final List<Move> pending;
	private final int hearts;
	private final String evolvesWhen;
	private final Species species;
	private Gender gender;
	private String examine;
	private String growsInto;
	private String nextForm;
	private boolean fainted;
	private long caughtAtMs;
	private String origin;
	private int[] stats;

	CreatureView(String name, int level, double xpProgress, double hpFraction, Rarity rarity, CombatType type,
		boolean gilded, String nickname)
	{
		this(name, level, xpProgress, hpFraction, rarity, type, gilded, nickname, StatRolls.AVERAGE);
	}

	CreatureView(String name, int level, double xpProgress, double hpFraction, Rarity rarity, CombatType type,
		boolean gilded, String nickname, StatRolls rolls)
	{
		this(name, level, xpProgress, hpFraction, rarity, type, gilded, nickname, rolls, 0);
	}

	CreatureView(String name, int level, double xpProgress, double hpFraction, Rarity rarity, CombatType type,
		boolean gilded, String nickname, StatRolls rolls, int npcId)
	{
		this(name, level, xpProgress, hpFraction, rarity, type, gilded, nickname, rolls, npcId,
			Collections.emptyList(), Collections.emptyList());
	}

	CreatureView(String name, int level, double xpProgress, double hpFraction, Rarity rarity, CombatType type,
		boolean gilded, String nickname, StatRolls rolls, int npcId, List<Move> moves, List<Move> pending)
	{
		this(name, level, xpProgress, hpFraction, rarity, type, gilded, nickname, rolls, npcId, moves, pending, 0,
			null);
	}

	/**
	 * Describes a creature with its moves.
	 *
	 * @param name the species name
	 * @param level the creature level
	 * @param xpProgress progress to the next level, from 0 to 1
	 * @param hpFraction the share of full health
	 * @param rarity the species' rarity
	 * @param type the species' combat style
	 * @param gilded whether it is gilded
	 * @param nickname its nickname, or null
	 * @param rolls its rolls and temperament
	 * @param npcId the NPC id its portrait is drawn from, or 0
	 * @param moves the moves it knows, in the order learned
	 * @param pending the moves that wait for a choice, oldest first
	 * @param hearts its bond hearts, 0 to {@value BondRules#MAX_HEARTS}
	 */
	CreatureView(String name, int level, double xpProgress, double hpFraction, Rarity rarity, CombatType type,
		boolean gilded, String nickname, StatRolls rolls, int npcId, List<Move> moves, List<Move> pending,
		int hearts)
	{
		this(name, level, xpProgress, hpFraction, rarity, type, gilded, nickname, rolls, npcId, moves, pending, hearts,
			null);
	}

	/**
	 * Describes a creature with its moves, its bond and what it is waiting to evolve.
	 *
	 * @param name the species name
	 * @param level the creature level
	 * @param xpProgress progress to the next level, from 0 to 1
	 * @param hpFraction the share of full health
	 * @param rarity the species' rarity
	 * @param type the species' combat style
	 * @param gilded whether it is gilded
	 * @param nickname its nickname, or null
	 * @param rolls its rolls and temperament
	 * @param npcId the NPC id its portrait is drawn from, or 0
	 * @param moves the moves it knows, in the order learned
	 * @param pending the moves that wait for a choice, oldest first
	 * @param hearts its bond hearts, 0 to {@value BondRules#MAX_HEARTS}
	 * @param evolvesWhen what it has the level for but not the condition, such as {@code Evolves at night}, or null
	 */
	CreatureView(String name, int level, double xpProgress, double hpFraction, Rarity rarity, CombatType type,
		boolean gilded, String nickname, StatRolls rolls, int npcId, List<Move> moves, List<Move> pending,
		int hearts, String evolvesWhen)
	{
		this(name, level, xpProgress, hpFraction, rarity, type, gilded, nickname, rolls, npcId, moves, pending, hearts,
			evolvesWhen, null);
	}

	private CreatureView(String name, int level, double xpProgress, double hpFraction, Rarity rarity, CombatType type,
		boolean gilded, String nickname, StatRolls rolls, int npcId, List<Move> moves, List<Move> pending,
		int hearts, String evolvesWhen, Species species)
	{
		this.hearts = hearts;
		this.evolvesWhen = evolvesWhen;
		this.species = species;
		this.moves = Collections.unmodifiableList(new ArrayList<>(moves));
		this.pending = Collections.unmodifiableList(new ArrayList<>(pending));
		this.npcId = npcId;
		this.rolls = rolls;
		this.gilded = gilded;
		this.nickname = nickname;
		this.name = name;
		this.level = level;
		this.xpProgress = xpProgress;
		this.hpFraction = hpFraction;
		this.rarity = rarity;
		this.type = type;
	}

	/** @return its bond hearts, 0 to {@value BondRules#MAX_HEARTS} */
	int hearts()
	{
		return hearts;
	}

	/**
	 * Attaches the species, so the card can say what it is good at.
	 *
	 * @param shaped the species of the creature, or null
	 * @return a copy of this view that knows its species
	 */
	CreatureView withSpecies(Species shaped)
	{
		return copyExtras(new CreatureView(name, level, xpProgress, hpFraction, rarity, type, gilded, nickname,
			rolls, npcId, moves, pending, hearts, evolvesWhen, shaped));
	}

	/**
	 * Attaches the gender, which the painted window shows with its own icon.
	 *
	 * @param shown the creature's gender, or null to show none
	 * @return a copy of this view that knows its gender
	 */
	CreatureView withGender(Gender shown)
	{
		CreatureView copy = withSpecies(species);
		copy.gender = shown;
		return copy;
	}

	/**
	 * Attaches the words the Summary page shows besides the numbers.
	 *
	 * @param examineText the wiki's examine line of the species, or null when it has none
	 * @param growsIntoText what the species grows into, such as {@code Grows into Lesser demon (20)}, or null
	 * @return a copy of this view with the words
	 */
	CreatureView withDetails(String examineText, String growsIntoText)
	{
		CreatureView copy = withSpecies(species);
		copy.examine = examineText;
		copy.growsInto = growsIntoText;
		return copy;
	}

	/**
	 * Attaches the next form the species grows into, for the Summary's "Grows into..." line.
	 *
	 * @param name the next form's name, or {@link SummaryContent#UNKNOWN_FORM} when the player has neither seen nor
	 *        caught it, or null when the species does not evolve
	 * @return a copy of this view with the next form
	 */
	CreatureView withNextForm(String name)
	{
		CreatureView copy = withSpecies(species);
		copy.nextForm = name;
		return copy;
	}

	/**
	 * Marks the creature as fainted, as {@link Creature#fainted} says; the window dresses a fainted row.
	 *
	 * @param down whether the creature is fainted
	 * @return a copy of this view with the mark
	 */
	CreatureView withFainted(boolean down)
	{
		CreatureView copy = withSpecies(species);
		copy.fainted = down;
		return copy;
	}

	/**
	 * Replaces the health, for a battle that is still being shown. No health left marks the creature fainted.
	 *
	 * @param fraction the share of full health, from 0 to 1
	 * @return a copy of this view with that health
	 */
	CreatureView withHealthNow(double fraction)
	{
		CreatureView copy = copyExtras(new CreatureView(name, level, xpProgress, fraction, rarity, type, gilded,
			nickname, rolls, npcId, moves, pending, hearts, evolvesWhen, species));
		copy.fainted = fainted || fraction <= 0;
		return copy;
	}

	/**
	 * Attaches the time the creature was caught, which the Storage sort by date caught reads.
	 *
	 * @param ms the catch time in epoch milliseconds, or 0 when unknown
	 * @return a copy of this view that knows when it was caught
	 */
	CreatureView withCaught(long ms)
	{
		CreatureView copy = withSpecies(species);
		copy.caughtAtMs = ms;
		return copy;
	}

	/**
	 * Names this creature among the others for as long as it is owned, through XP, level, nickname and evolution.
	 *
	 * @return a key made of when it was caught and what it rolled
	 */
	String identity()
	{
		return caughtAtMs + "/" + rolls.hashCode();
	}

	/**
	 * Attaches the creature's real stat numbers, which the Summary shows beside each bar.
	 *
	 * @param health its health when fully rested
	 * @param attack its attack
	 * @param defence its defence
	 * @param speed its speed
	 * @return a copy of this view that knows its stat numbers
	 */
	CreatureView withStats(int health, int attack, int defence, int speed)
	{
		CreatureView copy = withSpecies(species);
		copy.stats = new int[] {health, attack, defence, speed};
		return copy;
	}

	/**
	 * Notes what this creature holds.
	 *
	 * @param item the item, or null for nothing
	 * @return a copy of this view that knows it
	 */
	CreatureView withHeld(HeldItem item)
	{
		CreatureView copy = withSpecies(species);
		copy.held = item;
		return copy;
	}

	/** @return what the creature holds, or null for nothing */
	HeldItem held()
	{
		return held;
	}

	/**
	 * Notes where this creature came from.
	 *
	 * @param text the creature's {@link Origin}, or null for none
	 * @return a copy of this view that knows its origin
	 */
	CreatureView withOrigin(String text)
	{
		CreatureView copy = withSpecies(species);
		copy.origin = text;
		return copy;
	}

	/** @return the creature's {@link Origin}, or null when it has none or the view was built without it */
	String origin()
	{
		return origin;
	}

	private CreatureView copyExtras(CreatureView copy)
	{
		copy.origin = origin;
		copy.held = held;
		copy.caughtAtMs = caughtAtMs;
		copy.stats = stats;
		copy.gender = gender;
		copy.examine = examine;
		copy.growsInto = growsInto;
		copy.nextForm = nextForm;
		copy.fainted = fainted;
		return copy;
	}

	/** @return when the creature was caught in epoch milliseconds, or 0 when the view was built without it */
	long caughtAtMs()
	{
		return caughtAtMs;
	}

	/**
	 * @return a copy of the stat numbers in the order health, attack, defence, speed, or null when the view was built
	 *         without them
	 */
	int[] stats()
	{
		return stats == null ? null : stats.clone();
	}

	/** @return the creature's gender, or null when the view was built without one */
	Gender gender()
	{
		return gender;
	}

	/** @return the species' examine line, or null when it has none */
	String examine()
	{
		return examine;
	}

	/** @return what the species grows into, or null when the view was built without it */
	String growsInto()
	{
		return growsInto;
	}

	/** @return the next form's name or {@code ???}, or null when the species does not evolve or the view lacks it */
	String nextForm()
	{
		return nextForm;
	}

	/** @return whether the creature has fainted */
	boolean fainted()
	{
		return fainted;
	}

	/** @return the traits of the species, the combat style's first, or an empty list when the species is unknown */
	List<Trait> traits()
	{
		return species == null ? Collections.emptyList() : new ArrayList<>(species.traits());
	}

	/** @return up to two words for what the species is good or bad at, such as {@code Tough, Fast}; may be empty */
	String speciesWords()
	{
		return species == null ? "" : String.join(", ", species.words(2));
	}

	/** @return the species' first word, for the cramped card line; empty when it has none */
	String speciesWord()
	{
		return species == null || species.words(1).isEmpty() ? "" : species.words(1).get(0);
	}

	/** @return what the species does to each stat, such as {@code Health +12% · Attack -5%}; empty without data */
	String speciesFactors()
	{
		return species == null ? "" : species.describeFactors();
	}

	/** @return the species name, which stays the species name even when there is a nickname */
	String name()
	{
		return name;
	}

	/** @return what the creature waits for before it evolves, such as {@code Evolves at night}, or null */
	String evolvesWhen()
	{
		return evolvesWhen;
	}

	/** @return the NPC id its portrait is drawn from, or 0 for the species' first */
	int npcId()
	{
		return npcId;
	}

	/** @return the moves it knows, in the order learned; empty when the game has no moves */
	List<Move> moves()
	{
		return moves;
	}

	/** @return the moves that wait for the player to forget one or skip, oldest first */
	List<Move> pending()
	{
		return pending;
	}

	/** @return the nickname the player gave it, or null when it has none */
	String nickname()
	{
		return nickname;
	}

	/** @return the creature's rolls and temperament */
	StatRolls rolls()
	{
		return rolls;
	}

	/** @return the one-word rating of its rolls */
	StatRolls.Rating rating()
	{
		return rolls.rating();
	}

	/** @return the name of its temperament, such as Brave */
	String temperamentLabel()
	{
		return rolls.temperament().label();
	}

	/** @return what its temperament does, such as {@code +10% Speed, -10% Health}, or {@code no effect} */
	String temperamentEffect()
	{
		return rolls.temperament().effect();
	}

	/** @return its rolls with the net percentage each stat gets, as two HTML lines */
	String rollsNetLines()
	{
		return rolls.describeNet();
	}

	/** @return its four rolls as a line, such as {@code Health +3 · Attack -1 · Defence 0 · Speed +5} */
	String rollsLine()
	{
		return rolls.describe();
	}

	/** @return the creature level, 1 to 99 */
	int level()
	{
		return level;
	}

	/** @return progress to the next level, from 0 to 1 */
	double xpProgress()
	{
		return xpProgress;
	}

	/** @return the share of full health, from 0 to 1 */
	double hpFraction()
	{
		return hpFraction;
	}

	/** @return the species' rarity tier */
	Rarity rarity()
	{
		return rarity;
	}

	/** @return the species' combat style */
	CombatType type()
	{
		return type;
	}

	/** @return whether this is a rare gilded creature */
	boolean gilded()
	{
		return gilded;
	}

	@Override
	public boolean equals(Object other)
	{
		if (this == other)
			return true;

		if (!(other instanceof CreatureView))
			return false;

		CreatureView that = (CreatureView) other;
		return level == that.level
			&& gilded == that.gilded
			&& fainted == that.fainted
			&& Double.compare(xpProgress, that.xpProgress) == 0
			&& Double.compare(hpFraction, that.hpFraction) == 0
			&& rarity == that.rarity
			&& type == that.type
			&& Objects.equals(name, that.name)
			&& Objects.equals(nickname, that.nickname)
			&& npcId == that.npcId
			&& hearts == that.hearts
			&& moves.equals(that.moves)
			&& pending.equals(that.pending)
			&& Objects.equals(evolvesWhen, that.evolvesWhen)
			&& Objects.equals(nextForm, that.nextForm)
			&& caughtAtMs == that.caughtAtMs
			&& Objects.equals(origin, that.origin)
			&& rolls.equals(that.rolls);
	}

	/**
	 * Tells whether another view shows the same creature. A creature keeps its identity while it trains, so only what
	 * never changes counts: its species, rarity, type, rolls and the time it was caught. Level, experience, health,
	 * moves, hearts, gilding, the nickname and the evolution hints change on their own or by the player's hand and are
	 * left out, or a creature that gained experience would no longer be itself.
	 *
	 * @param that the other view
	 * @return true when both are the same creature, whatever has changed on it since
	 */
	boolean sameCreature(CreatureView that)
	{
		return rarity == that.rarity
			&& type == that.type
			&& Objects.equals(name, that.name)
			&& npcId == that.npcId
			&& caughtAtMs == that.caughtAtMs
			&& rolls.equals(that.rolls);
	}

	@Override
	public int hashCode()
	{
		return Objects.hash(name, level, xpProgress, hpFraction, rarity, type, gilded, nickname, rolls, npcId, moves,
			pending, hearts, fainted);
	}
}
