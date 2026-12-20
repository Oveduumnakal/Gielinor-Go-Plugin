/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Keeps the look a player already chose when the build-up looks arrived. The new default is steel glass that builds
 * up, but a setting that was never written reads its default: a player who chose a look before (in the intro or the
 * settings) must keep it, so their unwritten settings are written with the values they saw. A player who never chose
 * gets the new default. Runs once: afterwards the Build-up look setting is written. Holds no RuneLite types.
 */
final class LookRollout
{
	private LookRollout()
	{
	}

	/**
	 * Gives the settings to write so a look chosen before stays as it was.
	 *
	 * @param glass the stored Glass look setting, or null when it was never written
	 * @param border the stored Glass border setting, or null when it was never written
	 * @param buildUp the stored Build-up look setting, or null when it was never written
	 * @return the keys and values to write, in order; empty when the player never chose a look or this already ran
	 */
	static Map<String, Object> writes(String glass, String border, String buildUp)
	{
		Map<String, Object> out = new LinkedHashMap<>();
		if (buildUp != null || glass == null && border == null)
			return out;

		if (border == null)
			out.put(GielinorGoConfig.GLASS_BORDER, GlassBorder.BRONZE);

		out.put(GielinorGoConfig.WINDOW_BUILD_UP, false);
		return out;
	}
}
