/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The effects of support moves on one creature during a battle (issue 520): raised or lowered stats, a prayer, a
 * life drain, a ward against statuses, a taunt, and how many times each healing move was used. Effects end when the
 * creature leaves the fight ({@link #clear}); heal uses last the whole battle, or the whole Elite run when the run
 * shares its count ({@link #shareUses}). Nothing here is saved.
 */
final class MoveEffects
{
	/** One effect that is on, with the rounds it has left. */
	private static final class Active
	{
		private final Move move;
		private final Support what;
		private int turns;
		private boolean fresh;

		private Active(Move move, Support what)
		{
			this.move = move;
			this.what = what;
			this.turns = what.turns();
			this.fresh = what.kind() != Support.Kind.REGEN;
		}
	}

	private final List<Active> on = new ArrayList<>();
	private Map<String, Integer> used = new HashMap<>();
	private int acted;

	/**
	 * Makes heal uses count against a shared tally, so the Elite run carries them from battle to battle.
	 *
	 * @param tally the uses so far by move id; it is written to as moves are used
	 */
	void shareUses(Map<String, Integer> tally)
	{
		if (tally != null)
			this.used = tally;
	}

	/**
	 * @param move a move
	 * @return how many more times it can be used, or {@link Integer#MAX_VALUE} for no limit
	 */
	int usesLeft(Move move)
	{
		Support what = move.support();
		if (what == null || what.uses() == 0 || move.id() == null)
			return Integer.MAX_VALUE;

		return Math.max(0, what.uses() - used.getOrDefault(move.id(), 0));
	}

	/**
	 * Counts one use of a move with a use limit.
	 *
	 * @param move the move
	 */
	void spend(Move move)
	{
		Support what = move.support();
		if (what != null && what.uses() > 0 && move.id() != null)
			used.merge(move.id(), 1, Integer::sum);
	}

	/** @return how many times the creature acted since it entered the fight */
	int acted()
	{
		return acted;
	}

	/** Counts one action of the creature. */
	void act()
	{
		acted++;
	}

	/**
	 * @param what an effect
	 * @return whether the same effect is on already
	 */
	boolean has(Support what)
	{
		String key = what.key();
		for (Active one : on)
		{
			if (one.what.key().equals(key))
				return true;
		}

		return false;
	}

	/**
	 * Puts an effect on. A new prayer takes the place of another prayer.
	 *
	 * @param move the move that made it
	 */
	void add(Move move)
	{
		Support what = move.support();
		if (what == null)
			return;

		if (what.kind() == Support.Kind.PRAY)
			on.removeIf(one -> one.what.kind() == Support.Kind.PRAY);

		on.add(new Active(move, what));
	}

	/** @return the factor on attack */
	double attackFactor()
	{
		double factor = 1.0;
		for (Active one : on)
			factor *= 1.0 + one.what.attack();

		return Math.max(0.1, factor);
	}

	/** @return the factor on defence */
	double defenceFactor()
	{
		double factor = 1.0;
		for (Active one : on)
			factor *= 1.0 + one.what.defence();

		return Math.max(0.1, factor);
	}

	/** @return the factor on speed */
	double speedFactor()
	{
		double factor = 1.0;
		for (Active one : on)
			factor *= 1.0 + one.what.speed();

		return Math.max(0.1, factor);
	}

	/** @return the factor on the chance to hit */
	double accuracyFactor()
	{
		double factor = 1.0;
		for (Active one : on)
			factor *= 1.0 + one.what.accuracy();

		return Math.max(0.1, factor);
	}

	/**
	 * @param style the style of a hit on the creature
	 * @return the factor a prayer puts on its damage, 1 when no prayer covers it
	 */
	double guardAgainst(CombatType style)
	{
		for (Active one : on)
		{
			Support.Guard guard = one.what.guard();
			if (one.what.kind() == Support.Kind.PRAY && guard != null && guard.covers(style))
				return 1.0 - Support.GUARD_CUT;
		}

		return 1.0;
	}

	/** @return the prayer that is on, or null */
	Support.Guard prayer()
	{
		for (Active one : on)
		{
			if (one.what.kind() == Support.Kind.PRAY)
				return one.what.guard();
		}

		return null;
	}

	/** @return whether a ward keeps new statuses off */
	boolean warded()
	{
		return any(Support.Kind.PURIFY);
	}

	/** @return whether the creature is taunted into plain attacks */
	boolean taunted()
	{
		return any(Support.Kind.TAUNT);
	}

	private boolean any(Support.Kind kind)
	{
		for (Active one : on)
		{
			if (one.what.kind() == kind)
				return true;
		}

		return false;
	}

	/** @return the share of full health a life drain heals this round, 0 for none */
	double regen()
	{
		double share = 0;
		for (Active one : on)
		{
			if (one.what.kind() == Support.Kind.REGEN)
				share += one.what.heal();
		}

		return share;
	}

	/**
	 * Ends a round: every effect loses a round, except one put on during it, and the ones that run out end.
	 *
	 * @return the names of the moves whose effects ended
	 */
	List<String> endRound()
	{
		List<String> ended = new ArrayList<>();
		Iterator<Active> each = on.iterator();
		while (each.hasNext())
		{
			Active one = each.next();
			if (one.fresh)
			{
				one.fresh = false;
				continue;
			}

			if (--one.turns <= 0)
			{
				each.remove();
				ended.add(one.move.name());
			}
		}

		return ended;
	}

	/** Ends every effect, as the creature leaves the fight. Heal uses are kept. */
	void clear()
	{
		on.clear();
		acted = 0;
	}

	/** @return whether any effect is on */
	boolean any()
	{
		return !on.isEmpty();
	}

	/** @return the tags of the effects that are on, such as "ATK+ PRAY", or an empty text */
	String tags()
	{
		Set<String> tags = new LinkedHashSet<>();
		for (Active one : on)
			tags.addAll(one.what.tags());

		return String.join(" ", tags);
	}
}
