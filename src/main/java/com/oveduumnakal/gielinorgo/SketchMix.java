/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

/**
 * How one part is drawn in the Sketch animation: the order of its lines, the way its colours come in, and the number
 * its unevenness is made from. {@link ShardPicker} picks one for every opening. Holds no RuneLite types.
 */
final class SketchMix
{
	/** Lines and colours both outward from the place the part came from: what a part has until one is picked. */
	static final SketchMix PLAIN = new SketchMix(SketchOrder.OUTWARD, SketchFill.SPREAD, 0);

	final SketchOrder order;
	final SketchFill fill;
	final int seed;

	/**
	 * @param order the order the lines are drawn in
	 * @param fill how the colours come in
	 * @param seed picks where blots, strokes and patches lie
	 */
	SketchMix(SketchOrder order, SketchFill fill, int seed)
	{
		this.order = order;
		this.fill = fill;
		this.seed = seed;
	}

	@Override
	public String toString()
	{
		return order + " " + fill + " " + seed;
	}
}
