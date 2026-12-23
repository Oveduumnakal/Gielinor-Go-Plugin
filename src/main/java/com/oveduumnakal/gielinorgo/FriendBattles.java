/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.function.Consumer;
import java.util.function.LongSupplier;

/**
 * Battles between friends in the same RuneLite party. Both players send their team and half of a random seed, and
 * each computer then plays out the same battle on its own, so the two always agree on who won. Friend battles are
 * for fun: every creature fights at full health and nothing is won, but a creature that reaches 0 health faints. A
 * challenge is only fought once the player it names says yes.
 *
 * <p>Any party member can send any message, so nothing in a message is trusted: teams are checked against the
 * species list, and an answer only counts when it matches a challenge this player really sent. It has no link to
 * the game client, so two of these can be tested against each other.
 */
final class FriendBattles
{
	/** How long a challenge waits for its answer, in milliseconds. */
	static final long CHALLENGE_TIMEOUT_MS = 60_000L;

	/**
	 * How long the challenged player has to answer, in milliseconds. It is shorter than
	 * {@link #CHALLENGE_TIMEOUT_MS}, so the answer reaches the challenger while they still wait for it.
	 */
	static final long ANSWER_TIMEOUT_MS = 50_000L;

	/** Shortest time between two battles a player takes from friends, in milliseconds, so nobody can be flooded. */
	static final long REST_MS = 10_000L;

	/** Most party members remembered as players. */
	static final int MAX_FRIENDS = 50;

	/** Splits a boss egg's rarity from its species in a message. */
	private static final char EGG_SPECIES = '/';

	/** A party member who said they play, and the team and eggs they last showed. */
	private static final class Friend
	{
		private final int trainerLevel;
		private final String[] species;
		private final int[] levels;
		private final List<StatRolls> rolls;
		private final String[][] moves;
		private final List<String> eggs;
		private final boolean[] fainted;

		private Friend(int trainerLevel, String[] species, int[] levels, List<StatRolls> rolls, String[][] moves,
			List<String> eggs, boolean[] fainted)
		{
			this.fainted = fainted;
			this.trainerLevel = trainerLevel;
			this.species = species;
			this.levels = levels;
			this.rolls = rolls;
			this.moves = moves;
			this.eggs = eggs;
		}

		private boolean sameAs(Friend other)
		{
			return trainerLevel == other.trainerLevel && Arrays.equals(species, other.species)
				&& Arrays.equals(levels, other.levels) && rolls.equals(other.rolls)
				&& Arrays.deepEquals(moves, other.moves) && eggs.equals(other.eggs)
				&& Arrays.equals(fainted, other.fainted);
		}
	}

	/** A challenge this player sent that has not been answered yet. */
	private static final class Pending
	{
		private final long friendId;
		private final long battle;
		private final long seed;
		private final String[] species;
		private final int[] levels;
		private final int[][] rolls;
		private final String[] temperaments;
		private final String[][] moves;
		private final String[] held;
		private final boolean steered;
		private final long sentMs;
		private final List<Creature> creatures;

		private Pending(long friendId, GielinorGoPartyMessage sent, long sentMs, List<Creature> creatures)
		{
			this.creatures = creatures;
			this.friendId = friendId;
			this.battle = sent.battle();
			this.seed = sent.seed();
			this.species = sent.species();
			this.levels = sent.levels();
			this.rolls = sent.rolls();
			this.temperaments = sent.temperaments();
			this.moves = sent.moves();
			this.held = sent.held();
			this.steered = sent.steered();
			this.sentMs = sentMs;
		}
	}

	/** A challenge a friend sent that the player has not answered yet. */
	private static final class Asked
	{
		private final GielinorGoPartyMessage challenge;
		private final String friendName;
		private final long receivedMs;

		private Asked(GielinorGoPartyMessage challenge, String friendName, long receivedMs)
		{
			this.challenge = challenge;
			this.friendName = friendName;
			this.receivedMs = receivedMs;
		}
	}

	private final SpeciesTable species;
	private MoveTable moveTable = MoveTable.empty();
	private final Random random;
	private final LongSupplier clock;
	private final Consumer<GielinorGoPartyMessage> outbox;
	private final Consumer<Notice> notices;
	private final Map<Long, Friend> friends = new LinkedHashMap<>();
	private final Map<Long, Asked> asked = new LinkedHashMap<>();
	private Pending pending;
	private Pending cancelled;
	private FriendTurnBattle turnBattle;
	private FriendTurnBattle started;
	private boolean helloWanted;
	private boolean changed;
	private Runnable fainted = () ->
	{
	};
	private long lastBattleMs = -REST_MS;

	/**
	 * Creates the service with no friends known.
	 *
	 * @param species every catchable species
	 * @param random the source of battle numbers and seed halves
	 * @param clock wall-clock time in milliseconds
	 * @param outbox sends a message to the party
	 * @param notices receives each line the player should be told
	 */
	FriendBattles(SpeciesTable species, Random random, LongSupplier clock, Consumer<GielinorGoPartyMessage> outbox,
		Consumer<Notice> notices)
	{
		this.species = species;
		this.random = random;
		this.clock = clock;
		this.outbox = outbox;
		this.notices = notices;
	}

	/**
	 * Sets the moves creatures can learn, which the moves a friend sends are checked against. Without this call no
	 * move is known, so a creature fights with its basic attack and a message that names moves is turned away.
	 *
	 * @param table the moves
	 * @return this service
	 */
	FriendBattles withMoves(MoveTable table)
	{
		this.moveTable = table == null ? MoveTable.empty() : table;
		return this;
	}

	/**
	 * Sets what runs after creatures of the save fainted in a battle against a friend, so the save gets written.
	 *
	 * @param action the action
	 * @return this service
	 */
	FriendBattles whenFainted(Runnable action)
	{
		fainted = action;
		return this;
	}

	/**
	 * Tells the party that this player plays, and shows them the team.
	 *
	 * @param data the player's save
	 * @param askBack whether everyone who plays should say hello back, for a player who knows nobody yet
	 */
	void hello(SaveData data, boolean askBack)
	{
		GielinorGoPartyMessage hello = message(GielinorGoPartyMessage.HELLO, 0, 0, 0, data);
		outbox.accept(askBack ? hello.askingBack() : hello);
		helloWanted = false;
	}

	/**
	 * Reports whether someone in the party is waiting to hear that this player plays. The caller sends the hello,
	 * so a burst of people joining is answered once instead of once each.
	 *
	 * @return true when a hello is owed; calling this clears the flag
	 */
	boolean takeHelloWanted()
	{
		boolean wanted = helloWanted;
		helloWanted = false;
		return wanted;
	}

	/**
	 * Reports whether messages received since the last call changed anything the panel shows: a friend's team, a
	 * battle, or the state of a challenge. A message that told nothing new does not count, so a spammer cannot make
	 * the panel redraw.
	 *
	 * @return true when something changed; calling this clears the flag
	 */
	boolean takeChanged()
	{
		boolean was = changed;
		changed = false;
		return was;
	}

	/**
	 * Gives up on a challenge nobody answered, the player's own or one the player was asked about. A friend the player
	 * did not answer is sent a decline. Called once per game tick.
	 *
	 * @return true when a challenge just ran out of time, so the panel needs a refresh
	 */
	boolean expire()
	{
		long now = clock.getAsLong();
		boolean expired = false;
		Iterator<Asked> open = asked.values().iterator();
		while (open.hasNext())
		{
			Asked ask = open.next();
			if (now - ask.receivedMs <= ANSWER_TIMEOUT_MS)
				continue;

			open.remove();
			decline(ask.challenge.getMemberId(), ask.challenge.battle());
			tell("You did not answer " + ask.friendName + "'s challenge", Tone.BAD);
			expired = true;
		}

		if (pending != null && !waiting(now))
		{
			pending = null;
			tell("Your challenge got no answer", Tone.BAD);
			expired = true;
		}

		return expired;
	}

	/**
	 * Cancels the challenge this player sent, because another battle is starting. A battle already on is left
	 * alone. The friend is sent a {@link GielinorGoPartyMessage#LEAVE}, so they are no longer asked about it; one
	 * whose yes crosses that message on the way is sent a second one.
	 */
	void cancelChallenge()
	{
		if (pending == null)
			return;

		cancelled = pending;
		pending = null;
		changed = true;
		outbox.accept(GielinorGoPartyMessage.leave(cancelled.friendId, cancelled.battle));
	}

	/**
	 * Takes back the player's own challenge and declines every one they were asked about, for a player who is leaving
	 * the game.
	 */
	void withdraw()
	{
		cancelChallenge();
		for (Asked ask : asked.values())
			decline(ask.challenge.getMemberId(), ask.challenge.battle());

		changed |= !asked.isEmpty();
		asked.clear();
	}

	/**
	 * Tells which challenge of a friend waits for the player's answer.
	 *
	 * @param friendId the friend's party member id
	 * @return the battle number to pass to {@link #answer}, or 0 when the friend asks for nothing
	 */
	long challengeFrom(long friendId)
	{
		Asked ask = asked.get(friendId);
		return ask == null ? 0 : ask.challenge.battle();
	}

	/**
	 * Takes up or turns down a challenge the player was asked about. A challenge taken up is fought here at once, or,
	 * when both players choose their turns, handed over by {@link #takeStarted()}; the challenger fights the same
	 * battle when the answer reaches them. A yes that cannot start a battle now leaves the challenge open.
	 *
	 * @param friendId the challenger's party member id
	 * @param battle the battle number the player was shown; an answer to any other challenge is refused
	 * @param data the player's save
	 * @param accept true to fight, false to turn it down
	 * @param steering whether the player has Choose battle actions on
	 * @param free whether the player can start a battle now; false while another battle is on
	 * @return the battle seen from this player's side, or null when none was fought at once
	 */
	TeamBattleResult answer(long friendId, long battle, SaveData data, boolean accept, boolean steering,
		boolean free)
	{
		long now = clock.getAsLong();
		Asked ask = asked.get(friendId);
		if (ask == null || ask.challenge.battle() != battle || now - ask.receivedMs > ANSWER_TIMEOUT_MS)
		{
			changed = true;
			tell("That challenge is no longer open", Tone.BAD);
			return null;
		}

		if (!accept)
		{
			asked.remove(friendId);
			changed = true;
			decline(friendId, battle);
			return null;
		}

		if (!free || busy())
		{
			tell("Finish your battle first", Tone.BAD);
			return null;
		}

		List<Creature> team = fit(data, species);
		if (team.isEmpty())
		{
			tell(GoGame.FAINTED_TEAM_TEXT, Tone.BAD);
			return null;
		}

		GielinorGoPartyMessage reply = message(GielinorGoPartyMessage.ACCEPT, friendId, battle, random.nextLong(),
			data, team).steering(steering);
		List<Combatant> mine = fighters(reply);
		List<Combatant> theirs = fighters(ask.challenge);
		asked.remove(friendId);
		changed = true;
		if (mine == null || mine.isEmpty() || theirs == null)
		{
			decline(friendId, battle);
			return null;
		}

		cancelChallenge();
		lastBattleMs = now;
		outbox.accept(reply);
		long seed = ask.challenge.seed() ^ reply.seed();
		if (steering && ask.challenge.steered())
		{
			begin(new FriendTurnBattle(battle, friendId, ask.friendName, false, mine, theirs, seed, outbox)
				.sent(team));
			return null;
		}

		boolean leadFirst = leadIsFirst(mine, data);
		TeamBattleResult fought = fight(theirs, mine, seed, false, ask.friendName).withLeadFirst(leadFirst);
		faintAfter(team, mine);
		return fought;
	}

	private void decline(long friendId, long battle)
	{
		outbox.accept(new GielinorGoPartyMessage(GielinorGoPartyMessage.DECLINE, friendId, battle, 0, 0,
			new String[0], new int[0]));
	}

	/**
	 * Tells whether an answer belongs to a challenge that was cancelled and is still within its time.
	 *
	 * @param friendId the party member id of the sender
	 * @param battle the battle id the message names
	 * @return true when it does
	 */
	private boolean cancelledBy(long friendId, long battle)
	{
		return cancelled != null && cancelled.friendId == friendId && cancelled.battle == battle
			&& clock.getAsLong() - cancelled.sentMs <= CHALLENGE_TIMEOUT_MS;
	}

	/**
	 * Challenges a friend with the whole team. The battle happens when their answer arrives.
	 *
	 * @param friendId the friend's party member id
	 * @param friendName the friend's name
	 * @param data the player's save
	 */
	void challenge(long friendId, String friendName, SaveData data)
	{
		challenge(friendId, friendName, data, false);
	}

	/**
	 * Challenges a friend with the whole team, saying whether this player wants to choose the turns. The battle is
	 * played turn by turn only when the friend wants that too.
	 *
	 * @param friendId the friend's party member id
	 * @param friendName the friend's name
	 * @param data the player's save
	 * @param steering whether this player has Choose battle actions on
	 */
	void challenge(long friendId, String friendName, SaveData data, boolean steering)
	{
		if (busy())
		{
			tell("Finish your battle first", Tone.BAD);
			return;
		}

		if (asked.containsKey(friendId))
		{
			tell("Answer " + friendName + "'s challenge first", Tone.BAD);
			return;
		}

		Friend friend = friends.get(friendId);
		if (friend == null || friend.species.length == 0)
		{
			tell(friendName + " has no team to battle", Tone.BAD);
			return;
		}

		if (data.team.isEmpty())
		{
			tell(StarterRules.offered(data) ? GoGame.STARTER_FIRST_TEXT : "Catch a creature first", Tone.BAD);
			return;
		}

		List<Creature> team = fit(data, species);
		if (team.isEmpty())
		{
			tell(GoGame.FAINTED_TEAM_TEXT, Tone.BAD);
			return;
		}

		long now = clock.getAsLong();
		if (waiting(now))
		{
			tell("Still waiting for an answer", Tone.BAD);
			return;
		}

		GielinorGoPartyMessage sent = message(GielinorGoPartyMessage.CHALLENGE, friendId, random.nextLong(),
			random.nextLong(), data, team).steering(steering);
		pending = new Pending(friendId, sent, now, team);
		outbox.accept(sent);
		tell("Challenged " + friendName + "!", Tone.INFO);
	}

	/**
	 * Handles a message from another party member.
	 *
	 * @param message the message; nothing in it is trusted
	 * @param myId this player's party member id
	 * @param senderName the sender's name, as the party service knows it
	 * @param data the player's save
	 * @param accepting whether the player takes battles from friends
	 * @return the battle the message led to, seen from this player's side, or null when it led to none
	 */
	TeamBattleResult receive(GielinorGoPartyMessage message, long myId, String senderName, SaveData data,
		boolean accepting)
	{
		return receive(message, myId, senderName, data, accepting, true);
	}

	/**
	 * Handles a message from another party member, for a player who may be busy with a battle of their own. A
	 * challenge is not fought: it is kept for {@link #answer}. A friend who accepts a challenge while the player is
	 * busy starts no battle: the player is told and the friend is sent a {@link GielinorGoPartyMessage#LEAVE} so a
	 * side played turn by turn ends too. A challenge that arrives while the player's own is unanswered is declined.
	 * A battle that both players want to choose the turns of is not played here: it is handed over by
	 * {@link #takeStarted()}, and this returns null for it.
	 *
	 * @param message the message; nothing in it is trusted
	 * @param myId this player's party member id
	 * @param senderName the sender's name, as the party service knows it
	 * @param data the player's save
	 * @param accepting whether the player takes battles from friends
	 * @param free whether the player can start a battle now; false while another battle is on
	 * @return the battle the message led to, seen from this player's side, or null when it led to none or to a battle
	 *     that is played turn by turn
	 */
	TeamBattleResult receive(GielinorGoPartyMessage message, long myId, String senderName, SaveData data,
		boolean accepting, boolean free)
	{
		long sender = message.getMemberId();
		String kind = message.kind();
		if (kind == null || sender == myId)
			return null;

		if (kind.equals(GielinorGoPartyMessage.HELLO))
		{
			meet(message);
			return null;
		}

		if (message.to() != myId)
			return null;

		if (kind.equals(GielinorGoPartyMessage.TURN) || kind.equals(GielinorGoPartyMessage.LEAVE)
			|| kind.equals(GielinorGoPartyMessage.READY))
		{
			if (kind.equals(GielinorGoPartyMessage.LEAVE) && challengeFrom(sender) == message.battle())
			{
				asked.remove(sender);
				changed = true;
				tell(senderName + " took the challenge back", Tone.INFO);
				return null;
			}

			steer(message);
			return null;
		}

		boolean fights = kind.equals(GielinorGoPartyMessage.CHALLENGE) || kind.equals(GielinorGoPartyMessage.ACCEPT);
		if (fights && message.version() != GielinorGoPartyMessage.PROTOCOL)
		{
			tell(senderName + " runs a different version of Gielinor Go", Tone.BAD);
			return null;
		}

		if (kind.equals(GielinorGoPartyMessage.CHALLENGE))
		{
			challenged(message, senderName, data, accepting);
			return null;
		}

		if (kind.equals(GielinorGoPartyMessage.ACCEPT) && cancelledBy(sender, message.battle()))
		{
			cancelled = null;
			outbox.accept(GielinorGoPartyMessage.leave(sender, message.battle()));
			return null;
		}

		if (pending == null || pending.friendId != sender || pending.battle != message.battle()
			|| !waiting(clock.getAsLong()))
			return null;

		Pending answered = pending;
		pending = null;
		changed = true;
		if (kind.equals(GielinorGoPartyMessage.DECLINE))
		{
			tell(senderName + " is not battling right now", Tone.BAD);
			return null;
		}

		List<Combatant> mine = fighters(answered.species, answered.levels, answered.rolls, answered.temperaments,
			answered.moves, answered.held);
		List<Combatant> theirs = fighters(message);
		if (!kind.equals(GielinorGoPartyMessage.ACCEPT) || mine == null || theirs == null || theirs.isEmpty())
			return null;

		remember(message);
		if (!free)
		{
			tell(senderName + " accepted, but you are in a battle", Tone.BAD);
			outbox.accept(GielinorGoPartyMessage.leave(sender, answered.battle));
			return null;
		}

		lastBattleMs = clock.getAsLong();
		long seed = answered.seed ^ message.seed();
		if (answered.steered && message.steered())
		{
			begin(new FriendTurnBattle(answered.battle, sender, senderName, true, mine, theirs, seed, outbox)
				.sent(answered.creatures));
			return null;
		}

		boolean leadFirst = leadIsFirst(mine, data);
		TeamBattleResult fought = fight(mine, theirs, seed, true, senderName).withLeadFirst(leadFirst);
		faintAfter(answered.creatures, mine);
		return fought;
	}

	/**
	 * Forgets a friend who left the party.
	 *
	 * @param memberId the friend's party member id
	 */
	void forget(long memberId)
	{
		friends.remove(memberId);
		asked.remove(memberId);
		if (pending != null && pending.friendId == memberId)
			pending = null;

		if (turnBattle != null && turnBattle.friendId() == memberId)
			turnBattle.end(FriendTurnBattle.End.LEFT);
	}

	/** Forgets every friend, for when the player joins or leaves a party. */
	void clear()
	{
		friends.clear();
		asked.clear();
		pending = null;
		if (turnBattle != null)
			turnBattle.end(FriendTurnBattle.End.LEFT);
	}

	/**
	 * Hands over the battle that both players want to choose the turns of, once, as soon as it starts.
	 *
	 * @return the battle, or null when none started since the last call
	 */
	FriendTurnBattle takeStarted()
	{
		FriendTurnBattle taken = started;
		started = null;
		return taken;
	}

	/**
	 * Moves the clocks of the battle played turn by turn on. Called once per game tick.
	 *
	 * @return the battle that is on, or null when none is
	 */
	FriendTurnBattle tickTurnBattle()
	{
		if (turnBattle == null || turnBattle.over())
			return null;

		turnBattle.timeout(clock.getAsLong());
		return turnBattle;
	}

	/**
	 * Tells whether a battle played turn by turn is on against the given player, so its messages are not held to the
	 * rate limit of ordinary ones. The battle itself refuses a turn that is not due.
	 *
	 * @param memberId the other player's party member id
	 * @return true while such a battle is on
	 */
	boolean inTurnBattleWith(long memberId)
	{
		return busy() && turnBattle.friendId() == memberId;
	}

	/**
	 * Tells whether a battle played turn by turn is still on, so no other battle starts beside it.
	 *
	 * @return true while it is
	 */
	private boolean busy()
	{
		return turnBattle != null && !turnBattle.over();
	}

	private void begin(FriendTurnBattle battle)
	{
		turnBattle = battle;
		started = battle;
		changed = true;
	}

	/**
	 * Passes a message about the battle played turn by turn to that battle. A message from a different version, or
	 * one for no battle that is on, is dropped, except that a different version ends the battle.
	 *
	 * @param message a message of kind TURN, LEAVE or READY addressed to this player
	 */
	private void steer(GielinorGoPartyMessage message)
	{
		if (turnBattle == null || turnBattle.over() || turnBattle.friendId() != message.getMemberId())
			return;

		if (message.version() != GielinorGoPartyMessage.PROTOCOL)
		{
			turnBattle.end(FriendTurnBattle.End.OUT_OF_STEP);
			return;
		}

		turnBattle.remote(message, clock.getAsLong());
	}

	/**
	 * Lists the friends the panel shows.
	 *
	 * @param names the name of every member now in the party, by member id; a friend not in it is left out
	 * @return one view per friend, in the order they were met
	 */
	List<FriendView> views(Map<Long, String> names)
	{
		boolean waiting = waiting(clock.getAsLong());
		List<FriendView> views = new ArrayList<>();
		for (Map.Entry<Long, Friend> entry : friends.entrySet())
		{
			String name = names.get(entry.getKey());
			if (name == null)
				continue;

			Friend friend = entry.getValue();
			List<String> team = new ArrayList<>();
			for (int i = 0; i < friend.species.length; i++)
			{
				String rating = ratingNote(friend.rolls.get(i));
				team.add(species.find(friend.species[i]).name() + " " + friend.levels[i] + rating);
			}

			List<String> tradeable = new ArrayList<>();
			for (GielinorGoPartyMessage.Item item : tradeable(entry.getKey()))
				tradeable.add(FriendTrades.label(item, species));

			views.add(new FriendView(entry.getKey(), name, friend.trainerLevel, String.join(", ", team),
				friend.species.length > 0, waiting && pending.friendId == entry.getKey(), tradeable)
				.withChallenge(challengeFrom(entry.getKey())));
		}

		return views;
	}

	/**
	 * Lists what a friend has shown that can be asked for in a trade: the creatures on their team that have not
	 * fainted, then their eggs. The panel shows the same list in the same order, and passes back a place in it.
	 *
	 * @param friendId the friend's party member id
	 * @return the creatures and eggs, empty for someone unknown
	 */
	List<GielinorGoPartyMessage.Item> tradeable(long friendId)
	{
		List<GielinorGoPartyMessage.Item> items = new ArrayList<>();
		Friend friend = friends.get(friendId);
		if (friend == null)
			return items;

		for (int i = 0; i < friend.species.length; i++)
		{
			if (!friend.fainted[i])
				items.add(GielinorGoPartyMessage.Item.creature(friend.species[i], friend.levels[i], 0, false,
					friend.rolls.get(i), friend.moves[i]));
		}

		for (String egg : friend.eggs)
			items.add(eggItem(egg));

		return items;
	}

	/**
	 * Keeps a challenge until the player answers it, or declines it at once when the player takes no battles now.
	 *
	 * @param message the challenge
	 * @param senderName the challenger's name
	 * @param data the player's save
	 * @param accepting whether the player takes battles from friends
	 */
	private void challenged(GielinorGoPartyMessage message, String senderName, SaveData data, boolean accepting)
	{
		List<Combatant> theirs = fighters(message);
		if (theirs == null || theirs.isEmpty())
			return;

		long now = clock.getAsLong();
		long sender = message.getMemberId();
		if (!accepting || busy() || waiting(now) || fit(data, species).isEmpty() || now - lastBattleMs < REST_MS
			|| !remember(message))
		{
			decline(sender, message.battle());
			return;
		}

		changed = true;
		if (asked.put(sender, new Asked(message, senderName, now)) == null)
			tell(senderName + " challenges you. Answer on the Battle tab", Tone.INFO);
	}

	/**
	 * Tells whether the first creature of a team is the player's lead, the one that walks beside the player.
	 *
	 * @param mine the player's fighters, in order
	 * @param data the player's save
	 * @return true when the first fighter is of the species of the creature that follows the player: the lead, or the
	 *     first creature that has not fainted when the lead has
	 */
	private static boolean leadIsFirst(List<Combatant> mine, SaveData data)
	{
		Creature lead = data.lead();
		if (lead != null && lead.fainted)
		{
			lead = null;
			for (Creature creature : data.team)
			{
				if (!creature.fainted)
				{
					lead = creature;
					break;
				}
			}
		}

		return lead != null && !mine.isEmpty() && mine.get(0).speciesKey().equals(Species.keyFor(lead.species));
	}

	/**
	 * Notes a party member who says they play. Someone met for the first time, or who asks, is owed a hello in
	 * return, so both sides end up knowing each other whoever joined or logged in first.
	 *
	 * @param message their hello
	 */
	private void meet(GielinorGoPartyMessage message)
	{
		boolean known = friends.containsKey(message.getMemberId());
		if (remember(message) && (!known || message.askBack()))
			helloWanted = true;
	}

	/**
	 * Keeps the team a party member showed.
	 *
	 * @param message any message that carries the sender's team
	 * @return true when the team made sense and was kept
	 */
	private boolean remember(GielinorGoPartyMessage message)
	{
		long sender = message.getMemberId();
		if (fighters(message) == null)
			return false;

		if (!friends.containsKey(sender) && friends.size() >= MAX_FRIENDS)
			return false;

		int trainer = Math.max(1, Math.min(XpRules.MAX_LEVEL, message.trainer()));
		Friend kept = new Friend(trainer, message.species().clone(), message.levels().clone(),
			rollsFor(message.species().length, message.rolls(), message.temperaments()), movesKept(message),
			eggsOf(message.eggs()), faintedOf(message));
		Friend before = friends.put(sender, kept);
		changed |= before == null || !before.sameAs(kept);
		return true;
	}

	/**
	 * Reads the eggs a party member says they carry.
	 *
	 * @param sent the eggs as sent, see {@link GielinorGoPartyMessage#carrying}
	 * @return those that are real, a boss egg's species being one of its rarity, at most as many as a player can carry
	 */
	private List<String> eggsOf(String[] sent)
	{
		List<String> eggs = new ArrayList<>();
		for (int i = 0; sent != null && i < sent.length && eggs.size() < SaveData.MAX_EGGS; i++)
		{
			if (sent[i] != null && eggItem(sent[i]) != null)
				eggs.add(sent[i]);
		}

		return eggs;
	}

	/**
	 * Turns one egg as sent into what can be asked for in a trade.
	 *
	 * @param sent a rarity name, or a rarity name, {@code /} and a boss egg's species key
	 * @return the egg, or null when the text makes no sense
	 */
	private GielinorGoPartyMessage.Item eggItem(String sent)
	{
		int slash = sent.indexOf(EGG_SPECIES);
		Rarity rarity = FriendTrades.rarityNamed(slash < 0 ? sent : sent.substring(0, slash));
		if (rarity == null)
			return null;

		if (slash < 0)
			return GielinorGoPartyMessage.Item.egg(rarity.name(), 0);

		String key = sent.substring(slash + 1);
		Species boss = species.find(key);
		return boss == null || boss.rarity() != rarity ? null
			: GielinorGoPartyMessage.Item.egg(rarity.name(), 0, key);
	}

	/** @return which of the message's creatures have fainted, all false when it does not say */
	private static boolean[] faintedOf(GielinorGoPartyMessage message)
	{
		int count = message.species().length;
		boolean[] sent = message.fainted();
		return sent == null || sent.length != count ? new boolean[count] : sent.clone();
	}

	/**
	 * Plays out a battle between two teams. Both players call this with the same teams in the same order and the
	 * same seed, so both get the same battle; only the wording differs by side.
	 *
	 * @param first the challenger's team, at full health
	 * @param second the team of the player who was challenged, at full health
	 * @param seed both seed halves combined
	 * @param iAmFirst whether this player is the challenger
	 * @param friendName the other player's name
	 * @return the battle seen from this player's side
	 */
	private static TeamBattleResult fight(List<Combatant> first, List<Combatant> second, long seed, boolean iAmFirst,
		String friendName)
	{
		Random dice = new Random(seed);
		List<BattleLine> lines = new ArrayList<>();
		List<Duel> duels = new ArrayList<>();
		lines.add(new BattleLine("Battle with " + friendName + "!", Tone.INFO, true));
		int firstIndex = 0;
		int secondIndex = 0;
		while (firstIndex < first.size() && secondIndex < second.size())
		{
			Combatant one = first.get(firstIndex);
			Combatant two = second.get(secondIndex);
			List<BattleLine> hits = new ArrayList<>();
			boolean firstWon = BattleSim.duelWon(one, two, dice, hits, iAmFirst);
			int oneIndex = firstIndex;
			int twoIndex = secondIndex;
			if (firstWon)
			{
				two.knockOut();
				secondIndex++;
			}
			else
			{
				one.knockOut();
				firstIndex++;
			}

			Combatant mine = iAmFirst ? one : two;
			Combatant theirs = iAmFirst ? two : one;
			boolean iWon = firstWon == iAmFirst;
			BattleLine out = new BattleLine("Your " + mine.name() + (iWon ? " beat " : " lost to ") + friendName
				+ "'s " + theirs.name() + " (Lv " + theirs.level() + ")", iWon ? Tone.GOOD : Tone.BAD, true);
			lines.add(out);
			duels.add(new Duel(mine, iAmFirst ? oneIndex : twoIndex, theirs, iAmFirst ? twoIndex : oneIndex, hits, out,
				iWon));
		}

		boolean won = (secondIndex >= second.size()) == iAmFirst;
		if (won)
			lines.add(new BattleLine("You beat " + friendName + "!", Tone.GOOD, true));
		else
			lines.add(new BattleLine(friendName + " won this one", Tone.BAD, true));

		return new TeamBattleResult(won, lines, duels);
	}

	/**
	 * Turns the team a message carries into fighters at full health.
	 *
	 * @param message the message
	 * @return the fighters, or null when the team makes no sense, see
	 *     {@link #fighters(String[], int[], int[][], String[], String[][], String[])}
	 */
	private List<Combatant> fighters(GielinorGoPartyMessage message)
	{
		return fighters(message.species(), message.levels(), message.rolls(), message.temperaments(),
			message.moves(), message.held());
	}

	/**
	 * Turns a team from a message into fighters at full health.
	 *
	 * @param keys species keys, as sent
	 * @param levels creature levels, as sent
	 * @param rolls four rolls per creature, as sent; null means every creature is average
	 * @param temperaments a temperament name per creature, as sent; null means every creature is steady
	 * @param moves the move ids of each creature, as sent; null, or an empty list for a creature, means the moves its
	 *     level unlocked
	 * @param held the item name per creature, as sent; null, or a null entry, means it holds nothing
	 * @return the fighters, empty for an empty team, or null when the team makes no sense: too many creatures, an
	 *     unknown species, a level outside 1 to 99, rolls out of range or of the wrong shape, an unknown
	 *     temperament, moves that are too many, repeated, unknown to the species or not yet unlocked at its level, or
	 *     an unknown held item
	 */
	private List<Combatant> fighters(String[] keys, int[] levels, int[][] rolls, String[] temperaments,
		String[][] moves, String[] held)
	{
		if (keys == null || levels == null || keys.length != levels.length || keys.length > SaveData.TEAM_SIZE
			|| (moves != null && moves.length != keys.length) || (held != null && held.length != keys.length))
			return null;

		List<StatRolls> made = rollsFor(keys.length, rolls, temperaments);
		if (made == null)
			return null;

		List<Combatant> fighters = new ArrayList<>();
		for (int i = 0; i < keys.length; i++)
		{
			Species found = keys[i] == null ? null : species.find(keys[i]);
			if (found == null || levels[i] < 1 || levels[i] > XpRules.MAX_LEVEL)
				return null;

			List<Move> known = movesFor(found, levels[i], moves == null ? null : moves[i]);
			if (known == null)
				return null;

			String carried = held == null ? null : held[i];
			HeldItem item = HeldItem.named(carried);
			if (carried != null && item == null)
				return null;

			fighters.add(new Combatant(found, levels[i], 1.0, made.get(i)).holding(item).moves(known));
		}

		return fighters;
	}

	/**
	 * Checks the moves a message names for one creature.
	 *
	 * @param found the creature's species
	 * @param level the creature's level
	 * @param ids the move ids as sent, or null
	 * @return the moves; what the level unlocks when none are named; null when more than four are named, one is
	 *     missing or repeated, or one is not in the species' pool at this level
	 */
	private List<Move> movesFor(Species found, int level, String[] ids)
	{
		if (ids == null || ids.length == 0)
			return moveTable.movesAt(found, level);

		if (ids.length > MoveTable.MAX_KNOWN)
			return null;

		List<Move> known = new ArrayList<>();
		for (String id : ids)
		{
			if (id == null || !moveTable.knows(found, level, id) || known.contains(moveTable.find(id)))
				return null;

			known.add(moveTable.find(id));
		}

		return known;
	}

	/**
	 * Keeps the moves a message carries, as one array of ids for each creature.
	 *
	 * @param message a message whose team already made sense
	 * @return the ids per creature, empty for a creature that sent none
	 */
	private static String[][] movesKept(GielinorGoPartyMessage message)
	{
		String[][] kept = new String[message.species().length][];
		String[][] sent = message.moves();
		for (int i = 0; i < kept.length; i++)
			kept[i] = sent == null || sent[i] == null ? new String[0] : sent[i].clone();

		return kept;
	}

	/**
	 * Reads the rolls a message carries for a team.
	 *
	 * @param size how many creatures the team has
	 * @param rolls four rolls per creature, as sent, or null for all average
	 * @param temperaments a temperament name per creature, as sent, or null for all steady
	 * @return one set of rolls per creature, or null when an array is the wrong length, a roll is out of range or
	 *     a temperament is unknown
	 */
	private static List<StatRolls> rollsFor(int size, int[][] rolls, String[] temperaments)
	{
		if ((rolls != null && rolls.length != size) || (temperaments != null && temperaments.length != size))
			return null;

		List<StatRolls> made = new ArrayList<>(size);
		for (int i = 0; i < size; i++)
		{
			if (rolls != null && rolls[i] == null)
				return null;

			int[] values = rolls == null ? null : rolls[i];
			StatRolls one = StatRolls.of(values, temperaments == null ? null : temperaments[i]);
			if (one == null)
				return null;

			made.add(one);
		}

		return made;
	}

	/**
	 * Words a creature's rating for the end of a team line.
	 *
	 * @param rolls the creature's rolls
	 * @return a space and the rating in brackets, or an empty string for an average creature
	 */
	static String ratingNote(StatRolls rolls)
	{
		StatRolls.Rating rating = rolls.rating();
		return rating == StatRolls.Rating.AVERAGE ? "" : " (" + rating.label() + ")";
	}

	/**
	 * Lists the creatures that go into a battle with a friend: the team in order, without a creature of a species this
	 * version does not know and without one that has fainted. Fighter number {@code i} of the battle is the
	 * creature at place {@code i} of this list, on this side of the mapping and in
	 * {@link GoGame#startFriendBattle}.
	 *
	 * @param data the player's save
	 * @param table the species this version knows
	 * @return the creatures, in team order
	 */
	static List<Creature> fit(SaveData data, SpeciesTable table)
	{
		List<Creature> list = new ArrayList<>();
		for (Creature creature : data.team)
		{
			if (!creature.fainted && table.find(creature.species) != null)
				list.add(creature);
		}

		return list;
	}

	/**
	 * Makes the creatures of a fight played to the end faint when their fighter did. Nothing else is written: the
	 * health of the creatures that survived stays as it was, since friend battles are for fun.
	 *
	 * @param creatures the creatures that were sent, in the order of the fighters
	 * @param mine the fighters after the fight, in the same order
	 */
	private void faintAfter(List<Creature> creatures, List<Combatant> mine)
	{
		long now = clock.getAsLong();
		boolean any = false;
		for (int i = 0; i < creatures.size() && i < mine.size(); i++)
		{
			Creature creature = creatures.get(i);
			if (!mine.get(i).fainted() || creature.fainted)
				continue;

			creature.faint(now);
			any = true;
			tell((creature.nickname != null ? creature.nickname : species.find(creature.species).name())
				+ " fainted. Revive it at a bank", Tone.BAD);
		}

		if (any)
			fainted.run();
	}

	/**
	 * Makes a message that carries this player's team. Creatures of a species this version does not know are
	 * left out, so the other side never turns the whole team away.
	 *
	 * @param kind what the message is for
	 * @param to the party member it is for, or 0 for everyone
	 * @param battle the battle's number, or 0
	 * @param seed this player's half of the seed, or 0
	 * @param data the player's save
	 * @return the message
	 */
	private GielinorGoPartyMessage message(String kind, long to, long battle, long seed, SaveData data)
	{
		List<Creature> known = new ArrayList<>();
		for (Creature creature : data.team)
		{
			if (species.find(creature.species) != null)
				known.add(creature);
		}

		return message(kind, to, battle, seed, data, known);
	}

	/**
	 * Makes a message that carries the given creatures of this player's team.
	 *
	 * @param kind what the message is for
	 * @param to the party member it is for, or 0 for everyone
	 * @param battle the battle's number, or 0
	 * @param seed this player's half of the seed, or 0
	 * @param data the player's save, for the trainer level and the eggs
	 * @param known the creatures to list, in order
	 * @return the message
	 */
	private GielinorGoPartyMessage message(String kind, long to, long battle, long seed, SaveData data,
		List<Creature> known)
	{
		String[] keys = new String[known.size()];
		int[] levels = new int[known.size()];
		int[][] rolls = new int[known.size()][];
		String[] temperaments = new String[known.size()];
		String[][] moves = new String[known.size()][];
		boolean[] fainted = new boolean[known.size()];
		String[] held = new String[known.size()];
		for (int i = 0; i < keys.length; i++)
		{
			held[i] = known.get(i).held;
			fainted[i] = known.get(i).fainted;
			keys[i] = known.get(i).species;
			levels[i] = known.get(i).level();
			moves[i] = MoveLearning.sendable(known.get(i), species.find(known.get(i).species), moveTable);
			StatRolls own = known.get(i).rolls();
			rolls[i] = own.values();
			temperaments[i] = own.temperament() == Temperament.STEADY ? null : own.temperament().name();
		}

		String[] eggs = new String[data.eggs.size()];
		for (int i = 0; i < eggs.length; i++)
		{
			Egg egg = data.eggs.get(i);
			Rarity rarity = egg.rarityTier();
			eggs[i] = egg.species == null ? rarity.name() : rarity.name() + EGG_SPECIES + egg.species;
		}

		GielinorGoPartyMessage message = new GielinorGoPartyMessage(kind, to, battle, seed,
			XpRules.trainerLevelForXp(data.trainerXp), keys, levels);
		return message.rolled(rolls, temperaments)
			.moved(moves)
			.holding(held)
			.carrying(eggs)
			.fainting(fainted);
	}

	private boolean waiting(long now)
	{
		return pending != null && now - pending.sentMs <= CHALLENGE_TIMEOUT_MS;
	}

	private void tell(String text, Tone tone)
	{
		notices.accept(Notice.player(text, tone));
	}
}
