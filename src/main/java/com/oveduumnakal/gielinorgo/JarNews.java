/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import java.util.List;

/**
 * One thing the dot on the jar stands for: what to say about it, and the page of the window where it is. Immutable.
 * Holds no RuneLite types.
 */
final class JarNews
{
	private final WindowTab tab;
	private final String text;

	/**
	 * Creates the item.
	 *
	 * @param tab the page it is on
	 * @param text what to say about it
	 */
	JarNews(WindowTab tab, String text)
	{
		this.tab = tab;
		this.text = text;
	}

	/** @return the page it is on */
	WindowTab tab()
	{
		return tab;
	}

	/** @return what to say about it */
	String text()
	{
		return text;
	}

	/**
	 * Words the tip over the jar: a line for each item, then the page a click opens, which is the first item's.
	 *
	 * @param news what is waiting, the most pressing first
	 * @return the tip, or an empty text when nothing is waiting
	 */
	static String tip(List<JarNews> news)
	{
		if (news.isEmpty())
			return "";

		StringBuilder tip = new StringBuilder();
		for (JarNews item : news)
			tip.append(item.text).append('\n');

		return tip
			.append("Click to open ")
			.append(news.get(0).tab.label())
			.toString();
	}
}
