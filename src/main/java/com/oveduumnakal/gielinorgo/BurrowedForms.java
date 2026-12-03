/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

/**
 * The wyrms have a second NPC id for their burrowed form. That model is on another skeleton than the wyrm's attacks
 * and death, so a creature is always drawn as the form that has come up. A real monster can still carry the burrowed
 * id when it turns wild, and creatures saved before this rule can too. Holds no RuneLite types.
 */
final class BurrowedForms
{
	private BurrowedForms()
	{
	}

	/**
	 * Gives the NPC id to draw in place of a burrowed one.
	 *
	 * @param npcId an NPC id
	 * @return the matching id of the form that has come up for a burrowed wyrm, else the id itself
	 */
	static int awake(int npcId)
	{
		switch (npcId)
		{
			case 8610:
				return 8611;

			case 10398:
				return 10399;

			case 13031:
				return 13032;

			case 16297:
				return 16296;

			default:
				return npcId;
		}
	}
}
