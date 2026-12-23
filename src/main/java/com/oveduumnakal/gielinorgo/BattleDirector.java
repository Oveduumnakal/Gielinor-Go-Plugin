/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import java.util.Collections;
import java.util.List;
import java.util.function.IntSupplier;

/**
 * Runs a battle the player steers: it keeps the session and the choice timer, opens the prompt when the scene has
 * played the last turn, turns a choice into a turn of the game, hands the turn to the scene and to whoever shows the
 * text, and ends the battle when the player leaves it. It holds no game client types: the scene and the listener are
 * small interfaces the plugin fills in, so every rule can be tested with fakes. Every method must be called on the
 * game thread.
 */
final class BattleDirector
{
	/** What acts the battle out on screen. A battle with no scene is played in text only. */
	interface Scene
	{
		/** @return whether the scene is still on screen; false once it ended by itself */
		boolean active();

		/** @return whether the scene has played every turn it was given and waits for the next */
		boolean waiting();

		/**
		 * Adds a turn.
		 *
		 * @param turn the turn
		 */
		void append(TurnResult turn);

		/**
		 * Gives the battle its end: what is left plays, and the scene ends by itself.
		 *
		 * @param won whether the player won
		 */
		void finishWith(boolean won);

		/**
		 * Shows another creature of the team as the lead.
		 *
		 * @param entered the creature that steps in
		 */
		void showLead(Combatant entered);

		/** Ends the scene at once, with a fade, because the player ran. */
		void runAway();

		/**
		 * Ends the scene at once and drops every turn still queued on it, for a battle that cannot go on: the foe was
		 * caught or ran off, or the other side left.
		 */
		void end();
	}

	/** Hears what happens, to show it. */
	interface Listener
	{
		/**
		 * A turn was played.
		 *
		 * @param session the battle
		 * @param turn the turn
		 * @param closing the lines that close the battle when this turn ended it, else none
		 * @param hasScene whether a scene acts the turn out, so it shows the blows itself
		 */
		void turn(BattleSession session, TurnResult turn, List<BattleLine> closing, boolean hasScene);

		/**
		 * A jar was thrown. Called before the turn is shown, and before the director ends the scene of a battle a catch
		 * or a creature that ran off has over, so the catch effects start while the scene still holds the foe.
		 *
		 * @param session the battle
		 * @param jar the jar thrown
		 * @param outcome what it did
		 */
		void jarThrown(BattleSession session, JarType jar, CatchOutcome outcome);
	}

	/** Game ticks between the turns of an automatic battle played in text, so there is time to run. */
	static final int TEXT_PAUSE = 3;

	private final GoGame game;
	private final IntSupplier turnSeconds;
	private final Listener listener;
	private TurnClock clock;
	private BattleSession session;
	private Scene scene;
	private boolean promptOpen;
	private boolean automatic;
	private BattleChoice queued;
	private int waited;
	/** Whether the last choice played took up its turn; a jar that could not be thrown does not. */
	private boolean lastUsed;

	/**
	 * Makes a director with no battle.
	 *
	 * @param game the game
	 * @param turnSeconds gives the seconds a player has to choose, read each time a prompt opens
	 * @param listener who shows what happens
	 */
	BattleDirector(GoGame game, IntSupplier turnSeconds, Listener listener)
	{
		this.game = game;
		this.turnSeconds = turnSeconds;
		this.clock = new TurnClock(turnSeconds.getAsInt());
		this.listener = listener;
	}

	/** @return whether a battle is on */
	boolean active()
	{
		return session != null;
	}

	/** @return the battle, or null when none is on */
	BattleSession session()
	{
		return session;
	}

	/** @return whether the battle waits for the player's choice right now */
	boolean promptOpen()
	{
		return session != null && promptOpen;
	}

	/**
	 * Starts a battle. It waits for a choice at once when it has no scene, and as soon as the scene waits when it
	 * has one.
	 *
	 * @param battle the battle
	 * @param stage what acts it out, or null for text only
	 */
	void begin(BattleSession battle, Scene stage)
	{
		end();
		session = battle;
		scene = stage;
		promptOpen = false;
		if (stage == null && battle.friendTurn() != null)
			openFriend();
		else if (stage == null)
			open();
	}

	/**
	 * Starts a wild battle that plays itself turn by turn, the creature picking its own attacks. No choice is ever
	 * open, but the player may ask to run ({@link #flee()}), to use an item ({@link #queueItem}), to switch
	 * ({@link #queueSwitch}) or to throw a jar ({@link #queueCatch}). Walking away does
	 * not end it: what is left is played at once and the result is written, as a battle that plays itself always has.
	 *
	 * @param battle the battle
	 * @param stage what acts it out, or null for text only
	 */
	void beginAutomatic(BattleSession battle, Scene stage)
	{
		end();
		session = battle;
		scene = stage;
		promptOpen = false;
		automatic = true;
		queued = null;
		waited = 0;
	}

	/** @return whether the battle that is on plays itself */
	boolean automatic()
	{
		return session != null && automatic;
	}

	/**
	 * Asks to run from the automatic battle. The try is made in place of the creature's next attack, and replaces
	 * an item that was waiting.
	 *
	 * @return whether an automatic battle is on to run from
	 */
	boolean flee()
	{
		if (!automatic())
			return false;

		queued = BattleChoice.run();
		return true;
	}

	/**
	 * Asks to use an item in the automatic battle. It is used in place of the creature's next attack, and replaces a
	 * try to run or an item that was waiting. The item is spent only when the turn is played; it is kept when it
	 * would do nothing by then or the battle ends without that turn. Nothing is queued while a fainted creature
	 * waits to be replaced.
	 *
	 * @param item an item choice with its type and target
	 * @return whether the item now waits for its turn
	 */
	boolean queueItem(BattleChoice item)
	{
		if (!automatic() || item.kind() != BattleChoice.Kind.ITEM || item.itemType() == null
			|| session.state().needsSwitch())
			return false;

		queued = item;
		return true;
	}

	/**
	 * Asks to bring another creature into the automatic battle. It steps in in place of the creature's next attack,
	 * and replaces a try to run or an item that was waiting. Nothing is queued while a fainted creature waits to be
	 * replaced, since the battle brings the next one in by itself.
	 *
	 * @param next a switch choice with the place of the creature that steps in
	 * @return whether the switch now waits for its turn
	 */
	boolean queueSwitch(BattleChoice next)
	{
		if (!automatic() || next.kind() != BattleChoice.Kind.SWITCH || session.state().needsSwitch()
			|| !session.state().switchTargets().contains(next.teamIndex()))
			return false;

		queued = next;
		return true;
	}

	/**
	 * Asks to throw a jar in the automatic wild battle. It is thrown in place of the creature's next attack, with the
	 * odds of that turn, and replaces a try to run, an item or a switch that was waiting. The jar is spent only when
	 * the turn is played. Nothing is queued while a fainted creature waits to be replaced, or against a trainer.
	 *
	 * @param jar a catch choice that names its jar
	 * @return whether the throw now waits for its turn
	 */
	boolean queueCatch(BattleChoice jar)
	{
		if (!automatic() || !session.wild() || jar.kind() != BattleChoice.Kind.CATCH || jar.jar() == null
			|| session.state().needsSwitch())
			return false;

		queued = jar;
		return true;
	}

	/** @return whether a try to run from the automatic battle waits for its turn */
	boolean fleeing()
	{
		return automatic() && queued != null && queued.kind() == BattleChoice.Kind.RUN;
	}

	/**
	 * Plays an automatic battle to its end at once and writes the result, for a player who walks away, logs out or
	 * stops the plugin. Only the closing lines of the last turn are shown. Does nothing for any other battle.
	 */
	void finish()
	{
		if (!automatic())
			return;

		BattleSession played = session;
		Scene stage = scene;
		TurnResult last = playOut();
		if (stage != null)
			stage.end();

		if (last != null)
			listener.turn(played, last, game.closingLines(played, last), false);
	}

	/**
	 * Writes the result of an automatic battle without showing anything or touching the scene, for when the client is
	 * closing and this is not the game thread. Does nothing for any other battle.
	 */
	void settle()
	{
		if (automatic())
			playOut();
	}

	/** Plays the rest of the automatic battle and drops it. */
	private TurnResult playOut()
	{
		queued = null;
		TurnResult last = null;
		while (!session.over())
		{
			TurnResult turn = game.act(session, autoChoice());
			if (turn == null)
				break;

			last = turn;
		}

		drop();
		return last;
	}

	/**
	 * Describes the battle for the panel and the prompt.
	 *
	 * @return the view, or null when no choice is open
	 */
	BattleView view()
	{
		if (!promptOpen())
			return null;

		return game.battleView(session, clock.secondsLeft(), clock.fractionLeft());
	}

	/**
	 * Moves on by one game tick: opens the prompt when the scene is ready, counts the time to choose, and ends the
	 * battle as running when the player left it. A scene that ended by itself, such as one cleared by a map load, is
	 * dropped and the battle goes on as a text battle.
	 *
	 * @param forfeit whether the player left the battle: logged out, hopped, walked away or the creature is gone
	 */
	void gameTick(boolean forfeit)
	{
		if (session == null)
			return;

		if (forfeit)
		{
			if (automatic)
				finish();
			else
				giveUp();

			return;
		}

		if (scene != null && !scene.active())
			scene = null;

		if (session.friendTurn() != null)
		{
			friendTick();
			return;
		}

		if (automatic)
		{
			automaticTick();
			return;
		}

		if (!promptOpen)
		{
			if (scene == null || scene.waiting())
				open();

			return;
		}

		if (clock.tick())
			choose(autoChoice());
	}

	/**
	 * Chooses for the player when the time is up: the next creature after a faint, otherwise an attack.
	 *
	 * @return the choice
	 */
	BattleChoice autoChoice()
	{
		BattleState state = session.state();
		return state.needsSwitch() ? BattleChoice.switchTo(state.firstAlive()) : BattleChoice.attack();
	}

	/**
	 * Plays the player's choice.
	 *
	 * @param choice what the player chose
	 * @return true when the choice was played; false when no choice is open or the battle does not accept it
	 */
	boolean choose(BattleChoice choice)
	{
		if (session == null || !promptOpen)
			return false;

		if (session.friendTurn() != null)
			return chooseForFriend(choice);

		return play(choice);
	}

	/** Plays the next turn of an automatic battle once the scene is ready and the pause is over. */
	private void automaticTick()
	{
		if (scene != null && !scene.waiting())
			return;

		waited++;
		if (scene == null && waited < TEXT_PAUSE)
			return;

		waited = 0;
		if (queued != null && !session.state().needsSwitch())
		{
			BattleChoice asked = queued;
			queued = null;
			if (play(asked) && lastUsed)
				return;
		}

		play(autoChoice());
	}

	private boolean play(BattleChoice choice)
	{
		BattleSession played = session;
		JarType jar = choice.kind() == BattleChoice.Kind.CATCH && choice.jar() == null ? game.jarFor(played)
			: choice.jar();
		TurnResult turn = game.act(played, choice);
		lastUsed = turn != null && turn.turnUsed();
		if (turn == null)
			return false;

		if (!turn.turnUsed())
		{
			listener.turn(played, turn, Collections.emptyList(), scene != null);
			return true;
		}

		promptOpen = false;
		clock.close();
		Scene stage = scene;
		TurnResult.Status status = turn.status();
		List<BattleLine> closing = game.closingLines(played, turn);
		if (turn.thrown() != null)
			listener.jarThrown(played, jar, turn.thrown());

		if (stage != null)
			playOnScene(stage, turn, status);

		listener.turn(played, turn, closing, stage != null);
		if (status.over())
		{
			drop();
			return true;
		}

		if (stage == null && !automatic)
			open();

		return true;
	}

	private boolean chooseForFriend(BattleChoice choice)
	{
		if (choice.kind() == BattleChoice.Kind.RUN)
		{
			giveUp();
			return true;
		}

		if (!game.actFriend(session, choice))
			return false;

		friendPlayed();
		return true;
	}

	/**
	 * Moves a battle against a friend on by one game tick: ends it when the friend left or stopped answering, shows
	 * the turns that were played, and keeps the choice on screen once the scene has caught up. The time to choose
	 * is kept by the battle itself, which chooses for the player when it runs out; the clock here only counts the
	 * seconds shown (#582).
	 */
	private void friendTick()
	{
		BattleSession battle = session;
		game.friendEnded(battle);
		if (battle.friendTurn().ended() != null)
		{
			Scene stage = scene;
			session = null;
			scene = null;
			promptOpen = false;
			clock.close();
			if (stage != null)
				stage.end();

			return;
		}

		clock.tick();
		friendPlayed();
		if (session == null || promptOpen || (scene != null && !scene.waiting()))
			return;

		openFriend();
	}

	/** Opens the choice of a battle against a friend, on the time both players share, and tells the friend. */
	private void openFriend()
	{
		promptOpen = true;
		clock = new TurnClock(FriendTurnBattle.TURN_SECONDS);
		clock.open();
		game.friendOpened(session);
	}

	private void friendPlayed()
	{
		BattleSession played = session;
		TurnResult turn = game.friendTurn(played);
		while (turn != null && session != null)
		{
			promptOpen = false;
			clock.close();
			Scene stage = scene;
			TurnResult.Status status = turn.status();
			List<BattleLine> closing = game.closingLines(played, turn);
			if (stage != null)
				playOnScene(stage, turn, status);

			listener.turn(played, turn, closing, stage != null);
			if (status.over())
			{
				session = null;
				scene = null;
				return;
			}

			turn = game.friendTurn(played);
		}
	}

	private void playOnScene(Scene stage, TurnResult turn, TurnResult.Status status)
	{
		Combatant entered = turn.enteredMine();
		if (entered != null && stage.active())
			stage.showLead(entered);

		if (status == TurnResult.Status.RAN)
		{
			stage.runAway();
			return;
		}

		if (status == TurnResult.Status.CAUGHT || status == TurnResult.Status.FOE_FLED)
		{
			stage.end();
			return;
		}

		stage.append(turn);
		if (status == TurnResult.Status.WON)
			stage.finishWith(true);
		else if (status == TurnResult.Status.LOST)
			stage.finishWith(false);
	}

	/** Ends the battle as running: the player left it. Nothing is won, and the scene ends. */
	void giveUp()
	{
		BattleSession leaving = session;
		Scene stage = scene;
		drop();
		promptOpen = false;
		clock.close();
		if (leaving != null)
			game.forfeit(leaving);

		if (stage != null)
			stage.end();
	}

	/**
	 * Ends the battle for when the plugin stops or the player leaves the game: an automatic one is played out, any
	 * other is run from. Whatever was won or lost stays as it is. Running from an Elite battle counts as a loss and
	 * ends the run.
	 */
	void end()
	{
		if (automatic())
			finish();
		else if (session != null)
			giveUp();
	}

	private void drop()
	{
		session = null;
		scene = null;
		automatic = false;
		queued = null;
	}

	private void open()
	{
		promptOpen = true;
		clock = new TurnClock(turnSeconds.getAsInt());
		clock.open();
	}
}
