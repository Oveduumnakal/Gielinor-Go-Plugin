/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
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
 * Draws the intro's speakers at full height, standing or doing one of the game's emotes, as short runs of pictures.
 * Every run of a speaker is framed by their standing pose, so they keep one size from line to line. Models can only be
 * read and posed on the game thread while logged in, so a few poses are taken each game tick and the pictures are
 * painted off that thread.
 */
final class SpeakerPortraits
{
	private static final Logger log = LoggerFactory.getLogger(SpeakerPortraits.class);

	/**
	 * Width and height of a picture, in pixels: more than a creature picture, since the intro's window grows while it
	 * is on screen and a speaker stands most of the stage's height, so a smaller picture would be stretched and blur.
	 */
	static final int SIZE = 320;

	private static final int WISE_OLD_MAN = 2108;
	private static final int MAN = 3106;
	private static final int BRYN = RivalFigure.NPC_ID;
	private static final int POSES_PER_TICK = 8;

	/**
	 * How many emote loops are kept; at this size each holds several megabytes, and an emote is asked again. The
	 * three standing loops are never dropped: the Man's is not drawn until the jar is opened, so it was the first to
	 * go and he then waited behind every other loop in the queue.
	 */
	private static final int KEPT = 4;

	/** The room above a standing speaker, for arms an emote raises. */
	private static final double HEADROOM = 0.2;

	/** Game ticks a model that is not loaded yet is asked for before it is given up on. */
	private static final int PATIENCE = 50;

	/** One speaker doing one thing. */
	private static final class Key
	{
		private final IntroScript.Speaker speaker;
		private final IntroScript.Emote emote;

		private Key(IntroScript.Speaker speaker, IntroScript.Emote emote)
		{
			this.speaker = speaker;
			this.emote = emote;
		}

		@Override
		public boolean equals(Object other)
		{
			if (!(other instanceof Key))
				return false;

			Key key = (Key) other;
			return speaker == key.speaker && emote == key.emote;
		}

		@Override
		public int hashCode()
		{
			return Objects.hash(speaker, emote);
		}
	}

	/** A run asked for or being made. Only the game thread changes it. */
	private static final class Making
	{
		private final Key key;
		private final List<PortraitPainter.Mesh> poses = new ArrayList<>();
		private PortraitPainter.Mesh standing;
		private Model base;
		private Animation animation;
		private int[] frames;
		private int tries;

		private Making(Key key)
		{
			this.key = key;
		}
	}

	private final Client client;
	private final Executor painting;
	private final Set<Key> asked = ConcurrentHashMap.newKeySet();
	private final Map<Key, IdleStrip> ready = Collections.synchronizedMap(new LinkedHashMap<Key, IdleStrip>(16, 0.75f,
		true)
	{
		@Override
		protected boolean removeEldestEntry(Map.Entry<Key, IdleStrip> eldest)
		{
			if (size() <= KEPT)
				return false;

			asked.remove(eldest.getKey());
			return true;
		}
	});
	private final Map<Key, IdleStrip> standing = new ConcurrentHashMap<>();
	private final Set<Key> failed = ConcurrentHashMap.newKeySet();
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
	 * Gives a run of a speaker, asking for it when it is not made yet. Runs are made in the order first asked for.
	 *
	 * @param speaker who
	 * @param emote what they do; {@link IntroScript.Emote#NONE} for standing
	 * @return the run, or null while it is being made or when it cannot be drawn
	 */
	IdleStrip strip(IntroScript.Speaker speaker, IntroScript.Emote emote)
	{
		Key key = new Key(speaker, emote);
		IdleStrip made = emote == IntroScript.Emote.NONE ? standing.get(key) : ready.get(key);
		if (made == null && !failed.contains(key) && asked.add(key))
			waiting.add(new Making(key));

		return made;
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
		standing.clear();
		asked.clear();
		failed.clear();
	}

	/**
	 * @param speaker who
	 * @return the NPC whose model they are
	 */
	static int npcId(IntroScript.Speaker speaker)
	{
		switch (speaker)
		{
			case MAN:
				return MAN;
			case BRYN:
				return BRYN;
			default:
				return WISE_OLD_MAN;
		}
	}

	/**
	 * @param emote what a speaker does
	 * @return the game's animation of it
	 */
	static int animation(IntroScript.Emote emote)
	{
		switch (emote)
		{
			case WAVE:
				return AnimationID.EMOTE_WAVE;
			case BOW:
				return AnimationID.EMOTE_BOW;
			case SHRUG:
				return AnimationID.EMOTE_SHRUG;
			case CHEER:
				return AnimationID.EMOTE_CHEER;
			case PANIC:
				return AnimationID.EMOTE_PANIC;
			case YES:
				return AnimationID.EMOTE_YES;
			case GLASS_BOX:
				return AnimationID.EMOTE_GLASS_BOX;
			case LAUGH:
				return AnimationID.EMOTE_LAUGH;
			case CLAP:
				return AnimationID.EMOTE_CLAP;
			case CRY:
				return AnimationID.EMOTE_CRY;
			default:
				return AnimationID.HUMAN_READY;
		}
	}

	/** @return whether the model and animations are in hand; gives up when they never will be */
	private boolean load(Making current)
	{
		Animation stand = client.loadAnimation(AnimationID.HUMAN_READY);
		Animation animation = client.loadAnimation(animation(current.key.emote));
		if (unusable(stand) || unusable(animation))
		{
			log.debug("Gielinor Go: the {} animation has no frames to sample", current.key.emote);
			giveUp();
			return false;
		}

		NpcModels.Parts parts = stand == null || animation == null ? null
			: NpcModels.load(client, npcId(current.key.speaker));
		Model base = parts == null ? null : parts.scaled().light();
		if (base == null)
		{
			if (++current.tries >= PATIENCE)
				giveUp();

			return false;
		}

		AnimationController standing = new AnimationController(client, stand);
		standing.setFrame(0);
		current.standing = IdleService.copy(standing.animate(base));
		current.animation = animation;
		current.base = base;
		current.frames = IdleStrip.sample(animation.getFrameLengths().length);
		return true;
	}

	private static boolean unusable(Animation animation)
	{
		return animation != null && (animation.isMayaAnim() || animation.getFrameLengths() == null);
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
		painting.execute(() -> paint(current, millis));
	}

	private void paint(Making done, long[] millis)
	{
		try
		{
			List<BufferedImage> pictures = done.poses.isEmpty() ? null
				: PortraitPainter.paintFramed(done.poses, done.standing, HEADROOM, SIZE);
			if (pictures == null)
				failed.add(done.key);
			else if (done.key.emote == IntroScript.Emote.NONE)
				standing.put(done.key, new IdleStrip(pictures, millis));
			else
				ready.put(done.key, new IdleStrip(pictures, millis));
		}
		catch (RuntimeException e)
		{
			log.debug("Gielinor Go: could not paint a speaker", e);
			failed.add(done.key);
		}
	}

	private void giveUp()
	{
		if (making != null)
			failed.add(making.key);

		making = null;
	}
}
