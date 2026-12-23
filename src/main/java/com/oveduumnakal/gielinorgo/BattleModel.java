/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.IntSummaryStatistics;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Turns the City Champions, the Elite challenge, the Rival and the friends in the party into the {@link BattleBlock}s
 * of the painted Battle page, with the words and the gating of the old Battle tab. In a city with a champion the page
 * starts with that champion in a row of its own, and the friends come first only when somebody else is in the party.
 * Pure: no painting, no game. Holds no RuneLite types.
 */
final class BattleModel
{
	/** The start of the id of a champion's Challenge or Rematch button; the champion's id follows. */
	static final String CHAMPION_PREFIX = "battle:champion:";

	/** The id of the Elite Challenge button. */
	static final String ID_ELITE_CHALLENGE = "battle:elite:challenge";

	/** The id of the Elite Continue button. */
	static final String ID_ELITE_CONTINUE = "battle:elite:continue";

	/** The id of the Elite Forfeit button. */
	static final String ID_ELITE_FORFEIT = "battle:elite:forfeit";

	/** The id of the Rival's Challenge button. */
	static final String ID_RIVAL = "battle:rival:challenge";

	/** The start of the id of a friend's Challenge button; the member id follows. */
	static final String FRIEND_CHALLENGE_PREFIX = "battle:friend:challenge:";

	/** The start of the id of a friend's Trade button; the member id follows. */
	static final String FRIEND_TRADE_PREFIX = "battle:friend:trade:";

	/** The start of the id of an Accept button; the member id, a colon and the offer id follow. */
	static final String ACCEPT_PREFIX = "battle:friend:accept:";

	/** The start of the id of a Decline button; the member id, a colon and the offer id follow. */
	static final String DECLINE_PREFIX = "battle:friend:decline:";

	/** Starts the id of the button that accepts a friend's challenge, followed by the member id and the battle. */
	static final String FIGHT_PREFIX = "battle:friend:fight:";

	/** Starts the id of the button that declines a friend's challenge, followed by the member id and the battle. */
	static final String REFUSE_PREFIX = "battle:friend:refuse:";

	/** The start of the id of the arrow button that opens or closes a league; the league's id follows. */
	static final String LEAGUE_PREFIX = "battle:league:";

	/** The start of the id of a card's own hit, which carries its tooltip. */
	static final String CARD_PREFIX = "battle:card:";

	/** What shows when there are no champions. */
	static final String EMPTY_TEXT = "No City Champions are available.";

	/** What shows in the friends section outside a party. */
	static final String NO_PARTY_TEXT = "Join a RuneLite party with a friend to battle their team.";

	/** What shows in a party with nobody else playing. */
	static final String NOBODY_TEXT = "Nobody else in your party is playing Gielinor Go yet.";

	/** What shows in a party with friends. */
	static final String HINT_TEXT = "A friend battle can faint your team. Trades are for keeps.";

	private BattleModel()
	{
	}

	/**
	 * Builds the column with no league opened or closed by the player.
	 *
	 * @param panel what the game shows
	 * @param friends the friends in the party
	 * @return the blocks, top to bottom
	 */
	static List<BattleBlock> build(PanelState panel, FriendsState friends)
	{
		return build(panel, friends, Collections.emptyMap());
	}

	/**
	 * Builds the whole column: the champion of the city the player is in, the friends when somebody else is in the
	 * party, the rival, then each league with its champions and Elite challenge, and the friends last when the player
	 * is alone. With fewer than two leagues there are no league cards, only the champions and the Elite challenge.
	 *
	 * @param panel what the game shows
	 * @param friends the friends in the party
	 * @param choices the leagues the player has opened (true) or closed (false), by id
	 * @return the blocks, top to bottom
	 */
	static List<BattleBlock> build(PanelState panel, FriendsState friends, Map<String, Boolean> choices)
	{
		List<BattleBlock> blocks = new ArrayList<>();
		local(blocks, panel.champions());
		boolean company = !friends.friends().isEmpty();
		if (company)
			friends(blocks, friends);

		rival(blocks, panel.rival());
		if (panel.leagues().size() < 2)
		{
			champions(blocks, panel.champions());
			elite(blocks, panel.elite());
		}
		else
		{
			leagues(blocks, panel, choices);
		}

		if (!company)
			friends(blocks, friends);

		return blocks;
	}

	private static void local(List<BattleBlock> blocks, List<ChampionView> champions)
	{
		for (ChampionView champion : champions)
		{
			if (!champion.here())
				continue;

			blocks.add(BattleBlock.heading("YOU ARE IN " + champion.city().toUpperCase(Locale.ROOT)));
			blocks.add(localChampion(champion));
			return;
		}
	}

	/**
	 * @param view the champion of the city the player is in
	 * @return the low row at the top of the page: who it is, the levels of the team it would field now, whether it has
	 *         been beaten, and the button that challenges it
	 */
	static BattleBlock localChampion(ChampionView view)
	{
		String beaten = view.gold() ? "Gold sigil" : view.beaten() ? "Sigil won" : "Not beaten";
		List<BattleBlock.Item> items = new ArrayList<>();
		items.add(BattleBlock.Item.text(levels(view.rematchOpen() ? view.rematchTeam() : view.team()) + " · " + beaten,
			ThemeColor.SUBTEXT, false));
		items.add(BattleBlock.Item.buttons(challengeButton(view)));
		return BattleBlock.card(CARD_PREFIX + "here:" + view.id(), "Champion of " + view.city(), "", ThemeColor.HP_FILL,
				ThemeColor.HP_FILL, "", items)
			.withBadge(view.id(), sigil(view))
			.inline();
	}

	/**
	 * @param team creatures in one line, each a name and a level, with commas between
	 * @return the lowest and highest level, such as {@code Lv 4 to 7}
	 */
	private static String levels(String team)
	{
		IntSummaryStatistics levels = Arrays.stream(team.split(", "))
			.mapToInt(member -> Integer.parseInt(member.substring(member.lastIndexOf(' ') + 1)))
			.summaryStatistics();
		return levels.getMin() == levels.getMax() ? "Lv " + levels.getMin()
			: "Lv " + levels.getMin() + " to " + levels.getMax();
	}

	/** The one button that challenges a champion, so it reads and behaves the same wherever it is shown. */
	private static BattleBlock.Btn challengeButton(ChampionView view)
	{
		return new BattleBlock.Btn(CHAMPION_PREFIX + view.id(), view.beaten() ? "Rematch" : "Challenge", true,
			"Fight " + view.city() + "'s champion");
	}

	private static BattleBlock.Sigil sigil(ChampionView view)
	{
		if (view.gold())
			return BattleBlock.Sigil.GOLD;

		return view.beaten() ? BattleBlock.Sigil.NORMAL : BattleBlock.Sigil.LOCKED;
	}

	/**
	 * Tells whether a league's cards show. The player's choice wins; without one the league that shows is the one with
	 * an Elite run open, else the one the player is in, else the first.
	 *
	 * @param league the league
	 * @param panel what the game shows
	 * @param choices the leagues the player has opened or closed, by id
	 * @return true when its champions and Elite challenge are listed
	 */
	static boolean leagueOpen(LeagueView league, PanelState panel, Map<String, Boolean> choices)
	{
		Boolean chosen = choices.get(league.id());
		if (chosen != null)
			return chosen;

		return league.id().equals(defaultLeague(panel.leagues()));
	}

	private static String defaultLeague(List<LeagueView> leagues)
	{
		for (LeagueView league : leagues)
		{
			if (league.elite().mode() == EliteView.Mode.RUNNING)
				return league.id();
		}

		for (LeagueView league : leagues)
		{
			if (league.here())
				return league.id();
		}

		return leagues.isEmpty() ? "" : leagues.get(0).id();
	}

	private static void leagues(List<BattleBlock> blocks, PanelState panel, Map<String, Boolean> choices)
	{
		blocks.add(BattleBlock.heading(championsHeading(panel.champions())).withSigil(BattleBlock.Sigil.NORMAL));
		for (LeagueView league : panel.leagues())
		{
			boolean open = leagueOpen(league, panel, choices);
			blocks.add(leagueCard(league, open));
			if (!open)
				continue;

			for (ChampionView champion : league.champions())
				blocks.add(champion(champion));

			if (league.elite().mode() != EliteView.Mode.HIDDEN)
				blocks.add(eliteCard(league.elite()));
		}
	}

	/**
	 * @param league one league
	 * @param open whether its cards are listed under it
	 * @return the league's row, with its sigil count and the arrow that opens or closes it
	 */
	static BattleBlock leagueCard(LeagueView league, boolean open)
	{
		int beaten = 0;
		for (ChampionView champion : league.champions())
			beaten += champion.beaten() ? 1 : 0;

		boolean won = league.elite().titled();
		ThemeColor stripe = league.here() ? ThemeColor.HP_FILL : won ? ThemeColor.ACCENT : ThemeColor.ROW_BORDER;
		String status = (won ? "Won · " : "") + beaten + " / " + league.champions().size() + " sigils";
		List<BattleBlock.Item> items = new ArrayList<>();
		items.add(BattleBlock.Item.buttons(BattleBlock.Btn.arrow(LEAGUE_PREFIX + league.id(), open,
			(open ? "Hide" : "Show") + " the " + league.name() + " league")));
		return BattleBlock.card(CARD_PREFIX + "league:" + league.id(), league.name(), status, ThemeColor.ACCENT,
				stripe, "", items)
			.inline();
	}

	/**
	 * @param champions every champion
	 * @return the heading of the champions' section, such as {@code CITY CHAMPIONS  2 / 8 sigils, 1 gold}
	 */
	static String championsHeading(List<ChampionView> champions)
	{
		int beaten = 0;
		int gold = 0;
		for (ChampionView champion : champions)
		{
			beaten += champion.beaten() ? 1 : 0;
			gold += champion.gold() ? 1 : 0;
		}

		return "CITY CHAMPIONS  " + beaten + " / " + champions.size() + " sigils" + (gold > 0 ? ", " + gold + " gold"
			: "");
	}

	private static void champions(List<BattleBlock> blocks, List<ChampionView> champions)
	{
		blocks.add(BattleBlock.heading(championsHeading(champions)).withSigil(BattleBlock.Sigil.NORMAL));
		if (champions.isEmpty())
			blocks.add(BattleBlock.note(EMPTY_TEXT));

		for (ChampionView champion : champions)
			blocks.add(champion(champion));
	}

	/**
	 * @param view one champion
	 * @return the champion's card, worded as the old card was; it has no button, since the champion of the city the
	 *         player is in has its own row at the top of the page
	 */
	static BattleBlock champion(ChampionView view)
	{
		ThemeColor stripe = view.here() && !view.beaten() ? ThemeColor.HP_FILL
			: view.beaten() ? ThemeColor.ACCENT : ThemeColor.ROW_BORDER;
		String status = view.gold() ? "Gold sigil" : view.beaten() ? "Sigil" : view.here() ? "Here" : "";
		ThemeColor statusColor = view.here() && !view.beaten() ? ThemeColor.HP_FILL : ThemeColor.ACCENT;
		List<BattleBlock.Item> items = new ArrayList<>();
		items.add(BattleBlock.Item.text(view.team(), ThemeColor.TEXT, false));
		items.add(BattleBlock.Item.text("First win: " + view.reward(), ThemeColor.SUBTEXT, true));
		if (view.rematchOpen())
		{
			items.add(BattleBlock.Item.text("Rematch: " + view.rematchTeam(), ThemeColor.TEXT, false));
			items.add(BattleBlock.Item.text(view.rematchNote(), ThemeColor.SUBTEXT, true));
		}

		String tip = view.here() ? "" : "Go to " + view.city() + " to challenge its champion";
		return BattleBlock.card(CARD_PREFIX + "champion:" + view.id(), view.city(), status, statusColor, stripe, tip,
			items).withBadge(view.id(), sigil(view));
	}

	private static void elite(List<BattleBlock> blocks, EliteView view)
	{
		if (view.mode() == EliteView.Mode.HIDDEN)
			return;

		blocks.add(BattleBlock.heading("ELITE CHALLENGE"));
		blocks.add(eliteCard(view));
	}

	/**
	 * @param view the Elite challenge
	 * @return its card, worded as the old card was
	 */
	static BattleBlock eliteCard(EliteView view)
	{
		boolean live = view.mode() == EliteView.Mode.HERE || view.mode() == EliteView.Mode.RUNNING;
		ThemeColor stripe = live ? ThemeColor.HP_FILL : view.titled() ? ThemeColor.ACCENT : ThemeColor.ROW_BORDER;
		String status = "";
		ThemeColor statusColor = ThemeColor.ACCENT;
		if (view.mode() == EliteView.Mode.RUNNING)
		{
			status = "Elite " + view.stage() + " of " + view.stages();
			statusColor = ThemeColor.HP_FILL;
		}
		else if (view.titled())
		{
			status = "Grand Champion";
		}

		List<BattleBlock.Item> items = new ArrayList<>();
		items.add(BattleBlock.Item.text(describeElite(view), ThemeColor.TEXT, false));
		items.add(BattleBlock.Item.text("Reward: " + view.reward(), ThemeColor.SUBTEXT, false));
		if (view.mode() == EliteView.Mode.HERE)
		{
			items.add(BattleBlock.Item.buttons(new BattleBlock.Btn(ID_ELITE_CHALLENGE,
				view.titled() ? "Challenge again" : "Challenge", true, "Start the Elite run")));
		}

		if (view.mode() == EliteView.Mode.RUNNING)
		{
			items.add(BattleBlock.Item.buttons(
				new BattleBlock.Btn(ID_ELITE_CONTINUE, "Continue", true, "Fight the next Elite battle"),
				new BattleBlock.Btn(ID_ELITE_FORFEIT, "Forfeit", true, "Give up the run. You are asked first.")));
		}

		String id = view.league().isEmpty() ? "elite" : "elite:" + view.league();
		return BattleBlock.card(CARD_PREFIX + id, "Elite challenge", status, statusColor, stripe, "", items);
	}

	/**
	 * Words what the player can do about the Elite challenge right now.
	 *
	 * @param view the challenge
	 * @return a short line, or two for a run that is open
	 */
	static String describeElite(EliteView view)
	{
		switch (view.mode())
		{
			case LOCKED:
				return "Earn all " + view.needed() + " sigils · " + view.sigils() + " / " + view.needed();
			case AWAY:
				return "Go to " + view.place();
			case HERE:
				return "Four Elite trainers and the Grand Champion, back to back. Health carries over and nothing "
					+ "rests until the run ends.";
			default:
				return view.opponent() + ": " + view.team();
		}
	}

	private static void rival(List<BattleBlock> blocks, RivalView view)
	{
		if (view.mode() == RivalView.Mode.HIDDEN)
			return;

		blocks.add(BattleBlock.heading("RIVAL"));
		blocks.add(rivalCard(view));
	}

	/**
	 * @param view the rival
	 * @return the rival's card, worded as the old card was
	 */
	static BattleBlock rivalCard(RivalView view)
	{
		boolean ready = view.mode() == RivalView.Mode.READY;
		ThemeColor stripe = ready ? ThemeColor.HP_FILL
			: view.mode() == RivalView.Mode.BEATEN ? ThemeColor.ACCENT : ThemeColor.ROW_BORDER;
		List<BattleBlock.Item> items = new ArrayList<>();
		if (view.line() != null)
			items.add(BattleBlock.Item.text("\"" + view.line() + "\"", ThemeColor.TEXT, false));

		if (view.team() != null)
			items.add(BattleBlock.Item.text(view.team(), ThemeColor.TEXT, false));

		items.add(BattleBlock.Item.text(view.status(), ready ? ThemeColor.HP_FILL : ThemeColor.ACCENT, false));
		if (view.reward() != null)
			items.add(BattleBlock.Item.text("Win: " + view.reward(), ThemeColor.SUBTEXT, true));

		if (ready)
		{
			items.add(BattleBlock.Item.buttons(new BattleBlock.Btn(ID_RIVAL, "Challenge", true,
				"Fight " + view.name() + " anywhere")));
		}

		return BattleBlock.card(CARD_PREFIX + "rival", view.name(), "Battle " + view.battle() + " / "
			+ RivalRules.BATTLES, ThemeColor.SUBTEXT, stripe, "", items);
	}

	private static void friends(List<BattleBlock> blocks, FriendsState state)
	{
		blocks.add(BattleBlock.heading(state.friends().isEmpty() ? "FRIENDS" : "FRIENDS  " + state.friends().size()));
		blocks.add(BattleBlock.note(!state.inParty() ? NO_PARTY_TEXT : state.friends().isEmpty() ? NOBODY_TEXT
			: HINT_TEXT));
		for (FriendView friend : state.friends())
			blocks.add(friendCard(friend));
	}

	/**
	 * @param view one friend
	 * @return the friend's card, worded as the old card was
	 */
	static BattleBlock friendCard(FriendView view)
	{
		List<BattleBlock.Item> items = new ArrayList<>();
		items.add(BattleBlock.Item.text(view.challengeable() ? view.team() : "No creatures yet", ThemeColor.TEXT,
			false));
		String who = String.valueOf(view.memberId());
		items.add(BattleBlock.Item.buttons(
			new BattleBlock.Btn(FRIEND_CHALLENGE_PREFIX + who, view.waiting() ? "Waiting..." : "Challenge",
				view.challengeable() && !view.waiting() && view.challengeId() == 0,
				"Challenge " + view.name() + ". A creature that reaches 0 health faints"),
			new BattleBlock.Btn(FRIEND_TRADE_PREFIX + who, view.offered() ? "Offered..." : "Trade", !view.offered(),
				"Offer " + view.name() + " a trade")));
		if (view.challengeId() != 0)
		{
			items.add(BattleBlock.Item.text("Challenges you to a battle", ThemeColor.ACCENT, false));
			items.add(BattleBlock.Item.buttons(
				new BattleBlock.Btn(FIGHT_PREFIX + who + ":" + view.challengeId(), "Accept", true,
					"Fight now. A creature of yours that reaches 0 health faints."),
				new BattleBlock.Btn(REFUSE_PREFIX + who + ":" + view.challengeId(), "Decline", true,
					"Turn this battle down")));
		}

		if (!view.offer().isEmpty())
		{
			items.add(BattleBlock.Item.text("Offers " + view.offer(), ThemeColor.ACCENT, false));
			items.add(BattleBlock.Item.buttons(
				new BattleBlock.Btn(ACCEPT_PREFIX + who + ":" + view.offerId(), "Accept", true,
					"Take this trade. Nothing changes hands until " + view.name() + " confirms."),
				new BattleBlock.Btn(DECLINE_PREFIX + who + ":" + view.offerId(), "Decline", true,
					"Turn this trade down")));
		}

		return BattleBlock.card(CARD_PREFIX + "friend:" + who, view.name(), "Trainer Lv " + view.trainerLevel(),
			ThemeColor.SUBTEXT, ThemeColor.ROW_BORDER, "", items);
	}

	/**
	 * @param id a button id made with one of the friend prefixes
	 * @param prefix the prefix it starts with
	 * @return the member id after the prefix, or -1 when the id is not of that kind
	 */
	static long memberOf(String id, String prefix)
	{
		if (id == null || !id.startsWith(prefix))
			return -1;

		String rest = id.substring(prefix.length());
		int colon = rest.indexOf(':');
		try
		{
			return Long.parseLong(colon < 0 ? rest : rest.substring(0, colon));
		}
		catch (NumberFormatException e)
		{
			return -1;
		}
	}

	/**
	 * @param id an Accept or Decline button id
	 * @return the offer id the button was drawn for, or 0 when the id has none
	 */
	static long offerOf(String id)
	{
		int colon = id == null ? -1 : id.lastIndexOf(':');
		if (colon < 0)
			return 0;

		try
		{
			return Long.parseLong(id.substring(colon + 1));
		}
		catch (NumberFormatException e)
		{
			return 0;
		}
	}
}
