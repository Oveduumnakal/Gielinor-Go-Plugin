/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import java.awt.Dimension;
import java.awt.Rectangle;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/** Checks that the jar says what its dot stands for, clear of its bubbles (issue 550). */
public class JarNewsTest
{
	private static WindowSnapshot snapshot(List<EggView> eggs, TaskView tasks)
	{
		PanelState state = new PanelState(1, 0.0, 0, new EnumMap<>(JarType.class), JarType.BRONZE, 0,
			Collections.emptyList(), Collections.emptyList(), Collections.emptyList(), 0, 0, eggs,
			Collections.emptyList(), TodayView.NONE, tasks);
		return WindowSnapshot.of(1, state, false);
	}

	@Test
	public void aFinishedTaskAndAReadyEggAreBothNamedAndTheTaskIsOpened()
	{
		TaskView done = new TaskView(List.of(new TaskView.Row("Catch 3", 3, 3, true, "2 Iron jars", false)), 1, 3, 0L,
			0L);

		List<JarNews> news = snapshot(Collections.singletonList(new EggView(Rarity.COMMON, 0, 100)), done).news(0);

		assertEquals(2, news.size());
		assertEquals(WindowTab.TASKS, news.get(0).tab());
		assertEquals(WindowTab.BAG, news.get(1).tab());
		assertEquals("You finished a task\nAn egg is ready, waiting for room\nClick to open Tasks", JarNews.tip(news));
	}

	@Test
	public void nothingWaitingSaysNothing()
	{
		List<JarNews> news = snapshot(Collections.emptyList(), TaskView.NONE).news(0);

		assertTrue(news.isEmpty());
		assertEquals("", JarNews.tip(news));
		assertTrue(WindowSnapshot.EMPTY.news(0).isEmpty());
	}

	@Test
	public void theTipStaysClearOfTheJarAndItsBubbles()
	{
		Rectangle view = new Rectangle(0, 0, 765, 503);
		Dimension size = new Dimension(200, 40);
		int[][] corners = {{0, 0}, {721, 0}, {0, 459}, {721, 459}, {300, 200}};
		for (int[] corner : corners)
		{
			Rectangle jar = new Rectangle(corner[0], corner[1], WindowToggle.SIZE, WindowToggle.SIZE);
			Rectangle area = QuickNav.area(jar, view);

			Rectangle tip = Tooltip.beside(size, area, view, 6);

			assertTrue(area.contains(jar));
			assertFalse(tip.intersects(area));
			assertTrue(view.contains(tip));
		}
	}
}
