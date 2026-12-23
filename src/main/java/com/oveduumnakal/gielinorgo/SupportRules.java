/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import java.util.List;

/**
 * The rules of support moves (issue 520): when one fails, and when automatic play uses one. A move whose effect is on
 * already fails and wastes the turn, as does a heal with no uses left or at full health, and a status on a foe that
 * has one or is immune. Automatic play never picks a move that would fail.
 */
final class SupportRules
{
	/** Automatic play heals below this share of full health. */
	static final double HEAL_BELOW = 0.4;

	/** Automatic play starts a life drain only above this share of full health. */
	static final double DRAIN_ABOVE = 0.6;

	/** Automatic play raises, lowers, taunts or afflicts only while the foe has more than this share of its health. */
	static final double FOE_ABOVE = 0.5;

	/** Automatic play taunts when the foe's best move is at least this much stronger than a plain attack. */
	static final double TAUNT_POWER = 1.4;

	private SupportRules()
	{
	}

	/**
	 * Tells why a support move would fail now.
	 *
	 * @param user the creature using it
	 * @param foe the creature it faces
	 * @param move the move, which deals no damage
	 * @return the end of the battle line, such as "it is already on", or null when it works
	 */
	static String failure(Combatant user, Combatant foe, Move move)
	{
		Support what = move.support();
		if (what == null)
			return null;

		switch (what.kind())
		{
			case HEAL:
				if (user.effects().usesLeft(move) <= 0)
					return user.name() + " has no " + move.name() + " left";

				return user.hpFraction() >= 1.0 ? user.name() + " is already at full health" : null;

			case LOWER:
				return foe.effects().has(what) ? foe.name() + " is already affected" : null;

			case TAUNT:
				return foe.effects().has(what) ? foe.name() + " is already taunted" : null;

			case AFFLICT:
				Status wanted = what.status();
				if (wanted == null || foe.status() != null)
					return foe.name() + " already has a status";

				return foe.canAfflict(wanted) ? null : foe.name() + " cannot be " + wanted.past();

			case PURIFY:
				return user.effects().has(what) ? "the ward is already on" : null;

			default:
				return user.effects().has(what) ? "it is already on" : null;
		}
	}

	/**
	 * Picks the support move automatic play uses this turn, if any: it heals when low and a heal would keep it up,
	 * cures its status, prays against the foe's strongest style, drains early, afflicts while the foe is still
	 * healthy, and raises, lowers or taunts on its first turn in the fight while the foe is still healthy; a move that
	 * changes only speed waits for a foe that is faster. It never picks one when it can knock the foe out with an
	 * attack, nor one that would fail.
	 *
	 * @param user the creature choosing
	 * @param foe the creature it faces
	 * @param known the moves it knows
	 * @return the move, or null to attack
	 */
	static Move autoPick(Combatant user, Combatant foe, List<Move> known)
	{
		if (best(user, foe, known) >= foe.hp())
			return null;

		double threat = best(foe, user, foe.moves());
		Move strongest = strongest(foe, user, foe.moves());
		boolean first = user.effects().acted() == 0;
		boolean foeHealthy = foe.hpFraction() > FOE_ABOVE;
		for (Move move : known)
		{
			Support what = move.support();
			if (what == null || failure(user, foe, move) != null)
				continue;

			if (wanted(what, user, foe, threat, strongest, first, foeHealthy))
				return move;
		}

		return null;
	}

	private static boolean wanted(Support what, Combatant user, Combatant foe, double threat, Move strongest,
		boolean first, boolean foeHealthy)
	{
		switch (what.kind())
		{
			case HEAL:
				double healed = what.heal() * user.maxHp();
				return user.hpFraction() < HEAL_BELOW && threat < user.hp() + healed;

			case PURIFY:
				return user.status() != null;

			case PRAY:
				return strongest != null && what.guard() != null && what.guard().covers(strongest.style())
					&& user.effects().prayer() == null;

			case REGEN:
				return user.effects().acted() < 2 && user.hpFraction() > DRAIN_ABOVE;

			case AFFLICT:
				return foeHealthy;

			case TAUNT:
				return first && foeHealthy && strongest != null && strongest.power() >= TAUNT_POWER;

			default:
				return first && foeHealthy && (!onlySpeed(what) || foe.speedNow() >= user.speedNow());
		}
	}

	/** @return whether a raise or lowering changes only speed, which is worth a turn only against a faster foe */
	private static boolean onlySpeed(Support what)
	{
		return what.speed() != 0 && what.attack() == 0 && what.defence() == 0 && what.accuracy() == 0;
	}

	/**
	 * @param attacker a creature
	 * @param defender the creature it faces
	 * @param known the moves of the attacker
	 * @return the damage its strongest attack would usually do, counting a taunt
	 */
	static double best(Combatant attacker, Combatant defender, List<Move> known)
	{
		Move move = strongest(attacker, defender, known);
		return BattleSim.expectedDamage(attacker, move == null ? Move.basic(attacker.type()) : move, defender);
	}

	private static Move strongest(Combatant attacker, Combatant defender, List<Move> known)
	{
		if (attacker.effects().taunted())
			return Move.basic(attacker.type());

		Move best = null;
		double most = -1;
		for (Move move : known)
		{
			if (!move.damaging())
				continue;

			double damage = BattleSim.expectedDamage(attacker, move, defender);
			if (damage > most)
			{
				most = damage;
				best = move;
			}
		}

		return best;
	}
}
