package com.oveduumnakal.gielinorgo;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import net.runelite.cache.ConfigType;
import net.runelite.cache.IndexType;
import net.runelite.cache.definitions.FrameDefinition;
import net.runelite.cache.definitions.FramemapDefinition;
import net.runelite.cache.definitions.ModelDefinition;
import net.runelite.cache.definitions.NpcDefinition;
import net.runelite.cache.definitions.ObjectDefinition;
import net.runelite.cache.definitions.SequenceDefinition;
import net.runelite.cache.definitions.loaders.FrameLoader;
import net.runelite.cache.definitions.loaders.FramemapLoader;
import net.runelite.cache.definitions.loaders.ModelLoader;
import net.runelite.cache.definitions.loaders.NpcLoader;
import net.runelite.cache.definitions.loaders.ObjectLoader;
import net.runelite.cache.definitions.loaders.SequenceLoader;
import net.runelite.cache.fs.Archive;
import net.runelite.cache.fs.FSFile;
import net.runelite.cache.fs.Store;

/**
 * Reads creatures and scenery out of a copy of the game's cache, so the feature page can show them without a running
 * game. It never writes to the cache.
 */
final class CacheModels implements AutoCloseable
{
	/** The colour given to faces the game covers with a picture, which on the scenery used here are all leaves. */
	private static final short LEAVES = (short) (17 << 10 | 4 << 7 | 44);

	private final Store store;
	private final Map<Integer, FrameDefinition[]> frames = new HashMap<>();

	/**
	 * @param folder the folder with the {@code main_file_cache} files
	 */
	CacheModels(File folder) throws IOException
	{
		store = new Store(folder);
		store.load();
	}

	@Override
	public void close() throws IOException
	{
		store.close();
	}

	/**
	 * @param npc the NPC's id
	 * @return the creature, standing as its model was made
	 */
	SceneModel npc(int npc) throws IOException
	{
		byte[] data = config(ConfigType.NPC, npc);
		NpcDefinition def = new NpcLoader().configureForRevision(revision(ConfigType.NPC)).load(npc, data);
		List<ModelDefinition> parts = new ArrayList<>();
		for (int id : def.models)
		{
			ModelDefinition part = model(id);
			for (int i = 0; def.recolorToFind != null && i < def.recolorToFind.length; i++)
				part.recolor(def.recolorToFind[i], def.recolorToReplace[i]);

			parts.add(part);
		}

		return new SceneModel(def.name, merge(parts), def.size, def.widthScale / 128.0, def.heightScale / 128.0,
			def.ambient, def.contrast);
	}

	/**
	 * @param object the id of a piece of scenery
	 * @return its first model
	 */
	SceneModel object(int object) throws IOException
	{
		ObjectDefinition def = new ObjectLoader().configureForRevision(revision(ConfigType.OBJECT))
			.load(object, config(ConfigType.OBJECT, object));
		ModelDefinition part = model(def.getObjectModels()[0]);
		for (int i = 0; def.getRecolorToFind() != null && i < def.getRecolorToFind().length; i++)
			part.recolor(def.getRecolorToFind()[i], def.getRecolorToReplace()[i]);

		return new SceneModel(def.getName(), merge(Arrays.asList(part)), 1, def.getModelSizeX() / 128.0,
			def.getModelSizeHeight() / 128.0, def.getAmbient(), def.getContrast());
	}

	/**
	 * @param look a move's projectile
	 * @return its model in its own colours
	 */
	SceneModel projectile(ProjectileLook look) throws IOException
	{
		ModelDefinition part = model(look.modelId());
		for (int i = 0; i < look.recolorFrom().length; i++)
			part.recolor(look.recolorFrom()[i], look.recolorTo()[i]);

		return new SceneModel(look.name(), merge(Arrays.asList(part)), 1, 1, 1,
			look.ambient() - ProjectileLook.BASE_AMBIENT, look.contrast() - ProjectileLook.BASE_CONTRAST);
	}

	/**
	 * @param id the animation's id
	 * @return the animation's frames and how long each is shown, or null for one made in the game's newer way
	 */
	Motion motion(int id) throws IOException
	{
		if (id < 0)
			return null;

		SequenceDefinition def = new SequenceLoader().configureForRevision(revision(ConfigType.SEQUENCE))
			.load(id, config(ConfigType.SEQUENCE, id));
		if (def.frameIDs == null)
			return null;

		List<FrameDefinition> shown = new ArrayList<>();
		for (int frame : def.frameIDs)
			shown.add(frame(frame >> 16, frame & 0xFFFF));

		return new Motion(shown, def.frameLengths);
	}

	private FrameDefinition frame(int archive, int file) throws IOException
	{
		FrameDefinition[] all = frames.get(archive);
		if (all == null)
		{
			Archive group = store.getIndex(IndexType.ANIMATIONS).getArchive(archive);
			Collection<FSFile> files = group.getFiles(store.getStorage().loadArchive(group))
				.getFiles();
			int most = files.stream()
				.mapToInt(FSFile::getFileId)
				.max()
				.orElse(0);
			all = new FrameDefinition[most + 1];
			Map<Integer, FramemapDefinition> maps = new HashMap<>();
			for (FSFile each : files)
			{
				byte[] data = each.getContents();
				int map = (data[0] & 255) << 8 | data[1] & 255;
				if (!maps.containsKey(map))
				{
					Archive bones = store.getIndex(IndexType.SKELETONS).getArchive(map);
					maps.put(map, new FramemapLoader().load(map, bones.getFiles(store.getStorage().loadArchive(bones))
						.getFiles()
						.iterator()
						.next()
						.getContents()));
				}

				all[each.getFileId()] = new FrameLoader().load(maps.get(map), each.getFileId(), data);
			}

			frames.put(archive, all);
		}

		return all[file];
	}

	private int revision(ConfigType type)
	{
		return store.getIndex(IndexType.CONFIGS)
			.getArchive(type.getId())
			.getRevision();
	}

	private byte[] config(ConfigType type, int id) throws IOException
	{
		Archive group = store.getIndex(IndexType.CONFIGS).getArchive(type.getId());
		return group.getFiles(store.getStorage().loadArchive(group))
			.findFile(id)
			.getContents();
	}

	private ModelDefinition model(int id) throws IOException
	{
		Archive group = store.getIndex(IndexType.MODELS).getArchive(id);
		return new ModelLoader().load(id, group.decompress(store.getStorage().loadArchive(group)));
	}

	/** Joins the parts of a creature, keeping the bone groups its animations move. */
	private static ModelDefinition merge(List<ModelDefinition> parts)
	{
		ModelDefinition all = new ModelDefinition();
		for (ModelDefinition part : parts)
		{
			all.vertexCount += part.vertexCount;
			all.faceCount += part.faceCount;
		}

		all.vertexX = new int[all.vertexCount];
		all.vertexY = new int[all.vertexCount];
		all.vertexZ = new int[all.vertexCount];
		all.packedVertexGroups = new int[all.vertexCount];
		all.packedTransparencyVertexGroups = new int[all.faceCount];
		all.faceIndices1 = new int[all.faceCount];
		all.faceIndices2 = new int[all.faceCount];
		all.faceIndices3 = new int[all.faceCount];
		all.faceColors = new short[all.faceCount];
		all.faceTransparencies = new byte[all.faceCount];
		all.faceRenderTypes = new byte[all.faceCount];
		all.faceRenderPriorities = new byte[all.faceCount];
		int vertices = 0;
		int faces = 0;
		for (ModelDefinition part : parts)
		{
			System.arraycopy(part.vertexX, 0, all.vertexX, vertices, part.vertexCount);
			System.arraycopy(part.vertexY, 0, all.vertexY, vertices, part.vertexCount);
			System.arraycopy(part.vertexZ, 0, all.vertexZ, vertices, part.vertexCount);
			int[][] groups = part.getVertexGroups();
			for (int group = 0; groups != null && group < groups.length; group++)
			{
				for (int vertex : groups[group])
					all.packedVertexGroups[vertices + vertex] = group;
			}

			for (int face = 0; face < part.faceCount; face++)
			{
				int at = faces + face;
				all.faceIndices1[at] = vertices + part.faceIndices1[face];
				all.faceIndices2[at] = vertices + part.faceIndices2[face];
				all.faceIndices3[at] = vertices + part.faceIndices3[face];
				boolean textured = part.faceTextures != null && part.faceTextures[face] != -1;
				all.faceColors[at] = textured ? LEAVES : part.faceColors[face];
				all.faceTransparencies[at] = part.faceTransparencies == null ? 0 : part.faceTransparencies[face];
				all.packedTransparencyVertexGroups[at] = part.packedTransparencyVertexGroups == null ? SceneModel.STEADY
					: part.packedTransparencyVertexGroups[face];
				all.faceRenderTypes[at] = part.faceRenderTypes == null ? 0 : part.faceRenderTypes[face];
				all.faceRenderPriorities[at] = part.faceRenderPriorities == null ? part.priority
					: part.faceRenderPriorities[face];
			}

			vertices += part.vertexCount;
			faces += part.faceCount;
		}

		return all;
	}

	/** An animation: its frames and how long each is shown. */
	static final class Motion
	{
		private final List<FrameDefinition> frames;
		private final int[] lengths;

		private Motion(List<FrameDefinition> frames, int[] lengths)
		{
			this.frames = frames;
			this.lengths = lengths;
		}

		/** @return how long the animation runs, in client ticks */
		int ticks()
		{
			return Arrays.stream(lengths).sum();
		}

		/**
		 * @param tick client ticks since it started; it plays over and over
		 * @return the frame shown then
		 */
		FrameDefinition at(int tick)
		{
			int left = Math.floorMod(tick, Math.max(1, ticks()));
			for (int i = 0; i < lengths.length; i++)
			{
				if (left < lengths[i])
					return frames.get(i);

				left -= lengths[i];
			}

			return frames.get(frames.size() - 1);
		}
	}
}
