/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import com.google.gson.Gson;
import com.google.gson.JsonParseException;

import net.runelite.client.config.ConfigManager;

/**
 * Loads and saves one account's progress as a value in the RuneLite profile, so it follows the account across
 * computers the same way other per-account plugin data does. The value is JSON, compressed by {@link SaveCodec}.
 */
final class GoPersistence
{
	/** Config key the save is stored under. */
	static final String KEY_SAVE = "save";

	/** Config key a save that could not be read is copied to, so it is not lost when a fresh save replaces it. */
	static final String KEY_UNREADABLE = "saveUnreadable";

	/** Config key the save is copied to just before a reset, as a safety net. There is no way to restore it. */
	static final String KEY_BEFORE_RESET = "saveBeforeReset";

	/** Where the save is kept. A seam, so tests can use a plain map instead of a live {@link ConfigManager}. */
	interface Store
	{
		/**
		 * Reads a value for the current account.
		 *
		 * @param key the config key
		 * @return the stored text, or null when nothing is stored
		 */
		String get(String key);

		/**
		 * Writes a value for the current account.
		 *
		 * @param key the config key
		 * @param value the text to store
		 */
		void set(String key, String value);

		/**
		 * Writes a value for a named account, whichever account is current now. A store that has only one account
		 * writes to it.
		 *
		 * @param profileKey the config key of the account's profile
		 * @param key the config key
		 * @param value the text to store
		 */
		default void setIn(String profileKey, String key, String value)
		{
			set(key, value);
		}
	}

	private final Store store;
	private final Gson gson;

	GoPersistence(ConfigManager configManager, Gson gson)
	{
		this(backedBy(configManager), gson);
	}

	GoPersistence(Store store, Gson gson)
	{
		this.store = store;
		this.gson = gson;
	}

	/**
	 * Adapts a live config manager to the {@link Store} seam.
	 *
	 * @param configManager the RuneLite config manager
	 * @return a store that reads and writes the current account's profile
	 */
	static Store backedBy(ConfigManager configManager)
	{
		return new Store()
		{
			@Override
			public String get(String key)
			{
				return configManager.getRSProfileConfiguration(GielinorGoConfig.GROUP, key);
			}

			@Override
			public void set(String key, String value)
			{
				configManager.setRSProfileConfiguration(GielinorGoConfig.GROUP, key, value);
			}

			@Override
			public void setIn(String profileKey, String key, String value)
			{
				configManager.setConfiguration(GielinorGoConfig.GROUP, profileKey, key, value);
			}
		};
	}

	/**
	 * Loads the current account's save.
	 *
	 * @return the save, or a fresh one when nothing is stored or the stored value cannot be read
	 */
	SaveData load()
	{
		String stored = store.get(KEY_SAVE);
		if (stored == null || stored.trim().isEmpty())
			return SaveData.fresh();

		try
		{
			SaveData data = gson.fromJson(SaveCodec.unpack(stored), SaveData.class);
			if (data != null)
				return data.sanitized();
		}
		catch (JsonParseException e)
		{
			// Handled below: the unreadable save is set aside and a fresh one starts.
		}

		store.set(KEY_UNREADABLE, stored);
		return SaveData.fresh();
	}

	/**
	 * Copies the stored save to {@link #KEY_BEFORE_RESET}, replacing any earlier copy. The save itself is not touched.
	 * Nothing is copied when no save is stored.
	 */
	void backUp()
	{
		String json = store.get(KEY_SAVE);
		if (json == null || json.trim().isEmpty())
			return;

		store.set(KEY_BEFORE_RESET, json);
	}

	/**
	 * Saves progress for the current account.
	 *
	 * @param data the save to write
	 */
	void save(SaveData data)
	{
		store.set(KEY_SAVE, SaveCodec.pack(gson.toJson(data)));
	}

	/**
	 * Saves progress for a named account, which may no longer be the current one: the save made as the account
	 * changes must land in the account that is being left.
	 *
	 * @param data the save to write
	 * @param profileKey the config key of the account's profile, or null for the current account
	 */
	void save(SaveData data, String profileKey)
	{
		if (profileKey == null)
			save(data);
		else
			store.setIn(profileKey, KEY_SAVE, SaveCodec.pack(gson.toJson(data)));
	}
}
