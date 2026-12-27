package com.oveduumnakal.gielinorgo;

import java.util.Arrays;
import java.util.List;
import java.util.Random;

import com.google.gson.Gson;

/** A game with the plugin's own data in it and a made-up player who is a few weeks in. */
final class PageGame
{
	static final Gson GSON = new Gson();
	private static final long DAY = 86_400_000L;
	private static final String[] STORED = {"Goblin", "Cow", "Chicken", "Skeleton", "Zombie", "Guard", "Hill Giant",
		"Moss giant", "Scorpion", "Imp", "Unicorn", "Black Knight", "Giant rat", "Man", "Wolf", "Black bear", "Dwarf",
		"Ghost", "White Knight", "Rock Crab", "Sand Crab", "Seagull", "Monk", "Mugger", "Highwayman", "Druid",
		"Crocodile", "Jogre", "Yak", "Fox", "Ankou", "Bloodveld", "Banshee", "Cave crawler", "Cockatrice", "Pirate"};

	final SpeciesTable species = DataFiles.read(SpeciesTable.RESOURCE, "species", r -> SpeciesTable.load(GSON, r),
		() -> null);
	final GoGame game;
	private final long now = System.currentTimeMillis();

	PageGame()
	{
		SpeciesTable all = species;
		game = new GoGame(all,
			DataFiles.read(EvolutionTable.RESOURCE, "evolutions", r -> EvolutionTable.load(GSON, r, all),
				EvolutionTable::empty),
			DataFiles.read(ChampionTable.RESOURCE, "champions", r -> ChampionTable.load(GSON, r, all),
				ChampionTable::empty),
			new Random(5), () -> now, notice ->
			{
			});
		game.milestones(DataFiles.read(Family.RESOURCE, "families",
			r -> new Milestones(all, Family.load(GSON, r)), () -> null));
		game.bosses(DataFiles.read(BossTable.RESOURCE, "bosses", r -> BossTable.load(GSON, r, all), BossTable::empty));
		game.teamTowns(DataFiles.read(TeamTowns.RESOURCE, "towns", r -> TeamTowns.load(GSON, r), TeamTowns::empty));
		game.areaNames(DataFiles.read(AreaNames.RESOURCE, "areas", r -> AreaNames.load(GSON, r), AreaNames::empty));
		game.leagues(DataFiles.read(LeagueTable.RESOURCE, "leagues", r -> LeagueTable.load(GSON, r, all),
			LeagueTable::empty));
		game.rival(DataFiles.read(RivalTable.RESOURCE, "rival", r -> RivalTable.load(GSON, r, all),
			RivalTable::empty));
		game.rematches(DataFiles.read(RematchTable.RESOURCE, "rematches", r -> RematchTable.load(GSON, r, all),
			RematchTable::empty));
		game.moves(DataFiles.read(MoveTable.RESOURCE, "moves", r -> MoveTable.load(GSON, r), MoveTable::empty));
		game.examine(DataFiles.read(ExamineTable.RESOURCE, "examine", r -> ExamineTable.load(GSON, r),
			ExamineTable::empty));
		SkillingTable skilling = DataFiles.read(SkillingTable.RESOURCE, "skilling",
			r -> SkillingTable.load(GSON, r, all, animations()), SkillingTable::empty);
		game.whereFound(DataFiles.read(LocationTable.RESOURCE, "locations", r -> LocationTable.load(GSON, r),
			LocationTable::empty), skilling);
		SpawnCalendar calendar = new SpawnCalendar(all);
		game.today(() -> calendar.today(true, SpawnClock.system()));
		game.setBankNear(true);
	}

	/** @return which animation each creature plays */
	static AnimationTable animations()
	{
		return DataFiles.read(AnimationTable.RESOURCE, "animations", r -> AnimationTable.load(GSON, r),
			AnimationTable::empty);
	}

	private Creature creature(String name, int level, double hp, String nickname, HeldItem held)
	{
		Creature c = new Creature(species.find(name).key(), level, now - DAY * (level % 9 + 1));
		c.xp += (XpRules.xpForLevel(level + 1) - XpRules.xpForLevel(level)) * (level * 7 % 10) / 10;
		c.hpFraction = hp;
		c.hpStampMs = now;
		c.fainted = hp <= 0;
		c.nickname = nickname;
		c.origin = "Lumbridge";
		c.bond = level * 40;
		c.held = held == null ? null : held.name();
		Random random = new Random(name.hashCode() + level);
		Temperament[] kinds = Temperament.values();
		c.setRolls(new StatRolls(random.nextInt(11) - 5, random.nextInt(11) - 5, random.nextInt(11) - 5,
			random.nextInt(11) - 5, kinds[random.nextInt(kinds.length)]));
		c.gender = SpeciesGender.roll(c.species, random);
		return c;
	}

	/** @return what the window shows somebody who has not begun yet */
	static PanelState newPlayer()
	{
		PageGame fresh = new PageGame();
		fresh.game.load(SaveData.fresh());
		return fresh.game.snapshot();
	}

	/** @return what the window shows that player */
	PanelState state()
	{
		SaveData save = SaveData.fresh();
		save.introDone = true;
		save.team.add(creature("Green dragon", 34, 1, "Ember", HeldItem.WHETSTONE));
		save.team.add(creature("Lesser demon", 28, 0.82, null, null));
		save.team.add(creature("Skeleton", 41, 0.35, "Rattle", HeldItem.REDBERRIES));
		save.team.add(creature("Dark wizard", 26, 1, null, HeldItem.RUNE_POUCH));
		save.team.add(creature("Unicorn", 22, 0.6, null, null));
		save.team.add(creature("Hobgoblin", 25, 0, null, null));
		for (int i = 0; i < STORED.length; i++)
		{
			Creature c = creature(STORED[i], 3 + i * 5 % 37, 1, i % 11 == 3 ? "Bones" : null, null);
			c.gilded = i == 6;
			save.storage.add(c);
		}

		int[] jars = {31, 14, 6, 1, 3, 0, 2, 0, 4, 2, 0, 5, 1, 0, 3, 2, 0};
		for (JarType jar : JarType.values())
			save.jars.put(jar.name(), jars[jar.ordinal()]);

		int[] items = {8, 3, 2, 1};
		for (ItemType item : ItemType.values())
			save.items.put(item.name(), items[item.ordinal()]);

		for (HeldItem item : HeldItem.values())
			save.heldItems.put(item.name(), (item.ordinal() * 5 + 1) % 4);

		save.trainerXp = XpRules.xpForLevel(21) + 900;
		save.battlesWon = 63;
		save.stepProgress = 141;
		List<Species> all = species.all();
		for (int i = 0; i < 600; i++)
		{
			if (i % 13 == 0)
				save.caught.put(all.get(i).key(), 1 + i % 4);

			if (i % 7 == 0 || i % 13 == 0)
				save.seen.add(all.get(i).key());
		}

		for (List<Creature> owned : Arrays.asList(save.team, save.storage))
		{
			for (Creature c : owned)
			{
				save.caught.merge(c.species, 1, Integer::sum);
				save.seen.add(c.species);
			}
		}

		Egg rare = new Egg(Rarity.RARE);
		rare.tilesLeft = 838;
		rare.pinned = true;
		Egg uncommon = new Egg(Rarity.UNCOMMON);
		uncommon.tilesLeft = 1118;
		Egg boss = new Egg(species.find("Vorkath"));
		boss.tilesLeft = 2878;
		save.eggs.addAll(Arrays.asList(rare, uncommon, boss));
		save.sigils.addAll(Arrays.asList("lumbridge", "draynor-village", "al-kharid", "varrock"));
		save.tasks.streak = 17;
		save.chainSpecies = "goblin";
		save.chainCount = 12;
		game.load(save);
		game.takeDirty();
		return game.snapshot();
	}
}
