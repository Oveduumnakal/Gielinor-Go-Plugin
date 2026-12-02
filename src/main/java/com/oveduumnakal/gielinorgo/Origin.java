/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

/**
 * Where a creature came from, kept as one short text on {@link Creature#origin}: {@code caught:Lumbridge},
 * {@code hatched:Lumbridge} or {@code gift}. Only the area's name is kept, never a tile, and it never changes
 * afterwards. A creature with no origin (an older save, or one that came by trade) shows nothing but the day.
 */
final class Origin
{
	/** The origin of the starter the Wise Old Man gives. */
	static final String GIFT = "gift";

	private static final String CAUGHT = "caught:";
	private static final String HATCHED = "hatched:";

	private Origin()
	{
	}

	/**
	 * @param area the area's name
	 * @return the origin of a creature caught there
	 */
	static String caught(String area)
	{
		return area == null || area.isEmpty() ? null : CAUGHT + area;
	}

	/**
	 * @param area the area's name
	 * @return the origin of a creature that hatched there
	 */
	static String hatched(String area)
	{
		return area == null || area.isEmpty() ? null : HATCHED + area;
	}

	/**
	 * Words an origin.
	 *
	 * @param origin the origin, or null for none
	 * @return {@code Caught in Lumbridge}, {@code Hatched in Lumbridge} or {@code Gift from the Wise Old Man}; null
	 *     when the origin is none or not one this version knows
	 */
	static String text(String origin)
	{
		if (origin == null)
			return null;

		if (GIFT.equals(origin))
			return "Gift from the Wise Old Man";

		if (origin.startsWith(CAUGHT) && origin.length() > CAUGHT.length())
			return "Caught in " + origin.substring(CAUGHT.length());

		if (origin.startsWith(HATCHED) && origin.length() > HATCHED.length())
			return "Hatched in " + origin.substring(HATCHED.length());

		return null;
	}
}
