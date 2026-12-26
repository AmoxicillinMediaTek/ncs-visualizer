package com.ncsv.ncsvisualizer.util;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import net.fabricmc.loader.api.FabricLoader;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Resolves the {@code <gameDir>/ncsv/audios} folder that holds the local audio
 * files played by the visualizer rings.
 */
public final class NcsvPaths {
	private static final Logger LOGGER = LoggerFactory.getLogger("NCS Visualizer");

	private NcsvPaths() {
	}

	/** Root folder of the mod, {@code <gameDir>/ncsv}. */
	public static Path modFolder() {
		return FabricLoader.getInstance().getGameDir().resolve("ncsv");
	}

	/** Folder that holds the audio files, {@code <gameDir>/ncsv/audios}. */
	public static Path audiosFolder() {
		return modFolder().resolve("audios");
	}

	/**
	 * Creates {@code <gameDir>/ncsv/audios} if it does not exist yet. Safe to call
	 * repeatedly and from several threads.
	 */
	public static void ensureAudiosFolder() {
		Path folder = audiosFolder();

		try {
			Files.createDirectories(folder);
		} catch (IOException e) {
			LOGGER.error("Could not create the audio folder {}", folder, e);
		}
	}
}
