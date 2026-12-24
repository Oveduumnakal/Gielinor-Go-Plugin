/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.util.Arrays;

import org.junit.Test;

import net.runelite.client.config.ConfigManager;
import net.runelite.client.ui.overlay.OverlayManager;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** The places that take clicks are taken back on logout, since no overlay is drawn on the login screen (#576). */
public class HiddenClickAreasTest
{
	private static final Species GOBLIN = new Species("Goblin", 13, CombatType.STAB);

	private static void draw(java.util.function.Consumer<Graphics2D> render)
	{
		BufferedImage image = new BufferedImage(800, 600, BufferedImage.TYPE_INT_ARGB);
		Graphics2D g = image.createGraphics();
		try
		{
			render.accept(g);
		}
		finally
		{
			g.dispose();
		}
	}

	@Test
	public void aHiddenWindowPublishesAClosedView()
	{
		GielinorGoConfig config = mock(GielinorGoConfig.class);
		when(config.windowAnimations()).thenReturn(MotionMode.OFF);
		when(config.animation()).thenReturn(WindowAnimation.SHARD);
		when(config.windowFraction()).thenReturn(WindowFit.DEFAULT_FRACTION);
		GoWindow window = new GoWindow(config, mock(ConfigManager.class), mock(OverlayManager.class), () -> 1_000L,
			() -> 800, () -> 600, (message, x, y) ->
			{
			});
		window.shell().open(1_000L);
		draw(window::render);
		assertTrue(window.view().open());

		window.hidden();

		assertSame(WindowView.CLOSED, window.view());
	}

	@Test
	public void aWindowThatCannotBeDrawnPublishesAClosedView()
	{
		GielinorGoConfig config = mock(GielinorGoConfig.class);
		when(config.windowAnimations()).thenReturn(MotionMode.OFF);
		when(config.animation()).thenReturn(WindowAnimation.SHARD);
		when(config.windowFraction()).thenReturn(WindowFit.DEFAULT_FRACTION);
		boolean[] broken = {false};
		GoWindow window = new GoWindow(config, mock(ConfigManager.class), mock(OverlayManager.class), () -> 1_000L,
			() ->
			{
				if (broken[0])
					throw new IllegalStateException("no canvas");

				return 800;
			}, () -> 600, (message, x, y) ->
			{
			});
		window.shell().open(1_000L);
		draw(window::render);
		assertTrue(window.view().open());
		broken[0] = true;

		draw(window::render);

		assertSame(WindowView.CLOSED, window.view());
	}

	@Test
	public void hiddenBattleControlsCoverNothing()
	{
		BattleControlsModel model = new BattleControlsModel(choice ->
		{
		});
		BattleControls controls = new BattleControls(model, () -> WindowTheme.RUNELITE_DARK,
			() -> WindowFit.DEFAULT_FRACTION, () -> 800, () -> 600);
		Combatant mine = new Combatant(GOBLIN, "Bob", 42, 0.6);
		Combatant foe = new Combatant(GOBLIN, "Demon", 17, 0.25);
		model.show(new BattleView(mine, foe, false, true, JarType.BRONZE, 12, 10, 1.0,
			Arrays.asList(new BattleView.Option(1, "Imp", 9, 1.0))), BattleControlsModel.Keys.NONE);
		controls.getBounds().setBounds(10, 10, 200, 150);
		draw(controls::render);
		assertTrue(controls.view().covers(20, 20));

		controls.hidden();

		assertFalse(controls.view().covers(20, 20));
	}
}
