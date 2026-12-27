/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.LinkedList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Random;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.DoubleSupplier;
import java.util.function.IntSupplier;
import java.util.function.LongSupplier;
import java.util.function.Supplier;

/**
 * The game itself: jars, catching, training and battles, all applied to one {@link SaveData}. It has no link to
 * the game client, so every rule can be tested with a fixed random seed and a fake clock.
 */
final class GoGame
{
	/** The title for clearing the Elite challenge. */
	static final String TITLE_GRAND_CHAMPION = "GRAND_CHAMPION";

	/** The title for a complete Creature Log. */
	static final String TITLE_MASTER_COLLECTOR = "MASTER_COLLECTOR";

	/** The title for finishing the research of {@link ResearchRules#TITLE_AT} species. */
	static final String TITLE_RESEARCHER = "RESEARCHER";

	/** Tiles the player walks to find one Bronze jar. */
	static final int TILES_PER_JAR = 300;

	/** Bronze jars given for each OSRS level-up. */
	static final int JARS_PER_LEVEL_UP = 3;

	/** Chance that a battle win drops a jar. */
	static final double JAR_DROP_CHANCE = 0.25;

	/** Least health, as a share of full, the lead needs to start a battle. */
	static final double MIN_BATTLE_HP = 0.25;

	/** Chance that a battle win drops an egg, while the player has room for one. */
	static final double EGG_DROP_CHANCE = 0.10;

	/** Chance that a battle win over a roaming creature drops an egg, while the player has room for one. */
	static final double ROAMING_EGG_CHANCE = 0.30;

	/** Jars a task or streak pays when its egg has no free slot to go in. */
	static final int EGG_FALLBACK_JARS = 5;

	/** Bronze jars the first catch of a UTC day pays. */
	static final int STREAK_JARS = 2;

	/** The least share of full health a creature needs to take part in a battle of an Elite run. */
	static final double ELITE_MIN_HEALTH = 0.01;

	/** What the player is told when no creature of the team can fight because every one of them has fainted. */
	static final String FAINTED_TEAM_TEXT = "Your team has fainted. Revive it at a bank";

	/** What the player reads when something is refused because no starter is picked yet. */
	static final String STARTER_FIRST_TEXT = "Choose your first creature first.";

	/** What is said when picking a jar by hand ends the automatic choice. */
	static final String AUTO_JAR_OFF_TEXT = "Choosing jars for you is off.";

	/** What is said when there is no jar to throw, with the ways to get more. */
	static final String NO_JARS_TEXT = "No jars left. Walk, win battles or do tasks for more.";

	/** How to make room when the team and storage have none. */
	private static final String MAKE_ROOM_TEXT = "Release some in a city or bank.";

	/** What is said when the team and storage have no room, with the way to make some. */
	static final String STORAGE_FULL_TEXT = "Storage is full. " + MAKE_ROOM_TEXT;

	/** What is said when an egg is ready to hatch and there is no room for its creature. */
	static final String EGG_WAITS_TEXT = "An egg is ready, but storage is full. " + MAKE_ROOM_TEXT;

	/** Most evolutions one creature can go through in a single burst of XP. */
	private static final int MAX_EVOLUTIONS_AT_ONCE = 5;

	/**
	 * What open trades hold back. A creature or egg promised in a trade cannot be released or hatched, and the
	 * room a trade will need is not given to anything else.
	 */
	interface TradeLocks
	{
		/**
		 * Reports whether a creature is promised in a trade.
		 *
		 * @param creature the creature
		 * @return true while it cannot be released
		 */
		default boolean locked(Creature creature)
		{
			return false;
		}

		/**
		 * Reports whether an egg is promised in a trade.
		 *
		 * @param egg the egg
		 * @return true while it cannot hatch
		 */
		default boolean locked(Egg egg)
		{
			return false;
		}

		/**
		 * Reports whether the player has accepted a trade that gives a creature away and waits for the friend to
		 * confirm it. The friend may have made their half already, so it can no longer be held back.
		 *
		 * @param creature the creature
		 * @return true while it cannot be locked
		 */
		default boolean committed(Creature creature)
		{
			return false;
		}

		/** @return whether any trade is open, offered or waiting to be confirmed */
		default boolean open()
		{
			return false;
		}

		/**
		 * @return whether a trade the player is part of is under way, which blocks a reset: one they offered, or one
		 *     they agreed to; an offer they have not answered does not count
		 */
		default boolean blocksReset()
		{
			return open();
		}

		/** @return creature slots, in the team and storage together, that open trades will need */
		default int reservedCreatureSlots()
		{
			return 0;
		}

		/** @return egg slots that open trades will need */
		default int reservedEggSlots()
		{
			return 0;
		}
	}

	private static final TradeLocks NO_LOCKS = new TradeLocks()
	{
	};

	private final SpeciesTable species;
	private final EvolutionTable evolutions;
	private Conditions conditions = Conditions.NONE;
	private IntSupplier farming = () -> 1;
	private ExamineTable examine = ExamineTable.empty();
	private LocationTable locations = LocationTable.empty();
	private SkillingTable skilling = SkillingTable.empty();
	private final ChampionTable champions;
	private RematchTable rematches = RematchTable.empty();
	private final Random random;
	private final LongSupplier clock;
	private final Consumer<Notice> notices;
	private Consumer<Cue> cues = cue ->
	{
	};
	private BooleanSupplier autoPinEggs = () -> false;
	private SaveData data = SaveData.fresh();
	private List<LogEntry> log;
	private long xpCarry;
	private boolean dirty;
	private String cityId;
	private TradeLocks tradeLocks = NO_LOCKS;
	private Supplier<TodayView> today = () -> TodayView.NONE;
	private static final long DAY_MILLIS = 86_400_000L;
	private static final long HOUR_MILLIS = 3_600_000L;

	/** Dragon jars the first rematch win in a city pays, besides the gold sigil. */
	static final int REMATCH_FIRST_JARS = 5;

	/** Dragon jars a champion pays once per UTC day after its first rematch win. */
	static final int REMATCH_DAILY_JARS = 1;

	private final TaskCalendar taskCalendar = new TaskCalendar();
	private TaskBoard board;
	private final List<String> pinNews = new ArrayList<>();
	private final List<Creature> fresh = new ArrayList<>();
	private Milestones milestoneTable = Milestones.NONE;
	private boolean milestonesDue;
	private boolean evolutionDue;
	private boolean walking;
	private Creature bondLead;
	private int bondTiles;
	private BossTable bossTable = BossTable.empty();
	private final Set<String> bossEggsWaiting = new LinkedHashSet<>();
	private LeagueTable leagues = LeagueTable.empty();
	private League runLeague;
	private RivalTable rivals = RivalTable.empty();
	private EliteRun run;
	private String eliteHere;
	private boolean bankNear;
	private boolean bankOpen;
	private boolean inTown;
	private TeamTowns towns = TeamTowns.empty();
	private AreaNames areas = AreaNames.empty();
	private String here;
	private MoveTable moves = MoveTable.empty();
	private Random starterRandom = new Random();
	private List<Creature> starters;
	private Long starterSeed;

	/**
	 * Creates a game with a fresh save.
	 *
	 * @param species every catchable species
	 * @param random the source of every roll
	 * @param clock wall-clock time in milliseconds
	 * @param notices receives each line the player should be told, with whose head it belongs over
	 */
	GoGame(SpeciesTable species, Random random, LongSupplier clock, Consumer<Notice> notices)
	{
		this(species, EvolutionTable.empty(), ChampionTable.empty(), random, clock, notices);
	}

	/**
	 * Creates a game with a fresh save, evolution lines and City Champions.
	 *
	 * @param species every catchable species
	 * @param evolutions which species grow into which
	 * @param champions the City Champions
	 * @param random the source of every roll
	 * @param clock wall-clock time in milliseconds
	 * @param notices receives each line the player should be told, with whose head it belongs over
	 */
	GoGame(SpeciesTable species, EvolutionTable evolutions, ChampionTable champions, Random random,
		LongSupplier clock, Consumer<Notice> notices)
	{
		this.species = species;
		this.evolutions = evolutions;
		this.champions = champions;
		this.random = random;
		this.clock = clock;
		this.notices = notices;
	}

	/**
	 * Sets the examine lines the Creature Log shows.
	 *
	 * @param table the wiki's examine line for each species
	 */
	void examine(ExamineTable table)
	{
		this.examine = table;
		this.log = null;
	}

	/**
	 * Sets what the Creature Log says about where to get each species.
	 *
	 * @param places the places each species spawns
	 * @param skills the species gathering skills bring
	 */
	void whereFound(LocationTable places, SkillingTable skills)
	{
		this.locations = places;
		this.skilling = skills;
		this.log = null;
	}

	/**
	 * Sets where the panel's Today section comes from.
	 *
	 * @param source gives what the Today section shows right now
	 */
	void today(Supplier<TodayView> source)
	{
		this.today = source;
	}

	/** @return the live save */
	SaveData data()
	{
		return data;
	}

	/**
	 * Replaces the save, for a login or an account switch.
	 *
	 * @param loaded the save to play from
	 */
	void load(SaveData loaded)
	{
		data = loaded.sanitized();
		dropRemovedSpecies();
		pinNews.clear();
		fresh.clear();
		settleMoves();
		log = null;
		starters = null;
		bossEggsWaiting.clear();
		xpCarry = 0;
		dirty = false;
		run = null;
		milestonesDue = true;
		evolutionDue = true;
		settleMilestones();
	}

	/**
	 * Silently removes everything of a species the table no longer has, so a species that was cut from the game
	 * leaves no ghost behind: its creatures on the team and in Storage, and its Creature Log keys (caught, seen and
	 * gilded). Nothing is refunded or told to the player. Milestones already paid stay paid. It does nothing while
	 * the table is empty, which only happens when the species list failed to load, so a bad read never wipes a save.
	 */
	private void dropRemovedSpecies()
	{
		if (species.all().isEmpty())
			return;

		data.team.removeIf(creature -> species.find(creature.species) == null);
		data.storage.removeIf(creature -> species.find(creature.species) == null);
		data.caught.keySet().removeIf(key -> species.find(key) == null);
		data.seen.removeIf(key -> species.find(key) == null);
		data.gilded.removeIf(key -> species.find(key) == null);
	}

	/**
	 * Sets the random source of the starter rolls. It is separate from the game's own, so showing the offer never
	 * moves the rolls of a catch.
	 *
	 * @param random the source
	 */
	void starterRandom(Random random)
	{
		starterRandom = random;
	}

	/**
	 * Sets a stable seed for the starter rolls, usually one made from the account. With a seed, every roll of the
	 * offer starts from it, so the same account is offered the same three starters after a relog, a profile switch or
	 * a reset, and a pick always means the starter that was shown.
	 *
	 * @param seed the seed, or null to roll from the random source of {@link #starterRandom(Random)}
	 */
	void starterSeed(Long seed)
	{
		starterSeed = seed;
	}

	/**
	 * Tells whether progress is locked: the save is still waiting for its starter. While locked nothing is earned,
	 * counted or paid, and nothing earned is made up for later; only the XP snapshot keeps up. A species table that
	 * lacks a starter never locks, since no starter could be picked to lift it.
	 *
	 * @return true until a starter is picked
	 */
	boolean locked()
	{
		return StarterRules.offered(data) && startersKnown();
	}

	private boolean startersKnown()
	{
		for (String name : StarterRules.STARTERS)
		{
			if (species.find(name) == null)
				return false;
		}

		return true;
	}

	/**
	 * Tells whether the first-run intro is on offer: the save still waits for its starter and the intro has neither
	 * been finished nor skipped.
	 *
	 * @return true while the invitation is to be shown
	 */
	boolean introOffered()
	{
		return locked() && !data.introDone;
	}

	/** Records that the intro was finished or skipped. It does not lift the starter lock. */
	void finishIntro()
	{
		if (data.introDone)
			return;

		data.introDone = true;
		dirty = true;
	}

	/** @return whether progress is locked, after telling the player why nothing happened */
	private boolean refusedWhileLocked()
	{
		if (!locked())
			return false;

		tell(STARTER_FIRST_TEXT, Tone.BAD);
		return true;
	}

	/**
	 * Gives the starters on offer. They are rolled when first asked for and kept until picked or the offer ends,
	 * so closing and opening the panel never rerolls them. With a seed from {@link #starterSeed(Long)} a roll after a
	 * load gives the same three again.
	 *
	 * @return the three starters with what they grow into; empty when no starter is offered
	 */
	List<StarterView> starterOffer()
	{
		if (!StarterRules.offered(data))
		{
			starters = null;
			return Collections.emptyList();
		}

		if (!startersKnown())
			return Collections.emptyList();

		if (starters == null)
			starters = StarterRules.roll(starterSeed == null ? starterRandom : new Random(starterSeed),
				clock.getAsLong());

		List<CreatureView> shown = views(starters, clock.getAsLong());
		List<StarterView> offer = new ArrayList<>();
		for (int i = 0; i < shown.size(); i++)
			offer.add(new StarterView(shown.get(i), growsInto(starters.get(i).species)));

		return offer;
	}

	/**
	 * Takes one of the starters on offer: it joins as the lead. It is marked caught and seen in the Log, but pays
	 * no task, no streak and no trainer XP, because it is not a catch.
	 *
	 * @param index the place in {@link #starterOffer()}
	 * @return true when the starter joined; false when none is on offer or the place does not exist
	 */
	boolean pickStarter(int index)
	{
		List<StarterView> offer = starterOffer();
		if (offer.isEmpty() || index < 0 || index >= offer.size())
			return false;

		Creature picked = starters.get(index);
		starters = null;
		settleMoves(picked);
		keep(picked);
		recordOwned(picked);
		if (data.rival == null && RivalRules.counterOf(picked.species) != null)
			data.rival = new RivalProgress(RivalRules.counterOf(picked.species));

		tell(nameOf(picked) + " joined your team", Tone.GOOD);
		String rating = ratingNote(picked);
		if (!rating.isEmpty())
			tell(rating, Tone.FIND);

		settleMilestones();
		return true;
	}

	private String nextFormOf(String speciesKey)
	{
		EvolutionTable.Step step = evolutions.next(speciesKey);
		Species grown = step == null ? null : species.find(step.to());
		if (grown == null)
			return null;

		return knownSpecies(grown) ? grown.name() : SummaryContent.UNKNOWN_FORM;
	}

	private String growsInto(String speciesKey)
	{
		List<String> steps = new ArrayList<>();
		EvolutionTable.Step step = evolutions.next(speciesKey);
		for (int i = 0; i < MAX_EVOLUTIONS_AT_ONCE * 2 && step != null; i++)
		{
			Species grown = species.find(step.to());
			if (grown == null)
				break;

			steps.add(grown.name() + " (" + step.level() + ")");
			step = evolutions.next(grown.key());
		}

		return steps.isEmpty() ? "Does not evolve" : "Grows into " + String.join(", ", steps);
	}

	/**
	 * Tells why the save cannot be reset right now.
	 *
	 * @return the reason, worded for the player, or null when a reset is allowed. A battle on screen is checked by the
	 *     plugin, which owns it
	 */
	String resetBlocker()
	{
		if (eliteOpen())
			return "Finish or forfeit the Elite run first";

		if (tradeLocks.blocksReset())
			return "Finish or cancel the trade first";

		return null;
	}

	/**
	 * Puts the save back to a fresh one: the starting jars and nothing else. Settings are not part of the save. Call
	 * {@link #resetBlocker()} first.
	 */
	void reset()
	{
		load(SaveData.fresh());
		dirty = true;
		tell("Progress reset", Tone.INFO);
	}

	/**
	 * Words what a reset would lose, for the confirm dialog.
	 *
	 * @return for example {@code 6 creatures in your team, 41 in Storage, 212 species in the Log, 5 sigils}
	 */
	String resetSummary()
	{
		return data.team.size() + plural(data.team.size(), " creature", " creatures") + " in your team, "
			+ data.storage.size() + " in Storage, "
			+ knownCaughtSpecies() + " species in the Log, "
			+ data.sigils.size() + plural(data.sigils.size(), " sigil", " sigils") + ", "
			+ data.eggs.size() + plural(data.eggs.size(), " egg", " eggs");
	}

	private static String plural(int count, String one, String many)
	{
		return count == 1 ? one : many;
	}

	/**
	 * Sets the moves creatures can learn. Without this call no creature has any, and every creature fights with its
	 * one basic attack. Call it before {@link #load(SaveData)}, which gives old creatures their moves.
	 *
	 * @param table the moves
	 */
	void moves(MoveTable table)
	{
		moves = table == null ? MoveTable.empty() : table;
		if (data != null)
			settleMoves();
	}

	/** @return the moves creatures can learn */
	MoveTable moveTable()
	{
		return moves;
	}

	/** Gives every owned creature the moves it should have and drops the ones the moves data no longer allows. */
	private void settleMoves()
	{
		for (Creature creature : data.team)
			settleMoves(creature);

		for (Creature creature : data.storage)
			settleMoves(creature);
	}

	private void settleMoves(Creature creature)
	{
		Species found = species.find(creature.species);
		if (found == null || moves.size() == 0)
			return;

		if (creature.moves == null || creature.moves.isEmpty())
			MoveLearning.start(creature, found, moves);

		MoveLearning.settle(creature, found, moves);
	}

	/**
	 * @param creature a creature
	 * @return its place in the team, 0 for the lead, or -1 when it is not in the team
	 */
	int teamPlace(Creature creature)
	{
		for (int i = 0; i < data.team.size(); i++)
		{
			if (data.team.get(i) == creature)
				return i;
		}

		return -1;
	}

	/** @return whether the save changed since the last call; calling this clears the flag */
	boolean takeDirty()
	{
		boolean was = dirty;
		dirty = false;
		return was;
	}

	/**
	 * Finds the species for a monster name.
	 *
	 * @param name the monster's name, without colour tags
	 * @return the species, or null when the monster is not catchable
	 */
	Species speciesFor(String name)
	{
		return species.find(name);
	}

	/** @return the trainer level, 1 to 99 */
	int trainerLevel()
	{
		return XpRules.trainerLevelForXp(data.trainerXp);
	}

	/**
	 * Trains the team from XP the player just earned in the real game.
	 *
	 * @param gained OSRS XP gained, in any skill
	 */
	void addOsrsXp(int gained)
	{
		if (locked())
			return;

		if (gained > 0)
			payTasks(startTasks().gainedXp(gained));

		trainTeam(gained, false);
	}

	/**
	 * Turns OSRS XP into creature XP and shares it across the team.
	 *
	 * @param gained OSRS XP gained
	 * @param equally true to share equally with no extra for the lead, false for the usual lead share
	 * @return the creature XP handed out, 0 when the team is empty or the XP did not make a whole point
	 */
	private long trainTeam(int gained, boolean equally)
	{
		if (gained <= 0 || data.team.isEmpty())
			return 0;

		xpCarry += gained;
		long creatureXp = xpCarry / XpRules.OSRS_XP_PER_CREATURE_XP;
		if (creatureXp == 0)
			return 0;

		xpCarry -= creatureXp * XpRules.OSRS_XP_PER_CREATURE_XP;
		shareXp(creatureXp, equally);
		return creatureXp;
	}

	/**
	 * Credits XP gained while the plugin was not watching: it trains the team (shared equally, the lead gets no extra),
	 * and pays specialty jars, healing items and Bronze jars for levels gained. It never pays tasks, days played or
	 * walking rewards, and never reads the clock.
	 *
	 * @param result what the login's offline XP is worth
	 */
	void addOfflineXp(OfflineXp.Result result)
	{
		if (locked())
			return;

		if (result.isEmpty())
			return;

		String capped = result.capped() ? " (capped)" : "";
		long trained = (xpCarry + result.totalXp()) / XpRules.OSRS_XP_PER_CREATURE_XP;
		boolean told = false;
		if (trained > 0 && !data.team.isEmpty())
		{
			tell("Welcome back: your team trained +" + String.format(Locale.ROOT, "%,d", trained)
				+ " XP while you were away" + capped, Tone.GOOD);
			told = true;
		}

		trainTeam(result.totalXp(), true);
		int jars = 0;
		JarType pictured = null;
		int most = 0;
		for (Map.Entry<JarType, Integer> found : result.jars().entrySet())
		{
			data.addJars(found.getKey(), found.getValue());
			jars += found.getValue();
			if (found.getValue() > most)
			{
				most = found.getValue();
				pictured = found.getKey();
			}
		}

		int levelJars = result.levelUps() * JARS_PER_LEVEL_UP;
		if (levelJars > 0)
		{
			data.addJars(JarType.BRONZE, levelJars);
			jars += levelJars;
			if (levelJars > most)
				pictured = JarType.BRONZE;
		}

		int items = 0;
		ItemType shown = null;
		most = 0;
		for (Map.Entry<ItemType, Integer> found : result.items().entrySet())
		{
			data.addItems(found.getKey(), found.getValue());
			items += found.getValue();
			if (found.getValue() > most)
			{
				most = found.getValue();
				shown = found.getKey();
			}
		}

		dirty = true;
		if (jars > 0)
		{
			tell("Found " + (jars == 1 ? "a jar" : jars + " jars") + " while you were away" + (told ? "" : capped),
				Tone.FIND, pictured);
			told = true;
		}

		if (items > 0)
			notices.accept(Notice.playerItem("Found " + (items == 1 ? "an item" : items + " items")
				+ " while you were away" + (told ? "" : capped), Tone.FIND, shown));
	}

	/**
	 * Writes the OSRS XP the client reported into the save's snapshot, for the next login to compare against.
	 *
	 * @param xp the current XP by {@code Skill} name; only values above zero are kept
	 * @return true when the snapshot changed and the save needs writing
	 */
	boolean stampXp(Map<String, Integer> xp)
	{
		boolean changed = false;
		for (Map.Entry<String, Integer> entry : xp.entrySet())
		{
			Integer value = entry.getValue();
			if (value == null || value <= 0 || "OVERALL".equals(entry.getKey()))
				continue;

			Integer old = data.osrsXp.put(entry.getKey(), value);
			changed |= !value.equals(old);
		}

		if (changed)
			dirty = true;

		return changed;
	}

	/** @return a copy of the OSRS XP snapshot the save holds, by {@code Skill} name */
	Map<String, Integer> xpSnapshot()
	{
		return new HashMap<>(data.osrsXp);
	}

	/**
	 * Handles one XP drop from the real game: trains the team, and may turn up the skill's specialty jar.
	 *
	 * @param skill the skill's enum name, such as {@code MINING}
	 * @param gained OSRS XP gained in that skill
	 */
	void addSkillXp(String skill, int gained)
	{
		if (gained <= 0 || locked())
			return;

		addOsrsXp(gained);
		JarType jar = JarType.forSkill(skill);
		if (jar != null && random.nextDouble() < CatchRules.specialtyDropChance(gained))
		{
			data.addJars(jar, 1);
			dirty = true;
			tell(foundJars(jar, 1, skillName(skill)), Tone.FIND, jar);
		}

		rollSkillItems(skill, gained);
		rollSkillHeld(skill, gained);
	}

	/**
	 * Sets where the player's Farming level is read from, which decides which berries can be found. It is asked at
	 * each find, so a level read at login counts before any Farming XP is gained, and another account's does not
	 * linger (#590). Without this call the level is 1.
	 *
	 * @param level gives the level in the real game
	 */
	void farmingFrom(IntSupplier level)
	{
		farming = level;
	}

	private void rollSkillHeld(String skill, int gained)
	{
		List<HeldItem> pool = HeldItem.forSkill(skill, farming.getAsInt());
		if (pool.isEmpty() || random.nextDouble() >= HeldRules.xpChance(pool.get(0).oneUse(), gained))
			return;

		findHeld(pool.size() == 1 ? pool.get(0) : pool.get(random.nextInt(pool.size())), skillName(skill));
	}

	private void rollWinHeld()
	{
		if (random.nextDouble() >= HeldRules.WIN_CHANCE)
			return;

		List<HeldItem> pool = HeldItem.droppable(farming.getAsInt());
		findHeld(pool.get(random.nextInt(pool.size())), "battle win");
	}

	private void findHeld(HeldItem item, String source)
	{
		data.addHeld(item, 1);
		dirty = true;
		tell("Found " + item.label() + " (" + source + ")", Tone.FIND);
	}

	/**
	 * Gives a creature an item from the Bag to hold. What it held before goes back to the Bag.
	 *
	 * @param creature a team member or stored creature
	 * @param item the item
	 * @return true when the creature now holds it
	 */
	boolean giveHeld(Creature creature, HeldItem item)
	{
		if (locked() || item == null || !owns(creature) || data.heldCount(item) <= 0
			|| item.name().equals(creature.held))
			return false;

		returnHeld(creature);
		data.addHeld(item, -1);
		creature.held = item.name();
		dirty = true;
		tell(nameOf(creature) + " now holds " + item.label(), Tone.GOOD);
		return true;
	}

	/**
	 * Puts what a creature holds back in the Bag.
	 *
	 * @param creature a team member or stored creature
	 * @return true when it held something
	 */
	boolean takeHeld(Creature creature)
	{
		if (locked() || !owns(creature))
			return false;

		HeldItem item = HeldItem.named(creature.held);
		if (item == null)
			return false;

		returnHeld(creature);
		dirty = true;
		tell(item.label() + " is back in your Bag", Tone.INFO);
		return true;
	}

	private void returnHeld(Creature creature)
	{
		HeldItem item = HeldItem.named(creature.held);
		if (item != null)
			data.addHeld(item, 1);

		creature.held = null;
	}

	/**
	 * Counts tiles walked, and hands out a Bronze jar for every {@link #TILES_PER_JAR}.
	 *
	 * @param tiles tiles walked since the last call
	 */
	void addSteps(int tiles)
	{
		if (tiles <= 0 || locked())
			return;

		payTasks(startTasks().walked(tiles));
		walkWithLead(tiles);
		data.stepProgress += tiles;
		dirty = true;
		while (data.stepProgress >= TILES_PER_JAR)
		{
			data.stepProgress -= TILES_PER_JAR;
			data.addJars(JarType.BRONZE, 1);
			tell(foundJars(JarType.BRONZE, 1, null), Tone.FIND, JarType.BRONZE);
		}

		countForEggs(tiles);
	}

	/** @return whether the player carries at least one egg, so an action step would count toward something */
	boolean carriesEgg()
	{
		return !locked() && !data.eggs.isEmpty();
	}

	/**
	 * Counts actions that are not walking toward the eggs: skilling. Unlike {@link #addSteps} it touches nothing but
	 * the eggs, so it pays no jars, walk tasks or bond, and the caller has already limited how many there are
	 * ({@link ActionSteps}).
	 *
	 * @param steps action steps since the last call
	 */
	void addActionSteps(int steps)
	{
		if (steps <= 0 || data.eggs.isEmpty() || locked())
			return;

		dirty = true;
		countForEggs(steps);
	}

	/**
	 * Takes steps off every carried egg and hatches the ones that are done.
	 *
	 * @param steps the tiles walked or action steps taken
	 */
	private void countForEggs(int steps)
	{
		walking = true;
		Iterator<Egg> carried = data.eggs.iterator();
		while (carried.hasNext())
		{
			Egg egg = carried.next();
			boolean wasReady = egg.tilesLeft <= 0;
			egg.tilesLeft = Math.max(0, egg.tilesLeft - steps);
			if (egg.tilesLeft > 0)
				continue;

			if (tradeLocks.locked(egg))
				continue;

			if (hatch(egg))
				carried.remove();
			else if (!wasReady && !hasRoomForCreature())
				tell(EGG_WAITS_TEXT, Tone.BAD);
		}

		walking = false;
		settleMilestones();
		settleBossEggs();
	}

	/**
	 * Gives the lead a bond point for every {@link BondRules#TILES_PER_POINT} tiles walked. The part of a point
	 * walked so far is kept in memory only, and starts again when another creature takes the lead.
	 *
	 * @param tiles tiles walked since the last call
	 */
	private void walkWithLead(int tiles)
	{
		Creature lead = followerCreature();
		if (lead != bondLead)
		{
			bondLead = lead;
			bondTiles = 0;
		}

		if (lead == null)
			return;

		bondTiles += tiles;
		int points = bondTiles / BondRules.TILES_PER_POINT;
		bondTiles -= points * BondRules.TILES_PER_POINT;
		addBond(lead, points);
	}

	/**
	 * Adds bond points to a creature, and tells the player when that earns a heart.
	 *
	 * @param creature the creature
	 * @param points the points to add; nothing happens for 0 or less
	 */
	private void addBond(Creature creature, int points)
	{
		if (creature == null || points <= 0)
			return;

		int before = BondRules.hearts(creature.bond);
		creature.bond = (int) Math.min(Integer.MAX_VALUE, (long) creature.bond + points);
		dirty = true;
		if (BondRules.hearts(creature.bond) > before)
			tell(nameOf(creature) + "'s bond grew", Tone.GOOD);
	}

	/**
	 * Records where the player is standing, so the game knows which City Champion can be challenged.
	 *
	 * @param x world x
	 * @param y world y
	 * @param plane world plane
	 * @return true when the player walked into or out of a champion's city, so the panel needs a refresh
	 */
	boolean moveTo(int x, int y, int plane)
	{
		League held = leagues.eliteAt(x, y, plane);
		String heldId = held == null ? null : held.id();
		boolean eliteChanged = !Objects.equals(heldId, eliteHere);
		eliteHere = heldId;
		Champion here = champions.at(x, y, plane);
		String id = here == null ? null : here.id();
		inTown = towns.contains(x, y);
		if (id == null ? cityId == null : id.equals(cityId))
			return eliteChanged;

		cityId = id;
		return true;
	}

	/**
	 * Tells the game what the world is like, so evolutions with a condition can fire. Call it every tick; nothing
	 * happens unless something changed or a creature may have joined the team at its evolution level, as after a load,
	 * a catch, a hatch, a trade or a move out of Storage. A team creature that has its level and meets the condition
	 * evolves on the spot. Creatures in Storage do not evolve.
	 *
	 * @param now whether it is night and whether the player is underground
	 * @return true when the conditions changed or a creature evolved, so the panel needs a refresh
	 */
	boolean setConditions(Conditions now)
	{
		boolean changed = !now.equals(conditions);
		if (!changed && !evolutionDue)
			return false;

		conditions = now;
		evolutionDue = false;
		boolean evolved = false;
		for (Creature creature : new ArrayList<>(data.team))
			evolved |= evolveIfReady(creature);

		if (evolved)
		{
			dirty = true;
			cues.accept(Cue.EVOLVE);
		}

		return changed || evolved;
	}

	/**
	 * Sets where the game's sound cues go. Without this call they are dropped.
	 *
	 * @param sink receives each cue as it happens; the caller decides whether and how to play it
	 */
	void setCues(Consumer<Cue> sink)
	{
		this.cues = sink;
	}

	/**
	 * Tells the game whether a bank is near the player, so the team may be changed there.
	 *
	 * @param near true when a banker, bank booth or bank chest is within {@link BankSpots#NEAR_TILES} tiles
	 */
	void setBankNear(boolean near)
	{
		bankNear = near;
	}

	/**
	 * Tells the game whether the bank interface is open, so the team may be changed while it is.
	 *
	 * @param open true while the bank is open
	 */
	void setBankOpen(boolean open)
	{
		bankOpen = open;
	}

	/**
	 * Sets the list that names where creatures are met. Without it every place is {@link AreaNames#FALLBACK}.
	 *
	 * @param names the area names
	 */
	void areaNames(AreaNames names)
	{
		areas = names == null ? AreaNames.empty() : names;
	}

	/**
	 * Names a tile.
	 *
	 * @param x world x
	 * @param y world y
	 * @return the name of the area it is in
	 */
	String areaAt(int x, int y)
	{
		return areas.nameAt(x, y);
	}

	/**
	 * Tells the game where the player is, so an egg that hatches now remembers the place.
	 *
	 * @param x world x
	 * @param y world y
	 */
	void standingAt(int x, int y)
	{
		here = areas.nameAt(x, y);
	}

	/**
	 * Sets the towns where the team may be changed besides the City Champions' cities. They never let a champion be
	 * challenged. Without this call only a champion's city, a bank or an open bank allows a change.
	 *
	 * @param table the towns
	 */
	void teamTowns(TeamTowns table)
	{
		towns = table == null ? TeamTowns.empty() : table;
	}

	/** @return whether the player is inside a City Champion's area or a team-change town */
	boolean inTeamArea()
	{
		return cityId != null || inTown;
	}

	/** @return whether a bank is within reach or its interface is open */
	boolean nearBank()
	{
		return bankNear || bankOpen;
	}

	/** @return whether the team may be changed here; otherwise the player is told where to go */
	private boolean mayChangeTeam()
	{
		if (TeamSwapRule.allowed(cityId != null || inTown, bankNear, bankOpen))
			return true;

		tell(TeamSwapRule.REFUSAL, Tone.BAD);
		return false;
	}

	/**
	 * Challenges a City Champion with the whole team. Creatures too tired to battle sit out.
	 *
	 * @param championId the champion's id
	 * @return the battle, or null when no battle could start
	 */
	TeamBattleResult challenge(String championId)
	{
		if (refusedWhileLocked())
			return null;

		if (eliteBusy())
			return null;

		Champion champion = foe(championId);
		if (champion == null)
			return null;

		if (!champion.rival() && !champion.id().equals(cityId))
		{
			tell("Go to " + champion.city() + " to challenge its champion", Tone.BAD);
			return null;
		}

		boolean again = rematchOpen(champion);
		Champion foe = again ? rematchOf(champion) : champion;
		long now = clock.getAsLong();
		List<Creature> fighters = new ArrayList<>();
		List<Combatant> mine = new ArrayList<>();
		for (Creature creature : data.team)
		{
			Species found = species.find(creature.species);
			double health = creature.hpFractionAt(now);
			if (found == null || health < MIN_BATTLE_HP)
				continue;

			fighters.add(creature);
			mine.add(new Combatant(found, nameOf(creature), creature.level(), health, creature.rolls())
				.gilded(creature.gilded)
				.npc(creature.npcId)
				.holding(HeldItem.named(creature.held))
				.moves(MoveLearning.known(creature, found, moves)));
		}

		if (mine.isEmpty())
		{
			tell(noFighterText(), Tone.BAD);
			return null;
		}

		List<Combatant> theirs = new ArrayList<>();
		for (Champion.Member member : foe.team())
			theirs.add(foeOf(species.find(member.species()), member.level()));

		boolean leadFirst = fighters.get(0) == followerCreature();
		TeamBattleResult fought = BattleSim.teamFight(mine, theirs, random);
		noteMoves(mine, theirs);
		for (int i = 0; i < fighters.size(); i++)
			writeBack(fighters.get(i), mine.get(i), now);

		dirty = true;
		List<BattleLine> lines = new ArrayList<>();
		lines.add(openingLine(champion, again));
		lines.addAll(fought.lines());
		lines.addAll(verdictLines(champion, fought.won()));
		if (fought.won())
			payChampionWin(foe, again);

		promoteLiving();
		return new TeamBattleResult(fought.won(), lines, fought.duels()).withLeadFirst(leadFirst)
			.withRival(foe.rival());
	}

	/** Rewards an OSRS level-up with Bronze jars. */
	void onLevelUp()
	{
		if (locked())
			return;

		data.addJars(JarType.BRONZE, JARS_PER_LEVEL_UP);
		dirty = true;
		tell(foundJars(JarType.BRONZE, JARS_PER_LEVEL_UP, "level up"), Tone.FIND, JarType.BRONZE);
	}

	/**
	 * Records that the player met a species in the wild.
	 *
	 * @param entry the wild creature that appeared
	 * @return true when the species was new to the player, false when it was seen before
	 */
	boolean markSeen(WildEntry entry)
	{
		if (locked())
			return !data.seen.contains(entry.species().key());

		if (!data.seen.add(entry.species().key()))
			return false;

		log = null;
		dirty = true;
		return true;
	}

	/**
	 * Works out what the Creature Log knows of a wild creature's species now. It reads the saved counts directly,
	 * never the Log's entry list.
	 *
	 * @param entry the wild creature, whose {@link WildEntry#firstMeeting()} was set when it appeared
	 * @return caught with the count, else new for a first meeting, else seen
	 */
	WildRecord recordOf(WildEntry entry)
	{
		Integer count = data.caught.get(entry.species().key());
		return WildRecord.of(count == null ? 0 : count, entry.firstMeeting());
	}

	/**
	 * Picks the jar the Catch option throws: the selected type when the player owns one, otherwise the weakest
	 * type they do own.
	 *
	 * @return the jar type, or null when the player has no jars at all
	 */
	JarType jarToThrow()
	{
		JarType selected = selectedJar();
		if (data.jarCount(selected) > 0)
			return selected;

		for (JarType type : JarType.values())
		{
			if (data.jarCount(type) > 0)
				return type;
		}

		return null;
	}

	/**
	 * Picks the jar a throw at one wild creature uses: with the automatic choice on, {@link JarSuggest#auto} on its
	 * odds right now; otherwise {@link #jarToThrow()}. Everything that names the jar before a throw asks here, and so
	 * does the throw, so what is shown is what is thrown.
	 *
	 * @param entry the wild creature
	 * @param knockedOut whether it lies knocked out
	 * @param healthLeft the share of health it has left in a battle, or {@link CatchOdds#NOT_IN_BATTLE}
	 * @param status the status it has in that battle, or null for none
	 * @return the jar type, or null when the player has no jars at all
	 */
	JarType jarFor(WildEntry entry, boolean knockedOut, double healthLeft, Status status)
	{
		return data.autoJar ? JarSuggest.auto(jarChoices(entry, knockedOut, healthLeft, status)) : jarToThrow();
	}

	/**
	 * Picks the jar a throw in a battle uses, as {@link #jarFor(WildEntry, boolean, double, Status)} does.
	 *
	 * @param session the battle
	 * @return the jar type, or null when the player has no jars at all
	 */
	JarType jarFor(BattleSession session)
	{
		if (!session.wild())
			return jarToThrow();

		Combatant foe = session.state().foe();
		return jarFor(session.entry(), false, foe.hpFraction(), foe.status());
	}

	/**
	 * Lists every jar the player owns with its odds against one wild creature.
	 *
	 * @param entry the wild creature
	 * @param knockedOut whether it lies knocked out
	 * @param healthLeft the share of health it has left in a battle, or {@link CatchOdds#NOT_IN_BATTLE}
	 * @param status the status it has in that battle, or null for none
	 * @return one choice per owned jar, in enum order
	 */
	List<JarSuggest.JarChoice> jarChoices(WildEntry entry, boolean knockedOut, double healthLeft, Status status)
	{
		List<JarSuggest.JarChoice> choices = new ArrayList<>();
		for (Map.Entry<JarType, Integer> owned : ownedJars().entrySet())
		{
			JarType jar = owned.getKey();
			boolean matching = jar.specialty() && entry.traits().contains(jar.trait());
			choices.add(new JarSuggest.JarChoice(jar, owned.getValue(),
				CatchOdds.of(jar, entry, knockedOut, healthLeft, status), matching));
		}

		return choices;
	}

	/**
	 * Lists every jar the player has, for the wild creature menu. Read on the client thread, like
	 * {@link #jarToThrow()}.
	 *
	 * @return each jar with a count above 0 and its count, in enum order
	 */
	Map<JarType, Integer> ownedJars()
	{
		Map<JarType, Integer> owned = new EnumMap<>(JarType.class);
		for (JarType type : JarType.values())
		{
			int count = data.jarCount(type);
			if (count > 0)
				owned.put(type, count);
		}

		return owned;
	}

	/**
	 * Lists the specialty jars worth offering for one creature: owned, good at one of its traits, and not already
	 * the jar {@link #jarToThrow()} picks.
	 *
	 * @param entry the wild creature
	 * @return the jars, in enum order; empty when none apply
	 */
	List<JarType> matchingSpecialtyJars(WildEntry entry)
	{
		JarType standard = jarToThrow();
		List<JarType> matches = new ArrayList<>();
		for (JarType type : JarType.values())
		{
			boolean fits = type.specialty() && entry.traits().contains(type.trait());
			if (fits && type != standard && data.jarCount(type) > 0)
				matches.add(type);
		}

		return matches;
	}

	/**
	 * Throws the jar {@link #jarToThrow()} picks at a wild creature.
	 *
	 * @param entry the wild creature
	 * @return what happened, see {@link #tryCatch(WildEntry, JarType)}
	 */
	CatchOutcome tryCatch(WildEntry entry)
	{
		return tryCatch(entry, jarToThrow());
	}

	/**
	 * Throws a chosen jar at a wild creature.
	 *
	 * @param entry the wild creature
	 * @param jar the jar to throw, or null when the player has none
	 * @return what happened; the caller removes the creature from the wild on {@link CatchOutcome#CAUGHT} and
	 *     {@link CatchOutcome#FLED}
	 */
	CatchOutcome tryCatch(WildEntry entry, JarType jar)
	{
		return tryCatch(entry, jar, false);
	}

	/**
	 * Throws a chosen jar at a wild creature that may lie knocked out.
	 *
	 * @param entry the wild creature
	 * @param jar the jar to throw, or null when the player has none
	 * @param knockedOut whether the creature lies knocked out, which makes it easier to catch
	 * @return what happened, see {@link #tryCatch(WildEntry, JarType)}
	 */
	CatchOutcome tryCatch(WildEntry entry, JarType jar, boolean knockedOut)
	{
		return throwJar(entry, jar, () -> CatchRules.chance(jar, entry.combatLevel(), entry.weakened(),
			entry.traits(), knockedOut));
	}

	/**
	 * Throws a jar in the middle of a battle, at a creature that is still standing: the chance grows with the health
	 * it has lost and with a status ({@link CatchRules#inBattle}). The jar, the room and the trade locks are checked
	 * as for any throw.
	 *
	 * @param entry the wild creature
	 * @param jar the jar to throw, or null for the one {@link #jarFor} picks
	 * @param healthLeft the share of full health the creature has left
	 * @param status the status the creature has, or null for none
	 * @return what happened, see {@link #tryCatch(WildEntry, JarType)}
	 */
	private CatchOutcome tryCatchInBattle(WildEntry entry, JarType jar, double healthLeft, Status status)
	{
		JarType use = jar == null ? jarFor(entry, false, healthLeft, status) : jar;
		return throwJar(entry, use,
			() -> CatchRules.inBattle(use, entry.combatLevel(), entry.traits(), healthLeft, status));
	}

	private CatchOutcome throwJar(WildEntry entry, JarType jar, DoubleSupplier chance)
	{
		if (locked())
		{
			tell(entry, STARTER_FIRST_TEXT, Tone.BAD);
			return CatchOutcome.LOCKED;
		}

		String name = entry.species().name();
		if (jar == null || data.jarCount(jar) <= 0)
		{
			tell(NO_JARS_TEXT, Tone.BAD);
			return CatchOutcome.NO_JARS;
		}

		if (!hasRoomForCreature())
		{
			tell(STORAGE_FULL_TEXT, Tone.BAD);
			return CatchOutcome.FULL;
		}

		data.addJars(jar, -1);
		dirty = true;
		if (random.nextDouble() >= chance.getAsDouble())
		{
			if (random.nextDouble() < CatchRules.FLEE_CHANCE)
			{
				tell(entry, "Broke free and ran away!", Tone.BAD);
				cues.accept(Cue.BROKE_FREE);
				if (chainCount(entry.species()) > 0)
					endChain();

				return CatchOutcome.FLED;
			}

			tell(entry, "Broke free!", Tone.BAD);
			cues.accept(Cue.BROKE_FREE);
			return CatchOutcome.BROKE_FREE;
		}

		Creature caught = new Creature(entry.species().key(), entry.level(), clock.getAsLong());
		caught.gilded = entry.gilded();
		caught.npcId = entry.npcId();
		caught.origin = Origin.caught(entry.area());
		caught.setRolls(StatRolls.roll(random));
		caught.rollGender(random);
		MoveLearning.start(caught, entry.species(), moves);
		keep(caught);
		ResearchRecord record = researchRecord(caught.species);
		record.night |= conditions.night();
		record.cave |= entry.traits().contains(Trait.CAVE);
		recordOwned(caught);
		if (caught.gilded)
			tell(entry, "Caught gilded " + name + " (Lv " + entry.level() + ")!", Tone.FIND);
		else
			tell(entry, "Caught " + name + " (Lv " + entry.level() + ")!", Tone.GOOD);

		cues.accept(Cue.CATCH);
		String rating = ratingNote(caught);
		if (!rating.isEmpty())
			tell(entry, rating, Tone.FIND);

		extendChain(entry);
		addTrainerXp(CatchRules.catchXp(entry.level()));
		payCatch(entry);
		settleMilestones();
		return CatchOutcome.CAUGHT;
	}

	/**
	 * Sends the team into a battle against a wild creature, played to the end without the player's choices. It is
	 * the engine of a steered battle ({@link #startBattle}) answered by rule: every turn attacks, and when a
	 * creature faints the next one that can fight steps in for free. The battle is lost only when the whole team is
	 * down. The team fights in order and the creatures too tired to battle sit out, so when the lead is too tired
	 * the first rested creature opens. Winning, health, the daily tasks and the {@code battled} mark are settled by
	 * {@link #act} exactly as for a steered battle.
	 *
	 * @param entry the wild creature
	 * @return the battle, or null when no battle could start
	 */
	BattleResult battle(WildEntry entry)
	{
		BattleSession session = startAutoBattle(entry);
		if (session == null)
			return null;

		List<BattleLine> log = new ArrayList<>();
		List<TurnResult> turns = new ArrayList<>();
		log.add(session.opening());
		while (!session.over())
		{
			BattleState state = session.state();
			BattleChoice next = state.needsSwitch() ? BattleChoice.switchTo(state.firstAlive())
				: BattleChoice.attack();
			TurnResult turn = act(session, next);
			if (turn == null)
				break;

			turns.add(turn);
			log.addAll(turn.lines());
		}

		BattleState state = session.state();
		boolean won = state.ended() == TurnResult.Status.WON;
		log.add(BattleSim.closing(state.mine(), state.foe(), won));
		return new BattleResult(won, log, state.mine().hpFraction(), state.totalAttacks(), turns, session.fighter(0),
			session.fighters().get(0) == followerCreature());
	}

	/**
	 * Starts a wild battle that plays itself but is worked out one turn at a time, so the player can run partway.
	 * Whoever drives it picks the creature's own attack each turn ({@link #act}); the result is written on the turn
	 * that ends it.
	 *
	 * @param entry the wild creature
	 * @return the battle, or null when none could start
	 */
	BattleSession startAutoBattle(WildEntry entry)
	{
		if (refusedWhileLocked())
			return null;

		if (eliteBusy())
			return null;

		Creature lead = data.lead();
		Species leadSpecies = lead == null ? null : species.find(lead.species);
		if (leadSpecies == null)
		{
			tell("Catch a creature first", Tone.BAD);
			return null;
		}

		if (entry.battled())
		{
			tell(entry, "Already battled", Tone.BAD);
			return null;
		}

		List<Creature> fighters = new ArrayList<>();
		List<Combatant> mine = restedTeam(clock.getAsLong(), fighters);
		if (mine.isEmpty())
		{
			tell(allFainted() ? FAINTED_TEAM_TEXT
				: data.team.size() > 1 ? "Your team is too tired" : nameOf(lead) + " is too tired", Tone.BAD);
			return null;
		}

		Combatant foe = foeOf(entry.species(), entry.level());
		BattleState state = new BattleState(mine, Collections.singletonList(foe), random, BattleState.Mode.WILD,
			(jar, healthLeft, status) -> tryCatchInBattle(entry, jar, healthLeft, status));
		return new BattleSession(state, fighters, entry, null, BattleSim.opening(mine.get(0), foe));
	}

	/**
	 * Starts a battle against a wild creature that the player steers turn by turn. The lead fights first and the
	 * rest of the team, the ones rested enough to battle, can be switched in. Nothing is paid until the battle is
	 * over ({@link #act}). The battle does not change the creature until then; {@link #forfeit} ends one that
	 * cannot go on.
	 *
	 * @param entry the wild creature
	 * @return the battle, or null when no battle could start
	 */
	BattleSession startBattle(WildEntry entry)
	{
		if (refusedWhileLocked())
			return null;

		if (eliteBusy())
			return null;

		Creature lead = data.lead();
		Species leadSpecies = lead == null ? null : species.find(lead.species);
		if (leadSpecies == null)
		{
			tell("Catch a creature first", Tone.BAD);
			return null;
		}

		if (entry.battled())
		{
			tell(entry, "Already battled", Tone.BAD);
			return null;
		}

		long now = clock.getAsLong();
		if (lead.fainted)
		{
			if (restedTeam(now, new ArrayList<>()).isEmpty())
			{
				tell(noFighterText(), Tone.BAD);
				return null;
			}
		}
		else if (lead.hpFractionAt(now) < MIN_BATTLE_HP)
		{
			tell(nameOf(lead) + " is too tired", Tone.BAD);
			return null;
		}

		List<Creature> fighters = new ArrayList<>();
		List<Combatant> mine = restedTeam(now, fighters);
		Combatant foe = foeOf(entry.species(), entry.level());
		BattleState state = new BattleState(mine, Collections.singletonList(foe), random, BattleState.Mode.WILD,
			(jar, healthLeft, status) -> tryCatchInBattle(entry, jar, healthLeft, status));
		return new BattleSession(state, fighters, entry, null, BattleSim.opening(mine.get(0), foe));
	}

	/**
	 * Starts a battle against a City Champion that the player steers turn by turn. The team fights in order, the
	 * creatures too tired to battle sit out, and a fainted creature must be replaced.
	 *
	 * @param championId the champion's id
	 * @return the battle, or null when no battle could start
	 */
	BattleSession startChallenge(String championId)
	{
		if (refusedWhileLocked())
			return null;

		if (eliteBusy())
			return null;

		Champion champion = foe(championId);
		if (champion == null)
			return null;

		if (!champion.rival() && !champion.id().equals(cityId))
		{
			tell("Go to " + champion.city() + " to challenge its champion", Tone.BAD);
			return null;
		}

		List<Creature> fighters = new ArrayList<>();
		List<Combatant> mine = restedTeam(clock.getAsLong(), fighters);
		if (mine.isEmpty())
		{
			tell(noFighterText(), Tone.BAD);
			return null;
		}

		boolean again = rematchOpen(champion);
		Champion foe = again ? rematchOf(champion) : champion;
		List<Combatant> theirs = new ArrayList<>();
		for (Champion.Member member : foe.team())
			theirs.add(foeOf(species.find(member.species()), member.level()));

		BattleState state = new BattleState(mine, theirs, random, BattleState.Mode.CHAMPION);
		BattleSession session = new BattleSession(state, fighters, null, foe, openingLine(champion, again));
		return again ? session.rematch() : session;
	}

	/**
	 * Starts the player's side of a battle against a friend, played turn by turn. The teams are the ones both players
	 * sent, at full health, so nothing is read from the save but the creatures behind the fighters and how many of
	 * each item the player owns, which is copied into a budget for this battle. Creatures that had fainted were not
	 * sent, see {@link FriendBattles#fit}. Nothing is paid when it ends and no health is written back, but a creature
	 * that reached 0 health in it faints, as in any other battle; no item is ever taken from the save.
	 *
	 * @param battle the battle shared with the friend
	 * @return the battle
	 */
	BattleSession startFriendBattle(FriendTurnBattle battle)
	{
		BattleState state = battle.state();
		List<Creature> fighters = new ArrayList<>();
		List<Creature> sent = battle.sent().isEmpty() ? FriendBattles.fit(data, species) : battle.sent();
		for (Creature creature : sent)
		{
			if (fighters.size() < state.team().size())
				fighters.add(creature);
		}

		BattleLine opening = new BattleLine("Battle with " + battle.friendName() + "!", Tone.INFO, true);
		return new BattleSession(state, fighters, null, null, opening).friend(battle).friendItems(itemCounts());
	}

	/**
	 * Takes the player's choice for a turn of a battle against a friend and sends it. The turn is played when the
	 * friend's choice is in as well, and then comes out of {@link #friendTurn}. An item must be left in the budget
	 * the battle began with.
	 *
	 * @param session the battle
	 * @param choice what the player does
	 * @return false when the choice cannot be made now, which changes nothing
	 */
	boolean actFriend(BattleSession session, BattleChoice choice)
	{
		FriendTurnBattle battle = session.friendTurn();
		ItemType item = choice.kind() == BattleChoice.Kind.ITEM ? choice.itemType() : null;
		if (item != null && session.friendItemsLeft(item) <= 0)
		{
			tell("No " + item.label() + " left", Tone.BAD);
			return false;
		}

		String why = battle.refusal(choice);
		if (why != null)
		{
			if (item != null)
				tell(why, Tone.BAD);

			return false;
		}

		return battle.local(choice, clock.getAsLong());
	}

	/**
	 * Takes the next turn of a battle against a friend that has been played since the last call. An item the player
	 * chose in it is counted down in the battle's budget; the save is not touched.
	 *
	 * @param session the battle
	 * @return the turn, from the player's side, or null when none has been played
	 */
	TurnResult friendTurn(BattleSession session)
	{
		FriendTurnBattle.Played played = session.friendTurn().poll();
		if (played == null)
			return null;

		BattleChoice mine = played.mine();
		ItemType item = mine != null && mine.kind() == BattleChoice.Kind.ITEM ? mine.itemType() : null;
		if (item != null)
			session.useFriendItem(item);

		if (played.result().status().over())
			faintFromFriend(session);

		return played.result();
	}

	/**
	 * Makes the creatures that reached 0 health in a battle against a friend faint. The health of the survivors is
	 * not written back, and nothing else in the save changes. A creature a Revive draught brought back in the same
	 * battle stands, since its fighter does. It does nothing twice for the same creature.
	 *
	 * @param session the battle against a friend
	 */
	private void faintFromFriend(BattleSession session)
	{
		long now = clock.getAsLong();
		boolean any = false;
		List<Creature> fighters = session.fighters();
		for (int i = 0; i < fighters.size() && i < session.state().team().size(); i++)
		{
			Creature creature = fighters.get(i);
			Combatant fought = session.fighter(i);
			if (!fought.fainted() || creature.fainted || !Species.keyFor(creature.species).equals(fought.speciesKey()))
				continue;

			creature.faint(now);
			any = true;
			tell(nameOf(creature) + " fainted. Revive it at a bank", Tone.BAD);
		}

		if (any)
			friendFainted();
	}

	/**
	 * Takes in faints from a battle against a friend: the save is marked for writing, and a fainted lead gives its
	 * place to the first creature that stands.
	 */
	void friendFainted()
	{
		dirty = true;
		promoteLiving();
	}

	/**
	 * Opens the clock of the turn of a battle against a friend that waits, now that the player can see it.
	 *
	 * @param session the battle
	 */
	void friendOpened(BattleSession session)
	{
		session.friendTurn().opened(clock.getAsLong());
	}

	/**
	 * Moves the clock of a battle against a friend on, and finds out whether it ended with no result. When it did,
	 * the player is told why.
	 *
	 * @param session the battle
	 * @return what to tell the player when the friend left, stopped answering or went out of step; null while the
	 *     battle goes on, was played to the end, or was left by the player
	 */
	String friendEnded(BattleSession session)
	{
		FriendTurnBattle battle = session.friendTurn();
		battle.timeout(clock.getAsLong());
		FriendTurnBattle.End end = battle.ended();
		if (end != null)
			faintFromFriend(session);

		if (end == null || end == FriendTurnBattle.End.MINE)
			return null;

		String words = end.words(battle.friendName());
		tell(words, Tone.INFO);
		return words;
	}

	/**
	 * Tells whether a Battle against a wild creature would be accepted now, with no message and no side effect, so a
	 * menu can leave the Battle entry out when it would only be refused. A steered battle ({@link #startBattle})
	 * needs the lead rested to {@link #MIN_BATTLE_HP}. An automatic one ({@link #battle}) needs any team member
	 * rested to that, and refuses only when the whole team is too tired.
	 *
	 * @param now the time, for the health each creature has recovered
	 * @param steering true when the player steers the battle turn by turn
	 * @return true when a battle could start
	 */
	boolean canBattle(long now, boolean steering)
	{
		Creature lead = data.lead();
		if (lead == null)
			return false;

		if (steering && lead.fainted)
			return species.find(lead.species) != null && !restedTeam(now, new ArrayList<>()).isEmpty();

		if (steering)
			return species.find(lead.species) != null && lead.hpFractionAt(now) >= MIN_BATTLE_HP;

		return !restedTeam(now, new ArrayList<>()).isEmpty();
	}

	/** @return whether the team has creatures and every one of them has fainted */
	private boolean allFainted()
	{
		if (data.team.isEmpty())
			return false;

		for (Creature creature : data.team)
		{
			if (!creature.fainted)
				return false;
		}

		return true;
	}

	/** @return why no creature of the team can fight, in words the player reads */
	private String noFighterText()
	{
		if (data.team.isEmpty())
			return "Catch a creature first";

		return allFainted() ? FAINTED_TEAM_TEXT : "Your team is too tired";
	}

	/**
	 * Builds the fighters of a steered battle: the team in order, the creatures too tired to battle left out.
	 *
	 * @param now the time, for the health each creature has recovered
	 * @param fighters receives the saved creature behind each fighter, in the same order
	 * @return the fighters
	 */
	private List<Combatant> restedTeam(long now, List<Creature> fighters)
	{
		List<Combatant> mine = new ArrayList<>();
		for (Creature creature : data.team)
		{
			Species found = species.find(creature.species);
			double health = creature.hpFractionAt(now);
			if (found == null || health < MIN_BATTLE_HP)
				continue;

			fighters.add(creature);
			mine.add(new Combatant(found, nameOf(creature), creature.level(), health, creature.rolls())
				.gilded(creature.gilded)
				.npc(creature.npcId)
				.holding(HeldItem.named(creature.held))
				.moves(MoveLearning.known(creature, found, moves)));
		}

		return mine;
	}

	/**
	 * Plays one turn of a battle the player steers. The health of every creature that lost some is written to the
	 * saved creature after each turn. When the turn ends the battle the rewards are paid as for an automatic
	 * battle: a win over a wild creature through {@code rewardWin}, a win over a champion through
	 * {@code rewardChampionWin}, and the task hooks for both; a catch goes through the usual jar, storage and trade
	 * lock checks. A choice the battle does not accept now changes nothing.
	 *
	 * @param session the battle
	 * @param choice what the player does
	 * @return what the turn did, or null when the battle is over already or the choice was not accepted
	 */
	TurnResult act(BattleSession session, BattleChoice choice)
	{
		if (session.over())
			return null;

		ItemType item = choice.kind() == BattleChoice.Kind.ITEM ? choice.itemType() : null;
		if (item != null && data.itemCount(item) <= 0)
		{
			tell("No " + item.label() + " left", Tone.BAD);
			return null;
		}

		TurnResult turn;
		try
		{
			turn = session.state().step(choice);
		}
		catch (IllegalArgumentException e)
		{
			if (item != null)
				tell(e.getMessage(), Tone.BAD);

			return null;
		}

		if (item != null)
		{
			data.addItems(item, -1);
			dirty = true;
		}

		writeHealth(session);
		noteMoves(session.state());
		if (turn.status().over())
			settle(session, turn.status());

		return turn;
	}

	/**
	 * Ends a battle the player steers because the player left it: logging out, hopping, walking away or the creature
	 * going away. It counts as running, and in an Elite battle that ends the run: it counts as a loss.
	 *
	 * @param session the battle
	 * @return the turn that ended it, or null when the battle was over already
	 */
	TurnResult forfeit(BattleSession session)
	{
		if (session.friendTurn() != null)
		{
			session.friendTurn().leave();
			faintFromFriend(session);
			tell("You left the battle", Tone.INFO);
			return null;
		}

		TurnResult turn = act(session, BattleChoice.leave());
		if (turn != null && session.isElite())
		{
			for (BattleLine line : session.verdict())
				tell(line.text(), line.tone());
		}

		return turn;
	}

	/**
	 * The lines that close a battle the player steers, to show after the turn that ended it.
	 *
	 * @param session the battle
	 * @param turn the turn that ended it
	 * @return the closing lines; none when the turn did not end the battle, or the player ran or caught (an Elite
	 * battle always closes, a run included)
	 */
	List<BattleLine> closingLines(BattleSession session, TurnResult turn)
	{
		TurnResult.Status status = turn.status();
		if (session.isElite() && status.over())
			return session.verdict();

		if (status != TurnResult.Status.WON && status != TurnResult.Status.LOST)
			return Collections.emptyList();

		boolean won = status == TurnResult.Status.WON;
		if (session.friendTurn() != null)
		{
			String name = session.friendTurn().friendName();
			return Collections.singletonList(won ? new BattleLine("You beat " + name + "!", Tone.GOOD, true)
				: new BattleLine(name + " won this one", Tone.BAD, true));
		}

		if (session.wild())
		{
			BattleState state = session.state();
			return Collections.singletonList(BattleSim.closing(state.mine(), state.foe(), won));
		}

		return verdictLines(session.champion(), won);
	}

	/**
	 * Describes a steered battle that waits for a choice, for the panel and the on-screen prompt.
	 *
	 * @param session the battle
	 * @param secondsLeft the whole seconds left to choose
	 * @param timeLeft the share of the time left, from 0 to 1
	 * @return the view
	 */
	BattleView battleView(BattleSession session, int secondsLeft, double timeLeft)
	{
		BattleState state = session.state();
		List<BattleView.Option> options = new ArrayList<>();
		for (int place : state.switchTargets())
		{
			Combatant one = state.team().get(place);
			options.add(new BattleView.Option(place, one.name(), one.level(), one.hpFraction()));
		}

		JarType jar = jarFor(session);
		boolean canCatch = session.wild() && jar != null && !state.needsSwitch();
		BattleView view = new BattleView(state.mine(), state.foe(), state.needsSwitch(), canCatch, jar,
			jar == null ? 0 : data.jarCount(jar), secondsLeft, timeLeft, options, itemOptions(session));
		view.fleeChance(state.fleeChance());
		FriendTurnBattle friend = session.friendTurn();
		return friend == null ? view : view.againstFriend(friend.friendName(), !friend.mustChoose());
	}

	/**
	 * Lists the items the player owns that would do something in a battle right now, with their targets.
	 *
	 * @param session the battle; against a friend the count is what is left of the battle's own budget
	 * @return one option per such item, in item order
	 */
	List<BattleView.ItemOption> itemOptions(BattleSession session)
	{
		BattleState state = session.state();
		List<BattleView.ItemOption> items = new ArrayList<>();
		for (ItemType type : ItemType.values())
		{
			int count = itemsFor(session, type);
			List<BattleView.Option> targets = new ArrayList<>();
			for (int place : state.itemTargets(type))
			{
				Combatant one = state.team().get(place);
				targets.add(new BattleView.Option(place, one.name(), one.level(), one.hpFraction()));
			}

			if (count > 0 && !targets.isEmpty())
				items.add(new BattleView.ItemOption(type, count, targets));
		}

		return items;
	}

	/**
	 * Picks the item a hotkey uses: the first owned item, in item order, that would do something, on the creature in
	 * the fight when it is a target and otherwise on the first creature it would help.
	 *
	 * @param session the battle
	 * @return the choice, or null when no owned item would do anything now
	 */
	BattleChoice quickItem(BattleSession session)
	{
		BattleState state = session.state();
		for (ItemType type : ItemType.values())
		{
			List<Integer> targets = state.itemTargets(type);
			if (itemsFor(session, type) <= 0 || targets.isEmpty())
				continue;

			return BattleChoice.item(type, targets.contains(state.myIndex()) ? state.myIndex() : targets.get(0));
		}

		return null;
	}

	/**
	 * @param session a battle
	 * @param type an item
	 * @return how many of it the player may use in the battle: the budget it began with when the battle is against a
	 *     friend, otherwise what the save holds
	 */
	private int itemsFor(BattleSession session, ItemType type)
	{
		return session.friendTurn() != null ? session.friendItemsLeft(type) : data.itemCount(type);
	}

	private void writeHealth(BattleSession session)
	{
		long now = clock.getAsLong();
		List<Creature> fighters = session.fighters();
		for (int i = 0; i < fighters.size(); i++)
		{
			useUpBerry(fighters.get(i), session.fighter(i));
			if (!session.changed(i))
				continue;

			writeBack(fighters.get(i), session.fighter(i), now);
			session.written(i);
			dirty = true;
		}
	}

	/**
	 * Writes the health a creature ended a fight with to the saved creature. A creature that reached 0 health faints
	 * and says so; one that is up again, through a Revive draught in the same battle, loses the flag. Nothing here
	 * draws a random number, so a faint cannot move the battle stream.
	 *
	 * @param creature the saved creature
	 * @param fought the fighter that stood for it
	 * @param now the time, in milliseconds
	 */
	private void writeBack(Creature creature, Combatant fought, long now)
	{
		useUpBerry(creature, fought);
		if (fought.fainted())
		{
			boolean already = creature.fainted;
			creature.faint(now);
			if (!already)
				tell(nameOf(creature) + " fainted. Revive it at a bank", Tone.BAD);

			return;
		}

		creature.fainted = false;
		creature.hpFraction = fought.hpFraction();
		creature.hpStampMs = now;
	}

	/**
	 * Uses up the berry a fighter ate, once. When the creature no longer holds it, because it was taken back while the
	 * battle was still on, the berry comes out of the Bag instead.
	 */
	private void useUpBerry(Creature creature, Combatant fought)
	{
		HeldItem berry = fought.takeEaten();
		if (berry == null)
			return;

		if (berry.name().equals(creature.held))
			creature.held = null;
		else
			data.addHeld(berry, -1);

		dirty = true;
	}

	private void settle(BattleSession session, TurnResult.Status status)
	{
		settleOutcome(session, status);
		promoteLiving();
	}

	private void settleOutcome(BattleSession session, TurnResult.Status status)
	{
		BattleState state = session.state();
		if (session.isElite())
		{
			settleElite(session, status == TurnResult.Status.WON);
			dirty = true;
			return;
		}

		if (session.wild())
		{
			WildEntry entry = session.entry();
			if (status == TurnResult.Status.WON || status == TurnResult.Status.LOST
				|| status == TurnResult.Status.RAN)
				entry.markBattled(status == TurnResult.Status.WON);

			if (status == TurnResult.Status.WON)
			{
				Creature fighter = session.fighters().get(state.myIndex());
				rewardWin(fighter, species.find(fighter.species), entry);
				payTasks(startTasks().battleWon());
			}

			dirty = true;
			return;
		}

		if (status == TurnResult.Status.WON)
			payChampionWin(session.champion(), session.isRematch());

		dirty = true;
	}

	/**
	 * Settles a steered Elite battle that is over. A win pays the battle and moves the run on, clearing it after the
	 * Grand Champion. A loss, or running, ends the run. The closing lines are kept on the session.
	 *
	 * @param session the battle
	 * @param won whether the player won
	 */
	private void settleElite(BattleSession session, boolean won)
	{
		List<BattleLine> lines = new ArrayList<>();
		String opponent = session.champion().city();
		if (run == null || !run.open())
		{
			session.verdict(lines);
			return;
		}

		run.record(won);
		if (won)
		{
			rewardEliteWin(session.champion());
			boolean cleared = run.state() == EliteRun.State.CLEARED;
			lines.add(new BattleLine(cleared ? "You beat the Grand Champion!" : opponent + " beaten. Next: "
				+ run.opponent(), Tone.GOOD, true));
			if (cleared)
			{
				payEliteClear();
				run = null;
			}
		}
		else
		{
			lines.add(new BattleLine(session.state().ended() == TurnResult.Status.RAN
				? "You left the battle. The Elite challenge is over. Rest and try again"
				: opponent + " won. The Elite challenge is over. Rest and try again", Tone.BAD, true));
			run = null;
		}

		session.verdict(lines);
	}

	/**
	 * Tells which creature walks beside the player and leads the team into a fight: the lead, or, when the lead has
	 * fainted, the first creature of the team that has not.
	 *
	 * @return the creature, or null when the team is empty or every member has fainted
	 */
	Creature followerCreature()
	{
		Creature lead = data.lead();
		if (lead == null || !lead.fainted)
			return lead;

		for (Creature creature : data.team)
		{
			if (!creature.fainted)
				return creature;
		}

		return null;
	}

	/**
	 * After a fight, puts the first creature that has not fainted in the lead's place when the lead has fainted. It
	 * does nothing while an Elite run is open, since the order is frozen then; the run's end does it.
	 */
	private void promoteLiving()
	{
		if (eliteOpen() || data.team.isEmpty() || !data.team.get(0).fainted)
			return;

		for (int i = 1; i < data.team.size(); i++)
		{
			if (!data.team.get(i).fainted)
			{
				data.team.add(0, data.team.remove(i));
				dirty = true;
				return;
			}
		}
	}

	/**
	 * Makes a team member the lead.
	 *
	 * @param teamIndex position in the team
	 */
	void setLead(int teamIndex)
	{
		if (eliteBusy())
			return;

		if (teamIndex <= 0 || teamIndex >= data.team.size())
			return;

		data.team.add(0, data.team.remove(teamIndex));
		dirty = true;
	}

	/**
	 * Swaps two team members' places, so the one moved to the front becomes the lead. Nothing changes during an Elite
	 * run or for a place outside the team.
	 *
	 * @param first one place in the team
	 * @param second the other place
	 */
	void swapTeam(int first, int second)
	{
		if (eliteBusy())
			return;

		int size = data.team.size();
		if (first == second || first < 0 || second < 0 || first >= size || second >= size)
			return;

		Collections.swap(data.team, first, second);
		dirty = true;
	}

	/**
	 * Swaps two team members a panel picked, if both are still where the panel listed them.
	 *
	 * @param first one team member as the panel showed it
	 * @param second the other
	 */
	void swapTeam(TradePick first, TradePick second)
	{
		if (stillThere(first) && stillThere(second))
			swapTeam(first.index(), second.index());
	}

	/**
	 * Checks that a creature a panel picked is still where the panel listed it. When it is not, says so and the
	 * caller does nothing.
	 *
	 * @param pick the creature as the panel showed it
	 * @return true when the pick still points at the same creature
	 */
	private boolean stillThere(TradePick pick)
	{
		if (pick.matches(snapshot()))
			return true;

		tell("That creature moved. Try again.", Tone.BAD);
		return false;
	}

	/**
	 * Makes the creature a panel picked the lead, if it is still where the panel listed it.
	 *
	 * @param pick the team member as the panel showed it
	 */
	void setLead(TradePick pick)
	{
		if (stillThere(pick))
			setLead(pick.index());
	}

	/**
	 * Moves the team member a panel picked into storage, if it is still where the panel listed it.
	 *
	 * @param pick the team member as the panel showed it
	 */
	void moveToStorage(TradePick pick)
	{
		if (stillThere(pick))
			moveToStorage(pick.index());
	}

	/**
	 * Moves the stored creature a panel picked onto the team, if it is still where the panel listed it.
	 *
	 * @param pick the stored creature as the panel showed it
	 */
	void moveToTeam(TradePick pick)
	{
		if (stillThere(pick))
			moveToTeam(pick.index());
	}

	/**
	 * Rearranges storage for the Box view: swaps the stored creature a panel picked with another stored creature, or
	 * moves it to the end. Only the saved order changes. A creature promised in a trade may be moved, because the
	 * promise is kept by the creature, not by its place.
	 *
	 * @param from the stored creature that was dragged, as the panel showed it
	 * @param onto the stored creature it was dropped on, or null for an empty cell, which puts it last
	 */
	void arrangeStorage(TradePick from, TradePick onto)
	{
		if (from.from() != Holding.STORAGE || onto != null && onto.from() != Holding.STORAGE)
			return;

		if (!stillThere(from) || onto != null && !stillThere(onto))
			return;

		List<Creature> next = StorageArrange.apply(data.storage, from.index(),
			onto == null ? data.storage.size() : onto.index());
		if (next.equals(data.storage))
			return;

		data.storage.clear();
		data.storage.addAll(next);
		dirty = true;
	}

	/**
	 * Releases the stored creature a panel picked, if it is still where the panel listed it.
	 *
	 * @param pick the stored creature as the panel showed it
	 */
	void release(TradePick pick)
	{
		if (stillThere(pick))
			release(pick.index());
	}

	/**
	 * Locks or unlocks the creature a panel picked, if it is still where the panel listed it. A locked creature cannot
	 * be released or traded. A creature that an accepted trade is about to give away cannot be locked.
	 *
	 * @param pick the creature as the panel showed it
	 * @param locked true to lock it, false to unlock it
	 */
	void lock(TradePick pick, boolean locked)
	{
		if (!stillThere(pick))
			return;

		List<Creature> kept = pick.from() == Holding.TEAM ? data.team : data.storage;
		Creature creature = kept.get(pick.index());
		if (locked && tradeLocks.committed(creature))
		{
			tell(nameOf(creature) + " is promised in a trade", Tone.BAD);
			return;
		}

		creature.locked = locked;
		dirty = true;
	}

	/**
	 * Moves a team member into storage.
	 *
	 * @param teamIndex position in the team
	 */
	void moveToStorage(int teamIndex)
	{
		if (eliteBusy())
			return;

		if (!mayChangeTeam())
			return;

		if (teamIndex < 0 || teamIndex >= data.team.size())
			return;

		if (data.storage.size() >= SaveData.STORAGE_SIZE)
		{
			tell(STORAGE_FULL_TEXT, Tone.BAD);
			return;
		}

		Creature moved = data.team.remove(teamIndex);
		data.storage.add(moved);
		if (moved.fainted)
			moved.revive(ReviveRules.BANK_TO, clock.getAsLong());

		dirty = true;
	}

	/**
	 * Moves a stored creature onto the team.
	 *
	 * @param storageIndex position in storage
	 */
	void moveToTeam(int storageIndex)
	{
		if (eliteBusy())
			return;

		if (!mayChangeTeam())
			return;

		if (storageIndex < 0 || storageIndex >= data.storage.size())
			return;

		if (data.team.size() >= SaveData.TEAM_SIZE)
		{
			tell("Team is full", Tone.BAD);
			return;
		}

		data.team.add(data.storage.remove(storageIndex));
		evolutionDue = true;
		dirty = true;
	}

	/**
	 * Releases a stored creature for good. The lead gains creature XP for it.
	 *
	 * @param storageIndex position in storage
	 */
	void release(int storageIndex)
	{
		release(Collections.singletonList(storageIndex));
	}

	/**
	 * Releases several stored creatures for good, in any order. A locked creature, one promised in a trade and a place
	 * that does not exist are skipped. The lead gains the creature XP of every creature that went, with one line to
	 * say so.
	 *
	 * @param storageIndexes positions in storage
	 */
	void release(List<Integer> storageIndexes)
	{
		List<Integer> places = new ArrayList<>(new TreeSet<>(storageIndexes));
		Collections.reverse(places);
		long xp = 0;
		int count = 0;
		String lastName = null;
		for (int index : places)
		{
			if (index < 0 || index >= data.storage.size())
				continue;

			Creature kept = data.storage.get(index);
			if (kept.locked)
			{
				tell(nameOf(kept) + " is locked", Tone.BAD);
				continue;
			}

			if (tradeLocks.locked(kept))
			{
				tell(nameOf(kept) + " is promised in a trade", Tone.BAD);
				continue;
			}

			Species found = species.find(kept.species);
			xp += ReleaseRules.xp(kept.level(), found == null ? Rarity.COMMON : found.rarity());
			lastName = nameOf(kept);
			returnHeld(kept);
			data.storage.remove(index);
			count++;
		}

		if (count == 0)
			return;

		dirty = true;
		String what = count == 1 ? lastName : count + " creatures";
		Creature lead = data.lead();
		if (lead == null)
		{
			tell("Released " + what, Tone.INFO);
			return;
		}

		tell(nameOf(lead) + " +" + xp + " XP (released " + what + ")", Tone.GOOD);
		trainLead(lead, xp);
	}

	/**
	 * Gives the lead creature XP the way a battle win does: it can level, learn moves and evolve.
	 *
	 * @param lead the lead creature
	 * @param xp the creature XP to add
	 */
	private void trainLead(Creature lead, long xp)
	{
		int before = lead.level();
		lead.xp = XpRules.capped(lead.xp + xp);
		if (lead.level() > before)
			tell(nameOf(lead) + " grew to Lv " + lead.level() + "!", Tone.GOOD);

		if (evolveIfReady(lead))
			cues.accept(Cue.EVOLVE);
		else if (lead.level() > before)
			cues.accept(Cue.LEVEL_UP);

		learnMoves(lead, before);
	}

	/**
	 * Gives a creature a nickname, or takes it away. Nicknames stay on this computer.
	 *
	 * @param creature the creature to rename
	 * @param raw what the player typed; an empty name goes back to the species name
	 */
	void rename(Creature creature, String raw)
	{
		if (creature == null || !owns(creature))
			return;

		String typed = raw == null ? "" : raw.trim();
		String cleaned = Nickname.clean(typed);
		if (!typed.isEmpty() && cleaned == null)
		{
			tell("Names are 1 to " + Nickname.MAX_LENGTH + " letters, numbers, spaces or -", Tone.BAD);
			return;
		}

		String species = speciesNameOf(creature);
		String before = nameOf(creature);
		creature.nickname = cleaned;
		dirty = true;
		if (cleaned == null)
			tell(before + " is called " + species + " again", Tone.INFO);
		else
			tell("Renamed " + species + " to " + cleaned, Tone.INFO);
	}

	/**
	 * Chooses the jar thrown by the Catch option. Picking by hand ends the automatic choice, and says so.
	 *
	 * @param type the jar type
	 */
	void selectJar(JarType type)
	{
		if (type != null && data.autoJar)
		{
			autoJar(false);
			tell(AUTO_JAR_OFF_TEXT, Tone.INFO);
		}

		if (type == null || type.name().equals(data.selectedJar))
			return;

		data.selectedJar = type.name();
		dirty = true;
	}

	/** @return whether the jar for each throw is chosen for the player */
	boolean autoJar()
	{
		return data.autoJar;
	}

	/**
	 * Switches the automatic choice of jar on or off.
	 *
	 * @param on whether the jar is to be chosen for the player
	 */
	void autoJar(boolean on)
	{
		if (data.autoJar == on)
			return;

		data.autoJar = on;
		dirty = true;
	}

	/**
	 * Checks that a creature is still the player's, for a trade that was offered a while ago.
	 *
	 * @param creature the creature
	 * @return true when it is on the team or in storage
	 */
	boolean owns(Creature creature)
	{
		return data.team.contains(creature) || data.storage.contains(creature);
	}

	/**
	 * Checks that an egg is still the player's.
	 *
	 * @param egg the egg
	 * @return true when the player still carries it
	 */
	boolean owns(Egg egg)
	{
		return data.eggs.contains(egg);
	}

	/**
	 * Connects the game to the trades that hold things back.
	 *
	 * @param locks the open trades, or null for none
	 */
	void tradeLocks(TradeLocks locks)
	{
		tradeLocks = locks == null ? NO_LOCKS : locks;
	}

	/**
	 * Tells whether giving a creature away would leave a slot a new one can take. During an Elite run the team takes
	 * no newcomers, so a place freed on it is none (#588).
	 *
	 * @param creature the creature going
	 * @return false for a team creature while a run is open
	 */
	boolean givingFreesRoom(Creature creature)
	{
		return !eliteOpen() || !data.team.contains(creature);
	}

	/** @return whether the team or the storage can take one more creature, past the room trades will need */
	boolean hasRoomForCreature()
	{
		int teamRoom = eliteOpen() ? 0 : SaveData.TEAM_SIZE - data.team.size();
		int free = teamRoom + SaveData.STORAGE_SIZE - data.storage.size();
		return free > tradeLocks.reservedCreatureSlots();
	}

	/**
	 * Sets whether a newly acquired egg is pinned to the on-screen tracker. Without this call none is.
	 *
	 * @param enabled asked each time an egg arrives
	 */
	void autoPinEggs(BooleanSupplier enabled)
	{
		this.autoPinEggs = enabled;
	}

	/**
	 * Adds a newly acquired egg, pinned when the player wants that and the eggs box has room. A full box keeps what
	 * it has and says nothing.
	 *
	 * @param egg the egg
	 */
	private void addEgg(Egg egg)
	{
		if (autoPinEggs.getAsBoolean() && eggRefusal() == null)
			egg.pinned = true;

		data.eggs.add(egg);
	}

	/** @return whether the player can carry one more egg, past the room trades will need */
	boolean hasRoomForEgg()
	{
		return data.eggs.size() + tradeLocks.reservedEggSlots() < SaveData.MAX_EGGS;
	}

	/**
	 * Takes a creature out of the save, for a trade.
	 *
	 * @param creature the creature to give away
	 */
	void giveAway(Creature creature)
	{
		if (data.team.remove(creature) || data.storage.remove(creature))
		{
			returnHeld(creature);
			dirty = true;
		}
	}

	/**
	 * Takes an egg out of the save, for a trade.
	 *
	 * @param egg the egg to give away
	 */
	void giveAway(Egg egg)
	{
		if (data.eggs.remove(egg))
		{
			dirty = true;
			milestonesDue = true;
		}
	}

	/**
	 * Adds a creature that came from a trade, to the team when it has room and otherwise to storage. It counts in
	 * the Creature Log like a catch.
	 *
	 * @param creature the creature received
	 * @return false, changing nothing, when the team and the storage are both full
	 */
	boolean receive(Creature creature)
	{
		if (!hasRoomForCreature())
			return false;

		keep(creature);
		recordOwned(creature);
		settleMilestones();
		return true;
	}

	/**
	 * Adds an egg that came from a trade.
	 *
	 * @param egg the egg received
	 * @return false, changing nothing, when the player already carries {@link SaveData#MAX_EGGS} eggs
	 */
	boolean receive(Egg egg)
	{
		if (!hasRoomForEgg())
			return false;

		addEgg(egg);
		dirty = true;
		return true;
	}

	/**
	 * Pins a task to the on-screen tracker. A pin that is refused says why as floating text.
	 *
	 * @param slot the task's place: 0 to 2 for the day's tasks, 3 for the week's
	 * @return true when the task is pinned now; false when the slot is not a task, the task is finished, or the
	 *         tracker is full
	 */
	boolean pinTask(int slot)
	{
		if (slot < 0 || slot > TaskCalendar.DAILY_COUNT)
			return false;

		startTasks();
		if (taskPinned(slot))
			return true;

		boolean finished = slot == TaskCalendar.DAILY_COUNT ? data.tasks.weeklyPaid : data.tasks.dailyPaid[slot];
		String reason = PinRules.canPin(TrackerView.Kind.TASK, taskPinCount(), false, finished);
		if (reason != null)
		{
			tell(reason, Tone.BAD);
			return false;
		}

		setTaskPinned(slot, true);
		return true;
	}

	/**
	 * Takes a task off the on-screen tracker.
	 *
	 * @param slot the task's place: 0 to 2 for the day's tasks, 3 for the week's; any other place does nothing
	 */
	void unpinTask(int slot)
	{
		if (slot < 0 || slot > TaskCalendar.DAILY_COUNT)
			return;

		startTasks();
		if (taskPinned(slot))
			setTaskPinned(slot, false);
	}

	/**
	 * Pins a carried egg to the on-screen tracker. A pin that is refused says why as floating text.
	 *
	 * @param egg the egg
	 * @return true when the egg is pinned now; false when it is not carried or the tracker is full
	 */
	boolean pinEgg(Egg egg)
	{
		if (!data.eggs.contains(egg))
			return false;

		if (egg.pinned)
			return true;

		String reason = eggRefusal();
		if (reason != null)
		{
			tell(reason, Tone.BAD);
			return false;
		}

		egg.pinned = true;
		dirty = true;
		return true;
	}

	/**
	 * Takes a carried egg off the on-screen tracker.
	 *
	 * @param egg the egg
	 */
	void unpinEgg(Egg egg)
	{
		if (egg.pinned)
		{
			egg.pinned = false;
			dirty = true;
		}
	}

	/**
	 * Pins or unpins the egg a window picked, if it is still where the window listed it.
	 *
	 * @param pick the egg as the window showed it
	 * @param pinned true to pin it, false to unpin it
	 */
	void pinEgg(TradePick pick, boolean pinned)
	{
		if (!pick.matches(snapshot()) || pick.index() >= data.eggs.size())
		{
			tell("That egg moved. Try again.", Tone.BAD);
			return;
		}

		Egg egg = data.eggs.get(pick.index());
		if (pinned)
			pinEgg(egg);
		else
			unpinEgg(egg);
	}

	/** Takes every task, and the catch chain, off the on-screen tasks box. */
	void unpinTasks()
	{
		pinChain(false);
		startTasks();
		for (int slot = 0; slot <= TaskCalendar.DAILY_COUNT; slot++)
			unpinTask(slot);
	}

	/** Takes every egg off its on-screen box. */
	void unpinEggs()
	{
		for (Egg egg : data.eggs)
			unpinEgg(egg);
	}

	/** @return how many tasks are pinned */
	int taskPinCount()
	{
		startTasks();
		int count = 0;
		for (int slot = 0; slot <= TaskCalendar.DAILY_COUNT; slot++)
		{
			if (taskPinned(slot))
				count++;
		}

		return count;
	}

	/** @return how many eggs are pinned */
	int eggPinCount()
	{
		int count = 0;
		for (Egg egg : data.eggs)
		{
			if (egg.pinned)
				count++;
		}

		return count;
	}

	/** @return why one more egg cannot be pinned, or null when it can */
	private String eggRefusal()
	{
		return PinRules.canPin(TrackerView.Kind.EGG, eggPinCount(), false, false);
	}

	/**
	 * Hands over the names of the pinned eggs that hatched since the last call, so the tracker can say so.
	 *
	 * @return the egg names, such as {@code Rare egg}; empty when none hatched
	 */
	List<String> takePinNews()
	{
		List<String> news = new ArrayList<>(pinNews);
		pinNews.clear();
		return news;
	}

	/**
	 * Hands over the creatures caught, hatched, received or evolved since the last call, so their pictures can build
	 * themselves up.
	 *
	 * @return the creatures; empty when there are none
	 */
	List<Creature> takeFresh()
	{
		List<Creature> taken = new ArrayList<>(fresh);
		fresh.clear();
		return taken;
	}

	private boolean taskPinned(int slot)
	{
		return slot == TaskCalendar.DAILY_COUNT ? data.tasks.pinnedWeekly : data.tasks.pinnedDaily[slot];
	}

	private void setTaskPinned(int slot, boolean pinned)
	{
		if (slot == TaskCalendar.DAILY_COUNT)
			data.tasks.pinnedWeekly = pinned;
		else
			data.tasks.pinnedDaily[slot] = pinned;

		dirty = true;
	}

	/**
	 * Builds what the on-screen tracker shows from the panel's own rows and eggs.
	 *
	 * @param tasks the Tasks view, whose rows are the day's three tasks and then the week's
	 * @param eggs the egg views, in the order the player carries them
	 * @param chain the catch chain, or null for none
	 * @return the pinned tasks, the chain if pinned, and then the pinned eggs
	 */
	private static TrackerView trackerView(TaskView tasks, List<EggView> eggs, ChainView chain)
	{
		List<TrackerView.Line> lines = new ArrayList<>();
		List<TaskView.Row> rows = tasks.rows();
		for (int slot = 0; slot < rows.size(); slot++)
		{
			TaskView.Row row = rows.get(slot);
			if (row.pinned())
				lines.add(new TrackerView.Line(TrackerView.Kind.TASK, TrackerView.taskId(slot), row.label(),
					row.count(), row.fraction(), null, row.done()));
		}

		if (chain != null && chain.pinned())
			lines.add(chain.trackerLine());

		for (int place = 0; place < eggs.size(); place++)
		{
			EggView egg = eggs.get(place);
			if (egg.pinned())
				lines.add(new TrackerView.Line(TrackerView.Kind.EGG, TrackerView.eggId(place), egg.label(),
					egg.tilesLeft() <= 0 ? "Ready" : BagText.steps(egg.tilesLeft()), egg.progress(), egg.rarity(),
					false));
		}

		return new TrackerView(lines);
	}

	/** @return the name of the species a boss egg holds, or null for an ordinary egg */
	private String eggName(Egg egg)
	{
		Species fixed = egg.species == null ? null : species.find(egg.species);
		return fixed == null ? null : fixed.name();
	}

	/** @return a copy of everything the side panel shows, safe to hand to the UI thread */
	PanelState snapshot()
	{
		long now = clock.getAsLong();
		Map<JarType, Integer> jars = new EnumMap<>(JarType.class);
		for (JarType type : JarType.values())
			jars.put(type, data.jarCount(type));

		List<EggView> eggs = new ArrayList<>();
		for (Egg egg : data.eggs)
			eggs.add(new EggView(egg.rarityTier(), egg.tilesLeft, egg.tilesTotal, eggName(egg))
				.withPinned(egg.pinned));

		freezeTeam(now);
		TaskView tasks = startTasks().view(now, bestUnlockedJar());
		List<ChampionView> championCards = championViews();
		List<LeagueView> leagueCards = leagueViews(championCards);
		return new PanelState(trainerLevel(), XpRules.trainerProgress(data.trainerXp), data.battlesWon, jars,
			selectedJar(), data.stepProgress, views(data.team, now), views(data.storage, now), log(),
			knownCaughtSpecies(), data.seen.size(), eggs, championCards, today.get(), tasks, itemCounts())
			.withGoals(milestoneTable.progress(data), currentElite(leagueCards))
			.withLeagues(leagueCards)
			.withResetSummary(resetSummary())
			.withRival(rivalView())
			.withStarters(starterOffer())
			.withIntroOffered(introOffered())
			.withTitle(shownTitle(), titles())
			.withTracker(trackerView(tasks, eggs, chainView()))
			.withChain(chainView())
			.withHeld(heldCounts())
			.withAutoJar(data.autoJar);
	}

	private Map<HeldItem, Integer> heldCounts()
	{
		Map<HeldItem, Integer> counts = new EnumMap<>(HeldItem.class);
		for (HeldItem item : HeldItem.values())
		{
			int count = data.heldCount(item);
			if (count > 0)
				counts.put(item, count);
		}

		return counts;
	}

	/** @return how many caught species count toward the Log: known ones that are not quest-only */
	private int knownCaughtSpecies()
	{
		int known = 0;
		for (String key : data.caught.keySet())
		{
			Species found = species.find(key);
			if (found != null && !found.questOnly())
				known++;
		}

		return known;
	}

	private List<ChampionView> championViews()
	{
		List<ChampionView> views = new ArrayList<>();
		for (Champion written : champions.all())
		{
			Champion champion = fielded(written);
			String reward = champion.rewardJars() + " " + champion.rewardJar().label() + " jars";
			ChampionView view = new ChampionView(champion.id(), champion.city(), teamText(champion), reward,
				data.sigils.contains(champion.id()), champion.id().equals(cityId), champion.rewardJar());
			if (rematchOpen(champion))
			{
				view = view.withRematch(teamText(rematchOf(champion)),
					data.goldSigils.contains(champion.id()), rematchNote(champion));
			}

			views.add(view);
		}

		return views;
	}

	private String teamText(Champion champion)
	{
		List<String> team = new ArrayList<>();
		for (Champion.Member member : champion.team())
			team.add(species.find(member.species()).name() + " " + member.level());

		return String.join(", ", team);
	}

	/**
	 * Words when a champion's daily rematch reward can be won.
	 *
	 * @param champion the champion
	 * @return {@code Reward ready}, or {@code Reward again in 5 h} counted to the next UTC midnight
	 */
	private String rematchNote(Champion champion)
	{
		long now = clock.getAsLong();
		long today = taskCalendar.dayOf(now);
		Long paid = data.rematchDay.get(champion.id());
		if (paid == null || paid.longValue() < today)
			return "Reward ready";

		long left = (paid.longValue() + 1) * DAY_MILLIS - now;
		return "Reward again in " + Math.max(1L, (left + HOUR_MILLIS - 1) / HOUR_MILLIS) + " h";
	}

	/**
	 * Records that the player owns a creature of a species, for the Creature Log.
	 *
	 * @param creature the creature just caught, hatched or evolved
	 */
	private void recordOwned(Creature creature)
	{
		fresh.add(creature);
		data.caught.merge(creature.species, 1, Integer::sum);
		data.seen.add(creature.species);
		if (creature.gilded)
			data.gilded.add(creature.species);

		log = null;
		dirty = true;
		milestonesDue = true;
		finishResearch(creature.species);
	}

	/**
	 * Hatches an egg into a creature at the level of the egg's tier, see {@link Rarity#hatchLevel()}: of the egg's own
	 * species for a boss egg, otherwise of a random species of the egg's rarity.
	 *
	 * @param egg the egg whose walking is done
	 * @return true when the egg is used up; false when there is no room or no species to hatch, so it waits
	 */
	private boolean hatch(Egg egg)
	{
		if (!hasRoomForCreature())
			return false;

		Species born = egg.species == null ? null : species.find(egg.species);
		if (born == null)
		{
			List<Species> pool = new ArrayList<>();
			for (Species candidate : species.catchable())
			{
				if (candidate.rarity() == egg.rarityTier())
					pool.add(candidate);
			}

			if (pool.isEmpty())
				return false;

			born = pool.get(random.nextInt(pool.size()));
		}

		if (egg.pinned)
			pinNews.add(new EggView(egg.rarityTier(), 0, 0, eggName(egg)).label());

		Creature creature = new Creature(born.key(), egg.rarityTier().hatchLevel(), clock.getAsLong());
		creature.gilded = random.nextInt(gildedOneIn()) == 0;
		creature.origin = Origin.hatched(here);
		creature.setRolls(StatRolls.roll(random));
		creature.rollGender(random);
		MoveLearning.start(creature, born, moves);
		keep(creature);
		recordOwned(creature);
		tell("Egg hatched: " + (creature.gilded ? "gilded " : "") + born.name() + "!", Tone.FIND);
		cues.accept(Cue.HATCH);
		String rating = ratingNote(creature);
		if (!rating.isEmpty())
			tell(rating, Tone.FIND);

		payTasks(startTasks().hatched());
		return true;
	}

	/**
	 * Turns a creature into the next species of its line for every evolution level it has reached.
	 *
	 * @param creature the creature that just gained XP
	 * @return whether it evolved at least once
	 */
	private boolean evolveIfReady(Creature creature)
	{
		boolean evolved = false;
		EvolutionTable.Step step = evolutions.next(creature.species, conditions);
		for (int i = 0; i < MAX_EVOLUTIONS_AT_ONCE && step != null && creature.level() >= step.level(); i++)
		{
			Species grown = species.find(step.to());
			String before = nameOf(creature);
			String from = creature.species;
			researchRecord(from).evolved = true;
			creature.evolveInto(grown.key());
			creature.npcId = 0;
			MoveLearning.evolved(creature, grown, moves);
			recordOwned(creature);
			tell(before + " evolved into " + grown.name() + "!", Tone.GOOD);
			finishResearch(from);
			evolved = true;
			step = evolutions.next(creature.species, conditions);
		}

		settleMilestones();
		return evolved;
	}

	/**
	 * Pays a won champion battle: the champion's or the rival's reward and the tasks it finishes.
	 *
	 * @param champion the champion or rival that was beaten, as fought: with the rematch team for a rematch
	 * @param rematch whether the battle was a City Champion rematch
	 */
	private void payChampionWin(Champion champion, boolean rematch)
	{
		if (champion.rival())
		{
			rewardRivalWin(champion);
			payTasks(startTasks().battleWon());
			return;
		}

		if (rematch)
			rewardRematchWin(champion);
		else
			rewardChampionWin(champion);

		payTasks(startTasks().battleWon());
		payTasks(startTasks().championBeaten());
	}

	/**
	 * Finds who a challenge is against.
	 *
	 * @param id a City Champion's id, or {@link RivalRules#ID} for the rival
	 * @return the champion; the rival with the team for the next battle; or null when there is none, in which case
	 *     the player is told why for the rival
	 */
	private Champion foe(String id)
	{
		if (!RivalRules.ID.equals(id))
		{
			Champion written = champions.byId(id);
			return written == null ? null : fielded(written);
		}

		if (!rivals.available())
			return null;

		int won = data.rival == null ? 0 : data.rival.won;
		if (won >= RivalRules.BATTLES)
		{
			tell(rivals.name() + " has nothing left to prove", Tone.INFO);
			return null;
		}

		if (RivalRules.unlocked(data.sigils.size(), data.eliteClears) <= won)
		{
			tell(RivalRules.requirement(won + 1) + " to meet " + rivals.name() + " again", Tone.BAD);
			return null;
		}

		List<Champion.Member> team = rivals.team(rivalStarter(), won + 1);
		if (team.isEmpty())
			return null;

		return Champion.rival(rivals.name(), won + 1, team, bestUnlockedJar(), RivalRules.jars(won + 1));
	}

	/**
	 * Fixes the rival's starter when it is first needed and gives it.
	 *
	 * @return the species key of the rival's starter
	 */
	private String rivalStarter()
	{
		if (data.rival == null)
		{
			Creature lead = data.lead();
			Species leading = lead == null ? null : species.find(lead.species);
			data.rival = new RivalProgress(RivalRules.starterAgainst(leading, species));
			dirty = true;
		}

		return data.rival.starter;
	}

	private BattleLine openingLine(Champion champion, boolean rematch)
	{
		if (champion.rival())
			return new BattleLine(champion.title() + ": \"" + rivals.before(champion.rivalBattle()) + "\"",
				Tone.INFO, true, BattleLine.Kind.SPEECH);

		return new BattleLine((rematch ? "Rematch with the " : "Challenging the ") + champion.title() + "!",
			Tone.INFO, true);
	}

	private List<BattleLine> verdictLines(Champion champion, boolean won)
	{
		String title = champion.title();
		if (champion.rival())
		{
			if (!won)
				return Collections.singletonList(new BattleLine(title + " won. Rest and try again", Tone.BAD, true));

			return Arrays.asList(new BattleLine("You beat " + title + "!", Tone.GOOD, true),
				new BattleLine(title + ": \"" + rivals.after(champion.rivalBattle()) + "\"", Tone.INFO, true,
					BattleLine.Kind.SPEECH));
		}

		if (won)
			return Collections.singletonList(new BattleLine("You beat the " + title + "!", Tone.GOOD, true));

		return Collections.singletonList(new BattleLine("The " + title + " won. Rest and try again", Tone.BAD, true));
	}

	/**
	 * Pays the first win of one of the rival's battles: team XP, jars of the best tier, an egg and trainer XP. A
	 * battle already won pays nothing, and none can be won out of order.
	 *
	 * @param champion the rival's team that was beaten
	 */
	private void rewardRivalWin(Champion champion)
	{
		data.battlesWon++;
		int battle = champion.rivalBattle();
		if (data.rival == null || data.rival.won >= battle)
			return;

		data.rival.won = battle;
		long creatureXp = 0;
		for (Champion.Member member : champion.team())
			creatureXp += 20L + 5L * member.level();

		shareXp(creatureXp);
		tell(champion.title() + " is beaten (" + battle + " of " + RivalRules.BATTLES + ")", Tone.FIND);
		data.addJars(champion.rewardJar(), champion.rewardJars());
		tell(foundJars(champion.rewardJar(), champion.rewardJars(), "rival"), Tone.FIND, champion.rewardJar());
		tell(eggOrJars(RivalRules.egg(battle)), Tone.FIND);
		addTrainerXp(50L + 10L * champion.topLevel());
	}

	/** @return what the rival card on the Battle tab shows */
	private RivalView rivalView()
	{
		if (!rivals.available())
			return RivalView.NONE;

		String name = rivals.name();
		int won = data.rival == null ? 0 : data.rival.won;
		if (won >= RivalRules.BATTLES)
			return new RivalView(RivalView.Mode.BEATEN, name, RivalRules.BATTLES, rivals.after(RivalRules.BATTLES),
				null, null, "Beaten. " + name + " has nothing left to prove", null);

		int battle = won + 1;
		String line = won == 0 ? null : rivals.after(won);
		if (RivalRules.unlocked(data.sigils.size(), data.eliteClears) <= won)
			return new RivalView(RivalView.Mode.LOCKED, name, battle, line, null, null,
				RivalRules.requirement(battle) + " to meet " + name + (won == 0 ? "" : " again"), null);

		List<Champion.Member> members = rivals.team(rivalStarter(), battle);
		if (members.isEmpty())
			return RivalView.NONE;

		List<String> team = new ArrayList<>();
		for (Champion.Member member : members)
			team.add(species.find(member.species()).name() + " " + member.level());

		JarType jar = bestUnlockedJar();
		String reward = RivalRules.jars(battle) + " " + jar.label() + " jars, a " + RivalRules.egg(battle).label()
			+ " egg";
		return new RivalView(RivalView.Mode.READY, name, battle, rivals.before(battle), String.join(", ", team),
			reward, "Ready to fight anywhere", jar);
	}

	/**
	 * Sets the rival. Without this call there is none.
	 *
	 * @param table the rival's name, lines and teams
	 */
	void rival(RivalTable table)
	{
		rivals = table == null ? RivalTable.empty() : table;
	}

	/**
	 * Pays out a win against a City Champion: XP for the team every time, and the sigil, jars and trainer XP the
	 * first time.
	 *
	 * @param champion the champion that was beaten
	 */
	private void rewardChampionWin(Champion champion)
	{
		data.battlesWon++;
		boolean first = data.sigils.add(champion.id());
		long creatureXp = 0;
		for (Champion.Member member : champion.team())
			creatureXp += 20L + 5L * member.level();

		shareXp(first ? creatureXp : creatureXp / 2);
		addBond(followerCreature(), BondRules.CHAMPION_POINTS);
		if (!first)
			return;

		tell("Sigil of " + champion.city() + " earned!", Tone.FIND);
		cues.accept(Cue.SIGIL);
		data.addJars(champion.rewardJar(), champion.rewardJars());
		tell(foundJars(champion.rewardJar(), champion.rewardJars(), "champion"), Tone.FIND,
			champion.rewardJar());
		addTrainerXp(50L + 10L * champion.topLevel());
		giveItems(ItemType.LARGE_SALVE, ItemRules.CHAMPION_LARGE_SALVES, "champion");
		giveItems(ItemType.REVIVE, ItemRules.CHAMPION_REVIVES, "champion");
	}

	/**
	 * Sets the champions' second teams. Without this call a champion is always fought with the first team.
	 *
	 * @param table the rematch teams
	 */
	void rematches(RematchTable table)
	{
		rematches = table == null ? RematchTable.empty() : table;
	}

	/**
	 * Tells whether a champion is fought with the second team: the champion has one, and the champion's league has been
	 * won.
	 *
	 * @param champion the champion
	 * @return true when the next fight with the champion is a rematch
	 */
	private boolean rematchOpen(Champion champion)
	{
		if (rematches.teamOf(champion.id()).isEmpty())
			return false;

		League league = leagues.of(champion.id());
		return data.openRematches.contains(champion.id()) || league != null && data.leaguesWon.contains(league.id());
	}

	/** @return the champion with the levels its league is at for this player */
	private Champion fielded(Champion written)
	{
		return LeagueRules.town(written, tierOf(written.id()));
	}

	/** @return the champion with the rematch team, at the levels its league is at for this player */
	private Champion rematchOf(Champion champion)
	{
		return LeagueRules.rematch(rematches.rematchOf(champion), tierOf(champion.id()));
	}

	private int tierOf(String championId)
	{
		League league = leagues.of(championId);
		return LeagueRules.tier(data.leaguesWon, league == null ? null : league.id());
	}

	/**
	 * Pays out a won rematch: creature XP every time, the gold sigil and Dragon jars for the first win in a city, and
	 * a Dragon jar once per UTC day per champion after that. A later win the same day pays half the XP only.
	 *
	 * @param foe the champion as fought, carrying the rematch team
	 */
	private void rewardRematchWin(Champion foe)
	{
		data.battlesWon++;
		long creatureXp = 0;
		for (Champion.Member member : foe.team())
			creatureXp += 20L + 5L * member.level();

		long today = taskCalendar.dayOf(clock.getAsLong());
		boolean first = data.goldSigils.add(foe.id());
		Long paid = data.rematchDay.get(foe.id());
		boolean daily = paid == null || paid.longValue() < today;
		dirty = true;
		shareXp(daily ? creatureXp : creatureXp / 2);
		if (!daily)
		{
			tell("Reward for " + foe.city() + " paid today: creature XP only", Tone.INFO);
			return;
		}

		data.rematchDay.put(foe.id(), today);
		if (first)
		{
			tell("Gold sigil of " + foe.city() + " earned!", Tone.FIND);
			cues.accept(Cue.SIGIL);
			data.addJars(JarType.DRAGON, REMATCH_FIRST_JARS);
			tell(foundJars(JarType.DRAGON, REMATCH_FIRST_JARS, "champion"), Tone.FIND, JarType.DRAGON);
			milestonesDue = true;
			settleMilestones();
			return;
		}

		data.addJars(JarType.DRAGON, REMATCH_DAILY_JARS);
		tell(foundJars(JarType.DRAGON, REMATCH_DAILY_JARS, "champion"), Tone.FIND, JarType.DRAGON);
	}

	/**
	 * Sets the Creature Log milestones the game pays. Without this call there are none.
	 *
	 * @param table the milestones
	 */
	void milestones(Milestones table)
	{
		milestoneTable = table == null ? Milestones.NONE : table;
		milestonesDue = true;
	}

	/**
	 * Sets the bosses whose kills give an egg. Without this call there are none.
	 *
	 * @param table the boss table
	 */
	void bosses(BossTable table)
	{
		bossTable = table == null ? BossTable.empty() : table;
		log = null;
	}

	/** @return the bosses whose kills give an egg */
	BossTable bossTable()
	{
		return bossTable;
	}

	/**
	 * Handles a boss kill the game reported in the chat. The first kill of a boss always gives its egg, later kills
	 * give it {@link BossRules#LATER_CHANCE} of the time. With a full egg bag the egg waits, one place per boss,
	 * until a slot is free; a first-kill egg is only counted as paid once it is in the bag.
	 *
	 * @param chatName the boss or raid name from the kill-count line
	 */
	void bossKilled(String chatName)
	{
		if (locked())
			return;

		Species boss = bossTable.speciesFor(chatName);
		if (boss == null)
			return;

		boolean first = !data.bossKills.contains(boss.key());
		if (!BossRules.eggDrops(first, random))
			return;

		bossEggsWaiting.add(boss.key());
		settleBossEggs();
	}

	/** Gives the boss eggs that wait for a slot, as far as there are slots, unless the egg list is being walked. */
	private void settleBossEggs()
	{
		if (walking)
			return;

		Iterator<String> waiting = bossEggsWaiting.iterator();
		while (waiting.hasNext() && hasRoomForEgg())
		{
			Species boss = species.find(waiting.next());
			waiting.remove();
			if (boss == null)
				continue;

			addEgg(new Egg(boss));
			data.bossKills.add(boss.key());
			dirty = true;
			tell("You found a " + boss.name() + " egg!", Tone.FIND);
		}
	}

	/**
	 * @param entry a species
	 * @return how many of it were caught in a row, 0 when the chain is of another species or there is none
	 */
	int chainCount(Species entry)
	{
		return entry.key().equals(data.chainSpecies) ? data.chainCount : 0;
	}

	/**
	 * Pins the catch chain to the on-screen tasks box, or takes it off. The pin stays when one chain ends and the
	 * next begins.
	 *
	 * @param pinned true to pin it
	 */
	void pinChain(boolean pinned)
	{
		if (data.chainPinned != pinned)
		{
			data.chainPinned = pinned;
			dirty = true;
		}
	}

	/** Adds a catch to the chain, starting a new one when it is of another species. */
	private void extendChain(WildEntry entry)
	{
		Species caught = entry.species();
		if (!caught.key().equals(data.chainSpecies))
		{
			endChain();
			data.chainSpecies = caught.key();
		}

		data.chainCount++;
		int multiplier = ChainRules.multiplier(data.chainCount);
		if (multiplier > ChainRules.multiplier(data.chainCount - 1))
			tell(entry, ChainRules.line(caught.name(), data.chainCount) + "!", Tone.FIND);
	}

	/** Ends the chain, saying so when it had made the odds better. */
	private void endChain()
	{
		if (ChainRules.multiplier(data.chainCount) > 1)
			tell(chainName() + " chain ended at " + data.chainCount, Tone.INFO);

		data.chainSpecies = null;
		data.chainCount = 0;
		dirty = true;
	}

	private String chainName()
	{
		Species chained = species.find(data.chainSpecies);
		return chained == null ? data.chainSpecies : chained.name();
	}

	/** @return the catch chain for the window, or null when there is none */
	private ChainView chainView()
	{
		if (data.chainSpecies == null || data.chainCount < 1)
			return null;

		return new ChainView(chainName(), data.chainCount, data.chainPinned);
	}

	/** @return how many species' research is finished and paid */
	int researched()
	{
		int count = 0;
		for (ResearchRecord record : data.research.values())
		{
			if (record.paid)
				count++;
		}

		return count;
	}

	/**
	 * @param entry a species
	 * @return its research tasks and how far each is
	 */
	ResearchView research(Species entry)
	{
		ResearchRules.Facts facts = new ResearchRules.Facts();
		facts.boss = bossTable.isBoss(entry);
		facts.move = signatureOf(entry);
		facts.places = locations.placesOf(entry.key());
		facts.evolves = !evolutions.steps(entry.key()).isEmpty();
		ResearchRecord record = data.research.get(entry.key());
		return new ResearchView(ResearchRules.tasks(entry, facts, data.caught.getOrDefault(entry.key(), 0),
			record == null ? new ResearchRecord() : record));
	}

	private String signatureOf(Species entry)
	{
		return ResearchRules.signature(moves.movesAt(entry, CatchRules.usualWildLevel(entry.level())));
	}

	private ResearchRecord researchRecord(String key)
	{
		return data.research.computeIfAbsent(key, k -> new ResearchRecord());
	}

	private void countWin(String key)
	{
		ResearchRecord record = researchRecord(key);
		if (record.wins >= ResearchRules.WIN_TARGET)
			return;

		record.wins++;
		log = null;
		dirty = true;
		finishResearch(key);
	}

	/** Marks every species in a battle whose signature move it has used. */
	private void noteMoves(BattleState state)
	{
		noteMoves(state.team(), state.opponents());
	}

	private void noteMoves(List<Combatant> mine, List<Combatant> theirs)
	{
		mine.forEach(this::noteMove);
		theirs.forEach(this::noteMove);
	}

	private void noteMove(Combatant fighter)
	{
		Species entry = fighter.species();
		ResearchRecord record = data.research.get(entry.key());
		if (record != null && record.move)
			return;

		String signature = signatureOf(entry);
		if (signature == null || !fighter.hasUsed(signature))
			return;

		researchRecord(entry.key()).move = true;
		log = null;
		dirty = true;
		finishResearch(entry.key());
	}

	/** Pays a species' research once, the first time every task of it is done. */
	private void finishResearch(String key)
	{
		Species entry = species.find(key);
		if (entry == null || entry.questOnly() || locked())
			return;

		ResearchRecord record = data.research.get(entry.key());
		if (record == null || record.paid || !research(entry).complete())
			return;

		record.paid = true;
		log = null;
		dirty = true;
		JarType jar = bestUnlockedJar();
		data.addJars(jar, 1);
		tell("Research complete: " + entry.name() + "! +1 " + jar.label() + " jar, +" + ResearchRules.REWARD_XP
			+ " trainer XP", Tone.FIND);
		addTrainerXp(ResearchRules.REWARD_XP);
		if (researched() == ResearchRules.TITLE_AT)
			tell("Title earned: Researcher", Tone.FIND);
	}

	/** @return whether the Gilded charm is owned, which is milestone {@link Milestones#CHARM_ID} being paid */
	boolean hasGildedCharm()
	{
		return data.milestones.contains(Milestones.CHARM_ID);
	}

	/** @return how rare a gilded creature is: one in this many, 500 or half of it with the Gilded charm */
	int gildedOneIn()
	{
		return gildedOneIn(WildTracker.GILDED_ONE_IN);
	}

	/**
	 * Applies the Gilded charm to odds that may already carry an event boost.
	 *
	 * @param base the odds without the charm: one in this many
	 * @return {@code base}, or half of it with the charm
	 */
	int gildedOneIn(int base)
	{
		return hasGildedCharm() ? Math.max(1, base / 2) : base;
	}

	/**
	 * Applies the Gilded charm and the catch chain to a species' odds.
	 *
	 * @param entry the species that is turning wild
	 * @param base its odds without either: one in this many
	 * @return one in this many
	 */
	int gildedOneIn(Species entry, int base)
	{
		return Math.max(1, gildedOneIn(base) / ChainRules.multiplier(chainCount(entry)));
	}

	/**
	 * Pays the milestones that are reached and not yet paid, unless the egg list is being walked over. A reward with
	 * an egg waits for a free egg slot and is tried again at the next chance.
	 */
	private void settleMilestones()
	{
		if (milestonesDue && !walking && !locked())
			payMilestones();
	}

	/** Pays every reached, unpaid milestone whose reward fits and tells the player. */
	private void payMilestones()
	{
		milestonesDue = false;
		boolean paid = false;
		for (String id : milestoneTable.reached(data))
		{
			if (data.milestones.contains(id))
				continue;

			Milestones.Milestone milestone = milestoneTable.byId(id);
			Milestones.Reward reward = milestone.reward();
			if (reward.egg() != null && !hasRoomForEgg())
			{
				milestonesDue = true;
				continue;
			}

			data.milestones.add(id);
			dirty = true;
			paid = true;
			List<String> parts = new ArrayList<>();
			if (reward.jars() > 0)
			{
				data.addJars(reward.jar(), reward.jars());
				parts.add("+" + reward.jars() + " " + reward.jar().label() + " jars");
			}

			if (reward.specialtyJars() > 0)
			{
				for (JarType type : JarType.values())
				{
					if (type.specialty())
						data.addJars(type, reward.specialtyJars());
				}

				parts.add("+" + reward.specialtyJars() + " of every specialty jar");
			}

			if (reward.egg() != null)
			{
				addEgg(new Egg(reward.egg()));
				parts.add("+1 " + reward.egg().label() + " egg");
			}

			if (reward.charm())
				parts.add("Gilded charm: gilded odds doubled");

			if (reward.title())
				parts.add("Title: Master Collector");

			String line = "Milestone: " + milestone.label() + "! " + String.join(", ", parts);
			if (reward.jar() == null)
				tell(line, Tone.FIND);
			else
				tell(line, Tone.FIND, reward.jar());
		}

		if (paid)
			cues.accept(Cue.MILESTONE);
	}

	/** @return the titles the player has earned, Grand Champion first and Master Collector second */
	List<String> titles()
	{
		List<String> earned = new ArrayList<>();
		if (data.eliteClears > 0)
			earned.add(TITLE_GRAND_CHAMPION);

		if (data.milestones.contains(Milestones.COMPLETE_ID))
			earned.add(TITLE_MASTER_COLLECTOR);

		if (researched() >= ResearchRules.TITLE_AT)
			earned.add(TITLE_RESEARCHER);

		return earned;
	}

	/** @return the title the header shows: the one picked if it is earned, else the newest earned, or null for none */
	String shownTitle()
	{
		List<String> earned = titles();
		if (earned.isEmpty())
			return null;

		if (data.title != null && earned.contains(data.title))
			return data.title;

		return earned.get(earned.size() - 1);
	}

	/**
	 * Picks which earned title the header shows. A title that is not earned is ignored.
	 *
	 * @param title {@link #TITLE_GRAND_CHAMPION}, {@link #TITLE_MASTER_COLLECTOR} or {@link #TITLE_RESEARCHER}
	 */
	void pickTitle(String title)
	{
		if (!titles().contains(title))
			return;

		data.title = title;
		dirty = true;
	}

	/**
	 * Sets the regional leagues and their Elite challenges. Without this call there are none.
	 *
	 * @param table the leagues
	 */
	void leagues(LeagueTable table)
	{
		leagues = table == null ? LeagueTable.empty() : table;
		run = null;
	}

	/** @return whether an Elite run is open, so the team's health is carried and nothing rests */
	boolean eliteOpen()
	{
		return run != null && run.open();
	}

	/**
	 * Starts an Elite run and plays its first battle, or plays the next battle of a run that is open.
	 *
	 * @return the battle, or null when the challenge cannot start; the reason is told to the player
	 */
	TeamBattleResult eliteChallenge()
	{
		if (refusedWhileLocked())
			return null;

		if (!eliteOpen() && !eliteBegin())
			return null;

		return eliteBattle();
	}

	/**
	 * Starts an Elite run, or finds the next battle of the one that is open, as a battle the player steers turn by
	 * turn. The team keeps the health it carries and the battle is paid when it ends ({@link #act}): winning moves
	 * the run on, losing or running ends it. There is no catching, and the creatures too tired to fight sit out.
	 *
	 * @return the battle, or null when the challenge cannot start; the reason is told to the player
	 */
	BattleSession eliteSteered()
	{
		if (refusedWhileLocked())
			return null;

		if (!eliteOpen() && !eliteBegin())
			return null;

		long now = clock.getAsLong();
		freezeTeam(now);
		List<Creature> fighters = new ArrayList<>();
		List<Combatant> mine = eliteFighters(fighters, now, ELITE_MIN_HEALTH);
		if (mine.isEmpty())
		{
			run.forfeit();
			run = null;
			promoteLiving();
			tell("No creature is left to fight. The Elite run is over", Tone.BAD);
			return null;
		}

		int number = run.stage() + 1;
		BattleState state = new BattleState(mine, run.opponents(), random, BattleState.Mode.CHAMPION);
		BattleLine opening = new BattleLine("Elite challenge " + number + " of " + EliteTable.STAGES + ": "
			+ run.opponent() + "!", Tone.INFO, true);
		return new BattleSession(state, fighters, null, run.foe(), opening).elite(number);
	}

	/**
	 * Starts a run after checking that it may start.
	 *
	 * @return false when the challenge cannot start; the reason is told to the player
	 */
	private boolean eliteBegin()
	{
		long now = clock.getAsLong();
		boolean fit = !eliteFighters(new ArrayList<>(), now, MIN_BATTLE_HP).isEmpty();
		League league = eliteHere == null ? leagues.firstWithElite() : leagues.byId(eliteHere);
		String refusal = league == null ? "The Elite challenge is not available"
			: EliteRun.refusal(league.elite(), league.sigils(data.sigils), league.sigilsNeeded(),
				league.id().equals(eliteHere), hasRoomForEgg(), fit);
		if (refusal != null)
		{
			tell(refusal, Tone.BAD);
			return false;
		}

		for (Creature creature : data.team)
		{
			creature.hpFraction = creature.hpFractionAt(now);
			creature.hpStampMs = now;
		}

		runLeague = league;
		int tier = LeagueRules.tier(data.leaguesWon, league.id());
		run = new EliteRun(league.elite().atTier(tier), species).withMoves(moves);
		tell("The Elite challenge begins. Health carries over and nothing rests until it ends", Tone.INFO);
		return true;
	}

	/**
	 * Plays the next battle of the open Elite run.
	 *
	 * @return the battle, or null when no run is open
	 */
	TeamBattleResult eliteContinue()
	{
		return eliteOpen() ? eliteBattle() : null;
	}

	/** Gives up the open Elite run. The team starts resting again and the next attempt begins at trainer 1. */
	void eliteForfeit()
	{
		if (!eliteOpen())
			return;

		run.forfeit();
		run = null;
		promoteLiving();
		dirty = true;
		tell("You gave up the Elite challenge. Your team rests again", Tone.INFO);
	}

	/**
	 * Tells the player that something they asked for cannot be done during an Elite run.
	 *
	 * @return true while a run is open
	 */
	private boolean eliteBusy()
	{
		if (!eliteOpen())
			return false;

		tell("Finish or give up the Elite challenge first", Tone.BAD);
		return true;
	}

	/**
	 * Lists the creatures that can fight, with the health they carry.
	 *
	 * @param fighters receives the creatures, in team order
	 * @param now the time, for the health of a creature that is resting
	 * @param minHealth the least share of full health a creature may have and still fight
	 * @return the creatures as combatants, in the same order
	 */
	private List<Combatant> eliteFighters(List<Creature> fighters, long now, double minHealth)
	{
		List<Combatant> mine = new ArrayList<>();
		for (Creature creature : data.team)
		{
			Species found = species.find(creature.species);
			double health = creature.hpFractionAt(now);
			if (found == null || health < minHealth || health <= 0.0)
				continue;

			fighters.add(creature);
			Combatant fighter = new Combatant(found, nameOf(creature), creature.level(), health, creature.rolls())
				.gilded(creature.gilded)
				.npc(creature.npcId)
				.holding(HeldItem.named(creature.held))
				.moves(MoveLearning.known(creature, found, moves));
			if (run != null)
				fighter.effects().shareUses(run.healsUsed(creature));

			mine.add(fighter);
		}

		return mine;
	}

	/** Keeps the team from resting: every creature's health is stamped as of now while a run is open. */
	private void freezeTeam(long now)
	{
		if (!eliteOpen())
			return;

		for (Creature creature : data.team)
			creature.hpStampMs = now;
	}

	/**
	 * Fights the next battle of the open run and pays what it earns.
	 *
	 * @return the battle
	 */
	private TeamBattleResult eliteBattle()
	{
		long now = clock.getAsLong();
		freezeTeam(now);
		List<Creature> fighters = new ArrayList<>();
		List<Combatant> mine = eliteFighters(fighters, now, ELITE_MIN_HEALTH);
		if (mine.isEmpty())
		{
			run.forfeit();
			run = null;
			promoteLiving();
			tell("No creature is left to fight. The Elite run is over", Tone.BAD);
			return null;
		}

		int number = run.stage() + 1;
		String opponent = run.opponent();
		Champion foe = run.foe();
		boolean leadFirst = fighters.get(0) == followerCreature();
		List<Combatant> theirs = run.opponents();
		TeamBattleResult fought = run.fight(mine, theirs, random);
		noteMoves(mine, theirs);
		for (int i = 0; i < fighters.size(); i++)
			writeBack(fighters.get(i), mine.get(i), now);

		dirty = true;
		List<BattleLine> lines = new ArrayList<>();
		lines.add(new BattleLine("Elite challenge " + number + " of " + EliteTable.STAGES + ": " + opponent + "!",
			Tone.INFO, true));
		lines.addAll(fought.lines());
		if (fought.won())
		{
			rewardEliteWin(foe);
			boolean cleared = run.state() == EliteRun.State.CLEARED;
			lines.add(new BattleLine(cleared ? "You beat the Grand Champion!" : opponent + " beaten. Next: "
				+ run.opponent(), Tone.GOOD, true));
			if (cleared)
			{
				payEliteClear();
				run = null;
			}
		}
		else
		{
			lines.add(new BattleLine(opponent + " won. The Elite challenge is over. Rest and try again", Tone.BAD,
				true));
			run = null;
		}

		promoteLiving();
		return new TeamBattleResult(fought.won(), lines, fought.duels()).withLeadFirst(leadFirst);
	}

	/**
	 * Pays the creature XP of one won Elite battle: full until the league has been won, half after it.
	 *
	 * @param foe the team that was beaten
	 */
	private void rewardEliteWin(Champion foe)
	{
		data.battlesWon++;
		long creatureXp = 0;
		for (Champion.Member member : foe.team())
			creatureXp += 20L + 5L * member.level();

		shareXp(data.leaguesWon.contains(runLeague.id()) ? creatureXp / 2 : creatureXp);
		addBond(followerCreature(), BondRules.CHAMPION_POINTS);
		payTasks(startTasks().battleWon());
	}

	/** Pays the clear of a league's challenge: the big reward the first time, the small one after. */
	private void payEliteClear()
	{
		EliteTable elite = runLeague.elite();
		boolean first = data.leaguesWon.add(runLeague.id());
		data.eliteClears++;
		dirty = true;
		if (!first)
		{
			data.addJars(JarType.DRAGON, elite.laterDragonJars());
			tell("Elite challenge cleared again: +" + elite.laterDragonJars() + " Dragon jars", Tone.GOOD,
				JarType.DRAGON);
			return;
		}

		data.addJars(JarType.DRAGON, elite.firstDragonJars());
		for (JarType type : JarType.values())
		{
			if (type.specialty())
				data.addJars(type, elite.firstSpecialtyJars());
		}

		String name = runLeague.name();
		tell(name.isEmpty() ? "You are the Grand Champion!" : "You are the Grand Champion of " + name + "!",
			Tone.FIND);
		tell("+" + elite.firstDragonJars() + " Dragon jars, +" + elite.firstSpecialtyJars()
			+ " of every specialty jar", Tone.FIND, JarType.DRAGON);
		tell(eggOrJars(elite.firstEgg()), Tone.FIND);
	}

	/** @return every league as the Battle tab shows it, holding the champions' cards */
	private List<LeagueView> leagueViews(List<ChampionView> cards)
	{
		List<LeagueView> views = new ArrayList<>();
		for (League league : leagues.all())
		{
			List<ChampionView> own = new ArrayList<>();
			boolean here = league.id().equals(eliteHere);
			for (ChampionView card : cards)
			{
				if (!league.has(card.id()))
					continue;

				own.add(card);
				here |= card.here();
			}

			views.add(new LeagueView(league.id(), league.name(), own, eliteView(league), here));
		}

		return views;
	}

	/** @return the Elite card that matters most now: the run that is open, else the league the player is in */
	private static EliteView currentElite(List<LeagueView> views)
	{
		for (LeagueView view : views)
		{
			if (view.elite().mode() == EliteView.Mode.RUNNING)
				return view.elite();
		}

		for (LeagueView view : views)
		{
			if (view.here())
				return view.elite();
		}

		return views.isEmpty() ? EliteView.NONE : views.get(0).elite();
	}

	/** @return what the Elite card of one league shows */
	private EliteView eliteView(League league)
	{
		EliteTable elite = league.elite();
		if (!elite.available())
			return EliteView.NONE;

		int sigils = league.sigils(data.sigils);
		boolean titled = data.leaguesWon.contains(league.id());
		String reward = titled ? elite.laterDragonJars() + " Dragon jars"
			: elite.firstDragonJars() + " Dragon jars, " + elite.firstSpecialtyJars()
				+ " of every specialty jar, a " + elite.firstEgg().label() + " egg";
		if (eliteOpen() && runLeague == league)
		{
			return new EliteView(EliteView.Mode.RUNNING, sigils, run.stage() + 1, EliteTable.STAGES, run.opponent(),
				run.opponentTeam(), reward, titled)
				.in(league.id(), league.sigilsNeeded(), elite.place());
		}

		boolean here = league.id().equals(eliteHere) && !eliteOpen();
		EliteView.Mode mode = sigils < league.sigilsNeeded() ? EliteView.Mode.LOCKED
			: here ? EliteView.Mode.HERE : EliteView.Mode.AWAY;
		return new EliteView(mode, sigils, 0, EliteTable.STAGES, null, null, reward, titled)
			.in(league.id(), league.sigilsNeeded(), elite.place());
	}

	/**
	 * Finds the task board for the live save, making a new one when the save was replaced.
	 *
	 * @return the board
	 */
	private TaskBoard tasks()
	{
		if (board == null || !board.tracks(data.tasks))
			board = new TaskBoard(taskCalendar, data.tasks);

		return board;
	}

	/**
	 * Gets the task board ready for an event: the board for the live save, moved on to today and this week.
	 *
	 * @return the board
	 */
	private TaskBoard startTasks()
	{
		TaskBoard current = tasks();
		if (current.rollover(clock.getAsLong()))
			dirty = true;

		return current;
	}

	/**
	 * Handles a catch for the streak and the tasks: the first catch of a UTC day pays jars and may pay an egg.
	 *
	 * @param entry the creature just caught
	 */
	private void payCatch(WildEntry entry)
	{
		TaskBoard current = startTasks();
		TaskBoard.Streak streak = current.recordCatch();
		dirty = true;
		if (streak != null)
		{
			data.addJars(JarType.BRONZE, STREAK_JARS);
			String bonus = "+" + STREAK_JARS + " Bronze jars";
			if (streak.eggDue())
				bonus += ", " + eggOrJars(Rarity.UNCOMMON);

			tell("Day " + streak.days() + ": " + bonus, Tone.FIND);
		}

		boolean underground = entry.traits().contains(Trait.CAVE);
		payTasks(current.caught(entry.species().style(), underground));
	}

	/**
	 * Gives an egg, or jars when the player cannot carry another egg.
	 *
	 * @param rarity the egg's rarity
	 * @return the reward in words, for the line the player is told
	 */
	private String eggOrJars(Rarity rarity)
	{
		if (hasRoomForEgg())
		{
			addEgg(new Egg(rarity));
			return "+1 " + rarity.label() + " egg";
		}

		JarType best = bestUnlockedJar();
		data.addJars(best, EGG_FALLBACK_JARS);
		return "+" + EGG_FALLBACK_JARS + " " + best.label() + " jars instead of an egg";
	}

	/**
	 * Pays the tasks an event just finished and tells the player. Egg rewards are only ever paid for the weekly
	 * task, which no egg hatching can finish, so the egg list is never changed while a hatch walks over it.
	 *
	 * @param done the finished tasks
	 */
	private void payTasks(List<Task> done)
	{
		for (Task task : done)
		{
			JarType best = bestUnlockedJar();
			List<String> parts = new ArrayList<>();
			if (task.jars() > 0)
			{
				data.addJars(best, task.jars());
				parts.add("+" + task.jars() + " " + best.label() + (task.jars() == 1 ? " jar" : " jars"));
			}

			if (task.egg() != null)
				parts.add(eggOrJars(task.egg()));

			if (task.trainerXp() > 0)
				parts.add("+" + task.trainerXp() + " trainer XP");

			dirty = true;
			tell((task.weekly() ? "Weekly" : "Daily") + " task done: " + String.join(", ", parts), Tone.GOOD);
			if (task.trainerXp() > 0)
				addTrainerXp(task.trainerXp());
		}
	}

	/** @return the tier jar with the highest trainer level the player has reached */
	private JarType bestUnlockedJar()
	{
		JarType best = JarType.BRONZE;
		int level = trainerLevel();
		for (JarType type : JarType.values())
		{
			if (!type.specialty() && level >= type.trainerLevel() && type.trainerLevel() >= best.trainerLevel())
				best = type;
		}

		return best;
	}

	private JarType selectedJar()
	{
		for (JarType type : JarType.values())
		{
			if (type.name().equals(data.selectedJar))
				return type;
		}

		return JarType.BRONZE;
	}

	private void keep(Creature creature)
	{
		if (eliteOpen())
		{
			data.storage.add(creature);
			tell(nameOf(creature) + " went to storage: the Elite challenge is open, so your team stays as it is",
				Tone.INFO);
			return;
		}

		if (data.team.size() < SaveData.TEAM_SIZE)
		{
			data.team.add(creature);
			evolutionDue = true;
		}
		else
		{
			data.storage.add(creature);
		}
	}

	private void rewardWin(Creature lead, Species leadSpecies, WildEntry entry)
	{
		data.battlesWon++;
		Species beaten = entry.species();
		if (!bossTable.isBoss(beaten))
			countWin(beaten.key());

		if (leadSpecies != null && bossTable.isBoss(leadSpecies))
			countWin(leadSpecies.key());

		int before = lead.level();
		long won = BondRules.withBonus(20L + 5L * entry.level(), BondRules.hearts(lead.bond));
		lead.xp = XpRules.capped(lead.xp + won);
		if (lead == followerCreature())
			addBond(lead, BondRules.WIN_POINTS);

		if (lead.level() > before)
			tell(nameOf(lead) + " grew to Lv " + lead.level() + "!", Tone.GOOD);

		if (evolveIfReady(lead))
			cues.accept(Cue.EVOLVE);
		else if (lead.level() > before)
			cues.accept(Cue.LEVEL_UP);

		learnMoves(lead, before);
		addTrainerXp(5L + entry.level());
		if (random.nextDouble() < JAR_DROP_CHANCE)
		{
			JarType drop = randomUnlockedJar();
			data.addJars(drop, 1);
			tell(foundJars(drop, 1, "battle win"), Tone.FIND, drop);
		}

		double eggChance = entry.roaming() ? ROAMING_EGG_CHANCE : EGG_DROP_CHANCE;
		if (!hasRoomForEgg() || random.nextDouble() >= eggChance)
		{
			rollWinItems();
			return;
		}

		Rarity rarity = entry.species().rarity();
		if (entry.roaming())
			rarity = rarity.next();

		addEgg(new Egg(rarity));
		tell("+1 " + rarity.label() + " egg (battle win)", Tone.FIND);
		rollWinItems();
	}

	private JarType randomUnlockedJar()
	{
		List<JarType> unlocked = new ArrayList<>();
		int level = trainerLevel();
		for (JarType type : JarType.values())
		{
			if (!type.specialty() && level >= type.trainerLevel())
				unlocked.add(type);
		}

		int first = random.nextInt(unlocked.size());
		int second = random.nextInt(unlocked.size());
		return unlocked.get(Math.min(first, second));
	}

	private void addTrainerXp(long amount)
	{
		int before = trainerLevel();
		data.trainerXp += amount;
		dirty = true;
		int after = trainerLevel();
		if (after == before)
			return;

		tell("Trainer level " + after + "!", Tone.GOOD);
		for (JarType type : JarType.values())
		{
			if (type.trainerLevel() > before && type.trainerLevel() <= after)
				tell("Battles now drop " + type.label() + " jars", Tone.FIND);
		}
	}

	private void shareXp(long creatureXp)
	{
		shareXp(creatureXp, false);
	}

	/**
	 * Shares creature XP across the team, applies each creature's bond bonus, and tells the player what grew, evolved
	 * or learned.
	 *
	 * @param creatureXp creature XP to hand out
	 * @param equally true to share equally with no extra for the lead
	 */
	private void shareXp(long creatureXp, boolean equally)
	{
		int[] before = new int[data.team.size()];
		for (int i = 0; i < before.length; i++)
			before[i] = data.team.get(i).level();

		long[] xpBefore = new long[before.length];
		for (int i = 0; i < before.length; i++)
			xpBefore[i] = data.team.get(i).xp;

		if (equally)
			XpRules.shareEqually(data.team, creatureXp, random);
		else
			XpRules.share(data.team, creatureXp);

		for (int i = 0; i < before.length; i++)
		{
			Creature member = data.team.get(i);
			long gained = member.xp - xpBefore[i];
			member.xp = XpRules.capped(xpBefore[i] + BondRules.withBonus(gained, BondRules.hearts(member.bond)));
		}

		dirty = true;
		Cue loudest = null;
		for (int i = 0; i < before.length; i++)
		{
			Creature creature = data.team.get(i);
			if (creature.level() > before[i])
				tell(nameOf(creature) + " grew to Lv " + creature.level() + "!", Tone.GOOD);

			if (evolveIfReady(creature))
				loudest = Cue.stronger(loudest, Cue.EVOLVE);
			else if (creature.level() > before[i])
				loudest = Cue.stronger(loudest, Cue.LEVEL_UP);

			learnMoves(creature, before[i]);
		}

		if (loudest != null)
			cues.accept(loudest);
	}

	/**
	 * Teaches a creature the moves its new levels unlock and tells the player: a move is learned while there is
	 * room, and waits for a choice once the creature knows four.
	 *
	 * @param creature the creature that gained levels
	 * @param fromLevel the level it had before
	 */
	private void learnMoves(Creature creature, int fromLevel)
	{
		Species found = species.find(creature.species);
		if (found == null || creature.level() <= fromLevel || moves.size() == 0)
			return;

		if (creature.moves == null || creature.moves.isEmpty())
		{
			MoveLearning.start(creature, found, moves);
			dirty = true;
			return;
		}

		MoveLearning.Result result = MoveLearning.levelUp(creature, found, moves, fromLevel, creature.level());
		for (Move move : result.learned())
			tell(nameOf(creature) + " learned " + move.name() + "!", Tone.GOOD);

		for (Move move : result.queued())
			tell(nameOf(creature) + " wants to learn " + move.name(), Tone.FIND);

		if (!result.learned().isEmpty() || !result.queued().isEmpty())
			dirty = true;
	}

	private Combatant foeOf(Species foe, int level)
	{
		return new Combatant(foe, level, 1.0).moves(moves.movesAt(foe, level));
	}

	/**
	 * Settles the move a creature is waiting to learn: it replaces one of the four it knows, or is skipped.
	 *
	 * @param creature a creature of the team or storage
	 * @param forgetIndex the place in its known moves of the one to forget, or -1 to skip the new move
	 * @return true when a pending move was settled
	 */
	boolean resolveMove(Creature creature, int forgetIndex)
	{
		if (creature == null || !(data.team.contains(creature) || data.storage.contains(creature)))
			return false;

		MoveLearning.Resolution done = MoveLearning.resolve(creature, moves, forgetIndex);
		if (done == null)
			return false;

		dirty = true;
		if (done.wasLearned())
			tell(nameOf(creature) + " forgot " + done.forgotten().name() + " and learned " + done.move().name() + "!",
				Tone.GOOD);
		else
			tell(nameOf(creature) + " did not learn " + done.move().name(), Tone.INFO);

		return true;
	}

	/** @return how many of each healing item the player owns, with an entry for every item */
	private Map<ItemType, Integer> itemCounts()
	{
		Map<ItemType, Integer> counts = new EnumMap<>(ItemType.class);
		for (ItemType type : ItemType.values())
			counts.put(type, data.itemCount(type));

		return counts;
	}

	/**
	 * Rolls, after an XP drop, for each healing item the skill can turn up. Every item has its own roll, which is
	 * separate from the specialty jar's.
	 *
	 * @param skill the skill's enum name
	 * @param gained OSRS XP in the drop
	 */
	private void rollSkillItems(String skill, int gained)
	{
		for (ItemType type : ItemType.forSkill(skill))
		{
			if (random.nextDouble() < ItemRules.xpChance(gained))
				giveItems(type, 1, skillName(skill));
		}
	}

	/** Rolls, after a battle win, for each healing item a win can drop. */
	private void rollWinItems()
	{
		for (ItemType type : ItemType.values())
		{
			double chance = ItemRules.winChance(type);
			if (chance > 0 && random.nextDouble() < chance)
				giveItems(type, 1, "battle win");
		}

		rollWinHeld();
	}

	/**
	 * Adds healing items to the save and tells the player.
	 *
	 * @param type the item
	 * @param count how many
	 * @param source what the line names in brackets, such as {@code Herblore}
	 */
	private void giveItems(ItemType type, int count, String source)
	{
		data.addItems(type, count);
		dirty = true;
		String name = count == 1 ? type.label() : type.label() + "s";
		notices.accept(Notice.playerItem("+" + count + " " + name + " (" + source + ")", Tone.FIND, type));
	}

	/**
	 * Uses a healing item on a creature outside battle. Nothing is spent when the player has none, when the creature
	 * is not the player's, or when the item would do nothing.
	 *
	 * @param creature a team member or stored creature
	 * @param type the item
	 * @return true when an item was used up
	 */
	boolean useItem(Creature creature, ItemType type)
	{
		if (creature == null || type == null || !data.team.contains(creature) && !data.storage.contains(creature))
			return false;

		if (data.itemCount(type) <= 0)
		{
			tell("No " + type.label() + " left", Tone.BAD);
			return false;
		}

		if (type.cures())
		{
			tell("Nothing to cure", Tone.BAD);
			return false;
		}

		long now = clock.getAsLong();
		double health = creature.hpFractionAt(now);
		if (!ItemRules.appliesOutsideBattle(type, health, creature.fainted))
		{
			tell(refusal(creature, type), Tone.BAD);
			return false;
		}

		boolean wasFainted = creature.fainted;
		creature.fainted = false;
		creature.hpFraction = ItemRules.healthAfter(type, health);
		creature.hpStampMs = now;
		data.addItems(type, -1);
		dirty = true;
		if (wasFainted)
			tell(nameOf(creature) + " was revived to " + Math.round(creature.hpFraction * 100) + "% health",
				Tone.GOOD);
		else
			tell(nameOf(creature) + " is at " + Math.round(creature.hpFraction * 100) + "% health", Tone.GOOD);

		return true;
	}

	/**
	 * Revives a fainted creature for free. It needs the place to allow it, the same rule as changing the team (a
	 * city or team town, near a bank, or with the bank open), and no Elite run open. The creature comes back at
	 * {@link ReviveRules#BANK_TO} and rests from there. Nothing is spent.
	 *
	 * @param creature a team member or stored creature
	 * @return true when the creature was revived; otherwise the reason is told to the player
	 */
	boolean reviveAtBank(Creature creature)
	{
		if (creature == null || !data.team.contains(creature) && !data.storage.contains(creature))
			return false;

		if (!creature.fainted)
		{
			tell(nameOf(creature) + " has not fainted", Tone.BAD);
			return false;
		}

		if (eliteBusy())
			return false;

		if (!ReviveRules.mayReviveHere(inTeamArea(), bankNear, bankOpen))
		{
			tell(ReviveRules.placeRefusal(nameOf(creature)), Tone.BAD);
			return false;
		}

		creature.revive(ReviveRules.BANK_TO, clock.getAsLong());
		dirty = true;
		tell(nameOf(creature) + " was revived", Tone.GOOD);
		return true;
	}

	/**
	 * Revives the fainted creature a panel picked for free, if it is still where the panel listed it.
	 *
	 * @param pick the creature as the panel showed it
	 * @return true when the creature was revived
	 */
	boolean reviveAtBank(TradePick pick)
	{
		if (!stillThere(pick))
			return false;

		List<Creature> kept = pick.from() == Holding.TEAM ? data.team : data.storage;
		return reviveAtBank(kept.get(pick.index()));
	}

	/**
	 * Revives every fainted creature, in the team and in storage, when the player is somewhere that allows a free
	 * revive: a city or team town, near a bank, or with the bank open. Each comes back at
	 * {@link ReviveRules#BANK_TO}. It does nothing while an Elite run is open. Call it every tick when no battle is
	 * open; it is quiet when nothing has fainted.
	 *
	 * @return true when at least one creature was revived
	 */
	boolean reviveHere()
	{
		if (eliteOpen() || !ReviveRules.mayReviveHere(inTeamArea(), bankNear, bankOpen))
			return false;

		long now = clock.getAsLong();
		boolean any = false;
		for (List<Creature> kept : Arrays.asList(data.team, data.storage))
		{
			for (Creature creature : kept)
			{
				if (!creature.fainted)
					continue;

				creature.revive(ReviveRules.BANK_TO, now);
				tell(nameOf(creature) + " was revived", Tone.GOOD);
				any = true;
			}
		}

		dirty |= any;
		return any;
	}

	/**
	 * Stands one creature up when the player has been left with nothing: every creature they own, in the team and in
	 * storage, has fainted and the newest faint is {@link ReviveRules#RESCUE_MS} old. The first team creature, or the
	 * first stored one, comes back at {@link ReviveRules#RESCUE_TO}. It does nothing while an Elite run is open. The
	 * time is the wall clock, so a long logout counts.
	 *
	 * @return true when a creature was stood up
	 */
	boolean rescue()
	{
		if (eliteOpen())
			return false;

		long now = clock.getAsLong();
		Creature first = null;
		long latest = Long.MIN_VALUE;
		boolean alive = false;
		boolean any = false;
		for (List<Creature> kept : Arrays.asList(data.team, data.storage))
		{
			for (Creature creature : kept)
			{
				any = true;
				alive |= !creature.fainted;
				if (creature.fainted)
					latest = Math.max(latest, creature.hpStampMs);

				if (first == null)
					first = creature;
			}
		}

		if (!ReviveRules.rescueDue(now, latest, alive, any))
			return false;

		first.revive(ReviveRules.RESCUE_TO, now);
		dirty = true;
		tell("A passing healer got " + nameOf(first) + " back on its feet", Tone.GOOD);
		return true;
	}

	/**
	 * Words why an item cannot be used on a creature.
	 *
	 * @param creature the creature
	 * @param type the item
	 * @return the line to show
	 */
	private String refusal(Creature creature, ItemType type)
	{
		if (creature.fainted && !type.revives())
			return nameOf(creature) + " has fainted. Revive it first";

		if (type.revives())
			return nameOf(creature) + " does not need reviving";

		return nameOf(creature) + " is already at full health";
	}

	/**
	 * Tells the player something about themselves: a find, a reward, or something they cannot do.
	 *
	 * @param text the line
	 * @param tone its mood
	 */
	private void tell(String text, Tone tone)
	{
		notices.accept(Notice.player(text, tone));
	}

	/**
	 * Words a jar find: {@code Found a Bronze jar} or {@code Found 3 Bronze jars}, with an optional short source.
	 *
	 * @param jar the jar found
	 * @param count how many
	 * @param source what gave them, shown in brackets when it tells the player something, or null
	 * @return the line
	 */
	static String foundJars(JarType jar, int count, String source)
	{
		String what = count == 1 ? "a " + jar.label() + " jar" : count + " " + jar.label() + " jars";
		return "Found " + what + (source == null ? "" : " (" + source + ")");
	}

	/**
	 * Tells the player about a jar they found, with the jar's picture beside the line.
	 *
	 * @param text the line
	 * @param tone its mood
	 * @param jar the jar the line is about
	 */
	private void tell(String text, Tone tone, JarType jar)
	{
		notices.accept(Notice.player(text, tone, jar));
	}

	/**
	 * Tells the player something about a wild creature.
	 *
	 * @param entry the creature the line is about
	 * @param text the line
	 * @param tone its mood
	 */
	private void tell(WildEntry entry, String text, Tone tone)
	{
		notices.accept(Notice.creature(entry.wildId(), text, tone));
	}

	private static String skillName(String skill)
	{
		String lower = skill.toLowerCase(Locale.ROOT);
		return lower.substring(0, 1).toUpperCase(Locale.ROOT) + lower.substring(1);
	}

	/**
	 * Names a creature for the player's lines: its nickname when it has one, otherwise its species name.
	 *
	 * @param creature the creature
	 * @return the name to show
	 */
	private String nameOf(Creature creature)
	{
		return creature.nickname != null ? creature.nickname : speciesNameOf(creature);
	}

	/**
	 * Words the rating of a creature for the line that follows a catch or hatch.
	 *
	 * @param creature the creature
	 * @return the rating and temperament, such as {@code Strong (Brave)}, or an empty string for an average creature
	 */
	private static String ratingNote(Creature creature)
	{
		StatRolls rolls = creature.rolls();
		if (rolls.rating() == StatRolls.Rating.AVERAGE)
			return "";

		return rolls.rating().label() + " (" + rolls.temperament().label() + ")";
	}

	/**
	 * @param creature a creature the player owns
	 * @return its species name as written for the player, such as {@code Monkey Guard}; the saved key when the
	 *     species is no longer in the list
	 */
	String speciesNameOf(Creature creature)
	{
		Species found = species.find(creature.species);
		return found == null ? creature.species : found.name();
	}

	private String waitingText(Creature creature)
	{
		EvolutionCondition waiting = evolutions.waitingFor(creature.species, creature.level(), conditions);
		return waiting == null ? null : waiting.waitingText();
	}

	private static CreatureView withStats(CreatureView view, Species found, Creature creature)
	{
		Combatant fighter = new Combatant(found, creature.level(), 1.0, creature.rolls());
		return view.withStats(fighter.maxHp(), fighter.attack(), fighter.defence(), fighter.speed());
	}

	private List<CreatureView> views(List<Creature> creatures, long now)
	{
		List<CreatureView> views = new ArrayList<>(creatures.size());
		for (Creature creature : creatures)
		{
			Species found = species.find(creature.species);
			Rarity rarity = found == null ? Rarity.COMMON : found.rarity();
			CombatType type = found == null ? CombatType.CRUSH : found.style();
			CreatureView view = new CreatureView(speciesNameOf(creature), creature.level(),
				XpRules.progress(creature.xp), creature.hpFractionAt(now), rarity, type, creature.gilded,
				creature.nickname, creature.rolls(), found == null ? 0 : found.npcIdFor(creature.npcId),
				found == null ? Collections.emptyList() : MoveLearning.known(creature, found, moves),
				MoveLearning.pending(creature, moves), BondRules.hearts(creature.bond), waitingText(creature))
				.withSpecies(found)
				.withGender(creature.gender())
				.withCaught(creature.caughtAtMs)
				.withOrigin(creature.origin)
				.withHeld(HeldItem.named(creature.held))
				.withFainted(creature.fainted)
				.withLocked(creature.locked)
				.withDetails(examine.textFor(creature.species), found == null ? null : growsInto(found.key()))
				.withNextForm(found == null ? null : nextFormOf(found.key()));
			views.add(found == null ? view : withStats(view, found, creature));
		}

		return views;
	}

	private List<LogEntry.Stage> evolutionLine(Species entry)
	{
		LinkedList<Species> stages = new LinkedList<>();
		stages.add(entry);
		Set<String> visited = new HashSet<>();
		visited.add(entry.key());
		EvolutionTable.Step step = evolutions.previous(entry.key());
		while (step != null)
		{
			Species before = species.find(step.from());
			if (before == null || !visited.add(before.key()))
				break;

			stages.addFirst(before);
			step = evolutions.previous(before.key());
		}

		step = evolutions.next(entry.key());
		while (step != null)
		{
			Species after = species.find(step.to());
			if (after == null || !visited.add(after.key()))
				break;

			stages.addLast(after);
			step = evolutions.next(after.key());
		}

		if (stages.size() < 2)
			return Collections.emptyList();

		List<LogEntry.Stage> line = new ArrayList<>(stages.size());
		Set<String> inLine = new HashSet<>();
		for (Species stage : stages)
			inLine.add(stage.key());

		for (Species stage : stages)
			line.add(stageOf(stage, inLine));

		return line;
	}

	private boolean knownSpecies(Species stage)
	{
		Integer count = data.caught.get(stage.key());
		return data.seen.contains(stage.key()) || count != null && count > 0;
	}

	private LogEntry.Stage stageOf(Species stage, Set<String> inLine)
	{
		EvolutionTable.Step into = evolutions.previous(stage.key());
		if (into == null)
			return new LogEntry.Stage(stage.name(), knownSpecies(stage));

		List<LogEntry.Stage> others = new ArrayList<>();
		for (EvolutionTable.Step sibling : evolutions.steps(into.from()))
		{
			Species other = species.find(sibling.to());
			if (other != null && !inLine.contains(other.key()))
				others.add(new LogEntry.Stage(other.name(), knownSpecies(other), conditionOf(sibling),
					Collections.emptyList()));
		}

		return new LogEntry.Stage(stage.name(), knownSpecies(stage), conditionOf(into), others);
	}

	private static String conditionOf(EvolutionTable.Step step)
	{
		return step.when() == null ? null : step.when().phrase();
	}

	/** @return the research the Creature Log shows: only for a species the player has met and can still catch */
	private ResearchView shownResearch(Species entry)
	{
		boolean met = data.seen.contains(entry.key()) || data.caught.containsKey(entry.key());
		return met && !entry.questOnly() ? research(entry) : null;
	}

	private String foundLine(Species entry)
	{
		return FoundLine.of(entry, bossTable.isBoss(entry), locations.placesOf(entry.key()), skilling.sourceOf(entry),
			skilling.exclusive(entry));
	}

	private List<LogEntry> log()
	{
		if (log != null)
			return log;

		List<LogEntry> entries = new ArrayList<>(species.size());
		for (Species entry : species.all())
		{
			Integer count = data.caught.get(entry.key());
			if (entry.questOnly() && (count == null || count < 1))
				continue;

			entries.add(new LogEntry(entry.name(), entry.level(), entry.rarity(), entry.style(),
				count == null ? 0 : count, data.seen.contains(entry.key()), data.gilded.contains(entry.key()),
				entry.questOnly(), examine.textFor(entry.key()), evolutionLine(entry)).withFound(foundLine(entry))
				.withResearch(shownResearch(entry)));
		}

		log = Collections.unmodifiableList(entries);
		return log;
	}
}
