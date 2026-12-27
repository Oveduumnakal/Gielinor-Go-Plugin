/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import java.awt.Color;
import java.awt.Composite;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.BooleanSupplier;

/**
 * The Summary page's portrait box with its biome behind it: the loop, scaled to cover the box, a soft shadow and the
 * creature standing on it, the two layers shifting a little with the mouse. When it cannot be shown the page paints its
 * plain portrait instead. In the Field journal both are drawn in pencil, and the background moves like a
 * {@link FlipBook}; in Glass silver the background is stained glass ({@link StainedGlass}) that light moves behind, and
 * the creature is cut crystal ({@link CrystalCreature}). {@link PencilBox} makes and keeps them. Holds no RuneLite
 * types.
 */
final class SummaryScene
{
	/** Where the creature's feet stand, as a share of the box's height. */
	static final double FEET = 0.90;

	/** The most of the box's width a creature takes. */
	private static final double WIDEST = 0.65;

	/** The most of the room between the chips and the feet a creature takes. */
	private static final double TALLEST = 0.88;

	/** How much larger than the box the background is drawn, so a shifted one shows no edge. */
	private static final double OVERSCAN = 1.0 + 2 * Parallax.BACKGROUND + 0.01;

	/** Tells a creature cut in crystal from the same creature drawn in pencil. */
	private static final String CRYSTAL = "crystal";

	private static final Color SHADOW = new Color(0, 0, 0, 90);
	private static final Map<BufferedImage, Rectangle> TRIMMED = new WeakHashMap<>();

	private final BiomeTable biomes;
	private final BiomePlayer player;
	private final BooleanSupplier enabled;
	private final PencilBox pencils;
	private final Parallax parallax = new Parallax();
	private long paintedAt;

	/** What the last call painted behind the creature and where, or null for nothing that needs frosting. */
	private BufferedImage behind;
	private Rectangle behindAt;

	/**
	 * Creates the scene.
	 *
	 * @param biomes which biome each species lives in
	 * @param player plays the loops
	 * @param enabled whether the "Animated backgrounds" setting is on
	 * @param pencils makes the pictures for the Field journal and Glass silver, or null to show them as they are
	 */
	SummaryScene(BiomeTable biomes, BiomePlayer player, BooleanSupplier enabled, PencilBox pencils)
	{
		this.pencils = pencils;
		this.biomes = biomes;
		this.player = player;
		this.enabled = enabled;
	}

	/**
	 * Paints the portrait box.
	 *
	 * @param g the graphics
	 * @param ctx the frame's facts
	 * @param pictures where creature pictures are
	 * @param row the creature
	 * @param boxes the portrait box now, and the one it grows into; pictures are made for that one and shown smaller
	 *     meanwhile, as making them takes long
	 * @param top how far down the box the chips reach, which the creature stays under
	 * @param bob how far up the creature is drawn
	 * @return false when nothing was painted, so the plain portrait is wanted
	 */
	boolean paint(Graphics2D g, PageContext ctx, PortraitCache pictures, RowModel row, Rectangle2D[] boxes,
		double top, double bob, IdleStrip idle)
	{
		Rectangle2D box = boxes[0];
		behind = null;
		String biome = enabled.getAsBoolean() ? biomes.of(row.species()) : null;
		if (biome == null)
			return false;

		boolean moving = ctx.mode.loops();
		BufferedImage background = player.frame(biome, ctx.now, moving && !ctx.style.theme().paper());
		if (background == null)
			return false;

		follow(ctx, moving);
		WindowStyle st = ctx.style;
		double skew = st.pictureSkew();
		Shape clip = st.slant(box, skew);
		Shape saved = g.getClip();
		g.clip(clip);
		Object hint = g.getRenderingHint(RenderingHints.KEY_INTERPOLATION);
		g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
		Rectangle2D covered = cover(box, background.getWidth(), background.getHeight(), parallax.x(), parallax.y());
		int left = (int) Math.floor(covered.getX());
		int up = (int) Math.floor(covered.getY());
		int width = (int) Math.ceil(covered.getWidth()) + 1;
		int height = (int) Math.ceil(covered.getHeight()) + 1;
		Rectangle2D full = cover(boxes[1], background.getWidth(), background.getHeight(), 0, 0);
		int fullWidth = (int) Math.ceil(full.getWidth()) + 1;
		int fullHeight = (int) Math.ceil(full.getHeight()) + 1;
		PencilBox.Drawing drawing = !draws(ctx) ? null : st.theme().glass()
			? pencils.pane(biome, background, fullWidth, fullHeight, moving ? ctx.now : 0)
			: pencils.book(biome, fullWidth, fullHeight, moving);
		double drawn = drawing == null ? 0.0 : drawing.shown(ctx.now);
		if (drawn < 1.0)
		{
			Composite under = PageContext.fade(g, st.theme().glass() ? 1.0 - drawn : 1.0);
			g.drawImage(background, left, up, width, height, null);
			g.setComposite(under);
		}

		if (drawn > 0.0)
		{
			Composite under = PageContext.fade(g, drawn);
			g.drawImage(drawing.now(ctx.now, moving), left, up, width, height, null);
			g.setComposite(under);
		}

		if (st.theme().glass())
		{
			behind = drawn > 0.5 ? drawing.at(0) : background;
			behindAt = new Rectangle(left, up, width, height);
		}

		if (hint != null)
			g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, hint);

		creature(g, ctx, pictures, row, boxes, new double[] {top, bob}, idle);
		g.setClip(saved);
		PortraitFrame.border(g, st, row, box, clip, skew, ctx.now, ctx.mode);
		return true;
	}

	/**
	 * Darkens and blurs the scene where a clear label goes, or its white text would be lost on a bright one. Only in
	 * Glass silver, whose labels are clear, and only when the last call to {@link #paint} showed a scene.
	 *
	 * @param g the graphics
	 * @param label the label's outline
	 */
	void frost(Graphics2D g, Shape label)
	{
		if (behind != null)
			FrostedPatch.paint(g, label, behind, behindAt);
	}

	/** Glides the layers toward the mouse, from the middle again after the page was away. */
	private void follow(PageContext ctx, boolean moving)
	{
		if (ctx.now - paintedAt > BiomePlayer.IDLE_MS)
			parallax.rest();

		paintedAt = ctx.now;
		Point mouse = moving ? ctx.pointer() : null;
		Rectangle body = ctx.body;
		if (mouse == null || body.width <= 0 || body.height <= 0)
		{
			if (moving)
				parallax.toward(0, 0, ctx.now);
			else
				parallax.rest();

			return;
		}

		parallax.toward(2.0 * (mouse.x - body.x) / body.width - 1, 2.0 * (mouse.y - body.y) / body.height - 1, ctx.now);
	}

	private void creature(Graphics2D g, PageContext ctx, PortraitCache pictures, RowModel row, Rectangle2D[] boxes,
		double[] topAndBob, IdleStrip idle)
	{
		int npcId = row.view().npcId();
		BufferedImage still = pictures.image(row.species(), npcId);
		BufferedImage built = still == null ? null : pictures.buildFrame(row.species(), npcId, ctx.now, ctx.mode);
		BufferedImage image = built != null ? built : idle == null ? still : idle.at(ctx.now);
		if (image == null)
			return;

		double fade = built != null || idle != null ? 1.0 : pictures.alpha(row.species(), npcId, ctx.now, ctx.mode);
		Composite saved = PageContext.fade(g, fade);
		Rectangle shape = built != null ? trimmed(still) : idle == null ? trimmed(image) : idle.shape();
		Placed at = placed(boxes[0], topAndBob, shape, image.getWidth());
		boolean glass = ctx.style.theme().glass();
		PencilBox.Drawing drawing = glass ? crystal(ctx, pictures, row, idle,
			placed(boxes[1], topAndBob, shape, image.getWidth()).side)
			: drawing(ctx, row, still, idle, boxes[1], topAndBob[0]);
		if (built != null && drawing != null)
			drawing.hide(ctx.now);

		double drawn = drawing == null ? 0.0 : drawing.shown(ctx.now);
		if (drawn < 1.0)
		{
			shadow(g, at);
			Composite under = PageContext.fade(g, glass ? 1.0 - drawn : 1.0);
			BufferedImage shown = row.desaturated() ? PortraitFrame.grey(image) : image;
			if (built != null || idle != null)
				PortraitFrame.scaled(g, shown, at.left, at.up, at.side);
			else
				CrispImages.draw(g, shown, at.left, at.up, at.side);

			g.setComposite(under);
		}

		if (drawn > 0.0)
		{
			boolean moves = !glass && idle != null && drawing.size() == idle.size();
			BufferedImage shown = drawing.at(moves ? idle.indexAt(ctx.now) : 0);
			Composite under = PageContext.fade(g, drawn);
			if (drawn >= 1.0)
				shadow(g, at);

			int side = (int) Math.round(at.side);
			g.drawImage(row.desaturated() && !glass ? PortraitFrame.grey(shown) : shown, (int) Math.round(at.left),
				(int) Math.round(at.up), side, side, null);
			g.setComposite(under);
		}

		g.setComposite(saved);
	}

	/** Gives the creature cut in crystal, or null while its shape is not known. */
	private PencilBox.Drawing crystal(PageContext ctx, PortraitCache pictures, RowModel row, IdleStrip idle,
		double side)
	{
		if (!draws(ctx))
			return null;

		String species = row.species();
		int npcId = row.view().npcId();
		boolean moves = idle != null && !idle.poses().isEmpty();
		List<PortraitPainter.Mesh> shapes = moves ? idle.poses()
			: Collections.singletonList(pictures.shape(species, npcId));
		if (shapes.get(0) == null)
			return null;

		Object key = Arrays.asList(CRYSTAL, species, npcId, row.desaturated());
		return pencils.crystal(key, shapes, (int) Math.round(side), moves ? idle.indexAt(ctx.now) : 0,
			ctx.mode.loops() ? ctx.now : 0, row.desaturated());
	}

	/** Gives the creature drawn in pencil, or null where it is shown as it is. */
	private PencilBox.Drawing drawing(PageContext ctx, RowModel row, BufferedImage still, IdleStrip idle,
		Rectangle2D box, double top)
	{
		if (!draws(ctx) || !ctx.style.theme().paper() || still == null && idle == null)
			return null;

		List<BufferedImage> all = idle == null ? Collections.singletonList(still) : idle.pictures();
		Rectangle shape = idle == null ? trimmed(still) : idle.shape();
		double side = placed(box, new double[] {top, 0}, shape, all.get(0).getWidth()).side;
		Object key = Arrays.asList(row.species(), row.view().npcId(), all.size());
		return pencils.creature(key, all, (int) Math.round(side));
	}

	/** Tells whether the pictures are made over: in two of the themes, but not where only the page's ink is wanted. */
	private boolean draws(PageContext ctx)
	{
		WindowTheme theme = ctx.style.theme();
		return pencils != null && (theme.paper() || theme.glass()) && !ctx.style.hand().inkOnly;
	}

	/** Where a creature's picture goes. */
	private static final class Placed
	{
		private final Rectangle2D stood;
		private final double left;
		private final double up;
		private final double side;

		private Placed(Rectangle2D stood, double left, double up, double side)
		{
			this.stood = stood;
			this.left = left;
			this.up = up;
			this.side = side;
		}
	}

	private Placed placed(Rectangle2D box, double[] topAndBob, Rectangle shape, int width)
	{
		double dx = parallax.x() * Parallax.BACKGROUND * Parallax.MODEL * box.getWidth();
		double dy = parallax.y() * Parallax.BACKGROUND * Parallax.MODEL * box.getHeight();
		Rectangle2D stood = place(box, topAndBob[0], shape);
		double scale = stood.getHeight() / shape.height;
		double left = stood.getX() + dx - shape.x * scale;
		double up = stood.getY() + dy - shape.y * scale - topAndBob[1];
		stood.setRect(stood.getX() + dx, stood.getY() + dy, stood.getWidth(), stood.getHeight());
		return new Placed(stood, left, up, width * scale);
	}

	private static void shadow(Graphics2D g, Placed at)
	{
		Rectangle2D stood = at.stood;
		g.setColor(SHADOW);
		g.fill(new Ellipse2D.Double(stood.getCenterX() - stood.getWidth() * 0.4,
			stood.getMaxY() - stood.getHeight() * 0.04, stood.getWidth() * 0.8,
			Math.max(2, stood.getHeight() * 0.08)));
	}

	/**
	 * Gives where the background goes: scaled to cover the box with a little to spare, shifted against the mouse and
	 * never far enough to show an edge.
	 *
	 * @param box the portrait box
	 * @param width the background's width
	 * @param height the background's height
	 * @param mouseX the eased mouse position across, from -1 to 1
	 * @param mouseY the same, downward
	 * @return the rectangle to draw it in
	 */
	static Rectangle2D cover(Rectangle2D box, int width, int height, double mouseX, double mouseY)
	{
		double scale = Math.max(box.getWidth() / width, box.getHeight() / height) * OVERSCAN;
		double w = width * scale;
		double h = height * scale;
		return new Rectangle2D.Double(box.getCenterX() - w / 2 - mouseX * Parallax.BACKGROUND * box.getWidth(),
			box.getCenterY() - h / 2 - mouseY * Parallax.BACKGROUND * box.getHeight(), w, h);
	}

	/**
	 * Gives where the creature stands: its feet at {@link #FEET} of the box, centred, as large as fits under the chips.
	 *
	 * @param box the portrait box
	 * @param top how far down the box the chips reach
	 * @param shape the part of its picture the creature covers
	 * @return where that part goes
	 */
	static Rectangle2D place(Rectangle2D box, double top, Rectangle shape)
	{
		double feet = box.getY() + box.getHeight() * FEET;
		double room = Math.max(1, (feet - Math.max(box.getY(), top)) * TALLEST);
		double scale = Math.min(room / shape.height, box.getWidth() * WIDEST / shape.width);
		double w = shape.width * scale;
		double h = shape.height * scale;
		return new Rectangle2D.Double(box.getCenterX() - w / 2, feet - h, w, h);
	}

	/**
	 * Finds the part of a picture that is not empty.
	 *
	 * @param image the picture
	 * @return the smallest rectangle round everything seen, or the whole picture when nothing is
	 */
	static synchronized Rectangle trimmed(BufferedImage image)
	{
		Rectangle have = TRIMMED.get(image);
		if (have != null)
			return have;

		int left = image.getWidth();
		int top = image.getHeight();
		int right = -1;
		int bottom = -1;
		for (int y = 0; y < image.getHeight(); y++)
		{
			for (int x = 0; x < image.getWidth(); x++)
			{
				if (image.getRGB(x, y) >>> 24 < 32)
					continue;

				left = Math.min(left, x);
				right = Math.max(right, x);
				top = Math.min(top, y);
				bottom = Math.max(bottom, y);
			}
		}

		Rectangle found = right < 0 ? new Rectangle(0, 0, image.getWidth(), image.getHeight())
			: new Rectangle(left, top, right - left + 1, bottom - top + 1);
		TRIMMED.put(image, found);
		return found;
	}
}
