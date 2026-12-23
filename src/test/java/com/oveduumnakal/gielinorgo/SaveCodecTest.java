/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.Random;

import com.google.gson.Gson;
import com.google.gson.JsonParseException;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

/** The stored form of the save: compressed, still reading plain saves, and short enough for RuneLite. */
public class SaveCodecTest
{
	/** Most characters RuneLite's published server code takes for one setting. */
	private static final int LIMIT = 262_144;

	private final Gson gson = new Gson();

	/** A {@link GoPersistence.Store} backed by a plain map. */
	private static final class MapStore implements GoPersistence.Store
	{
		private final Map<String, String> values = new HashMap<>();

		@Override
		public String get(String key)
		{
			return values.get(key);
		}

		@Override
		public void set(String key, String value)
		{
			values.put(key, value);
		}
	}

	@Test
	public void packedTextReadsBack()
	{
		String json = "{\"trainerXp\":777,\"note\":\"caf\u00e9\"}";

		String stored = SaveCodec.pack(json);

		assertTrue(stored.startsWith(SaveCodec.PREFIX));
		assertEquals(json, SaveCodec.unpack(stored));
	}

	@Test
	public void theSameSaveIsStoredTheSameWay()
	{
		assertEquals(SaveCodec.pack("{\"trainerXp\":1}"), SaveCodec.pack("{\"trainerXp\":1}"));
	}

	@Test
	public void aPlainSaveStillLoads()
	{
		MapStore store = new MapStore();
		store.set(GoPersistence.KEY_SAVE, "{\"version\":1,\"trainerXp\":777}");

		assertEquals(777, new GoPersistence(store, gson).load().trainerXp);
	}

	@Test(expected = JsonParseException.class)
	public void cutShortTextIsRefused()
	{
		String stored = SaveCodec.pack("{\"trainerXp\":777}");

		SaveCodec.unpack(stored.substring(0, stored.length() / 2));
	}

	@Test
	public void aDamagedSaveIsSetAside()
	{
		MapStore store = new MapStore();
		store.set(GoPersistence.KEY_SAVE, SaveCodec.PREFIX + "not base64!");

		SaveData loaded = new GoPersistence(store, gson).load();

		assertEquals(0, loaded.trainerXp);
		assertEquals(SaveCodec.PREFIX + "not base64!", store.get(GoPersistence.KEY_UNREADABLE));
	}

	@Test
	public void aCompletedSaveFitsInOneSetting() throws Exception
	{
		SpeciesTable species;
		try (Reader reader = new InputStreamReader(SpeciesTable.class.getResourceAsStream(SpeciesTable.RESOURCE),
			StandardCharsets.UTF_8))
		{
			species = SpeciesTable.load(gson, reader);
		}

		MoveTable moves;
		try (Reader reader = new InputStreamReader(MoveTable.class.getResourceAsStream(MoveTable.RESOURCE),
			StandardCharsets.UTF_8))
		{
			moves = MoveTable.load(gson, reader);
		}

		MapStore store = new MapStore();
		GoPersistence persistence = new GoPersistence(store, gson);
		persistence.save(completed(species, moves));
		String stored = store.get(GoPersistence.KEY_SAVE);

		assertTrue("plain it is over the limit", SaveCodec.unpack(stored).length() > LIMIT);
		assertTrue("stored it has room to spare: " + stored.length(), stored.length() < LIMIT / 2);
		assertEquals(SaveData.STORAGE_SIZE, persistence.load().storage.size());
	}

	/** A save with full Storage and every species caught, gilded and researched, filled with varied values. */
	private static SaveData completed(SpeciesTable species, MoveTable moves)
	{
		Random random = new Random(7);
		SaveData data = SaveData.fresh();
		Species[] all = species.all().toArray(new Species[0]);
		for (int i = 0; i < SaveData.TEAM_SIZE + SaveData.STORAGE_SIZE; i++)
		{
			Species kind = all[random.nextInt(all.length)];
			Creature creature = new Creature(kind.key(), random.nextInt(13_000_000),
				1_700_000_000_000L + random.nextInt(Integer.MAX_VALUE));
			MoveLearning.start(creature, kind, moves);
			creature.origin = "Caught in " + all[random.nextInt(all.length)].key();
			creature.nickname = Long.toString(random.nextLong() >>> 1, 36).substring(0, 8);
			creature.held = HeldItem.MAUL_WEIGHT.name();
			creature.hpFraction = random.nextDouble();
			creature.hpStampMs = creature.caughtAtMs + random.nextInt(1_000_000);
			creature.temperament = "BRAVE";
			creature.gender = Gender.FEMALE;
			creature.rollHp = random.nextInt(21) - 10;
			creature.rollDefence = random.nextInt(21) - 10;
			creature.rollSpeed = random.nextInt(21) - 10;
			creature.bond = random.nextInt(255);
			creature.npcId = random.nextInt(15_000);
			creature.rollAttack = random.nextInt(21) - 10;
			(i < SaveData.TEAM_SIZE ? data.team : data.storage).add(creature);
		}

		for (Species kind : all)
		{
			data.caught.put(kind.key(), 1 + random.nextInt(99));
			data.seen.add(kind.key());
			data.gilded.add(kind.key());
			ResearchRecord record = new ResearchRecord();
			record.wins = 10 + random.nextInt(90);
			record.move = true;
			record.night = true;
			record.cave = true;
			record.evolved = true;
			record.paid = true;
			data.research.put(kind.key(), record);
		}

		return data;
	}
}
