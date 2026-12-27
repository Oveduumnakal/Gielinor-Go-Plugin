/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

/**
 * Keeps the shapes of the creatures shown last, and says which one to take again when it is asked for after it had to
 * go. All of them together would be tens of megabytes. Any thread may use it. Holds no RuneLite types.
 */
final class ShapeShelf
{
	/** How many shapes are kept: a team and a page of others. */
	static final int KEPT = 40;

	private final Map<String, PortraitPainter.Mesh> shapes = new LinkedHashMap<>(16, 0.75f, true);
	private final Set<String> missed = new HashSet<>();

	/**
	 * Keeps a shape, and lets the one go that was not asked for longest when there are too many.
	 *
	 * @param key whose it is
	 * @param shape the shape
	 */
	synchronized void put(String key, PortraitPainter.Mesh shape)
	{
		missed.remove(key);
		shapes.put(key, shape);
		if (shapes.size() <= KEPT)
			return;

		Iterator<String> oldest = shapes.keySet()
			.iterator();
		oldest.next();
		oldest.remove();
	}

	/**
	 * @param key whose shape is wanted
	 * @return the shape, or null when it is not here
	 */
	synchronized PortraitPainter.Mesh get(String key)
	{
		return shapes.get(key);
	}

	/**
	 * Tells whether a shape that is not here has to be asked for, which it does once until it is answered.
	 *
	 * @param key whose shape is wanted
	 * @return true the first time
	 */
	synchronized boolean miss(String key)
	{
		return !shapes.containsKey(key) && missed.add(key);
	}

	/**
	 * Says that a shape could not be taken this time, so that it is asked for again.
	 *
	 * @param key whose it is
	 */
	synchronized void unanswered(String key)
	{
		missed.remove(key);
	}

	/** @return how many shapes are kept */
	synchronized int size()
	{
		return shapes.size();
	}

	/** Lets everything go. */
	synchronized void clear()
	{
		shapes.clear();
		missed.clear();
	}
}
