/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.Executor;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import net.runelite.api.Animation;
import net.runelite.api.AnimationController;
import net.runelite.api.Client;
import net.runelite.api.GameState;
import net.runelite.api.Model;
import net.runelite.api.gameval.AnimationID;

/**
 * Draws the intro's speakers as short loops of pictures, standing at full height. Models can only be read and posed on
 * the game thread while logged in, so a few poses are taken each game tick and the pictures are painted off that
 * thread.
 */
final class SpeakerPortraits
{
	private static final Logger log = LoggerFactory.getLogger(SpeakerPortraits.class);

	/** Width and height of a picture, in pixels. */
	static final int SIZE = PortraitService.SIZE;

	private static final int WISE_OLD_MAN = 2108;
	private static final int MAN = 3106;
	private static final int POSES_PER_TICK = 2;

	/** Game ticks a model that is not loaded yet is asked for before it is given up on. */
	private static final int PATIENCE = 50;

	/** A loop asked for or being made. Only the game thread changes it. */
	private static final class Making
	{
		private final IntroScript.Speaker speaker;
		private final List<PortraitPainter.Mesh> poses = new ArrayList<>();
		private Model base;
		private Animation animation;
		private int[] frames;
		private int tries;

		private Making(IntroScript.Speaker speaker)
		{
			this.speaker = speaker;
		}
	}

	private final Client client;
	private final Executor painting;
	private final Map<IntroScript.Speaker, IdleStrip> ready = new ConcurrentHashMap<>();
	private final Set<IntroScript.Speaker> asked = ConcurrentHashMap.newKeySet();
	private final Set<IntroScript.Speaker> failed = ConcurrentHashMap.newKeySet();
	private final Queue<Making> waiting = new ConcurrentLinkedQueue<>();
	private Making making;

	/**
	 * Creates the service.
	 *
	 * @param client the game client
	 * @param painting paints pictures off the game thread
	 */
	SpeakerPortraits(Client client, Executor painting)
	{
		this.client = client;
		this.painting = painting;
	}

	/**
	 * Gives a speaker's loop, asking for it when it is not made yet.
	 *
	 * @param speaker who
	 * @return the loop, or null while it is being made or when it cannot be drawn
	 */
	IdleStrip strip(IntroScript.Speaker speaker)
	{
		IdleStrip made = ready.get(speaker);
		if (made == null && !failed.contains(speaker) && asked.add(speaker))
			waiting.add(new Making(speaker));

		return made;
	}

	/**
	 * Tells whether a speaker was given up on, so the caller can fall back.
	 *
	 * @param speaker who
	 * @return true when they cannot be drawn
	 */
	boolean failed(IntroScript.Speaker speaker)
	{
		return failed.contains(speaker);
	}

	/** Takes a few poses of the loop in hand. Called once per game tick, on the game thread. */
	void tick()
	{
		if (client.getGameState() != GameState.LOGGED_IN)
			return;

		if (making == null)
			making = waiting.poll();

		if (making == null)
			return;

		try
		{
			if (making.base == null && !load(making))
				return;

			pose(making);
		}
		catch (RuntimeException | AssertionError e)
		{
			log.debug("Gielinor Go: could not draw a speaker", e);
			giveUp();
		}
	}

	/** Forgets every loop and request, for when the plugin stops. Call on the game thread. */
	void clear()
	{
		waiting.clear();
		making = null;
		ready.clear();
		asked.clear();
		failed.clear();
	}

	/**
	 * @param speaker who
	 * @return the NPC whose model they are
	 */
	static int npcId(IntroScript.Speaker speaker)
	{
		return speaker == IntroScript.Speaker.WOM ? WISE_OLD_MAN : MAN;
	}

	/** @return whether the model and animation are in hand; gives up when they never will be */
	private boolean load(Making current)
	{
		Animation animation = client.loadAnimation(AnimationID.HUMAN_READY);
		if (animation != null && (animation.isMayaAnim() || animation.getFrameLengths() == null))
		{
			log.debug("Gielinor Go: the standing animation has no frames to sample");
			giveUp();
			return false;
		}

		NpcModels.Parts parts = animation == null ? null : NpcModels.load(client, npcId(current.speaker));
		Model base = parts == null ? null : parts.scaled().light();
		if (base == null)
		{
			if (++current.tries >= PATIENCE)
				giveUp();

			return false;
		}

		current.animation = animation;
		current.base = base;
		current.frames = IdleStrip.sample(animation.getFrameLengths().length);
		return true;
	}

	private void pose(Making current)
	{
		AnimationController controller = new AnimationController(client, current.animation);
		for (int i = 0; i < POSES_PER_TICK && current.poses.size() < current.frames.length; i++)
		{
			controller.setFrame(current.frames[current.poses.size()]);
			current.poses.add(IdleService.copy(controller.animate(current.base)));
		}

		if (current.poses.size() < current.frames.length)
			return;

		making = null;
		long[] millis = IdleStrip.millis(current.frames, current.animation.getFrameLengths());
		painting.execute(() -> paint(current.speaker, current.poses, millis));
	}

	private void paint(IntroScript.Speaker speaker, List<PortraitPainter.Mesh> poses, long[] millis)
	{
		try
		{
			List<BufferedImage> pictures = poses.isEmpty() ? null : PortraitPainter.paintAll(poses, SIZE);
			if (pictures == null)
				failed.add(speaker);
			else
				ready.put(speaker, new IdleStrip(pictures, millis));
		}
		catch (RuntimeException e)
		{
			log.debug("Gielinor Go: could not paint a speaker", e);
			failed.add(speaker);
		}
	}

	private void giveUp()
	{
		if (making != null)
			failed.add(making.speaker);

		making = null;
	}
}
