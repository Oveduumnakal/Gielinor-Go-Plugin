/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Who acts when in a battle that is acted out on screen. The lead creature first walks up to the other one; then
 * each battle line is one beat, {@link #BEAT_TICKS} game ticks apart, an attack by one side and a reaction by the
 * other; at the last line the loser goes down and stays down for a few seconds. An automatic battle is planned in
 * full when it starts. A battle the player steers is fed beat by beat ({@link #append}) and waits in
 * {@link Phase#WAITING} whenever it has played everything it was given, until the next turn is appended or the
 * battle is ended with {@link #finishWith(boolean)}. It has no link to the game client, so the order of events can
 * be tested tick by tick.
 */
final class BattleTimeline
{
	/** Most game ticks to wait for the lead to arrive. When they are up the lead is put in place. */
	static final int MAX_WALK_TICKS = 8;

	/** Game ticks from one attack to the next, the same pace as the battle lines ({@link NoticeBoard#LINE_TICKS}). */
	static final int BEAT_TICKS = NoticeBoard.LINE_TICKS;

	/**
	 * Most game ticks a beat waits for a melee attacker to get back on its spot before the next attack starts. The
	 * walk back takes less than a beat, but game ticks do not always arrive 600 ms apart, so the gate stops a late
	 * burst of them from starting the reply too early. It is short, so a stuck body cannot stall a battle.
	 */
	static final int MAX_HOLD_TICKS = 2;

	/** Game ticks the lead stays down when it loses: about five seconds. */
	static final int HOLD_TICKS = 8;

	/** Game ticks a beaten wild creature stays down, knocked out and open to a jar: about ten seconds. */
	static final int KNOCKED_OUT_TICKS = 17;

	/** Client ticks, 20 ms each, an attack's lunge or a recoil lasts. Shorter than a game tick (30). */
	static final int LUNGE_TICKS = 18;

	/** How far a creature with no attack animation lunges at the other, in tiles. */
	static final double LUNGE_TILES = 0.4;

	/** How far a creature with no reaction animation is knocked back, in tiles. */
	static final double RECOIL_TILES = 0.15;

	/** The stage a battle is at. */
	enum Phase
	{
		/** The lead is walking up to the other creature. */
		WALKING,

		/** The battle lines are being played, one every {@link #BEAT_TICKS} game ticks. */
		FIGHTING,

		/** A battle the player steers has played every beat it was given and waits for the next turn. */
		WAITING,

		/** The loser is down. */
		DOWN,

		/** Over: everyone is back to normal. */
		DONE
	}

	/** What happens on one game tick of the fight. */
	enum Beat
	{
		/** The opening line: both creatures face each other and nobody strikes. */
		FACE_OFF,

		/** The lead creature attacks and the other one reacts. */
		LEAD_ATTACKS,

		/** The other creature attacks and the lead reacts. */
		FOE_ATTACKS,

		/** The lead creature uses its second attack, such as a breath, and the other one reacts. */
		LEAD_SPECIAL,

		/** The other creature uses its second attack and the lead reacts. */
		FOE_SPECIAL,

		/** A creature is hurt by poison, venom or burn: it flinches and nobody attacks. */
		DOT,

		/** A creature loses its turn to freeze or stun: it shakes in place and nobody attacks. */
		SKIP,

		/** A status starts or wears off: nothing moves, and the tags change. */
		TAG,

		/** A creature uses a move that deals no damage (issue 520): it acts in place and nobody reacts. */
		CAST,

		/** The result is out and the loser goes down. */
		FINISH,

		/** The lead creature goes down, but the battle goes on: another creature of the team must step in. */
		LEAD_FELL,

		/** Another creature of the team steps in as the lead, in a battle that played its switches by itself. */
		LEAD_ENTERS
	}

	/** One beat of the fight, with how the attack of that beat is made. */
	static final class Step
	{
		private final Beat beat;
		private final CombatType style;
		private final ProjectileLook look;
		private final Combatant entered;
		private final boolean missed;
		private boolean onLead;
		private BattleLine tags;
		private BattleHealth health;

		/**
		 * Describes the step in which a creature of the team steps in as the lead.
		 *
		 * @param entered the creature that steps in
		 */
		Step(Combatant entered)
		{
			this.beat = Beat.LEAD_ENTERS;
			this.style = null;
			this.look = null;
			this.entered = entered;
			this.missed = false;
		}

		/**
		 * Describes a step with no projectile.
		 *
		 * @param beat what happens
		 * @param style the style of the attack, or null when the beat is not an attack
		 */
		Step(Beat beat, CombatType style)
		{
			this(beat, style, null);
		}

		/**
		 * Describes a step.
		 *
		 * @param beat what happens
		 * @param style the style of the attack, or null when the beat is not an attack
		 * @param look what the projectile looks like, or null when the attack has none
		 */
		Step(Beat beat, CombatType style, ProjectileLook look)
		{
			this(beat, style, look, false);
		}

		/**
		 * Describes a step that may be a miss.
		 *
		 * @param beat what happens
		 * @param style the style of the attack, or null when the beat is not an attack
		 * @param look what the projectile looks like, or null when the attack has none
		 * @param missed whether the attack misses: it is acted out, but the target does not react
		 */
		Step(Beat beat, CombatType style, ProjectileLook look, boolean missed)
		{
			this.beat = beat;
			this.style = style;
			this.look = look;
			this.entered = null;
			this.missed = missed;
		}

		/**
		 * Describes a beat about a status: a creature hurt by it, a creature that loses its turn, or a tag that
		 * changes.
		 *
		 * @param beat {@link Beat#DOT}, {@link Beat#SKIP} or {@link Beat#TAG}
		 * @param line the line of the beat, over the creature it is about, carrying the tags afterwards
		 * @return the step
		 */
		static Step ofStatus(Beat beat, BattleLine line)
		{
			Step step = new Step(beat, null);
			step.onLead = line.overPlayer();
			step.tags = line.tagged() ? line : null;
			return step;
		}

		/** @return for a status beat, whether it is about the lead creature (the player's), else the other one */
		boolean onLead()
		{
			return onLead;
		}

		/** @return the health around this beat, or null when it is not known */
		BattleHealth health()
		{
			return health;
		}

		/** @return whether this beat says which status each creature has afterwards */
		boolean tagged()
		{
			return tags != null;
		}

		/** @return the status the lead has after this beat, null for none or when {@link #tagged()} is false */
		Status leadStatus()
		{
			return tags == null ? null : tags.mineStatus();
		}

		/** @return the status the other creature has after this beat, null for none */
		Status foeStatus()
		{
			return tags == null ? null : tags.foeStatus();
		}

		/** @return whether the attack of this beat misses, so the target does not react */
		boolean missed()
		{
			return missed;
		}

		/** @return the creature that steps in at a {@link Beat#LEAD_ENTERS} beat, else null */
		Combatant entered()
		{
			return entered;
		}

		/** @return what happens */
		Beat beat()
		{
			return beat;
		}

		/** @return the style of the attack, or null when the beat is not an attack */
		CombatType style()
		{
			return style;
		}

		/** @return what the projectile looks like, or null when the attack is made by stepping in */
		ProjectileLook look()
		{
			return look;
		}

		/** @return whether the attacker steps up to the target: a melee attack, or a beat with no style given */
		boolean melee()
		{
			return style == null || style.melee();
		}
	}

	private final List<Step> steps;
	private boolean leadWon;
	private boolean sealed;
	private Phase phase = Phase.WALKING;
	private int walked;
	private int next;
	private int held;
	private int holdSpent;
	private int holdTaken;
	private int wait;
	private int sinceFirst = -1;
	private int faceOffs;

	/**
	 * Plans a battle.
	 *
	 * @param steps what happens on each beat of the fight, in order; a missing {@link Beat#FINISH} is added
	 * @param leadWon whether the player's creature won, so the other one is the loser when it is false
	 */
	BattleTimeline(List<Step> steps, boolean leadWon)
	{
		this(steps, leadWon, true);
	}

	private BattleTimeline(List<Step> steps, boolean leadWon, boolean sealed)
	{
		this.steps = new ArrayList<>(steps);
		if (sealed && (this.steps.isEmpty() || this.steps.get(this.steps.size() - 1).beat() != Beat.FINISH))
			this.steps.add(new Step(Beat.FINISH, null));

		this.leadWon = leadWon;
		this.sealed = sealed;
		countFaceOffs(this.steps);
	}

	private void countFaceOffs(List<Step> added)
	{
		for (Step step : added)
		{
			if (step.beat() == Beat.FACE_OFF)
				faceOffs++;
		}
	}

	/**
	 * Plans the start of a battle the player steers: the beats known so far, and no end yet.
	 *
	 * @param steps what happens on the first beats, usually the face-off
	 * @return a timeline that waits for more beats once it has played these
	 */
	static BattleTimeline open(List<Step> steps)
	{
		return new BattleTimeline(steps, false, false);
	}

	/**
	 * Adds the beats of the next turn of a battle the player steers. A battle that is waiting goes on with them.
	 * Beats added to a battle that already has its end are ignored.
	 *
	 * @param more the beats, in order
	 */
	void append(List<Step> more)
	{
		if (sealed)
			return;

		steps.addAll(more);
		countFaceOffs(more);
		if (phase == Phase.WAITING && next < steps.size())
			phase = Phase.FIGHTING;
	}

	/**
	 * Gives a battle the player steers its end: the beats that are left play, and then the loser goes down. Does
	 * nothing for a battle that already has its end.
	 *
	 * @param won whether the player's creature won
	 */
	void finishWith(boolean won)
	{
		if (sealed)
			return;

		sealed = true;
		leadWon = won;
		steps.add(new Step(Beat.FINISH, null));
		if (phase == Phase.WAITING)
			phase = Phase.FIGHTING;
	}

	/** @return whether the battle has its end, so nothing more can be added */
	boolean sealed()
	{
		return sealed;
	}

	/** @return whether a battle the player steers has played everything it was given and waits for the next turn */
	boolean waiting()
	{
		return phase == Phase.WAITING;
	}

	/**
	 * Turns battle lines into steps. The opening line is a beat where nobody strikes ({@link Beat#FACE_OFF}), so text
	 * and blows stay one to one; a line that is only text makes no step. A hit keeps the style of the move that made
	 * it, and a miss is marked so the target does not react. Status lines are beats too: hurt ({@link Beat#DOT}),
	 * lost turn ({@link Beat#SKIP}) and a status that starts or ends ({@link Beat#TAG}). A move that deals no damage is
	 * acted in place ({@link Beat#CAST}).
	 *
	 * @param lines the lines of the battle, in order
	 * @return one step per line that is something to see
	 */
	static List<Step> stepsOf(List<BattleLine> lines)
	{
		List<Step> steps = new ArrayList<>();
		for (BattleLine line : lines)
		{
			int before = steps.size();
			switch (line.kind())
			{
				case OPENING:
					steps.add(new Step(Beat.FACE_OFF, null));
					break;

				case LEAD_HIT:
					steps.add(new Step(line.special() ? Beat.LEAD_SPECIAL : Beat.LEAD_ATTACKS, line.style(),
						ProjectileLook.of(line.style(), line.special(), line.icy(), line.move()), line.miss()));
					steps.get(steps.size() - 1).tags = line.tagged() ? line : null;
					break;

				case FOE_HIT:
					steps.add(new Step(line.special() ? Beat.FOE_SPECIAL : Beat.FOE_ATTACKS, line.style(),
						ProjectileLook.of(line.style(), line.special(), line.icy(), line.move()), line.miss()));
					steps.get(steps.size() - 1).tags = line.tagged() ? line : null;
					break;

				case STATUS_DAMAGE:
					steps.add(Step.ofStatus(Beat.DOT, line));
					break;

				case SKIPPED:
					steps.add(Step.ofStatus(Beat.SKIP, line));
					break;

				case STATUS:
					steps.add(Step.ofStatus(Beat.TAG, line));
					break;

				case SUPPORT:
					steps.add(Step.ofStatus(Beat.CAST, line));
					break;

				case CLOSING:
					steps.add(new Step(Beat.FINISH, null));
					break;

				default:
					break;
			}

			if (steps.size() > before)
				steps.get(before).health = line.health();
		}

		return steps;
	}

	/**
	 * Moves the battle on by one game tick.
	 *
	 * @param arrived whether the lead has reached its place beside the other creature
	 * @return what happens on this tick of the fight, or null when nothing does (still walking, or already down)
	 */
	Step tick(boolean arrived)
	{
		return tick(arrived, true);
	}

	/**
	 * Moves the battle on by one game tick, and holds the next attack while a melee attacker is still on its way
	 * back, for at most {@link #MAX_HOLD_TICKS} game ticks.
	 *
	 * @param arrived whether the lead has reached its place beside the other creature
	 * @param settled whether neither creature is in the middle of a melee turn
	 * @return what happens on this tick of the fight, or null when nothing does (still walking, held, or already down)
	 */
	Step tick(boolean arrived, boolean settled)
	{
		if (sinceFirst >= 0)
			sinceFirst++;

		if (phase == Phase.WALKING)
		{
			walked++;
			if (!arrived && walked < MAX_WALK_TICKS)
				return null;

			phase = Phase.FIGHTING;
		}

		if (phase == Phase.WAITING && next < steps.size())
			phase = Phase.FIGHTING;

		if (phase == Phase.FIGHTING)
		{
			if (wait > 0)
			{
				wait--;
				return null;
			}

			if (next >= steps.size())
			{
				phase = Phase.WAITING;
				return null;
			}

			if (!settled && holdSpent < MAX_HOLD_TICKS && attacks(steps.get(next)))
			{
				holdSpent++;
				holdTaken++;
				return null;
			}

			holdSpent = 0;
			wait = BEAT_TICKS - 1;
			Step step = steps.get(next++);
			if (sinceFirst < 0)
				sinceFirst = 0;

			if (step.beat() == Beat.FINISH)
			{
				phase = Phase.DOWN;
				held = 0;
			}

			return step;
		}

		if (phase == Phase.DOWN && ++held >= holdTicks())
			phase = Phase.DONE;

		return null;
	}

	private static boolean attacks(Step step)
	{
		Beat beat = step.beat();
		return beat == Beat.LEAD_ATTACKS || beat == Beat.FOE_ATTACKS || beat == Beat.LEAD_SPECIAL
			|| beat == Beat.FOE_SPECIAL;
	}

	/**
	 * Tells how many game ticks the next attack was held since this was last called, so the battle lines can wait
	 * the same time.
	 *
	 * @return game ticks, 0 for none
	 */
	int takeHeldTicks()
	{
		int taken = holdTaken;
		holdTaken = 0;
		return taken;
	}

	/**
	 * Makes the beat that just started last longer, because its attack takes more than {@link #BEAT_TICKS}: the next
	 * beat starts that many game ticks later. Call it on the tick {@link #tick(boolean)} returned the step.
	 *
	 * @param extraTicks game ticks to add, 0 or less for none
	 */
	void stretch(int extraTicks)
	{
		if (extraTicks > 0)
			wait += extraTicks;
	}

	/** @return whether the battle's result is in, so no turn can be added and only what is left plays */
	boolean over()
	{
		return sealed;
	}

	/** @return how many game ticks the loser stays down: {@link #KNOCKED_OUT_TICKS} for a wild loser */
	int holdTicks()
	{
		return leadWon ? KNOCKED_OUT_TICKS : HOLD_TICKS;
	}

	/** @return whether the wild creature lies knocked out: the lead won and the loser is down */
	boolean knockedOut()
	{
		return leadWon && phase == Phase.DOWN;
	}

	/**
	 * Tells whether the battle lines may start showing: from one game tick after the first beat, so each line
	 * appears as its blow lands ({@link TurnMotion#IMPACT_TICK} client ticks, one game tick, after its beat starts).
	 *
	 * The face-off beat has no text (the opening line is not shown), so the lines wait one more beat for each face-off.
	 *
	 * @return true from one game tick after the first beat, plus one beat for each face-off
	 */
	boolean linesDue()
	{
		return sinceFirst >= 1 + faceOffs * BEAT_TICKS;
	}

	/** @return the stage the battle is at */
	Phase phase()
	{
		return phase;
	}

	/** @return whether the battle lines have started: true from the tick the first beat plays */
	boolean fightStarted()
	{
		return phase != Phase.WALKING;
	}

	/** @return whether the lead is the one that goes down */
	boolean leadLost()
	{
		return !leadWon;
	}

	/**
	 * Works out how far a creature is pushed along its facing at one moment of a lunge or a recoil: out and back
	 * again, smoothly.
	 *
	 * @param age client ticks since the beat began
	 * @param tiles the furthest it goes, in tiles; negative for backwards
	 * @return the distance along the facing, 0 at the start and again once {@link #LUNGE_TICKS} are up
	 */
	static double lunge(int age, double tiles)
	{
		if (age < 0 || age >= LUNGE_TICKS)
			return 0.0;

		return tiles * Math.sin(Math.PI * age / LUNGE_TICKS);
	}

	/** @return the steps, for tests and logging */
	List<Step> steps()
	{
		return Collections.unmodifiableList(steps);
	}
}
