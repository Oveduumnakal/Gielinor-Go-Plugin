package com.oveduumnakal.gielinorgo;

import java.awt.Color;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.io.IOException;

/** Shows each jar up close: it lands, rocks and gives off the burst that is its own. */
final class JarScenes
{
	private static final int SIDE = 260;
	private static final int BEFORE = 24;
	private static final int AFTER = 26;

	private JarScenes()
	{
	}

	/** @return the size of a clip */
	static int side()
	{
		return SIDE;
	}

	static void burst(Clip clip, JarType jar, long seed) throws IOException
	{
		double pitch = Math.toRadians(16);
		double away = 170;
		double[] at = {0, -away * Math.cos(pitch), -away * Math.sin(pitch) - 14};
		JarLiveView.Camera camera = new JarLiveView.Camera(at, 0, pitch, SIDE * 1.75, SIDE / 2.0, SIDE * 0.56);
		JarModel model = JarShapes.build(jar, true);
		int from = JarLanding.ROCK_CAUGHT - BEFORE;
		int until = JarLanding.ROCK_CAUGHT + JarLanding.BURST_TICKS + AFTER;
		for (int since = from; since < until; since += 2)
		{
			BufferedImage picture = new BufferedImage(SIDE, SIDE, BufferedImage.TYPE_INT_RGB);
			Graphics2D g = picture.createGraphics();
			WindowStyle.prepare(g);
			g.setPaint(new GradientPaint(0, 0, new Color(0x2B3324), 0, SIDE, new Color(0x171B14)));
			g.fillRect(0, 0, SIDE, SIDE);
			boolean resting = since >= JarLanding.ROCK_CAUGHT;
			double lean = resting ? 0 : JarLanding.tilt(CatchOutcome.CAUGHT, since, seed);
			double[] ground = camera.canvas(0, 0, 0);
			g.setColor(new Color(0, 0, 0, 70));
			g.fillOval((int) ground[0] - 44, (int) ground[1] - 11, 88, 24);
			JarLiveView view = JarLiveView.standing(camera, new double[] {0, 0, 0}, lean);
			Rectangle area = JarRenderer.bounds(model, view);
			g.drawImage(JarRenderer.render(model, view, area, 4, 0.5, 0xB4), area.x, area.y, null);
			double[] top = view.screen(view.view(new double[] {0, JarShapes.HEIGHT - JarLathe.PIVOT, 0}));
			double[] base = view.screen(view.view(new double[] {0, -JarLathe.PIVOT, 0}));
			double burst = JarLanding.burst(CatchOutcome.CAUGHT, since);
			if (burst >= 0)
				JarBurstPainter.paint(g, JarBurst.at(jar, false, burst, seed), top[0], top[1],
					new JarShatterPainter.Fit(base, top).pixels(), 1);

			g.dispose();
			clip.add(picture);
		}
	}
}
