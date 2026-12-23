/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import java.lang.reflect.Type;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonSerializationContext;
import com.google.gson.JsonSerializer;
import com.google.gson.annotations.JsonAdapter;

/**
 * What the player has done towards one species' research, apart from how many they have caught, which the Creature
 * Log already counts. Saved to the profile, so every field here is part of the persisted schema.
 *
 * <p>A field that is 0 or false is left out of the save, which there is one of these in for every species met. It
 * reads back as 0 or false.
 */
@JsonAdapter(ResearchRecord.Sparse.class)
final class ResearchRecord
{
	/** Writes only the fields that hold something. A field added to the record has to be added here too. */
	static final class Sparse implements JsonSerializer<ResearchRecord>
	{
		@Override
		public JsonElement serialize(ResearchRecord record, Type type, JsonSerializationContext context)
		{
			JsonObject json = new JsonObject();
			if (record.wins != 0)
				json.addProperty("wins", record.wins);

			flag(json, "move", record.move);
			flag(json, "night", record.night);
			flag(json, "cave", record.cave);
			flag(json, "evolved", record.evolved);
			flag(json, "paid", record.paid);
			return json;
		}

		private static void flag(JsonObject json, String name, boolean set)
		{
			if (set)
				json.addProperty(name, true);
		}
	}

	/** Wild battles won against the species, or with one of it for a boss. */
	int wins;

	/** Whether its signature move has been seen in a battle. */
	boolean move;

	/** Whether one was caught at night. */
	boolean night;

	/** Whether one was caught underground. */
	boolean cave;

	/** Whether one has evolved. */
	boolean evolved;

	/** Whether the reward for finishing the research has been paid. */
	boolean paid;
}
