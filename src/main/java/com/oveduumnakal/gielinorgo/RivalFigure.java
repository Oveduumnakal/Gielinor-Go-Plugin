/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import java.util.ArrayList;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import net.runelite.api.Client;
import net.runelite.api.WorldView;
import net.runelite.api.coords.LocalPoint;

/**
 * The rival, Bryn, standing in the world during a battle against them: a full-size person, where the creatures are
 * pet-sized, one tile behind the opposing creature and facing the player. Like the opposing creatures the figure is
 * only added to the player's own scene; nothing is sent to the game and other players see nothing. It is there from
 * the start of the scene until {@link #remove} is called.
 */
final class RivalFigure
{
	/** The NPC the rival is drawn as, the one the first-run intro shows. */
	static final int NPC_ID = 3113;

	private static final Logger log = LoggerFactory.getLogger(RivalFigure.class);

	/** Scene units in one tile. */
	private static final int TILE = 128;

	private final CreatureBody body;
	private final double x;
	private final double y;
	private final int facing;
	private volatile StageAnchors.Spot spot;

	private RivalFigure(CreatureBody body, double x, double y, int facing)
	{
		this.body = body;
		this.x = x;
		this.y = y;
		this.facing = facing;
	}

	/**
	 * Lists the tiles that count as behind the opposing creature, best first: the step straight away from the
	 * player, rounded to a whole tile, then the same step along the longer axis alone.
	 *
	 * @param dx how far the opposing creature is from the player, east, in tiles
	 * @param dy how far the opposing creature is from the player, north, in tiles
	 * @return the offsets from the opposing creature's tile, {x, y}; none when the two are on the same spot
	 */
	static List<int[]> behind(double dx, double dy)
	{
		List<int[]> steps = new ArrayList<>();
		double length = Math.hypot(dx, dy);
		if (length == 0.0)
			return steps;

		int[] rounded = {(int) Math.round(dx / length), (int) Math.round(dy / length)};
		steps.add(rounded);
		int[] axis = Math.abs(dx) >= Math.abs(dy)
			? new int[] {(int) Math.signum(dx), 0}
			: new int[] {0, (int) Math.signum(dy)};
		if (axis[0] != rounded[0] || axis[1] != rounded[1])
			steps.add(axis);

		return steps;
	}

	/**
	 * Builds the rival and stands them behind the opposing creature. They are not in the scene until {@link #show}.
	 *
	 * @param client the game client
	 * @param animations the animation ids of each NPC
	 * @param follower the lead creature, which knows which tiles are free
	 * @param playerX the player's world x, in tiles
	 * @param playerY the player's world y, in tiles
	 * @param foeX the opposing creature's world x, in tiles
	 * @param foeY the opposing creature's world y, in tiles
	 * @return the figure, or null when no free tile is behind the opposing creature or the rival cannot be drawn
	 */
	static RivalFigure stand(Client client, AnimationTable animations, FollowerService follower, double playerX,
		double playerY, double foeX, double foeY)
	{
		CreatureBody built = null;
		try
		{
			for (int[] step : behind(foeX - playerX, foeY - playerY))
			{
				double tileX = Math.round(foeX) + step[0];
				double tileY = Math.round(foeY) + step[1];
				if (!follower.spotFree(tileX, tileY))
					continue;

				built = CreatureBody.fullSized(client, animations, NPC_ID);
				if (built == null)
					return null;

				return new RivalFigure(built, tileX, tileY, FollowerPath.angle(playerX - tileX, playerY - tileY));
			}
		}
		catch (RuntimeException | AssertionError e)
		{
			log.debug("Gielinor Go: could not stand the rival in the scene", e);
		}

		return null;
	}

	/**
	 * Puts the rival where they stand, or takes them out of the scene while that spot is off the map.
	 *
	 * @param view the top level world view
	 * @param plane the plane the scene is on
	 */
	void show(WorldView view, int plane)
	{
		int sceneX = (int) Math.round((x - view.getBaseX() + 0.5) * TILE);
		int sceneY = (int) Math.round((y - view.getBaseY() + 0.5) * TILE);
		boolean inScene = sceneX >= 0 && sceneY >= 0 && sceneX < view.getSizeX() * TILE
			&& sceneY < view.getSizeY() * TILE;
		if (!inScene)
		{
			spot = null;
			if (body.isActive())
				body.setActive(false);

			return;
		}

		LocalPoint at = new LocalPoint(sceneX, sceneY, view);
		spot = new StageAnchors.Spot(at, plane, body.drawnHeight());
		body.setLocation(at, plane);
		body.setOrientation(facing);
		if (!body.isActive())
			body.setActive(true);
	}

	/** @return where the rival is drawn, or null while they are not; may be called from the render thread */
	StageAnchors.Spot spot()
	{
		return spot;
	}

	/** Takes the rival out of the scene. Safe to call at any time, any number of times; it never throws. */
	void remove()
	{
		spot = null;
		try
		{
			if (body.isActive())
				body.setActive(false);
		}
		catch (RuntimeException | AssertionError e)
		{
			log.debug("Gielinor Go: could not remove the rival", e);
		}
	}
}
