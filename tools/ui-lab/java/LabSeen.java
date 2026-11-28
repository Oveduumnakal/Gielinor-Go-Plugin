package com.oveduumnakal.gielinorgo;

import java.util.BitSet;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

/**
 * What ran while each scene was drawn: the methods that read a control, and the theme colours looked up. The lab's copy
 * of the plugin reports to it.
 */
final class LabSeen
{
	/** What one scene has used so far. */
	static final class Used
	{
		final BitSet methods = new BitSet();
		final Set<String> colors = new TreeSet<>();
	}

	private static final Map<String, Used> SCENES = new HashMap<>();
	private static Used target;

	private LabSeen()
	{
	}

	/** @return what the scene of this name has used, which what runs from now on is added to */
	static Used watch(String scene)
	{
		target = SCENES.computeIfAbsent(scene, key -> new Used());
		return target;
	}

	/** Forgets what the scene of this name has used, so what an earlier visit clicked through to is not kept. */
	static void forget(String scene)
	{
		SCENES.remove(scene);
	}

	/** Stops noting, so that work done for no scene is not counted for the last one. */
	static void stop()
	{
		target = null;
	}

	static void method(int number)
	{
		if (target != null)
			target.methods.set(number);
	}

	static void color(ThemeColor name)
	{
		if (target != null)
			target.colors.add(name.name());
	}
}
