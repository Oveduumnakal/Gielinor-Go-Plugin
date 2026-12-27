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
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.LongSupplier;

/**
 * What the painted window knows of creature pictures. Painting asks for a picture every frame and must never wait, so
 * this holds the pictures that have arrived and asks the {@link PortraitSource} once for each that has not; the source
 * calls back whenever the picture is ready, on whatever thread it likes, and the next frame draws it. A picture that
 * arrives late fades in over {@link WindowTimes#PORTRAIT_FADE}; one that was already drawn is there at once, without a
 * fade. Species without a model never get a picture, so the window draws its backdrop alone.
 *
 * <p>With the build-up effect on, a picture that arrives late, or the picture of a creature just caught, hatched or
 * evolved, builds itself up from its triangles once instead of fading in, see {@link ModelAssembly}. The still
 * picture waits, hidden, while the build-up is painted, and fades in as before when it takes too long. Holds no
 * RuneLite types.
 */
final class PortraitCache
{
	/** How long a picture waits, hidden, for its build-up before it fades in without one, in milliseconds. */
	static final long BUILD_WAIT = 2000;

	/** How long a build-up nothing has shown is kept, in milliseconds, so a creature sent to storage lets it go. */
	static final long BUILD_KEPT = 60_000;

	/** A build-up asked for, painted or playing. */
	private static final class Build
	{
		private final long asked;
		private volatile IdleStrip strip;
		private volatile long start = -1;

		private Build(long asked)
		{
			this.asked = asked;
		}
	}

	private final PortraitSource source;
	private final LongSupplier clock;
	private final Map<String, BufferedImage> images = new ConcurrentHashMap<>();
	private final Map<String, Long> arrived = new ConcurrentHashMap<>();
	private final Set<String> asked = ConcurrentHashMap.newKeySet();
	private final Set<String> askedAhead = ConcurrentHashMap.newKeySet();
	private final Map<String, Build> builds = new ConcurrentHashMap<>();
	private volatile Thread requester;
	private volatile BooleanSupplier buildUp = () -> false;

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
			ask(key, onReady -> source.request(species, npcId, onReady), () -> build(key, species, npcId));

		return images.get(key);
	}

	/**
	 * Gives the standing shape a creature's picture was painted from.
	 *
	 * @param species the species name
	 * @param npcId the NPC id the creature looks like, or 0
	 * @return the shape, or null while it is not known
	 */
	PortraitPainter.Mesh shape(String species, int npcId)
	{
		return source.shape(species, npcId);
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
				ask(key, onReady -> source.requestAhead(creature.name(), creature.npcId(), onReady), () ->
				{
				});
		}
	}

	/**
	 * Sends one request. A picture may be answered twice, once for each way of asking, and keeps the time it first
	 * arrived so that it never fades in again.
	 *
	 * @param key the picture's key
	 * @param send hands the source what to call when the picture is ready
	 * @param late what to do when the picture first arrives late, after the frame that asked for it
	 */
	private void ask(String key, Consumer<Consumer<BufferedImage>> send, Runnable late)
	{
		requester = Thread.currentThread();
		try
		{
			send.accept(picture ->
			{
				boolean now = Thread.currentThread() == requester;
				if (arrived.putIfAbsent(key, now ? -1L : clock.getAsLong()) == null && !now)
					late.run();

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

		if (building(key, nowMs, mode) != null)
			return 0.0;

		Long at = arrived.get(key);
		long ms = mode.fadeMs(WindowTimes.PORTRAIT_FADE);
		if (at == null || at < 0 || ms <= 0)
			return 1.0;

		return Math.max(0.0, Math.min(1.0, (double) (nowMs - at) / ms));
	}

	/**
	 * Turns the build-up effect on or off.
	 *
	 * @param on whether a Tessellation look is selected, asked each time a picture would build up
	 */
	void buildUp(BooleanSupplier on)
	{
		buildUp = on;
	}

	/**
	 * Has a creature's picture build itself up the next time it shows, for a creature just caught, hatched or evolved.
	 *
	 * @param species the species name or key
	 * @param npcId the NPC id the creature looks like, or 0
	 */
	void replay(String species, int npcId)
	{
		build(PortraitSource.cacheKey(species, npcId), species, npcId);
	}

	/**
	 * Gives the picture a creature's build-up shows now, starting it the first time it is asked for.
	 *
	 * @param species the species name
	 * @param npcId the NPC id the creature looks like, or 0
	 * @param nowMs the time in milliseconds
	 * @param mode the motion mode; a mode without fades shows no build-up
	 * @return the picture, or null when no build-up is playing; a hidden still picture still has its alpha at 0
	 *     while the build-up is being painted
	 */
	BufferedImage buildFrame(String species, int npcId, long nowMs, MotionMode mode)
	{
		Build build = building(PortraitSource.cacheKey(species, npcId), nowMs, mode);
		if (build == null || build.strip == null)
			return null;

		synchronized (build)
		{
			if (build.start < 0)
				build.start = nowMs;

			return build.strip.at(Math.min(nowMs - build.start, build.strip.length() - 1));
		}
	}

	private void build(String key, String species, int npcId)
	{
		if (!buildUp.getAsBoolean())
			return;

		sweep();
		Build build = new Build(clock.getAsLong());
		if (builds.putIfAbsent(key, build) == null)
			source.requestBuild(species, npcId, strip -> build.strip = strip);
	}

	/**
	 * Lets go of the build-ups nothing will ask for again: those nothing has shown for {@link #BUILD_KEPT}, and those
	 * cut short, as by the window closing, whose own length has since passed.
	 */
	void sweep()
	{
		long now = clock.getAsLong();
		for (Map.Entry<String, Build> entry : builds.entrySet())
		{
			Build build = entry.getValue();
			boolean cut = build.start >= 0 && now - build.start >= build.strip.length();
			boolean unseen = build.start < 0 && now - build.asked > BUILD_KEPT;
			if (cut)
				arrived.put(entry.getKey(), -1L);

			if (cut || unseen)
				builds.remove(entry.getKey(), build);
		}
	}

	/** @return how many build-ups are being waited for or played */
	int buildsHeld()
	{
		return builds.size();
	}

	/**
	 * Gives a picture's build-up while it is waited for or playing, letting it go once it is done or waited too long.
	 *
	 * @param key the picture's key
	 * @param nowMs the time in milliseconds
	 * @param mode the motion mode; a reader without fades is given none, and it is left for the readers that have them
	 * @return the build-up, or null for none
	 */
	private Build building(String key, long nowMs, MotionMode mode)
	{
		Build build = builds.get(key);
		if (build == null || !mode.fades())
			return null;

		boolean done;
		synchronized (build)
		{
			IdleStrip strip = build.strip;
			if (build.start >= 0)
				done = nowMs - build.start >= strip.length();
			else
				done = strip == null ? nowMs - build.asked >= BUILD_WAIT : nowMs - build.asked >= BUILD_KEPT;
		}

		if (done || !buildUp.getAsBoolean())
		{
			builds.remove(key, build);
			arrived.put(key, build.start >= 0 ? -1L : nowMs);
			return null;
		}

		return build;
	}

	/** Forgets every picture, for when the plugin stops. */
	void clear()
	{
		builds.clear();
		images.clear();
		arrived.clear();
		asked.clear();
		askedAhead.clear();
	}
}
