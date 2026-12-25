/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

/**
 * The patterns a part of the window can be cut in for the Tessellation animation. {@link ShardPicker} picks a new one
 * each time something opens (#800). Holds no RuneLite types.
 */
enum ShardPattern
{
	/** Triangles in three sizes, as {@link UiReveal.Lattice} cuts them. */
	TRIANGLES(null),

	/** Tilted squares and triangles. */
	SNUB_SQUARE(Tiling.snubSquare()),

	/** Five-sided tiles, all alike, turned four ways. */
	CAIRO(Tiling.cairo()),

	/** Plain squares. */
	SQUARE_GRID(Tiling.squareGrid()),

	/** Diamonds that read as stacked cubes. */
	RHOMBILLE(Tiling.rhombille());

	private final Tiling tiling;

	ShardPattern(Tiling tiling)
	{
		this.tiling = tiling;
	}

	/** @return the tiles that repeat, or null for the triangles, which do not */
	Tiling tiling()
	{
		return tiling;
	}
}
