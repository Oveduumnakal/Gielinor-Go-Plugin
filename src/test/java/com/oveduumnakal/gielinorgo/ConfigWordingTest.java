/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;

import org.junit.Test;

import net.runelite.client.config.ConfigItem;

import static org.junit.Assert.assertEquals;

/**
 * The settings use the same words as the rest of the plugin: battles are Automatic or turn based, as in the intro,
 * and the window is not called by the name the code has for it.
 */
public class ConfigWordingTest
{
	@Test
	public void theBattleSettingIsNamedAfterTheIntrosChoiceAndKeepsItsKey()
	{
		String found = null;
		for (Method method : GielinorGoConfig.class.getMethods())
		{
			ConfigItem item = method.getAnnotation(ConfigItem.class);
			if (item != null && item.keyName().equals(GielinorGoConfig.CHOOSE_BATTLE_ACTIONS))
				found = item.name();
		}

		assertEquals("chooseBattleActions", GielinorGoConfig.CHOOSE_BATTLE_ACTIONS);
		assertEquals("Turn-based battles", found);
	}

	@Test
	public void noSettingSaysPaintedWindowOrTheOldSettingName()
	{
		List<String> outdated = new ArrayList<>();
		for (Method method : GielinorGoConfig.class.getMethods())
		{
			ConfigItem item = method.getAnnotation(ConfigItem.class);
			if (item == null)
				continue;

			String words = (item.name() + " " + item.description()).replace('\n', ' ').toLowerCase();
			if (words.contains("painted") || words.contains("battle actions"))
				outdated.add(method.getName());
		}

		assertEquals(new ArrayList<String>(), outdated);
	}
}
