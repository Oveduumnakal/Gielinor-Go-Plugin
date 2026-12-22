/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import java.util.function.Supplier;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import net.runelite.api.Client;
import net.runelite.api.WorldView;

/**
 * Acts out the turns of a duel between two bodies, the same way in a battle against a wild creature and in a team
 * battle: a melee attacker steps up, strikes and steps back, a ranged or magic attacker stays put and a
 * {@link BattleProjectile} crosses the gap, and the blow lands at {@link TurnMotion#IMPACT_TICK} for every style.
 * It owns the turn in progress and the projectile; the stage that uses it owns the bodies and everything else.
 * Every method must be called on the game thread.
 */
final class DuelActing
{
	private static final Logger log = LoggerFactory.getLogger(DuelActing.class);

	/** Share of a body's height a projectile leaves from and lands at. */
	private static final double SHOT_HEIGHT = 0.6;

	/** One of the two bodies of a duel. */
	interface Side
	{
		/**
		 * Acts out a move.
		 *
		 * @param act the move
		 */
		void act(CreatureBody.Act act);

		/**
		 * Steps up to the target, strikes and steps back.
		 *
		 * @param distance how far it steps, in tiles
		 * @param act the attack
		 */
		void meleeTurn(double distance, CreatureBody.Act act);

		/**
		 * Tells how long the animation of a move runs.
		 *
		 * @param act the move
		 * @return its length in client ticks, 0 when it has none
		 */
		default int actTicks(CreatureBody.Act act)
		{
			return 0;
		}

		/** @return whether the body is in the middle of a melee turn: stepping up, striking or stepping back */
		default boolean turning()
		{
			return false;
		}

		/** @return the body's world x, in tiles */
		double x();

		/** @return the body's world y, in tiles */
		double y();

		/** @return how tall the body is drawn, in scene units */
		double height();

		/** @return how large the body is drawn compared with the real monster, where 1.0 is as modelled */
		default double drawScale()
		{
			return 1.0;
		}

		/**
		 * Gives the height of the ground the body is drawn on.
		 *
		 * @return the scene's z of its feet, or NaN when it is not known, in which case a projectile follows the
		 *     terrain under its flight
		 */
		default double groundZ()
		{
			return Double.NaN;
		}
	}

	/** The one flying object of a duel: an arrow, a bolt or a breath. A turn launches it once. */
	interface Shot
	{
		/**
		 * Gets a flight ready.
		 *
		 * @param flight which look
		 * @param route the way it flies
		 * @param casterScale how large the caster is drawn compared with the real monster
		 * @return false when the look has no model, so this attack shows no projectile
		 */
		boolean launch(ProjectileLook flight, ProjectilePath route, double casterScale);

		/**
		 * Puts the projectile where it is at a moment of the turn.
		 *
		 * @param age client ticks since the turn began
		 * @param view the top level world view
		 * @param plane the plane of the battle
		 */
		void place(int age, WorldView view, int plane);

		/** Takes the projectile out of the scene. */
		void hide();

		/** Takes the projectile out of the scene for good. */
		void remove();
	}

	/** Makes the lead creature's side of a duel from the follower. */
	private static final class LeadSide implements Side
	{
		private final FollowerService follower;

		private LeadSide(FollowerService follower)
		{
			this.follower = follower;
		}

		@Override
		public void act(CreatureBody.Act act)
		{
			follower.act(act);
		}

		@Override
		public void meleeTurn(double distance, CreatureBody.Act act)
		{
			follower.meleeTurn(distance, act);
		}

		@Override
		public int actTicks(CreatureBody.Act act)
		{
			return follower.actTicks(act);
		}

		@Override
		public boolean turning()
		{
			return follower.turning();
		}

		@Override
		public double x()
		{
			return follower.x();
		}

		@Override
		public double y()
		{
			return follower.y();
		}

		@Override
		public double height()
		{
			return follower.tagHeight();
		}

		@Override
		public double drawScale()
		{
			return follower.drawScale();
		}

		@Override
		public double groundZ()
		{
			return follower.groundZ();
		}
	}

	private final Client client;
	private final ProjectileModels projectileModels;
	private final Side lead;
	private final Side foe;
	private double gap = TurnMotion.GAP_TILES;
	private final Supplier<Shot> shots;
	private Shot projectile;

	/** Whether a projectile failed in this scene, so none is built again until {@link #release()}. */
	private boolean projectileFailed;
	private BattleTimeline.Step lastAttack;
	private int turnAge = TurnMotion.TURN_TICKS;
	private boolean impactPending;
	private boolean impactMissed;
	private boolean impactOnLead;
	private volatile Status leadTag;
	private volatile Status foeTag;
	private volatile Double leadHealth;
	private volatile Double foeHealth;
	private volatile int shownPlace = -1;
	private BattleHealth struck;

	/**
	 * Creates the helper with no turn in progress.
	 *
	 * @param client the game client
	 * @param projectileModels where the models of the projectiles are built
	 * @param lead the lead creature's side
	 * @param foe the other creature's side
	 */
	DuelActing(Client client, ProjectileModels projectileModels, Side lead, Side foe)
	{
		this.client = client;
		this.projectileModels = projectileModels;
		this.lead = lead;
		this.foe = foe;
		this.shots = () -> new BattleProjectile(this.client, this.projectileModels);
	}

	/**
	 * Creates the helper with its own source of projectiles, so a test can count the casts.
	 *
	 * @param shots makes the projectile, once, the first time a turn needs one
	 * @param lead the lead creature's side
	 * @param foe the other creature's side
	 */
	DuelActing(Supplier<Shot> shots, Side lead, Side foe)
	{
		this.client = null;
		this.projectileModels = null;
		this.lead = lead;
		this.foe = foe;
		this.shots = shots;
	}

	/**
	 * Tells whether the next attack may start.
	 *
	 * @return true when neither creature is in the middle of a melee turn
	 */
	boolean settled()
	{
		return !lead.turning() && !foe.turning();
	}

	/**
	 * Makes the lead creature's side of a duel.
	 *
	 * @param follower the lead creature
	 * @return its side
	 */
	static Side leadOf(FollowerService follower)
	{
		return new LeadSide(follower);
	}

	/**
	 * Sets how far apart the two bodies stand, edge to edge, so a melee attacker knows how far to step.
	 *
	 * @param tiles the gap that worked, in tiles
	 */
	void setGap(double tiles)
	{
		gap = tiles;
	}

	/**
	 * Plays one beat of a duel: the blow of the beat before lands first, if it has not yet.
	 *
	 * @param step the beat
	 * @param leadLost whether the lead is the one that goes down at {@link BattleTimeline.Beat#FINISH}
	 */
	void play(BattleTimeline.Step step, boolean leadLost)
	{
		if (isAttack(step))
		{
			if (step == lastAttack)
				return;

			lastAttack = step;
		}
		else
		{
			lastAttack = null;
		}

		landBlow();
		startHealth(step);
		switch (step.beat())
		{
			case FACE_OFF:
				break;

			case LEAD_ATTACKS:
				leadStrikes(step, CreatureBody.Act.ATTACK);
				break;

			case FOE_ATTACKS:
				foeStrikes(step, CreatureBody.Act.ATTACK);
				break;

			case LEAD_SPECIAL:
				leadStrikes(step, CreatureBody.Act.SPECIAL);
				break;

			case FOE_SPECIAL:
				foeStrikes(step, CreatureBody.Act.SPECIAL);
				break;

			case DOT:
			case SKIP:
				if (step.onLead())
					lead.act(CreatureBody.Act.HIT);
				else
					foe.act(CreatureBody.Act.HIT);

				break;

			case TAG:
				break;

			case CAST:
				if (step.onLead())
					lead.act(CreatureBody.Act.ATTACK);
				else
					foe.act(CreatureBody.Act.ATTACK);

				break;

			case LEAD_FELL:
				lead.act(CreatureBody.Act.DEFEATED);
				break;

			case LEAD_ENTERS:
				break;

			default:
				if (leadLost)
					lead.act(CreatureBody.Act.DEFEATED);
				else
					foe.act(CreatureBody.Act.DEFEATED);

				break;
		}

		if (step.tagged())
		{
			leadTag = step.leadStatus();
			foeTag = step.foeStatus();
		}
		else if (step.beat() == BattleTimeline.Beat.FINISH || step.beat() == BattleTimeline.Beat.LEAD_FELL
			|| step.beat() == BattleTimeline.Beat.LEAD_ENTERS)
		{
			leadTag = null;
			foeTag = null;
		}
	}

	/**
	 * @param step a beat
	 * @return whether it is an attack, which starts a cast or a shot and so must start only once
	 */
	private static boolean isAttack(BattleTimeline.Step step)
	{
		BattleTimeline.Beat beat = step.beat();
		return beat == BattleTimeline.Beat.LEAD_ATTACKS || beat == BattleTimeline.Beat.FOE_ATTACKS
			|| beat == BattleTimeline.Beat.LEAD_SPECIAL || beat == BattleTimeline.Beat.FOE_SPECIAL;
	}

	/**
	 * Tells how many game ticks the beat that {@link #play} just started lasts: {@link BattleTimeline#BEAT_TICKS},
	 * or longer when the attack or the reaction to it takes longer. Call it right after {@link #play}.
	 *
	 * @param step the beat that was played
	 * @return game ticks, never less than {@link BattleTimeline#BEAT_TICKS}
	 */
	int beatTicks(BattleTimeline.Step step)
	{
		try
		{
			switch (step.beat())
			{
				case LEAD_ATTACKS:
					return attackBeat(step, lead, foe, CreatureBody.Act.ATTACK);

				case FOE_ATTACKS:
					return attackBeat(step, foe, lead, CreatureBody.Act.ATTACK);

				case LEAD_SPECIAL:
					return attackBeat(step, lead, foe, CreatureBody.Act.SPECIAL);

				case FOE_SPECIAL:
					return attackBeat(step, foe, lead, CreatureBody.Act.SPECIAL);

				case DOT:
				case SKIP:
					Side flinching = step.onLead() ? lead : foe;
					return AttackLength.flinchTicks(flinching.actTicks(CreatureBody.Act.HIT));

				case CAST:
					Side casting = step.onLead() ? lead : foe;
					return AttackLength.flinchTicks(casting.actTicks(CreatureBody.Act.ATTACK));

				default:
					return BattleTimeline.BEAT_TICKS;
			}
		}
		catch (RuntimeException | AssertionError e)
		{
			log.debug("Gielinor Go: could not time a beat", e);
			return BattleTimeline.BEAT_TICKS;
		}
	}

	private static int attackBeat(BattleTimeline.Step step, Side attacker, Side target, CreatureBody.Act act)
	{
		return AttackLength.beatTicks(step.melee(), attacker.actTicks(act), target.actTicks(CreatureBody.Act.HIT),
			!step.missed());
	}

	/**
	 * Tells which status a creature of the duel shows as a tag right now. May be called from the render thread.
	 *
	 * @param onLead true for the lead creature, false for the other one
	 * @return the status, or null for none
	 */
	/**
	 * @param onLead whether to ask about the creature on the player's side
	 * @return the share of full health the scene shows for it, or null while it is not known
	 */
	Double healthOf(boolean onLead)
	{
		return onLead ? leadHealth : foeHealth;
	}

	/**
	 * @param place a creature's place in the player's battle team
	 * @return the share of full health the scene shows for it, or null when it is not the one on stage
	 */
	Double teamHealth(int place)
	{
		return place == shownPlace ? leadHealth : null;
	}

	/**
	 * Sets what the scene shows for one creature, as one comes in or leaves.
	 *
	 * @param onLead whether it is the creature on the player's side
	 * @param share the share of full health, or null to show none
	 */
	void showHealth(boolean onLead, Double share)
	{
		if (onLead)
		{
			leadHealth = share;
			shownPlace = -1;
		}
		else
		{
			foeHealth = share;
		}
	}

	/**
	 * Clears what floated over a creature as another one steps into its place: its status tag and its health bar. A
	 * blow that is still to land keeps its damage for the creature that stays.
	 *
	 * @param onLead whether the creature stepping in is on the player's side
	 */
	void stepIn(boolean onLead)
	{
		if (struck != null)
		{
			leadHealth = struck.lead();
			foeHealth = struck.foe();
			struck = null;
		}

		if (onLead)
			leadTag = null;
		else
			foeTag = null;

		showHealth(onLead, null);
	}

	/**
	 * Takes the health a beat starts with. An attack's own damage waits for the blow to land.
	 */
	private void startHealth(BattleTimeline.Step step)
	{
		if (step.beat() == BattleTimeline.Beat.LEAD_ENTERS)
		{
			leadHealth = null;
			shownPlace = -1;
		}

		BattleHealth around = step.health();
		if (around == null)
			return;

		shownPlace = around.minePlace();
		if (isAttack(step))
		{
			leadHealth = around.leadBefore();
			foeHealth = around.foeBefore();
			struck = around;
		}
		else
		{
			leadHealth = around.lead();
			foeHealth = around.foe();
		}
	}

	Status tagOf(boolean onLead)
	{
		return onLead ? leadTag : foeTag;
	}

	/**
	 * The lead attacks: a melee attacker steps up to the other body, any other stays put and shoots. The other body
	 * reacts when the blow lands ({@link #advanceTurn(WorldView, int)}).
	 *
	 * @param step the step
	 * @param act the lead's attack
	 */
	private void leadStrikes(BattleTimeline.Step step, CreatureBody.Act act)
	{
		if (step.melee())
			lead.meleeTurn(gap - TurnMotion.CONTACT_TILES, act);
		else
			lead.act(act);

		beginTurn(step, false);
	}

	/**
	 * The other creature attacks, the same way. The lead reacts when the blow lands.
	 *
	 * @param step the step
	 * @param act the other creature's attack
	 */
	private void foeStrikes(BattleTimeline.Step step, CreatureBody.Act act)
	{
		if (step.melee())
			foe.meleeTurn(gap - TurnMotion.CONTACT_TILES, act);
		else
			foe.act(act);

		beginTurn(step, true);
	}

	/**
	 * Starts counting a turn and, for a shot, sends the projectile on its way. A miss is acted out like a hit, but the
	 * target does not react.
	 *
	 * @param step the step
	 * @param leadIsHit whether the lead is the one that is hit
	 */
	private void beginTurn(BattleTimeline.Step step, boolean leadIsHit)
	{
		turnAge = 0;
		impactPending = true;
		impactMissed = step.missed();
		impactOnLead = leadIsHit;
		if (projectile != null)
			projectile.remove();

		if (step.melee() || step.look() == null || projectileFailed)
			return;

		try
		{
			Side from = leadIsHit ? foe : lead;
			Side to = leadIsHit ? lead : foe;
			ProjectilePath route = new ProjectilePath(from.x(), from.y(), from.height() * SHOT_HEIGHT, from.groundZ(),
				to.x(), to.y(), to.height() * SHOT_HEIGHT, to.groundZ());
			if (projectile == null)
				projectile = shots.get();

			projectile.launch(step.look(), route, from.drawScale());
		}
		catch (RuntimeException | AssertionError e)
		{
			log.debug("Gielinor Go: could not launch a projectile", e);
			projectileFailed = true;
			dropProjectile();
		}
	}

	/**
	 * Moves the turn on by one client tick: the blow lands at {@link TurnMotion#IMPACT_TICK}, and a projectile that
	 * is in the air is placed. A failure costs the projectile, not the battle.
	 *
	 * @param view the top level world view
	 * @param plane the plane of the battle
	 */
	void advanceTurn(WorldView view, int plane)
	{
		if (turnAge >= TurnMotion.TURN_TICKS)
			return;

		turnAge++;
		if (impactPending && turnAge >= TurnMotion.IMPACT_TICK)
			landBlow();

		if (projectile == null)
			return;

		try
		{
			projectile.place(turnAge, view, plane);
		}
		catch (RuntimeException | AssertionError e)
		{
			log.debug("Gielinor Go: could not move the projectile", e);
			projectileFailed = true;
			dropProjectile();
		}
	}

	/** Makes the target of the turn react, unless the attack missed, and takes the projectile away. */
	private void landBlow()
	{
		if (struck != null)
		{
			leadHealth = struck.lead();
			foeHealth = struck.foe();
			struck = null;
		}

		if (!impactPending)
			return;

		impactPending = false;
		if (!impactMissed)
			reactToHit();

		if (projectile != null)
			projectile.hide();
	}

	/** Makes the target of the turn flinch. A miss never calls this. */
	private void reactToHit()
	{
		if (impactOnLead)
			lead.act(CreatureBody.Act.HIT);
		else
			foe.act(CreatureBody.Act.HIT);
	}

	/** Ends a turn that is cut short: no blow lands and the projectile goes. */
	void settle()
	{
		impactPending = false;
		turnAge = TurnMotion.TURN_TICKS;
		if (projectile != null)
			projectile.hide();
	}

	/** Ends the turn and takes the projectile away for good, for when the scene is over. Safe at any time. */
	void release()
	{
		leadTag = null;
		foeTag = null;
		leadHealth = null;
		foeHealth = null;
		shownPlace = -1;
		struck = null;
		impactPending = false;
		turnAge = TurnMotion.TURN_TICKS;
		lastAttack = null;
		projectileFailed = false;
		dropProjectile();
	}

	/** Takes the projectile away for good: after a failure, it is not tried again in this scene. */
	private void dropProjectile()
	{
		Shot gone = projectile;
		projectile = null;
		if (gone == null)
			return;

		try
		{
			gone.remove();
		}
		catch (RuntimeException | AssertionError e)
		{
			log.debug("Gielinor Go: could not remove the projectile", e);
		}
	}
}
