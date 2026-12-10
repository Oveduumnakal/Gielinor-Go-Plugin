/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

/**
 * What the player has done towards one species' research, apart from how many they have caught, which the Creature
 * Log already counts. Saved to the profile, so every field here is part of the persisted schema.
 */
final class ResearchRecord
{
	/** Wild battles won against the species, or with one of it for a boss. */
	int wins;

	/** Whether its signature move has been seen in a battle. */
	boolean move;

	/** Whether one was caught at night. */
	boolean night;

	/** Whether one was caught underground. */
	boolean cave;

	/** Whether one has evolved. */
	boolean evolved;

	/** Whether the reward for finishing the research has been paid. */
	boolean paid;
}
