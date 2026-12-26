package com.ncsv.ncsvisualizer.util;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;

/**
 * Validation of the file names accepted by {@code /ncsv audio <name> <file>}.
 *
 * <p>Only plain file names inside {@code ncsv/audios} are allowed. Anything that
 * could escape that folder (path separators, {@code ..}, absolute paths, drive
 * letters) is rejected.
 */
public final class NcsvAudioFiles {
	/** Extensions the client is able to decode. */
	public static final String[] SUPPORTED_EXTENSIONS = {".ogg", ".mp3"};

	private NcsvAudioFiles() {
	}

	/**
	 * Checks whether the given user supplied name is a safe, plain file name.
	 */
	public static boolean isSafeFileName(String name) {
		if (name == null) {
			return false;
		}

		String trimmed = name.trim();

		if (trimmed.isEmpty() || trimmed.length() > 128) {
			return false;
		}

		if (trimmed.contains("/") || trimmed.contains("\\") || trimmed.contains("..") || trimmed.contains("\0")) {
			return false;
		}

		// Reject anything that is not a simple "name.extension" token.
		for (int i = 0; i < trimmed.length(); i++) {
			char c = trimmed.charAt(i);

			if (c < 0x20 || c == 0x7F || c == ':' || c == '*' || c == '?' || c == '"' || c == '<' || c == '>' || c == '|') {
				return false;
			}
		}

		return trimmed.equals(trimmed.trim()) && !trimmed.startsWith(".");
	}

	/** Whether the extension of the given file name is one we can decode. */
	public static boolean hasSupportedExtension(String name) {
		String lower = name.toLowerCase(Locale.ROOT);

		for (String extension : SUPPORTED_EXTENSIONS) {
			if (lower.endsWith(extension)) {
				return true;
			}
		}

		return false;
	}

	/**
	 * Resolves a validated file name inside the audios folder.
	 *
	 * @throws IOException when the file does not exist or is not a regular file
	 */
	public static Path resolve(String name) throws IOException {
		if (!isSafeFileName(name)) {
			throw new IOException("Invalid file name");
		}

		Path folder = NcsvPaths.audiosFolder().toRealPath();
		Path file = folder.resolve(name).normalize();

		if (!file.startsWith(folder) || !Files.isRegularFile(file)) {
			throw new IOException("File not found: " + name);
		}

		return file;
	}

	/** Lists the playable audio files that are currently present. */
	public static java.util.List<String> listAvailable() {
		java.util.List<String> result = new java.util.ArrayList<>();

		try {
			if (!Files.isDirectory(NcsvPaths.audiosFolder())) {
				return result;
			}

			try (java.util.stream.Stream<Path> stream = Files.list(NcsvPaths.audiosFolder())) {
				stream.filter(Files::isRegularFile)
						.map(p -> p.getFileName().toString())
						.filter(NcsvAudioFiles::hasSupportedExtension)
						.sorted()
						.forEach(result::add);
			}
		} catch (IOException ignored) {
			// A missing folder simply means there is nothing to play yet.
		}

		return result;
	}
}
