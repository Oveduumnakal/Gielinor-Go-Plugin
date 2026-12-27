/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import net.runelite.client.config.ConfigManager;

/**
 * Carries a look saved with the settings that came before the Theme and Animation lists over to them, once: the old
 * settings are removed as they are read, so what is picked later is never overwritten. A settings profile that was not
 * in use then still holds the old ones, so this runs again when the profile changes.
 */
final class OldLookSettings
{
	/** The key of the setting that switched glass on and off. */
	static final String GLASS_LOOK = "glassLook";

	/** The key of the setting that picked the glass's metal. */
	static final String GLASS_BORDER = "glassBorder";

	/** The key of the setting that switched the build-up from shards on and off. */
	static final String SHARD_LOOK = "shardLook";

	/** The key of the setting that picked the animation, before each theme had its own (#812). */
	static final String ANIMATION = "animation";

	private OldLookSettings()
	{
	}

	/**
	 * Writes the theme the old settings stand for and removes them, and those of the animation, which comes with the
	 * theme. Does nothing when there are none.
	 *
	 * @param configManager the settings
	 */
	static void carryOver(ConfigManager configManager)
	{
		carryTheme(configManager);
		for (String gone : new String[] {SHARD_LOOK, ANIMATION})
		{
			if (configManager.getConfiguration(GielinorGoConfig.GROUP, gone) != null)
				configManager.unsetConfiguration(GielinorGoConfig.GROUP, gone);
		}
	}

	private static void carryTheme(ConfigManager configManager)
	{
		String glass = configManager.getConfiguration(GielinorGoConfig.GROUP, GLASS_LOOK);
		String border = configManager.getConfiguration(GielinorGoConfig.GROUP, GLASS_BORDER);
		if (glass == null && border == null)
			return;

		configManager.setConfiguration(GielinorGoConfig.GROUP, GielinorGoConfig.THEME,
			WindowLook.ofOldSettings(glass, border));
		configManager.unsetConfiguration(GielinorGoConfig.GROUP, GLASS_LOOK);
		configManager.unsetConfiguration(GielinorGoConfig.GROUP, GLASS_BORDER);
	}
}
