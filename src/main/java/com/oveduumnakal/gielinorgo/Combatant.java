/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

/** One side of a battle: a species at a level, with the stats that follow from the two. */
final class Combatant
{
	private final String name;
	private final String speciesKey;
	private final CombatType type;
	private final int level;
	private final int maxHp;
	private final int attack;
	private final int defence;
	private final int speed;
	private double hp;
	private boolean gilded;
	private final Species species;
	private int npcId;
	private List<Move> moves;
	private Status status;
	private final Set<String> movesUsed = new HashSet<>();
	private int statusTurns;
	private int venomStep;
	private final MoveEffects effects = new MoveEffects();
	private HeldItem held;
	private boolean eaten;
	private boolean toUseUp;
	private HeldItem raise;

	/**
	 * Builds a fighter.
	 *
	 * @param species the species
	 * @param level the creature level, 1 to 99
	 * @param hpFraction the share of full health it starts with, from 0 to 1
	 */
	Combatant(Species species, int level, double hpFraction)
	{
		this(species, species.name(), level, hpFraction);
	}

	/**
	 * Builds a fighter that goes by another name in the battle lines, such as a nickname.
	 *
	 * @param species the species
	 * @param displayName the name the battle lines use
	 * @param level the creature level, 1 to 99
	 * @param hpFraction the share of full health it starts with, from 0 to 1
	 */
	Combatant(Species species, String displayName, int level, double hpFraction)
	{
		this(species, displayName, level, hpFraction, StatRolls.AVERAGE);
	}

	/**
	 * Builds a fighter with rolls and a temperament, under the species name.
	 *
	 * @param species the species
	 * @param level the creature level, 1 to 99
	 * @param hpFraction the share of full health it starts with, from 0 to 1
	 * @param rolls the creature's rolls and temperament
	 */
	Combatant(Species species, int level, double hpFraction, StatRolls rolls)
	{
		this(species, species.name(), level, hpFraction, rolls);
	}

	/**
	 * Builds a fighter with rolls and a temperament that goes by another name in the battle lines.
	 *
	 * @param species the species
	 * @param displayName the name the battle lines use
	 * @param level the creature level, 1 to 99
	 * @param hpFraction the share of full health it starts with, from 0 to 1
	 * @param rolls the creature's rolls and temperament; {@link StatRolls#AVERAGE} leaves every stat as it was
	 */
	Combatant(Species species, String displayName, int level, double hpFraction, StatRolls rolls)
	{
		double tier = tier(species.level());
		this.name = displayName;
		this.species = species;
		this.speciesKey = species.key();
		this.type = species.style();
		this.moves = Collections.singletonList(Move.basic(species.style()));
		this.level = level;
		this.maxHp = scaled(20 + 2.0 * level + tier * level / 2.0, Stat.HEALTH, rolls);
		this.attack = scaled(5 + level / 2.0 + tier * level / 8.0, Stat.ATTACK, rolls);
		this.defence = scaled(5 + level / 2.0 + tier * level / 10.0, Stat.DEFENCE, rolls);
		this.speed = scaled(5 + level / 2, Stat.SPEED, rolls);
		this.hp = maxHp * Math.max(0.0, Math.min(1.0, hpFraction));
	}

	/**
	 * How much a species' combat level adds to its stats: one, plus one for each time the combat level doubles. A
	 * stronger species stays stronger, but by far less than its combat level suggests, so a weak one is still of use.
	 * Uses {@link StrictMath}, which gives the same digits on every computer: both players of a friend battle work
	 * the stats out for themselves.
	 *
	 * @param combatLevel the species' combat level
	 * @return the factor the creature level is multiplied by, at least 1
	 */
	static double tier(int combatLevel)
	{
		return 1 + StrictMath.log(Math.max(1, combatLevel)) / StrictMath.log(2);
	}

	/**
	 * Applies the species' factor, then the creature's rolls and temperament, to a stat the level formula gave.
	 *
	 * @param base the stat from the species level and the creature level
	 * @param stat which stat it is
	 * @param rolls the creature's rolls and temperament
	 * @return the stat, rounded
	 */
	private int scaled(double base, Stat stat, StatRolls rolls)
	{
		return (int) Math.round(base * species.factor(stat) * rolls.factor(stat));
	}

	/** @return the name the battle lines use: the species name, or a nickname */
	String name()
	{
		return name;
	}

	/** @return the key of the species, so a battle that is acted out on screen can draw it */
	String speciesKey()
	{
		return speciesKey;
	}

	/**
	 * Notes that this fighter is a gilded creature. It only changes how the fighter is drawn, never a stat.
	 *
	 * @param shining whether the creature is gilded
	 * @return this fighter
	 */
	Combatant gilded(boolean shining)
	{
		this.gilded = shining;
		return this;
	}

	/**
	 * Notes which NPC the creature was caught as, so it is drawn like the variant that was caught. It only changes
	 * how the fighter is drawn, never a stat.
	 *
	 * @param saved the creature's saved NPC id, 0 when unknown
	 * @return this fighter
	 */
	Combatant npc(int saved)
	{
		this.npcId = species.npcIdFor(saved);
		return this;
	}

	/** @return the NPC id to draw the creature with, 0 when it has none: a creature with no source NPC is the first */
	int npcId()
	{
		return npcId;
	}

	/** @return whether the creature is gilded, so it is drawn gold */
	boolean isGilded()
	{
		return gilded;
	}

	/** @return the combat style */
	CombatType type()
	{
		return type;
	}

	/**
	 * Gives the fighter its moves. A fighter that is never given any fights with one basic attack of its own style,
	 * which is the one attack every creature had before moves existed.
	 *
	 * @param known the moves, in the order the creature knows them; null or empty keeps the basic attack
	 * @return this fighter
	 */
	Combatant moves(List<Move> known)
	{
		if (known != null && !known.isEmpty())
			this.moves = Collections.unmodifiableList(new ArrayList<>(known));

		return this;
	}

	/** @return the moves the fighter can use, in the order it knows them; never empty */
	List<Move> moves()
	{
		return moves;
	}

	/** @return the creature level */
	int level()
	{
		return level;
	}

	/** @return health when fully rested */
	int maxHp()
	{
		return maxHp;
	}

	/** @return the attack stat */
	int attack()
	{
		return attack;
	}

	/** @return the defence stat */
	int defence()
	{
		return defence;
	}

	/** @return the speed stat: the higher one attacks first */
	int speed()
	{
		return speed;
	}

	/** @return the effects of support moves on the fighter in this battle */
	MoveEffects effects()
	{
		return effects;
	}

	/** @return attack with the raises and lowerings that are on */
	double attackNow()
	{
		return attack * effects.attackFactor() * (raise == HeldItem.CADAVA_BERRIES ? HeldRules.BERRY_RAISE : 1.0);
	}

	/** @return defence with the raises and lowerings that are on */
	double defenceNow()
	{
		return defence * effects.defenceFactor() * (raise == HeldItem.DWELLBERRIES ? HeldRules.BERRY_RAISE : 1.0);
	}

	/** @return speed with the raises and lowerings that are on */
	double speedNow()
	{
		return speed * effects.speedFactor();
	}

	/** @return health left */
	double hp()
	{
		return hp;
	}

	/** @return the share of full health left, from 0 to 1 */
	double hpFraction()
	{
		return Math.max(0.0, hp / maxHp);
	}

	/** @return whether the fighter is out of health */
	boolean fainted()
	{
		return hp <= 0;
	}

	/**
	 * Puts an item in the fighter's hands.
	 *
	 * @param item the item, or null for none
	 * @return this fighter
	 */
	Combatant holding(HeldItem item)
	{
		held = item;
		return this;
	}

	/** @return what the fighter brought into the battle, even once eaten, or null for nothing */
	HeldItem held()
	{
		return held;
	}

	/** @return the berry it still has to eat, or null for none */
	private HeldItem berry()
	{
		return held != null && held.oneUse() && !eaten ? held : null;
	}

	private void eaten()
	{
		eaten = true;
		toUseUp = true;
	}

	/** @return the berry eaten since the last call, which the owner has used up, or null for none */
	HeldItem takeEaten()
	{
		if (!toUseUp)
			return null;

		toUseUp = false;
		return held;
	}

	/**
	 * Eats the berry if now is its moment: below half health for Redberries, Cadava berries and Dwellberries, and
	 * with a status for Jangerberries.
	 *
	 * @return what happened, to follow the fighter's name, or null when nothing did
	 */
	String eat()
	{
		HeldItem berry = berry();
		if (berry == null || fainted())
			return null;

		if (berry == HeldItem.JANGERBERRIES)
		{
			Status cured = status;
			if (cured == null)
				return null;

			clearStatus();
			eaten();
			return " ate its " + berry.label() + " and is cured of " + cured.noun();
		}

		if (hpFraction() >= HeldRules.EAT_BELOW)
			return null;

		if (berry == HeldItem.REDBERRIES)
		{
			eaten();
			int healed = heal(HeldRules.BERRY_HEAL);
			return " ate its " + berry.label() + ": +" + healed + " (" + (int) Math.ceil(hp) + "/" + maxHp + ")";
		}

		if (berry != HeldItem.CADAVA_BERRIES && berry != HeldItem.DWELLBERRIES)
			return null;

		eaten();
		raise = berry;
		return " ate its " + berry.label() + (berry == HeldItem.CADAVA_BERRIES ? ": attack up" : ": defence up");
	}

	/**
	 * Lets White berries soften a blow that would knock the fighter out from full health.
	 *
	 * @param damage the damage about to land
	 * @return the damage that lands: all but 1 HP when the berries act, else the damage as it was
	 */
	int endure(int damage)
	{
		if (berry() != HeldItem.WHITE_BERRIES || hp < maxHp || damage < hp || maxHp <= 1)
			return damage;

		eaten();
		return maxHp - 1;
	}

	/**
	 * Lets Poison ivy berries poison whoever has just hit the fighter. They are kept for later when that creature
	 * cannot be poisoned now.
	 *
	 * @param attacker the creature that hit
	 * @param random the source a status draws from
	 * @return whether the attacker is now poisoned
	 */
	boolean sting(Combatant attacker, Random random)
	{
		if (berry() != HeldItem.POISON_IVY_BERRIES || !attacker.afflict(Status.POISON, random))
			return false;

		eaten();
		return true;
	}

	/** @return the health a Cooked meal gives back at the end of this round, which it has now done; 0 for none */
	int meal()
	{
		if (held != HeldItem.COOKED_MEAL || fainted() || hp >= maxHp)
			return 0;

		return heal(HeldRules.MEAL_SHARE);
	}

	/**
	 * @param style the style of an attack
	 * @return what the held item multiplies its damage by
	 */
	double heldBoost(CombatType style)
	{
		return held != null && held.style() == style ? HeldRules.STYLE_BOOST : 1.0;
	}

	/** Drops what only lasts while the fighter is in the fight, such as a berry's raised attack. */
	void leaveFight()
	{
		raise = null;
		effects.clear();
	}

	/** Takes the fighter out of the battle, for a duel that ran out of turns. */
	void knockOut()
	{
		hp = 0;
	}

	/**
	 * Takes damage.
	 *
	 * @param damage the health to remove
	 */
	void hit(int damage)
	{
		hp = Math.max(0, hp - damage);
	}

	/** @return the fighter's species */
	Species species()
	{
		return species;
	}

	/**
	 * Notes that the fighter has used a move, for the research tasks.
	 *
	 * @param move the move's name, or null for the basic attack
	 */
	void used(String move)
	{
		if (move != null)
			movesUsed.add(move);
	}

	/**
	 * @param move a move's name
	 * @return whether the fighter has used it in this battle
	 */
	boolean hasUsed(String move)
	{
		return movesUsed.contains(move);
	}

	/** @return the status the fighter has, or null for none */
	Status status()
	{
		return status;
	}

	/** @return the turns the fighter's status has left, 0 for none */
	int statusTurns()
	{
		return statusTurns;
	}

	/** @return how many venom ticks have landed, which sets how hard the next one hits */
	int venomStep()
	{
		return venomStep;
	}

	/** @return the traits of the fighter's species, in a set the caller may change */
	Set<Trait> traits()
	{
		return species.traits();
	}

	/**
	 * Tells whether a status could be put on the fighter now: it has none and its traits do not block it.
	 *
	 * @param wanted the status
	 * @return true when {@link #afflict} would put it on: the fighter has no status, is not immune and no ward of
	 *     Purify is on
	 */
	boolean canAfflict(Status wanted)
	{
		boolean charmed = held == HeldItem.ANTIPOISON_CHARM && (wanted == Status.POISON || wanted == Status.VENOM);
		return status == null && !charmed && !effects.warded() && !wanted.blockedBy(species.traits());
	}

	/**
	 * Puts a status on the fighter. A fighter that already has one keeps it, and one that is immune stays free. A
	 * freeze draws once, to roll whether it lasts one turn or two.
	 *
	 * @param wanted the status
	 * @param random the source of the freeze length
	 * @return whether the status was put on
	 */
	boolean afflict(Status wanted, Random random)
	{
		if (!canAfflict(wanted))
			return false;

		status = wanted;
		venomStep = 0;
		statusTurns = wanted == Status.FREEZE ? 1 + random.nextInt(2) : wanted.turns();
		return true;
	}

	/** Takes the status away, as a switch, a cure or the end of a pairing does. */
	void clearStatus()
	{
		status = null;
		statusTurns = 0;
		venomStep = 0;
	}

	/**
	 * Ends a round for a fighter: a damaging status takes its health and runs down by one round, and ends when its
	 * rounds are up. A fighter with no such status takes nothing.
	 *
	 * @return the health taken, 0 when none
	 */
	int endOfRound()
	{
		if (status == null || !status.damaging())
			return 0;

		int damage = status.roundDamage(maxHp, venomStep);
		venomStep++;
		hit(damage);
		if (--statusTurns <= 0)
			clearStatus();

		return damage;
	}

	/**
	 * Asks whether the fighter loses its turn. A freeze always does, and a stun does half the time with one draw;
	 * either runs down by one turn and ends when its turns are up. Any other status, or none, never does and draws
	 * nothing.
	 *
	 * @param random the source of the stun roll
	 * @return true when the fighter cannot move this turn
	 */
	boolean skipsTurn(Random random)
	{
		if (status == null || !status.skipping())
			return false;

		boolean skip = status == Status.FREEZE || random.nextDouble() < Status.STUN_SKIP_CHANCE;
		if (--statusTurns <= 0)
			clearStatus();

		return skip;
	}

	/**
	 * Restores health, as a salve does. Health never goes above full.
	 *
	 * @param share the share of full health to restore, from 0 to 1
	 * @return the health restored, a whole number of points
	 */
	int heal(double share)
	{
		double before = hp;
		hp = Math.min(maxHp, hp + share * maxHp);
		return (int) Math.round(hp - before);
	}

	/**
	 * Brings a fainted fighter back, as a Revive draught does.
	 *
	 * @param share the share of full health it comes back with
	 */
	void revive(double share)
	{
		hp = Math.max(hp, maxHp * Math.max(0.0, Math.min(1.0, share)));
	}
}
