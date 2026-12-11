/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import java.awt.image.BufferedImage;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;
import java.util.function.LongSupplier;

/**
 * What the painted window knows of creature pictures. Painting asks for a picture every frame and must never wait, so
 * this holds the pictures that have arrived and asks the {@link PortraitSource} once for each that has not; the source
 * calls back whenever the picture is ready, on whatever thread it likes, and the next frame draws it. A picture that
 * arrives late fades in over {@link WindowTimes#PORTRAIT_FADE}; one that was already drawn is there at once, without a
 * fade. Species without a model never get a picture, so the window draws its backdrop alone. Holds no RuneLite types.
 */
final class PortraitCache
{
	private final PortraitSource source;
	private final LongSupplier clock;
	private final Map<String, BufferedImage> images = new ConcurrentHashMap<>();
	private final Map<String, Long> arrived = new ConcurrentHashMap<>();
	private final Set<String> asked = ConcurrentHashMap.newKeySet();
	private final Set<String> askedAhead = ConcurrentHashMap.newKeySet();
	private volatile Thread requester;

	/**
	 * Creates the cache.
	 *
	 * @param source where pictures come from
	 * @param clock the time in milliseconds, to time the fade
	 */
	PortraitCache(PortraitSource source, LongSupplier clock)
	{
		this.source = source;
		this.clock = clock;
	}

	/**
	 * Gives the picture of a creature, asking for it the first time.
	 *
	 * @param species the species name
	 * @param npcId the NPC id the creature looks like, or 0
	 * @return the picture, or null while it has not arrived
	 */
	BufferedImage image(String species, int npcId)
	{
		String key = PortraitSource.cacheKey(species, npcId);
		BufferedImage have = images.get(key);
		if (have != null)
			return have;

		if (asked.add(key))
			ask(key, onReady -> source.request(species, npcId, onReady));

		return images.get(key);
	}

	/**
	 * Asks for the picture of every creature of the team now, so each is drawn before anything shows it. The source
	 * draws one a game tick, which a pop-up that asked only when it opened would have to wait through.
	 *
	 * @param team the team
	 */
	void prepare(List<CreatureView> team)
	{
		for (CreatureView creature : team)
			image(creature.name(), creature.npcId());
	}

	/**
	 * Asks for the pictures of creatures nothing shows yet, such as those in storage, to be drawn once everything that
	 * is wanted now has been. Showing one of them before then moves it up, through {@link #image(String, int)}.
	 *
	 * @param stored the creatures
	 */
	void prepareLater(List<CreatureView> stored)
	{
		for (CreatureView creature : stored)
		{
			String key = PortraitSource.cacheKey(creature.name(), creature.npcId());
			if (!asked.contains(key) && askedAhead.add(key))
				ask(key, onReady -> source.requestAhead(creature.name(), creature.npcId(), onReady));
		}
	}

	/**
	 * Sends one request. A picture may be answered twice, once for each way of asking, and keeps the time it first
	 * arrived so that it never fades in again.
	 *
	 * @param key the picture's key
	 * @param send hands the source what to call when the picture is ready
	 */
	private void ask(String key, Consumer<Consumer<BufferedImage>> send)
	{
		requester = Thread.currentThread();
		try
		{
			send.accept(picture ->
			{
				arrived.putIfAbsent(key, Thread.currentThread() == requester ? -1L : clock.getAsLong());
				images.put(key, picture);
			});
		}
		finally
		{
			requester = null;
		}
	}

	/**
	 * Gives how much of a picture shows while it fades in.
	 *
	 * @param species the species name
	 * @param npcId the NPC id the creature looks like, or 0
	 * @param nowMs the time in milliseconds
	 * @param mode the motion mode; a mode without fades shows the picture at once
	 * @return 0 before it arrived, 1 once it has faded in or when it needed no fade
	 */
	double alpha(String species, int npcId, long nowMs, MotionMode mode)
	{
		String key = PortraitSource.cacheKey(species, npcId);
		if (!images.containsKey(key))
			return 0.0;

		Long at = arrived.get(key);
		long ms = mode.fadeMs(WindowTimes.PORTRAIT_FADE);
		if (at == null || at < 0 || ms <= 0)
			return 1.0;

		return Math.max(0.0, Math.min(1.0, (double) (nowMs - at) / ms));
	}

	/** Forgets every picture, for when the plugin stops. */
	void clear()
	{
		images.clear();
		arrived.clear();
		asked.clear();
		askedAhead.clear();
	}
}
