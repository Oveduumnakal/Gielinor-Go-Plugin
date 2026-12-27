package com.oveduumnakal.gielinorgo;

import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferInt;
import java.io.File;
import java.io.IOException;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import javax.imageio.ImageIO;

/** Saves pictures as WebP and runs of pictures as MP4, by handing the frames to ffmpeg. */
final class Clip implements AutoCloseable
{
	/** Frames a second: one frame for every two client ticks. */
	static final int RATE = 25;
	private static final String QUALITY = "25";

	private final File poster;
	private final int posterFrame;
	private final Process process;
	private final OutputStream out;
	private final int width;
	private final int height;
	private int frames;

	/**
	 * @param file the clip to write; a still is saved beside it with the same name
	 * @param width the width, which must be even
	 * @param height the height, which must be even
	 * @param posterFrame the frame that is saved as the still
	 */
	Clip(File file, int width, int height, int posterFrame) throws IOException
	{
		this(file, width, height, posterFrame, RATE);
	}

	/**
	 * @param file the clip to write; a still is saved beside it with the same name
	 * @param width the width, which must be even
	 * @param height the height, which must be even
	 * @param posterFrame the frame that is saved as the still
	 * @param rate how many frames are shown a second
	 */
	Clip(File file, int width, int height, int posterFrame, int rate) throws IOException
	{
		this.width = width;
		this.height = height;
		this.posterFrame = posterFrame;
		poster = new File(file.getParentFile(), file.getName().replace(".mp4", ".webp"));
		process = run("-f", "rawvideo", "-pix_fmt", "bgra", "-s", width + "x" + height, "-r", String.valueOf(rate),
			"-i", "-", "-an", "-c:v", "libx264", "-preset", "slow", "-crf", QUALITY, "-pix_fmt", "yuv420p",
			"-threads", "2", "-movflags", "+faststart", file.getPath());
		out = process.getOutputStream();
	}

	private static Process run(String... args) throws IOException
	{
		List<String> command = new ArrayList<>(Arrays.asList("ffmpeg", "-y", "-loglevel", "error"));
		command.addAll(Arrays.asList(args));
		return new ProcessBuilder(command).redirectError(ProcessBuilder.Redirect.INHERIT).start();
	}

	private static void finish(Process process, File file) throws IOException
	{
		try
		{
			if (process.waitFor() != 0)
				throw new IOException("ffmpeg could not write " + file);
		}
		catch (InterruptedException e)
		{
			throw new IOException(e);
		}
	}

	/** Adds the next frame. */
	void add(BufferedImage frame) throws IOException
	{
		BufferedImage plain = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
		Graphics2D g = plain.createGraphics();
		g.drawImage(frame, 0, 0, null);
		g.dispose();
		DataBufferInt buffer = (DataBufferInt) plain.getRaster().getDataBuffer();
		int[] pixels = buffer.getData();
		byte[] bytes = new byte[pixels.length * 4];
		for (int i = 0; i < pixels.length; i++)
		{
			bytes[i * 4] = (byte) pixels[i];
			bytes[i * 4 + 1] = (byte) (pixels[i] >> 8);
			bytes[i * 4 + 2] = (byte) (pixels[i] >> 16);
			bytes[i * 4 + 3] = -1;
		}

		out.write(bytes);
		if (frames++ == posterFrame)
			still(plain, poster, 82);
	}

	@Override
	public void close() throws IOException
	{
		out.close();
		finish(process, poster);
	}

	/**
	 * Saves one picture.
	 *
	 * @param picture the picture
	 * @param file the WebP file to write
	 * @param quality from 0 to 100, where 100 keeps every pixel as it is
	 */
	static void still(BufferedImage picture, File file, int quality) throws IOException
	{
		Process encoder = run("-f", "png_pipe", "-i", "-", "-c:v", "libwebp", "-lossless", quality == 100 ? "1" : "0",
			"-quality", String.valueOf(quality), "-compression_level", "6", file.getPath());
		try (OutputStream png = encoder.getOutputStream())
		{
			ImageIO.write(picture, "png", png);
		}

		finish(encoder, file);
	}
}
