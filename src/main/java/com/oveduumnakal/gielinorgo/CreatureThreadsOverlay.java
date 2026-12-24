/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import java.awt.Dimension;
import java.awt.Graphics2D;
import java.util.function.Consumer;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import net.runelite.api.Client;
import net.runelite.client.ui.overlay.Overlay;
import net.runelite.client.ui.overlay.OverlayLayer;
import net.runelite.client.ui.overlay.OverlayPosition;

/**
 * Draws the pen lines on the wild creatures and the follower while they come and go in Sketch. It lies under the jar
 * on the ground, so threads go into the jar's mouth.
 */
final class CreatureThreadsOverlay extends Overlay
{
	private static final Logger log = LoggerFactory.getLogger(CreatureThreadsOverlay.class);

	private final Client client;
	private final Consumer<Consumer<CreatureBody>> bodies;

	/**
	 * @param client the game client
	 * @param bodies hands every creature that may be drawn to the one it is given
	 */
	CreatureThreadsOverlay(Client client, Consumer<Consumer<CreatureBody>> bodies)
	{
		this.client = client;
		this.bodies = bodies;
		setPosition(OverlayPosition.DYNAMIC);
		setLayer(OverlayLayer.ABOVE_SCENE);
		setPriority(PRIORITY_LOW);
	}

	@Override
	public Dimension render(Graphics2D graphics)
	{
		bodies.accept(body -> draw(graphics, body));
		return null;
	}

	private void draw(Graphics2D graphics, CreatureBody body)
	{
		if (body == null || !body.isActive() || !body.sketching())
			return;

		try
		{
			body.drawLines(graphics, JarFlightOverlay.camera(client));
		}
		catch (RuntimeException | AssertionError e)
		{
			log.debug("Gielinor Go: could not draw the lines of NPC {}", body.npcId(), e);
			body.dropLines();
		}
	}
}
