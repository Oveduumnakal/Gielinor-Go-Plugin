/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

/** The orders the lines of a part can be drawn in by the Sketch animation. Holds no RuneLite types. */
enum SketchOrder
{
	/** From the place the part came from outward. */
	OUTWARD,

	/** The long lines of boxes first, then what is in them. */
	BORDERS,

	/** Row by row, each from left to right. */
	WRITING,

	/** By several pens at once, each outward from a place of its own. */
	PENS
}
