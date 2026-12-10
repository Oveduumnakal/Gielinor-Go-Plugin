/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.junit.Test;

import net.runelite.client.config.ConfigItem;
import net.runelite.client.config.ConfigSection;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

/**
 * Checks that the settings stay grouped: every setting a player can see sits in a section that exists, hidden ones
 * sit in none, and no two settings of one section share a place.
 */
public class ConfigSectionTest
{
	private static Set<String> sectionKeys() throws IllegalAccessException
	{
		Set<String> keys = new HashSet<>();
		for (Field field : GielinorGoConfig.class.getFields())
		{
			if (field.getAnnotation(ConfigSection.class) != null)
				keys.add((String) field.get(null));
		}

		return keys;
	}

	@Test
	public void everyVisibleSettingIsInAKnownSection() throws IllegalAccessException
	{
		Set<String> sections = sectionKeys();
		List<String> wrong = new ArrayList<>();
		for (Method method : GielinorGoConfig.class.getMethods())
		{
			ConfigItem item = method.getAnnotation(ConfigItem.class);
			if (item == null)
				continue;

			boolean placed = sections.contains(item.section());
			if (item.hidden() == placed)
				wrong.add(item.keyName() + " in '" + item.section() + "'");
		}

		assertEquals(new ArrayList<String>(), wrong);
	}

	@Test
	public void noTwoSettingsOfASectionShareAPosition()
	{
		Set<String> seen = new HashSet<>();
		List<String> clashes = new ArrayList<>();
		for (Method method : GielinorGoConfig.class.getMethods())
		{
			ConfigItem item = method.getAnnotation(ConfigItem.class);
			if (item != null && !item.hidden() && !seen.add(item.section() + "/" + item.position()))
				clashes.add(item.keyName());
		}

		assertEquals(new ArrayList<String>(), clashes);
	}

	@Test
	public void thereAreEightSections() throws IllegalAccessException
	{
		assertEquals(8, sectionKeys().size());
		assertTrue(sectionKeys().contains(GielinorGoConfig.SECTION_HOTKEYS));
	}
}
