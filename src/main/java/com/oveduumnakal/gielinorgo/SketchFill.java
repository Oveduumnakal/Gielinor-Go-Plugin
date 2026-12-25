/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

/** The ways the colours of a part can come in behind its lines in the Sketch animation. Holds no RuneLite types. */
enum SketchFill
{
	/** They spread from the place the part came from, with one soft edge. */
	SPREAD(0.2),

	/** Several blots of ink grow until they meet. */
	BLOTS(0.06),

	/** Slanted pen strokes close together, which then grow into one another. */
	HATCHING(0.05),

	/** One patch after another is scribbled in with a coloured pencil, loosely first and then tightly. */
	PENCIL(0.035);

	private final double edge;

	SketchFill(double edge)
	{
		this.edge = edge;
	}

	/** @return how long one pixel takes to colour, as a share of all the colouring */
	double edge()
	{
		return edge;
	}
}
