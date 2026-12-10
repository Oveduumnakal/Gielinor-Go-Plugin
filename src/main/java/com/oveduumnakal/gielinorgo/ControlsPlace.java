/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import java.awt.Dimension;
import java.awt.Point;
import java.awt.Rectangle;
import java.util.List;

/** Where the battle controls open before the player has moved them. It has no RuneLite types. */
final class ControlsPlace
{
	/** The distance from the left edge of the canvas when nothing is in the way. */
	static final int FIRST_X = 12;

	/** The distance from the top edge of the canvas. */
	static final int FIRST_Y = 12;

	/** The space left between the controls and a box they moved past. */
	static final int GAP = 8;

	private ControlsPlace()
	{
	}

	/**
	 * Starts top left and steps right past every box in the way.
	 *
	 * @param size the size of the controls
	 * @param boxes the boxes to stay clear of; empty ones are ignored
	 * @return the top left corner for the controls
	 */
	static Point first(Dimension size, List<Rectangle> boxes)
	{
		Rectangle wanted = new Rectangle(FIRST_X, FIRST_Y, size.width, size.height);
		boolean moved = true;
		while (moved)
		{
			moved = false;
			for (Rectangle box : boxes)
			{
				if (!box.isEmpty() && box.intersects(wanted))
				{
					wanted.x = box.x + box.width + GAP;
					moved = true;
				}
			}
		}

		return new Point(wanted.x, wanted.y);
	}
}
