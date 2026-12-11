/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/**
 * A battle played one turn at a time. Both teams, the creature of each in the fight and the seeded random source
 * live here, and {@link #step(BattleChoice)} plays one turn for a choice of the player. An automatic battle is a
 * loop that always attacks (see {@link BattleSim}); a battle the player steers is the same loop with a choice
 * from the player. It holds no game client types.
 *
 * <p>A turn is a round: the faster creature attacks, then the other, and the round stops early when one of them
 * faints or when {@link BattleSim#MAX_TURNS} attacks have been made against the same opponent. Who is faster is
 * decided once for each pairing of two creatures, by {@link BattleSim#movesFirst}, the first time they attack.
 *
 * <p>Every attack makes its random calls in this fixed order, and a call that has nothing to decide is not made, so
 * a creature with one move of accuracy 1 and no status makes exactly the calls battles made before moves existed:
 * (1) the stun roll, one draw, only when the attacker is stunned; a frozen or stunned creature that loses its turn
 * makes no other call; (2) the pick of the move, one draw, only when the attacker has more than one move and was not
 * told which to use; the pick is weighted by power times accuracy times the combat triangle against the opposing
 * creature, and every known move keeps a weight above zero; (3) the accuracy
 * roll, one draw, only when the move's accuracy is below 1; (4) the damage spread, one draw, only when the move
 * hits; (5) the effect roll, one draw, only when the move hits, the defender is still up and free of a status, and
 * the move has an effect that could be put on it; (6) the trait roll of a poisonous attacker's melee hit, one draw,
 * only when the hit is still unaffected and the defender can be poisoned; (7) when a freeze was just put on, one
 * {@code nextInt} draw for its length. At the end of a round, poison, venom and burn take health with no draw, the
 * creature that moved first taking its share first.
 *
 * <p>The other choices come first in their turn: a switch, a jar, an item or a run happens before the opposing
 * creature attacks, whoever is faster. A switch costs the turn: the opposing creature attacks the one that stepped
 * in. A switch after a faint is free. An item costs the turn too, and uses no random draw: a salve heals a creature
 * that is up and hurt, a Revive draught brings back one that fainted in this battle, and an Antidote cures poison,
 * venom or burn on the creature in the fight. A jar that does not catch lets the opposing creature attack. Running
 * ends the battle at once.
 */
final class BattleState
{
	/** Decides what a thrown jar does, so the rules of catching stay outside the battle. */
	interface CatchJudge
	{
		/**
		 * Throws a jar at the opposing creature.
		 *
		 * @param jar the jar chosen, or null to let the game pick one
		 * @param foeHealthLeft the share of full health the opposing creature has left, from 0 to 1
		 * @param foeStatus the status the opposing creature has, or null for none
		 * @return what the throw did; {@link CatchOutcome#NO_JARS} and {@link CatchOutcome#FULL} use no turn
		 */
		CatchOutcome throwJar(JarType jar, double foeHealthLeft, Status foeStatus);
	}

	/** How a battle words its lines and what it does to the loser of a pairing. */
	static final class Mode
	{
		/** A single fight between two creatures, as {@link BattleSim#fight} plays it. */
		static final Mode SINGLE = new Mode(true, false, false, false);

		/** A team battle played in one go, as {@link BattleSim#teamFight} plays it. */
		static final Mode TEAM = new Mode(true, true, true, false);

		/** A wild battle the player steers: one opposing creature, a line for every switch. */
		static final Mode WILD = new Mode(true, false, true, true);

		/** A City Champion battle the player steers. */
		static final Mode CHAMPION = new Mode(true, true, true, true);

		private final boolean mineFirstWording;
		private final boolean knockOutLines;
		private final boolean knockOutLoser;
		private final boolean switchLines;

		private Mode(boolean mineFirstWording, boolean knockOutLines, boolean knockOutLoser, boolean switchLines)
		{
			this.mineFirstWording = mineFirstWording;
			this.knockOutLines = knockOutLines;
			this.knockOutLoser = knockOutLoser;
			this.switchLines = switchLines;
		}

		/**
		 * The mode of one duel between two creatures, which keeps no knock-out lines and leaves the loser as it is.
		 *
		 * @param firstIsMine whether the player's side is the first creature, which words the lines
		 * @return the mode
		 */
		static Mode duel(boolean firstIsMine)
		{
			return new Mode(firstIsMine, false, false, false);
		}
	}

	private static final int NONE = -1;

	private final List<Combatant> mine;
	private final List<Combatant> theirs;
	private final Random random;
	private final Mode mode;
	private final CatchJudge judge;
	private int myIndex;
	private int foeIndex;
	private boolean orderKnown;
	private boolean mineFirst;
	private int attacks;
	private int totalAttacks;
	private boolean needsSwitch;
	private boolean foeNeedsSwitch;
	private boolean friendTurns;
	private boolean mineIsFirst = true;
	private int foeMoveChoice = NONE;
	private TurnResult.Status over;
	private List<BattleLine> duelHits = new ArrayList<>();

	/**
	 * Starts a battle with the first creature of each side in the fight.
	 *
	 * @param mine the player's creatures, in the order they fight; their health is changed by the battle
	 * @param theirs the opposing creatures, in the order they fight
	 * @param random the source of damage spread and of the first move on a level tie
	 * @param mode how the lines are worded and what happens to a loser
	 */
	BattleState(List<Combatant> mine, List<Combatant> theirs, Random random, Mode mode)
	{
		this(mine, theirs, random, mode, null);
	}

	/**
	 * Starts a battle in which jars can be thrown.
	 *
	 * @param mine the player's creatures, in the order they fight; their health is changed by the battle
	 * @param theirs the opposing creatures, in the order they fight
	 * @param random the source of damage spread and of the first move on a level tie
	 * @param mode how the lines are worded and what happens to a loser
	 * @param judge decides what a thrown jar does, or null when jars cannot be thrown
	 */
	BattleState(List<Combatant> mine, List<Combatant> theirs, Random random, Mode mode, CatchJudge judge)
	{
		if (mine.isEmpty() || theirs.isEmpty())
			throw new IllegalArgumentException("Both sides need a creature");

		this.mine = new ArrayList<>(mine);
		this.theirs = new ArrayList<>(theirs);
		this.random = random;
		this.mode = mode;
		this.judge = judge;
	}

	/** @return the player's creature in the fight */
	Combatant mine()
	{
		return mine.get(myIndex);
	}

	/** @return the opposing creature in the fight */
	Combatant foe()
	{
		return theirs.get(foeIndex);
	}

	/** @return the place of the player's creature in the fight, in the order the team was given */
	int myIndex()
	{
		return myIndex;
	}

	/** @return the place of the opposing creature in the fight */
	int foeIndex()
	{
		return foeIndex;
	}

	/** @return the player's creatures, in the order they were given */
	List<Combatant> team()
	{
		return Collections.unmodifiableList(mine);
	}

	/** @return the opposing creatures, in the order they were given */
	List<Combatant> opponents()
	{
		return Collections.unmodifiableList(theirs);
	}

	/** @return whether the player must pick the next creature, because the one in the fight fainted */
	boolean needsSwitch()
	{
		return needsSwitch;
	}

	/**
	 * Tells whether the opposing side must pick its next creature, because the one in the fight fainted. Only a
	 * battle played with {@link #step(BattleChoice, BattleChoice)} ever says so; an opposing team of a battle with
	 * one choice a turn steps in by itself.
	 *
	 * @return true while the opposing side owes a free switch
	 */
	boolean foeNeedsSwitch()
	{
		return foeNeedsSwitch;
	}

	/** @return where the battle ended, or null while it goes on */
	TurnResult.Status ended()
	{
		return over;
	}

	/** @return how many attacks have been made against the opponent now in the fight */
	int attacks()
	{
		return attacks;
	}

	/** @return how many attacks have been made in the whole battle */
	int totalAttacks()
	{
		return totalAttacks;
	}

	/** @return the share of its health the opposing creature has lost, from 0 to 1 */
	double foeHealthLost()
	{
		return 1.0 - foe().hpFraction();
	}

	/**
	 * Finds the places of the player's creatures that could step in.
	 *
	 * @return the places, in team order, of every creature that has not fainted and is not in the fight
	 */
	List<Integer> switchTargets()
	{
		List<Integer> places = new ArrayList<>();
		for (int i = 0; i < mine.size(); i++)
		{
			if (i != myIndex && !mine.get(i).fainted())
				places.add(i);
		}

		return places;
	}

	/** @return the place of the first creature of the player's that has not fainted, or -1 when none is left */
	int firstAlive()
	{
		for (int i = 0; i < mine.size(); i++)
		{
			if (!mine.get(i).fainted())
				return i;
		}

		return NONE;
	}

	/**
	 * Plays one turn.
	 *
	 * @param choice what the player does; after a faint only a switch or {@link BattleChoice#leave()} is allowed
	 * @return what happened and where the battle stands
	 * @throws IllegalStateException when the battle is over
	 * @throws IllegalArgumentException when the choice cannot be made now
	 */
	TurnResult step(BattleChoice choice)
	{
		if (over != null)
			throw new IllegalStateException("The battle is over: " + over);

		if (needsSwitch && choice.kind() != BattleChoice.Kind.SWITCH && !choice.sure())
			throw new IllegalArgumentException("A creature must be picked first");

		Turn turn = new Turn();
		switch (choice.kind())
		{
			case ATTACK:
				if (choice.moveIndex() >= mine().moves().size())
					throw new IllegalArgumentException("No such move: " + choice.moveIndex());

				attackRound(turn, choice.moveIndex());
				break;

			case SWITCH:
				switchTo(choice.teamIndex(), turn);
				break;

			case CATCH:
				throwJar(choice.jar(), turn);
				break;

			case RUN:
				run(choice.sure(), turn);
				break;

			default:
				useItem(choice.itemType(), choice.teamIndex(), turn);
				break;
		}

		return turn.result();
	}

	/** What one turn has done so far. */
	private final class Turn
	{
		private final List<BattleLine> lines = new ArrayList<>();
		private final List<BattleLine> hits = new ArrayList<>();
		private Duel duel;
		private boolean used = true;
		private Combatant enteredMine;
		private Combatant enteredFoe;
		private boolean mineFainted;
		private boolean foeFainted;
		private boolean voluntary;
		private boolean voluntaryFoe;
		private CatchOutcome thrown;

		private TurnResult result()
		{
			TurnResult.Status status = over != null ? over
				: needsSwitch ? TurnResult.Status.NEEDS_SWITCH : TurnResult.Status.ONGOING;
			return new TurnResult(status, lines, hits, duel, used, enteredMine, enteredFoe, mineFainted, foeFainted,
				voluntary, thrown, voluntaryFoe);
		}
	}

	private void attackRound(Turn turn, int moveIndex)
	{
		decideOrder();
		attackIfAble(mineFirst, turn, moveIndex);
		attackIfAble(!mineFirst, turn, moveIndex);
		endRound(turn);
		settle(turn);
	}

	private void decideOrder()
	{
		if (orderKnown)
			return;

		mineFirst = mineIsFirst ? BattleSim.movesFirst(mine(), foe(), random)
			: !BattleSim.movesFirst(foe(), mine(), random);
		orderKnown = true;
	}

	/**
	 * Makes one creature's attack, if both can still fight.
	 *
	 * @param mineAttacks whether the player's creature attacks
	 * @param turn the turn to record it in
	 * @param moveIndex the move the player chose, used only when the player's creature attacks; -1 lets it pick
	 */
	private void attackIfAble(boolean mineAttacks, Turn turn, int moveIndex)
	{
		if (mine().fainted() || foe().fainted() || attacks >= BattleSim.MAX_TURNS)
			return;

		Combatant attacker = mineAttacks ? mine() : foe();
		Combatant defender = mineAttacks ? foe() : mine();
		Status held = attacker.status();
		if (attacker.skipsTurn(random))
		{
			note(turn, BattleSim.skipped(attacker, held, wordingOf(mineAttacks)), mineAttacks, held);
			if (attacker.status() == null)
				note(turn, BattleSim.shookOff(attacker, wordingOf(mineAttacks)), mineAttacks, null);

			return;
		}

		if (held != null && attacker.status() == null)
			note(turn, BattleSim.shookOff(attacker, wordingOf(mineAttacks)), mineAttacks, null);

		Move move = pick(attacker, defender, mineAttacks ? moveIndex : foeMoveChoice);
		attacker.effects().act();
		if (attacker.effects().taunted() && !move.plain())
		{
			turn.lines.add(new BattleLine(attacker.name() + " is taunted and can only attack",
				wordingOf(mineAttacks) ? Tone.BAD : Tone.GOOD, wordingOf(mineAttacks)));
			move = Move.basic(attacker.type());
		}

		attacker.used(move.name());
		if (!move.damaging())
		{
			useSupport(mineAttacks, move, turn);
			eatBerry(turn, !mineAttacks);
			return;
		}

		double mineBefore = mine().hpFraction();
		double foeBefore = foe().hpFraction();
		boolean wording = mineAttacks == mode.mineFirstWording;
		BattleLine line;
		Status inflicted = null;
		boolean landed = !misses(attacker, move);
		boolean endured = false;
		if (!landed)
		{
			line = BattleSim.miss(attacker, wording, move);
		}
		else
		{
			int rolled = BattleSim.damage(attacker, move, defender, random);
			int damage = defender.endure(rolled);
			endured = damage < rolled;
			defender.hit(damage);
			line = BattleSim.strike(attacker, defender, damage, wording, move);
			inflicted = rollStatus(attacker, defender, move);
		}

		line = stamped(line, mineBefore, foeBefore);
		turn.hits.add(line);
		turn.lines.add(line);
		duelHits.add(line);
		attacks++;
		totalAttacks++;
		if (endured)
			tellHeld(turn, !mineAttacks, " hung on with its " + HeldItem.WHITE_BERRIES.label(), mine().hpFraction(),
				foe().hpFraction());

		if (inflicted != null)
			note(turn, BattleSim.afflicted(defender, inflicted, wordingOf(!mineAttacks)), !mineAttacks, inflicted);

		if (landed && defender.sting(attacker, random))
			note(turn, BattleSim.afflicted(attacker, Status.POISON, wordingOf(mineAttacks)), mineAttacks,
				Status.POISON);

		eatBerry(turn, !mineAttacks);
		eatBerry(turn, mineAttacks);
	}

	/** Lets a creature eat its berry if what has just happened calls for it, and says so. */
	private void eatBerry(Turn turn, boolean aboutMine)
	{
		double mineBefore = mine().hpFraction();
		double foeBefore = foe().hpFraction();
		String did = (aboutMine ? mine() : foe()).eat();
		if (did != null)
			tellHeld(turn, aboutMine, did, mineBefore, foeBefore);
	}

	/** Adds the line for something a held item did, with the health both creatures had before it. */
	private void tellHeld(Turn turn, boolean aboutMine, String did, double mineBefore, double foeBefore)
	{
		Combatant holder = aboutMine ? mine() : foe();
		BattleLine line = new BattleLine(holder.name() + did, wordingOf(aboutMine) ? Tone.GOOD : Tone.BAD,
			wordingOf(aboutMine), BattleLine.Kind.STATUS);
		record(turn, stamped(tagsNow(line), mineBefore, foeBefore));
	}

	/** Gives a creature with a Cooked meal its health back at the end of a round. */
	private void meal(Turn turn, boolean aboutMine)
	{
		double mineBefore = mine().hpFraction();
		double foeBefore = foe().hpFraction();
		Combatant eater = aboutMine ? mine() : foe();
		int healed = eater.meal();
		if (healed > 0)
			tellHeld(turn, aboutMine, "'s " + HeldItem.COOKED_MEAL.label() + " heals +" + healed + " ("
				+ (int) Math.ceil(eater.hp()) + "/" + eater.maxHp() + ")", mineBefore, foeBefore);
	}

	/**
	 * Rolls whether a move misses: its accuracy, times the attacker's accuracy while a lowering is on. A move that
	 * cannot miss makes no roll, so battles without support moves roll as they always did.
	 */
	private boolean misses(Combatant attacker, Move move)
	{
		double chance = move.accuracy() * attacker.effects().accuracyFactor();
		return chance < 1.0 && random.nextDouble() >= chance;
	}

	/**
	 * Makes a move that deals no damage (issue 520). It fails, wasting the turn, when {@link SupportRules#failure}
	 * says so; a move on the foe can miss; otherwise it heals, cures, puts an effect on its user or on the foe, or puts
	 * a status on the foe. A change of speed lets the order of the next round be decided again.
	 */
	private void useSupport(boolean mineAttacks, Move move, Turn turn)
	{
		Combatant user = mineAttacks ? mine() : foe();
		Combatant target = mineAttacks ? foe() : mine();
		Support what = move.support();
		double mineBefore = mine().hpFraction();
		double foeBefore = foe().hpFraction();
		boolean wording = wordingOf(mineAttacks);
		String failed = SupportRules.failure(user, target, move);
		Status inflicted = null;
		BattleLine line;
		if (failed != null)
		{
			line = BattleSim.supportFailed(user, move, failed, wording);
		}
		else if (!what.kind().onSelf() && misses(user, move))
		{
			line = BattleSim.supportMissed(user, move, wording);
		}
		else
		{
			user.effects().spend(move);
			String outcome = applySupport(user, target, move);
			inflicted = what.kind() == Support.Kind.AFFLICT ? target.status() : null;
			line = BattleSim.supportUsed(user, move, outcome, wording);
			if (what.speed() != 0)
				orderKnown = false;
		}

		record(turn, stamped(tagsNow(line), mineBefore, foeBefore));
		attacks++;
		totalAttacks++;
		if (inflicted != null)
			note(turn, BattleSim.afflicted(target, inflicted, wordingOf(!mineAttacks)), !mineAttacks, inflicted);
	}

	/**
	 * Does what a support move does, once it is known to work.
	 *
	 * @return the end of the battle line, such as ": +30 (80/100)", or an empty text
	 */
	private String applySupport(Combatant user, Combatant target, Move move)
	{
		Support what = move.support();
		switch (what.kind())
		{
			case HEAL:
				int healed = user.heal(what.heal());
				return ": +" + healed + " (" + (int) Math.ceil(user.hp()) + "/" + user.maxHp() + ")";

			case PURIFY:
				Status cured = user.status();
				user.clearStatus();
				user.effects().add(move);
				return cured == null ? ": no status can land" : ": cured of " + cured.noun();

			case AFFLICT:
				target.afflict(what.status(), random);
				return "";

			case LOWER:
			case TAUNT:
				target.effects().add(move);
				return what.kind() == Support.Kind.TAUNT ? ": " + target.name() + " is taunted"
					: ": " + target.name() + "'s " + what.shortChanges();

			default:
				user.effects().add(move);
				return what.kind() == Support.Kind.RAISE ? ": " + what.shortChanges() : "";
		}
	}

	/**
	 * Rolls what a hit does besides damage: the move's own effect first, then the trait rule that lets a poisonous
	 * creature poison with a melee hit. A roll that cannot change anything is not made.
	 *
	 * @return the status put on the defender, or null for none
	 */
	private Status rollStatus(Combatant attacker, Combatant defender, Move move)
	{
		if (defender.fainted())
			return null;

		Move.Effect effect = move.effect();
		Status wanted = effect == null ? null : Status.named(effect.status());
		if (wanted != null && effect.chance() > 0 && defender.canAfflict(wanted)
			&& random.nextDouble() < effect.chance() && defender.afflict(wanted, random))
			return wanted;

		if (move.style().melee() && attacker.traits().contains(Trait.POISONOUS)
			&& defender.canAfflict(Status.POISON) && random.nextDouble() < Status.POISONOUS_HIT_CHANCE
			&& defender.afflict(Status.POISON, random))
			return Status.POISON;

		return null;
	}

	private boolean wordingOf(boolean playersCreature)
	{
		return playersCreature == mode.mineFirstWording;
	}

	/** @return the line with the health both creatures have now */
	BattleLine stamped(BattleLine line)
	{
		Combatant mineNow = mine();
		Combatant foeNow = foe();
		return stamped(line, mineNow.hpFraction(), foeNow.hpFraction());
	}

	/**
	 * Copies a line with the health around it, turned so that the player's side of the scene comes first, as the
	 * status tags are.
	 */
	private BattleLine stamped(BattleLine line, double mineBefore, double foeBefore)
	{
		double mineNow = mine().hpFraction();
		double foeNow = foe().hpFraction();
		return line.withHealth(mode.mineFirstWording
			? new BattleHealth(myIndex, mineBefore, foeBefore, mineNow, foeNow)
			: new BattleHealth(-1, foeBefore, mineBefore, foeNow, mineNow));
	}

	/**
	 * Records a line about a status. It is acted out as a beat of its own and carries the status each side has once
	 * it has happened, so a scene can show the tags.
	 *
	 * @param turn the turn
	 * @param line the line
	 * @param aboutMine whether the creature the line is about is the player's
	 * @param shown the status that creature still shows at this line, null when it has none by now
	 */
	private void note(Turn turn, BattleLine line, boolean aboutMine, Status shown)
	{
		Status mineShows = aboutMine ? shown : mine().status();
		Status foeShows = aboutMine ? foe().status() : shown;
		BattleLine tagged = stamped(mode.mineFirstWording ? line.withTags(mineShows, foeShows)
			: line.withTags(foeShows, mineShows));
		turn.hits.add(tagged);
		turn.lines.add(tagged);
		duelHits.add(tagged);
	}

	/**
	 * Ends a round: poison, venom and burn take their health, the creature that attacked first taking its share
	 * first, or when nobody has attacked yet this pairing the one {@link BattleSim#movesFirst} puts first, and a
	 * creature that faints ends the round for the other. Nothing happens when either is already down.
	 */
	private void endRound(Turn turn)
	{
		if (mine().fainted() || foe().fainted())
			return;

		if (!orderKnown && (bites(mine()) || bites(foe())))
			decideOrder();

		boolean mineFirstNow = mineFirst;
		hurtByStatus(turn, mineFirstNow);
		if (!mine().fainted() && !foe().fainted())
			hurtByStatus(turn, !mineFirstNow);

		if (mine().fainted() || foe().fainted())
			return;

		drain(turn, mineFirstNow);
		drain(turn, !mineFirstNow);
		meal(turn, mineFirstNow);
		meal(turn, !mineFirstNow);
		double mineSpeed = mine().speedNow();
		double foeSpeed = foe().speedNow();
		wearOff(turn, mineFirstNow);
		wearOff(turn, !mineFirstNow);
		if (mineSpeed != mine().speedNow() || foeSpeed != foe().speedNow())
			orderKnown = false;
	}

	/** @return the line with the status each side has now, turned as the scene is */
	private BattleLine tagsNow(BattleLine line)
	{
		Status mineShows = mine().status();
		Status foeShows = foe().status();
		return mode.mineFirstWording ? line.withTags(mineShows, foeShows) : line.withTags(foeShows, mineShows);
	}

	/** Records a line that is acted out as a beat of the fight. */
	private void record(Turn turn, BattleLine line)
	{
		turn.hits.add(line);
		turn.lines.add(line);
		duelHits.add(line);
	}

	/** Heals a creature whose life drain is on, at the end of a round. */
	private void drain(Turn turn, boolean aboutMine)
	{
		Combatant drinker = aboutMine ? mine() : foe();
		double share = drinker.effects().regen();
		if (share <= 0 || drinker.hpFraction() >= 1.0)
			return;

		double mineBefore = mine().hpFraction();
		double foeBefore = foe().hpFraction();
		int healed = drinker.heal(share);
		BattleLine line = new BattleLine(drinker.name() + " drains life +" + healed + " ("
			+ (int) Math.ceil(drinker.hp()) + "/" + drinker.maxHp() + ")",
			wordingOf(aboutMine) ? Tone.GOOD : Tone.BAD, wordingOf(aboutMine), BattleLine.Kind.STATUS);
		record(turn, stamped(tagsNow(line), mineBefore, foeBefore));
	}

	/** Ends a round for the effects on a creature, telling which ran out. */
	private void wearOff(Turn turn, boolean aboutMine)
	{
		Combatant one = aboutMine ? mine() : foe();
		for (String name : one.effects().endRound())
			turn.lines.add(new BattleLine(one.name() + "'s " + name + " wore off", Tone.INFO, wordingOf(aboutMine)));
	}

	private static boolean bites(Combatant one)
	{
		return one.status() != null && one.status().damaging();
	}

	private void hurtByStatus(Turn turn, boolean aboutMine)
	{
		Combatant victim = aboutMine ? mine() : foe();
		Status held = victim.status();
		if (held == null || !held.damaging())
			return;

		int damage = victim.endOfRound();
		note(turn, BattleSim.statusDamage(victim, held, damage, wordingOf(aboutMine)), aboutMine, held);
		if (!victim.fainted() && victim.status() == null)
			note(turn, BattleSim.shookOff(victim, wordingOf(aboutMine)), aboutMine, null);

		eatBerry(turn, aboutMine);
	}

	/**
	 * Picks the move an attacker uses. A move the player chose is used as it is. Otherwise a support move is used when
	 * {@link SupportRules#autoPick} calls for one; else a creature with one attack uses it, and any other picks among
	 * its attacks by one weighted draw, so the stronger and the more accurate moves, and those the combat triangle
	 * favours against the defender, come up more often. A creature that knows no attack uses a plain one.
	 */
	private Move pick(Combatant attacker, Combatant defender, int chosen)
	{
		List<Move> known = attacker.moves();
		if (chosen >= 0 && chosen < known.size())
			return known.get(chosen);

		Move support = SupportRules.autoPick(attacker, defender, known);
		if (support != null)
			return support;

		List<Move> attacking = new ArrayList<>();
		for (Move move : known)
		{
			if (move.damaging())
				attacking.add(move);
		}

		if (attacking.isEmpty())
			return Move.basic(attacker.type());

		if (attacking.size() == 1)
			return attacking.get(0);

		double[] weights = new double[attacking.size()];
		double total = 0;
		for (int i = 0; i < weights.length; i++)
		{
			Move move = attacking.get(i);
			weights[i] = move.power() * move.accuracy() * move.style().multiplierAgainst(defender.type());
			total += weights[i];
		}

		double roll = random.nextDouble() * total;
		for (int i = 0; i < weights.length; i++)
		{
			roll -= weights[i];
			if (roll < 0)
				return attacking.get(i);
		}

		return attacking.get(attacking.size() - 1);
	}

	private void switchTo(int place, Turn turn)
	{
		if (place < 0 || place >= mine.size() || place == myIndex || mine.get(place).fainted())
			throw new IllegalArgumentException("Cannot switch to " + place);

		boolean free = needsSwitch;
		Combatant before = mine();
		before.clearStatus();
		before.leaveFight();
		myIndex = place;
		needsSwitch = false;
		orderKnown = false;
		attacks = 0;
		duelHits = new ArrayList<>();
		turn.enteredMine = mine();
		turn.voluntary = !free;
		if (mode.switchLines)
		{
			if (!free)
				turn.lines.add(new BattleLine(before.name() + " comes back", Tone.INFO, true));

			turn.lines.add(new BattleLine("Go, " + mine().name() + "!", Tone.INFO, true));
		}

		if (free)
			return;

		attackIfAble(false, turn, -1);
		endRound(turn);
		settle(turn);
	}

	/**
	 * Finds the creatures of the player's team an item would do something for right now.
	 *
	 * @param type the item
	 * @return the places, in team order; empty when the item would do nothing, or when the player must pick the next
	 *     creature first
	 */
	List<Integer> itemTargets(ItemType type)
	{
		return itemTargets(type, true);
	}

	/**
	 * Finds the creatures of one side an item would do something for right now.
	 *
	 * @param type the item
	 * @param forMine whether the item is for the player's side, rather than the opposing one
	 * @return the places, in that side's team order; empty when the item would do nothing, or when that side must
	 *     pick its next creature first
	 */
	private List<Integer> itemTargets(ItemType type, boolean forMine)
	{
		List<Integer> places = new ArrayList<>();
		List<Combatant> side = forMine ? mine : theirs;
		int active = forMine ? myIndex : foeIndex;
		boolean picking = forMine ? needsSwitch : foeNeedsSwitch;
		if (type == null || over != null || picking)
			return places;

		if (type.cures())
		{
			Status held = side.get(active).status();
			if (held != null && held.curable())
				places.add(active);

			return places;
		}

		for (int i = 0; i < side.size(); i++)
		{
			Combatant one = side.get(i);
			boolean fits = type.revives() ? one.fainted() : !one.fainted() && one.hpFraction() < 1.0;
			if (fits)
				places.add(i);
		}

		return places;
	}

	/**
	 * Uses an item as the turn's action. The opposing creature then attacks, and the round ends as it does for a
	 * switch.
	 *
	 * @throws IllegalArgumentException when no item was picked or it would do nothing for that creature
	 */
	private void useItem(ItemType type, int place, Turn turn)
	{
		if (type == null)
			throw new IllegalArgumentException("Pick an item first");

		if (!itemTargets(type).contains(place))
			throw new IllegalArgumentException(itemRefusal(type, place));

		applyItem(type, mine.get(place), true, turn);
		attackIfAble(false, turn, -1);
		endRound(turn);
		settle(turn);
	}

	/**
	 * Does what an item does to the creature it is used on, and says so in the turn's lines.
	 *
	 * @param type the item
	 * @param target the creature it is used on
	 * @param aboutMine whether the creature is the player's, so its lines show over the player
	 * @param turn the turn to record it in
	 */
	private void applyItem(ItemType type, Combatant target, boolean aboutMine, Turn turn)
	{
		if (type.cures())
		{
			Status cured = target.status();
			target.clearStatus();
			note(turn, new BattleLine(target.name() + " is cured of " + cured.noun(), Tone.GOOD, aboutMine,
				BattleLine.Kind.STATUS), aboutMine, null);
		}
		else if (type.revives())
		{
			target.revive(ItemRules.REVIVE_TO);
			turn.lines.add(new BattleLine(target.name() + " is back on their feet (" + (int) Math.ceil(target.hp())
				+ "/" + target.maxHp() + ")", Tone.GOOD, aboutMine));
		}
		else
		{
			int healed = target.heal(type.heal());
			turn.lines.add(new BattleLine(target.name() + " is healed +" + healed + " (" + (int) Math.ceil(target.hp())
				+ "/" + target.maxHp() + ")", Tone.GOOD, aboutMine));
		}
	}

	private String itemRefusal(ItemType type, int place)
	{
		if (needsSwitch)
			return "A creature must be picked first";

		if (place < 0 || place >= mine.size())
			return "No such creature: " + place;

		String name = mine.get(place).name();
		if (type.cures())
			return "Nothing to cure";

		if (type.revives())
			return name + " has not fainted";

		return mine.get(place).fainted() ? name + " has fainted" : name + " is already at full health";
	}

	private void throwJar(JarType jar, Turn turn)
	{
		if (judge == null)
			throw new IllegalArgumentException("Jars cannot be thrown in this battle");

		Combatant target = foe();
		CatchOutcome outcome = judge.throwJar(jar, target.hpFraction(), target.status());
		turn.thrown = outcome;
		switch (outcome)
		{
			case CAUGHT:
				over = TurnResult.Status.CAUGHT;
				break;

			case FLED:
				over = TurnResult.Status.FOE_FLED;
				break;

			case BROKE_FREE:
				attackIfAble(false, turn, -1);
				endRound(turn);
				settle(turn);
				break;

			default:
				turn.used = false;
				break;
		}
	}

	/** @return the chance a try to run gets away now, from 0 to 1; 1 when running cannot fail in this battle */
	double fleeChance()
	{
		if (mode != Mode.WILD)
			return 1.0;

		Combatant out = mine();
		Combatant opponent = foe();
		return FleeRules.chance(out.level(), opponent.level(), opponent.status() != null);
	}

	/**
	 * Runs away. Against a wild creature the try can fail, which costs the turn: the creature attacks, as when it
	 * breaks out of a jar.
	 *
	 * @param sure whether the battle ends whatever the odds
	 * @param turn the turn to record it in
	 */
	private void run(boolean sure, Turn turn)
	{
		Combatant out = mine();
		Combatant opponent = foe();
		if (sure || mode != Mode.WILD
			|| FleeRules.escapes(out.level(), opponent.level(), opponent.status() != null, random))
		{
			over = TurnResult.Status.RAN;
			turn.lines.add(new BattleLine("You ran away", Tone.INFO, true));
			return;
		}

		turn.lines.add(new BattleLine("You could not get away!", Tone.BAD, true));
		decideOrder();
		attackIfAble(false, turn, -1);
		endRound(turn);
		settle(turn);
	}

	/** Ends the pairing in the fight when one of the two fainted or the attack limit was reached. */
	private void settle(Turn turn)
	{
		boolean capped = !mine().fainted() && !foe().fainted() && attacks >= BattleSim.MAX_TURNS;
		if (!mine().fainted() && !foe().fainted() && !capped)
			return;

		boolean won = mineIsFirst ? BattleSim.ahead(mine(), foe()) : !BattleSim.ahead(foe(), mine());
		Combatant fighter = mine();
		Combatant opponent = foe();
		fighter.clearStatus();
		opponent.clearStatus();
		Combatant gone = won ? opponent : fighter;
		gone.leaveFight();
		if (mode.knockOutLoser)
		{
			if (won)
				opponent.knockOut();
			else
				fighter.knockOut();
		}

		turn.mineFainted = !won;
		turn.foeFainted = won;
		BattleLine out = null;
		if (mode.knockOutLines)
		{
			out = stamped(BattleSim.knockOutLine(fighter, opponent, won));
			turn.lines.add(out);
			turn.duel = new Duel(fighter, myIndex, opponent, foeIndex, duelHits, out, won);
		}

		duelHits = new ArrayList<>();
		attacks = 0;
		orderKnown = false;
		if (friendTurns)
		{
			settleFriend(turn, won);
			return;
		}

		if (won && foeIndex + 1 < theirs.size())
		{
			foeIndex++;
			turn.enteredFoe = foe();
			return;
		}

		if (won)
		{
			over = TurnResult.Status.WON;
			return;
		}

		if (firstOther() == NONE)
		{
			over = TurnResult.Status.LOST;
			return;
		}

		needsSwitch = true;
		if (mode.switchLines)
			turn.lines.add(new BattleLine("Choose your next creature", Tone.INFO, true));
	}

	/**
	 * Turns the battle into one in which both sides choose, as a battle between two players does. Each side picks
	 * its own creature in the fight, its own moves and its own items, and a side whose creature fainted picks the
	 * next one, while the other side waits. Both players run the same battle from their own side; the draws, the
	 * order of a tie and the winner of a duel that stops level are decided from the point of view of the side that
	 * is first, so both players get the same battle.
	 *
	 * @param iAmFirst whether the player's side is the first one of the pair, the challenger
	 * @return this battle
	 */
	BattleState friendMatch(boolean iAmFirst)
	{
		friendTurns = true;
		mineIsFirst = iAmFirst;
		return this;
	}

	/**
	 * Tells whether the battle is played with a choice for each side.
	 *
	 * @return true after {@link #friendMatch(boolean)}
	 */
	boolean friendMatch()
	{
		return friendTurns;
	}

	/**
	 * Lists the places of the opposing creatures that could step in.
	 *
	 * @return the places, in the order the opposing team was given, of every creature that has not fainted and is not
	 *     in the fight
	 */
	List<Integer> foeSwitchTargets()
	{
		List<Integer> places = new ArrayList<>();
		for (int i = 0; i < theirs.size(); i++)
		{
			if (i != foeIndex && !theirs.get(i).fainted())
				places.add(i);
		}

		return places;
	}

	/**
	 * Checks the choice of one side of a battle with a choice for each side, changing nothing.
	 *
	 * @param forMine whether the choice is the player's, rather than the opposing side's
	 * @param choice the choice; null when that side owes none this turn
	 * @return null when the choice can be made now, or why it cannot
	 */
	String refusal(boolean forMine, BattleChoice choice)
	{
		boolean picking = forMine ? needsSwitch : foeNeedsSwitch;
		boolean idle = forMine ? foeNeedsSwitch : needsSwitch;
		if (over != null)
			return "The battle is over";

		if (idle)
			return choice == null ? null : "Nothing to choose now";

		if (choice == null)
			return "No choice made";

		List<Combatant> side = forMine ? mine : theirs;
		int active = forMine ? myIndex : foeIndex;
		BattleChoice.Kind kind = choice.kind();
		if (picking && kind != BattleChoice.Kind.SWITCH)
			return "A creature must be picked first";

		switch (kind)
		{
			case ATTACK:
				List<Move> known = side.get(active).moves();
				return choice.moveIndex() >= known.size() ? "No such move" : null;

			case SWITCH:
				int place = choice.teamIndex();
				boolean fine = place >= 0 && place < side.size() && place != active && !side.get(place).fainted();
				return fine ? null : "Cannot switch to " + place;

			case ITEM:
				return choice.itemType() != null && itemTargets(choice.itemType(), forMine).contains(choice.teamIndex())
					? null : "That item would do nothing";

			default:
				return "Not a choice in a battle between players";
		}
	}

	/**
	 * Plays one turn of a battle with a choice for each side. Both choices are checked before anything changes.
	 * Switches and items come first, the first side's before the second's, then the sides that attack do so, the
	 * faster first. A side that owes a free switch, because its creature fainted, picks the creature alone; the other
	 * side makes no choice that turn.
	 *
	 * @param mineChoice the player's choice, or null when the opposing side owes a free switch
	 * @param theirChoice the opposing side's choice, or null when the player owes a free switch
	 * @return what happened, from the player's side
	 * @throws IllegalStateException when the battle is over or is not a battle between players
	 * @throws IllegalArgumentException when either choice cannot be made now
	 */
	TurnResult step(BattleChoice mineChoice, BattleChoice theirChoice)
	{
		if (over != null || !friendTurns)
			throw new IllegalStateException("Not a battle between players that is still on");

		String mineWhy = refusal(true, mineChoice);
		String theirWhy = refusal(false, theirChoice);
		if (mineWhy != null || theirWhy != null)
			throw new IllegalArgumentException(mineWhy != null ? mineWhy : theirWhy);

		Turn turn = new Turn();
		if (needsSwitch || foeNeedsSwitch)
		{
			if (needsSwitch)
				switchSide(true, mineChoice.teamIndex(), turn, true);
			else
				switchSide(false, theirChoice.teamIndex(), turn, true);

			return turn.result();
		}

		if (mineIsFirst)
		{
			actApart(true, mineChoice, turn);
			actApart(false, theirChoice, turn);
		}
		else
		{
			actApart(false, theirChoice, turn);
			actApart(true, mineChoice, turn);
		}

		boolean mineAttacks = mineChoice.kind() == BattleChoice.Kind.ATTACK;
		boolean foeAttacks = theirChoice.kind() == BattleChoice.Kind.ATTACK;
		foeMoveChoice = foeAttacks ? theirChoice.moveIndex() : NONE;
		if (mineAttacks && foeAttacks)
		{
			decideOrder();
			attackIfAble(mineFirst, turn, mineChoice.moveIndex());
			attackIfAble(!mineFirst, turn, mineChoice.moveIndex());
		}
		else if (mineAttacks)
		{
			attackIfAble(true, turn, mineChoice.moveIndex());
		}
		else if (foeAttacks)
		{
			attackIfAble(false, turn, NONE);
		}

		foeMoveChoice = NONE;
		endRound(turn);
		settle(turn);
		return turn.result();
	}

	/** Makes the choice of one side that is not an attack: a switch or an item. An attack does nothing here. */
	private void actApart(boolean forMine, BattleChoice choice, Turn turn)
	{
		if (choice.kind() == BattleChoice.Kind.SWITCH)
		{
			switchSide(forMine, choice.teamIndex(), turn, false);
		}
		else if (choice.kind() == BattleChoice.Kind.ITEM)
		{
			List<Combatant> side = forMine ? mine : theirs;
			applyItem(choice.itemType(), side.get(choice.teamIndex()), forMine, turn);
		}
	}

	/**
	 * Steps in another creature for one side of a battle between players. The creature that leaves loses its status
	 * and the pairing starts again, as it does when the player switches in any other battle.
	 *
	 * @param forMine whether it is the player's side
	 * @param place the place of the creature that steps in
	 * @param turn the turn to record it in
	 * @param free whether the switch is free, after a faint, rather than a turn spent
	 */
	private void switchSide(boolean forMine, int place, Turn turn, boolean free)
	{
		List<Combatant> side = forMine ? mine : theirs;
		Combatant before = side.get(forMine ? myIndex : foeIndex);
		before.clearStatus();
		before.leaveFight();
		if (forMine)
		{
			myIndex = place;
			needsSwitch = false;
			turn.enteredMine = mine();
			turn.voluntary = !free;
		}
		else
		{
			foeIndex = place;
			foeNeedsSwitch = false;
			turn.enteredFoe = foe();
			turn.voluntaryFoe = !free;
		}

		orderKnown = false;
		attacks = 0;
		duelHits = new ArrayList<>();
		Combatant entered = side.get(place);
		if (forMine)
		{
			if (!free)
				turn.lines.add(new BattleLine(before.name() + " comes back", Tone.INFO, true));

			turn.lines.add(new BattleLine("Go, " + entered.name() + "!", Tone.INFO, true));
		}
		else
		{
			if (!free)
				turn.lines.add(new BattleLine("Their " + before.name() + " comes back", Tone.INFO, false));

			turn.lines.add(new BattleLine("Their " + entered.name() + " steps in!", Tone.INFO, false));
		}
	}

	/**
	 * Ends the pairing of a battle between players: the loser is already knocked out, and its side either has no
	 * creature left, which ends the battle, or owes the choice of the next one.
	 */
	private void settleFriend(Turn turn, boolean won)
	{
		if (won)
		{
			if (foeSwitchTargets().isEmpty())
				over = TurnResult.Status.WON;
			else
				foeNeedsSwitch = true;

			return;
		}

		if (firstOther() == NONE)
		{
			over = TurnResult.Status.LOST;
			return;
		}

		needsSwitch = true;
		turn.lines.add(new BattleLine("Choose your next creature", Tone.INFO, true));
	}

	/**
	 * Boils the state of a battle between players down to one number, the same for both players whichever side they
	 * are: the health, status and fainting of every creature, which creature of each side is in the fight, who owes a
	 * switch, and how many attacks the pairing has seen. Two players whose battles went out of step get different
	 * numbers.
	 *
	 * @return the hash
	 */
	int stateHash()
	{
		List<Combatant> first = mineIsFirst ? mine : theirs;
		List<Combatant> second = mineIsFirst ? theirs : mine;
		int hash = 17;
		for (List<Combatant> side : Arrays.asList(first, second))
		{
			hash = hash * 31 + side.size();
			for (Combatant one : side)
			{
				Status held = one.status();
				hash = hash * 31 + (int) Math.round(one.hp() * 100);
				hash = hash * 31 + (one.fainted() ? 1 : 0);
				hash = hash * 31 + (held == null ? -1 : held.ordinal());
				hash = hash * 31 + one.statusTurns();
				hash = hash * 31 + one.venomStep();
			}
		}

		hash = hash * 31 + (mineIsFirst ? myIndex : foeIndex);
		hash = hash * 31 + (mineIsFirst ? foeIndex : myIndex);
		hash = hash * 31 + ((mineIsFirst ? needsSwitch : foeNeedsSwitch) ? 1 : 0);
		hash = hash * 31 + ((mineIsFirst ? foeNeedsSwitch : needsSwitch) ? 1 : 0);
		return hash * 31 + attacks;
	}

	private int firstOther()
	{
		for (int i = 0; i < mine.size(); i++)
		{
			if (i != myIndex && !mine.get(i).fainted())
				return i;
		}

		return NONE;
	}
}
