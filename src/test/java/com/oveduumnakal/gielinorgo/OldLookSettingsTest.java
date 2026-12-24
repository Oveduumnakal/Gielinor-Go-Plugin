/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import org.junit.Test;

import net.runelite.client.config.ConfigManager;

import static org.junit.Assert.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Checks that a look saved before the Theme list keeps its place in it, and is carried over only once (#794). */
public class OldLookSettingsTest
{
	private static final String GROUP = GielinorGoConfig.GROUP;

	private static ConfigManager saved(String glass, String border)
	{
		ConfigManager settings = mock(ConfigManager.class);
		when(settings.getConfiguration(GROUP, OldLookSettings.GLASS_LOOK)).thenReturn(glass);
		when(settings.getConfiguration(GROUP, OldLookSettings.GLASS_BORDER)).thenReturn(border);
		return settings;
	}

	@Test
	public void bronzeGlassBecomesFieldJournalAndEveryOtherLookStays()
	{
		assertEquals(WindowLook.FIELD_JOURNAL, WindowLook.ofOldSettings("true", "BRONZE"));
		assertEquals(WindowLook.FIELD_JOURNAL, WindowLook.ofOldSettings(null, "BRONZE"));
		assertEquals(WindowLook.GLASS_SILVER, WindowLook.ofOldSettings("true", "STEEL_BLUE"));
		assertEquals(WindowLook.GLASS_SILVER, WindowLook.ofOldSettings("true", null));
		assertEquals(WindowLook.RUNELITE_DARK, WindowLook.ofOldSettings("false", "BRONZE"));
		assertEquals(WindowLook.RUNELITE_DARK, WindowLook.ofOldSettings("false", "STEEL_BLUE"));
	}

	@Test
	public void theOldSettingsAreWrittenAsAThemeAndRemoved()
	{
		ConfigManager settings = saved("true", "BRONZE");

		OldLookSettings.carryOver(settings);

		verify(settings).setConfiguration(GROUP, GielinorGoConfig.THEME, WindowLook.FIELD_JOURNAL);
		verify(settings).unsetConfiguration(GROUP, OldLookSettings.GLASS_LOOK);
		verify(settings).unsetConfiguration(GROUP, OldLookSettings.GLASS_BORDER);
	}

	@Test
	public void theShardLookBecomesAnAnimationWhicheverWayItWasSet()
	{
		for (String shard : new String[] {"true", "false"})
		{
			ConfigManager settings = saved(null, null);
			when(settings.getConfiguration(GROUP, OldLookSettings.SHARD_LOOK)).thenReturn(shard);

			OldLookSettings.carryOver(settings);

			WindowAnimation kept = "true".equals(shard) ? WindowAnimation.SHARD : WindowAnimation.SMOOTH;
			verify(settings).setConfiguration(GROUP, GielinorGoConfig.ANIMATION, kept);
			verify(settings).unsetConfiguration(GROUP, OldLookSettings.SHARD_LOOK);
			verify(settings, never()).setConfiguration(anyString(), anyString(), any(WindowLook.class));
		}
	}

	@Test
	public void aThemeAlreadyPickedIsLeftAlone()
	{
		ConfigManager settings = saved(null, null);

		OldLookSettings.carryOver(settings);

		verify(settings, never()).setConfiguration(anyString(), anyString(), any(WindowLook.class));
		verify(settings, never()).setConfiguration(anyString(), anyString(), any(WindowAnimation.class));
		verify(settings, never()).unsetConfiguration(anyString(), anyString());
	}
}
