/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

/**
 * The game's own camera looking at a jar in flight. The jar spins about its axis and tumbles end over end toward where
 * it is going, and the camera may look from any side. The projection is the game's: the same sums as
 * {@code Perspective.modelToCanvas}, kept in fractions of a pixel so a small jar does not shake. A test holds the two
 * together. Positions are in local units, with x east, y north and height larger downward, as the game counts them.
 * Holds no RuneLite types.
 */
final class JarLiveView implements JarView
{
	/**
	 * The height a thrown jar is drawn at in the game, in local units: about a quarter of a tile, in proportion to the
	 * player and the creature.
	 */
	static final double JAR_HEIGHT = 31;

	/** Angle units in a full turn of the game's camera. */
	static final int CAMERA_TURN = 16384;

	/** The nearest a thing can be to the camera and still be drawn. */
	private static final double NEAREST = 50;

	/** The radius of the widest part of the jar's body, in units of the jar: what it rests on when it lies. */
	static final double RADIUS = 42;

	/** Local units per unit of the jar. */
	private static final double UNIT = JAR_HEIGHT / JarShapes.HEIGHT;

	/** How high a jar's turning point is above its base, in local units. */
	static final double PIVOT_HEIGHT = JarLathe.PIVOT * UNIT;

	/** Where the game's camera is, how it points and where it draws. */
	static final class Camera
	{
		private final double x;
		private final double y;
		private final double height;
		private final double yaw;
		private final double pitch;
		private final double zoom;
		private final double centreX;
		private final double centreY;

		/**
		 * Describes a camera.
		 *
		 * @param position its x, y and height
		 * @param yaw how far it is turned, in radians
		 * @param pitch how far it looks down, in radians
		 * @param zoom the game's scale
		 * @param centreX the middle of the viewport on the canvas
		 * @param centreY the same, downward
		 */
		Camera(double[] position, double yaw, double pitch, double zoom, double centreX, double centreY)
		{
			this.x = position[0];
			this.y = position[1];
			this.height = position[2];
			this.yaw = yaw;
			this.pitch = pitch;
			this.zoom = zoom;
			this.centreX = centreX;
			this.centreY = centreY;
		}

		/**
		 * Puts a point of the world on the canvas with the game's own sums.
		 *
		 * @param east its x in local units
		 * @param north its y in local units
		 * @param down its height as the game counts it, larger being lower
		 * @return its x and y on the canvas and how far ahead of the camera it is, or null when it is nearer than
		 *     anything is drawn
		 */
		double[] canvas(double east, double north, double down)
		{
			double[] turned = turn(east - x, north - y, height - down);
			double away = -turned[2];
			if (away < NEAREST)
				return null;

			return new double[] {centreX + turned[0] * zoom / away, centreY - turned[1] * zoom / away, away};
		}

		/** @return how far it is turned, in radians */
		double yaw()
		{
			return yaw;
		}

		/** @return how far it looks down, in radians */
		double pitch()
		{
			return pitch;
		}

		/**
		 * Turns a direction of the world to the camera.
		 *
		 * @param east how far east
		 * @param north how far north
		 * @param up how far up
		 * @return how far right, up and toward the camera
		 */
		private double[] turn(double east, double north, double up)
		{
			double right = east * Math.cos(yaw) + north * Math.sin(yaw);
			double ahead = north * Math.cos(yaw) - east * Math.sin(yaw);
			double below = -up * Math.cos(pitch) - ahead * Math.sin(pitch);
			double away = ahead * Math.cos(pitch) - up * Math.sin(pitch);
			return new double[] {right, -below, -away};
		}
	}

	/**
	 * Turns one of the game's camera angles into radians.
	 *
	 * @param units the angle in {@link #CAMERA_TURN} units to a turn
	 * @return the angle in radians
	 */
	static double radians(int units)
	{
		return units * 2 * Math.PI / CAMERA_TURN;
	}

	private final Camera camera;
	private final double[] centre;
	private final double spin;
	private final double tumble;
	private final double headingEast;
	private final double headingNorth;
	private final double lift;
	private final double[] pivot;
	private final double roll;
	private final double strength;

	/**
	 * Looks at a jar in flight, turning about the middle of its body.
	 *
	 * @param camera the game's camera
	 * @param at the jar's turning point as x, y and height
	 * @param turns how far it has spun and tumbled, in radians
	 * @param headingEast the east part of the way it is going
	 * @param headingNorth the north part; both 0 count as north
	 */
	JarLiveView(Camera camera, double[] at, double turns, double headingEast, double headingNorth)
	{
		this(camera, at, turns, turns, new double[] {headingEast, headingNorth}, 0);
	}

	private JarLiveView(Camera camera, double[] at, double spin, double tumble, double[] heading, double lift)
	{
		this.camera = camera;
		double[] turned = camera.turn(at[0] - camera.x, at[1] - camera.y, camera.height - at[2]);
		this.centre = turned;
		this.spin = spin;
		this.tumble = tumble;
		this.lift = lift;
		double length = Math.hypot(heading[0], heading[1]);
		this.headingEast = length == 0 ? 0 : heading[0] / length;
		this.headingNorth = length == 0 ? 1 : heading[1] / length;
		double[] top = view(new double[] {0, 1, 0});
		this.pivot = view(new double[] {0, 0, 0});
		double[] axis = {top[0] - pivot[0], top[1] - pivot[1], top[2] - pivot[2]};
		this.roll = Math.atan2(-axis[0], axis[1]);
		this.strength = Math.min(1.0, 2 * Math.hypot(axis[0], axis[1]) / UNIT);
	}

	/**
	 * Looks at a jar in flight that spins and tumbles at different rates, so it can land upright and facing the camera.
	 *
	 * @param camera the game's camera
	 * @param at the jar's turning point as x, y and height
	 * @param spin how far it has turned about its own axis, in radians
	 * @param tumble how far it has turned end over end, in radians
	 * @param headingEast the east part of the way it is going
	 * @param headingNorth the north part; both 0 count as north
	 * @return the view
	 */
	static JarLiveView flying(Camera camera, double[] at, double spin, double tumble, double headingEast,
		double headingNorth)
	{
		return new JarLiveView(camera, at, spin, tumble, new double[] {headingEast, headingNorth}, 0);
	}

	/**
	 * Looks at a jar standing on the ground, its front to the camera, leaning to the camera's left or right about the
	 * middle of its base.
	 *
	 * @param camera the game's camera
	 * @param base the middle of the jar's base as x, y and height
	 * @param lean how far it leans, in radians, positive to the camera's right
	 * @return the view
	 */
	static JarLiveView standing(Camera camera, double[] base, double lean)
	{
		double[] right = {Math.cos(camera.yaw), Math.sin(camera.yaw)};
		return new JarLiveView(camera, base, facing(camera), lean, right, JarLathe.PIVOT);
	}

	/**
	 * Looks at a jar tipping over onto its side and rolling. It tips about the edge of its base on the side it falls
	 * to, so once it lies its body rests on the ground; then it rolls without slipping, toward the camera or away.
	 *
	 * @param camera the game's camera
	 * @param base where the middle of the jar's base stood before it tipped, as x, y and height
	 * @param lean how far it has tipped, in radians, positive to the camera's right; a right angle lies it down
	 * @param roll how far it has rolled about its own axis, in radians, positive toward the camera
	 * @return the view
	 */
	static JarLiveView toppled(Camera camera, double[] base, double lean, double roll)
	{
		double side = Math.signum(lean);
		double tipped = Math.abs(lean);
		double radius = RADIUS * UNIT;
		double aside = side * radius * (1 - Math.cos(tipped));
		double rolled = roll * radius;
		double[] right = {Math.cos(camera.yaw), Math.sin(camera.yaw)};
		double[] toward = {Math.sin(camera.yaw), -Math.cos(camera.yaw)};
		double[] at = {base[0] + right[0] * aside + toward[0] * rolled, base[1] + right[1] * aside + toward[1] * rolled,
			base[2] - radius * Math.sin(tipped)};
		return new JarLiveView(camera, at, facing(camera) + side * roll, lean, right, JarLathe.PIVOT);
	}

	/**
	 * Gives the spin that turns a jar's front to the camera.
	 *
	 * @param camera the game's camera
	 * @return the spin in radians
	 */
	static double facing(Camera camera)
	{
		return camera.yaw;
	}

	/** @return whether the jar is far enough in front of the camera to be drawn */
	boolean inFront()
	{
		return -centre[2] >= NEAREST;
	}

	@Override
	public double[] view(double[] point)
	{
		double x = point[0] * Math.cos(spin) + point[2] * Math.sin(spin);
		double z = -point[0] * Math.sin(spin) + point[2] * Math.cos(spin);
		double east = x * UNIT;
		double north = -z * UNIT;
		double up = (point[1] + lift) * UNIT;

		double along = east * headingEast + north * headingNorth;
		double aside = east * headingNorth - north * headingEast;
		double forward = along * Math.cos(tumble) + up * Math.sin(tumble);
		double raised = up * Math.cos(tumble) - along * Math.sin(tumble);
		return camera.turn(forward * headingEast + aside * headingNorth,
			forward * headingNorth - aside * headingEast, raised);
	}

	@Override
	public double[] reflection(double[] point)
	{
		double across = point[0] * Math.cos(roll) - point[1] * Math.sin(roll);
		double up = point[0] * Math.sin(roll) + point[1] * Math.cos(roll);
		double z = point[2];
		double pitch = camera.pitch;
		return new double[] {pivot[0] + across * UNIT, pivot[1] + (up * Math.cos(pitch) - z * Math.sin(pitch)) * UNIT,
			pivot[2] + (up * Math.sin(pitch) + z * Math.cos(pitch)) * UNIT};
	}

	@Override
	public double reflectionStrength()
	{
		return strength;
	}

	@Override
	public double[] screen(double[] turned)
	{
		double away = Math.max(NEAREST, -(centre[2] + turned[2]));
		return new double[] {camera.centreX + (centre[0] + turned[0]) * camera.zoom / away,
			camera.centreY - (centre[1] + turned[1]) * camera.zoom / away};
	}

	@Override
	public boolean faces(double[] at, double[] normal)
	{
		return normal[0] * (centre[0] + at[0]) + normal[1] * (centre[1] + at[1])
			+ normal[2] * (centre[2] + at[2]) < 0;
	}

	@Override
	public double pixelsPerUnit()
	{
		return UNIT * camera.zoom / Math.max(NEAREST, -centre[2]);
	}
}
