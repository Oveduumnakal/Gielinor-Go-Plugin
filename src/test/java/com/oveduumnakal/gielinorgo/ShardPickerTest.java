/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import java.util.EnumMap;
import java.util.Map;
import java.util.Random;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;

/** Checks that the patterns come at random, all of them, and never the same one twice in a row. */
public class ShardPickerTest
{
	@Test
	public void theSamePatternNeverComesTwiceInARowAndAllComeAboutEquallyOften()
	{
		ShardPicker picker = new ShardPicker(new Random(800));
		Map<ShardPattern, Integer> seen = new EnumMap<>(ShardPattern.class);
		ShardPattern last = null;
		int rounds = 5_000;
		for (int i = 0; i < rounds; i++)
		{
			ShardPattern next = picker.next();
			assertNotEquals(last, next);
			seen.merge(next, 1, Integer::sum);
			last = next;
		}

		assertEquals(ShardPattern.values().length, seen.size());
		for (Map.Entry<ShardPattern, Integer> each : seen.entrySet())
			assertEquals(each.getKey().name(), 0.2, each.getValue() / (double) rounds, 0.03);
	}

	@Test
	public void onePatternCanBeHeldForPicturesToCompare()
	{
		ShardPicker picker = new ShardPicker();
		picker.only(ShardPattern.RHOMBILLE);
		assertEquals(ShardPattern.RHOMBILLE, picker.next());
		assertEquals(ShardPattern.RHOMBILLE, picker.next());
	}

	@Test
	public void theFirstPatternCanBeAny()
	{
		Map<ShardPattern, Integer> seen = new EnumMap<>(ShardPattern.class);
		for (int seed = 0; seed < 200; seed++)
			seen.merge(new ShardPicker(new Random(seed)).next(), 1, Integer::sum);

		assertEquals(ShardPattern.values().length, seen.size());
	}
}
