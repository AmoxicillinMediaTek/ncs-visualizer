package com.ncsv.ncsvisualizer.util;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Named colours that can be used with {@code /ncsv create <name> <color>} plus a
 * hex ({@code #RRGGBB}) fallback.
 */
public final class NcsvColors {
	/** Default ring colour: bright neon yellow. */
	public static final int DEFAULT = 0xFFFF33;

	private static final Map<String, Integer> NAMED = new LinkedHashMap<>();

	static {
		NAMED.put("yellow", 0xFFFF33);
		NAMED.put("gold", 0xFFC83D);
		NAMED.put("orange", 0xFF8A1F);
		NAMED.put("red", 0xFF2D2D);
		NAMED.put("pink", 0xFF5CC8);
		NAMED.put("magenta", 0xE14BFF);
		NAMED.put("purple", 0x9B3BFF);
		NAMED.put("violet", 0x7A5CFF);
		NAMED.put("blue", 0x2D7BFF);
		NAMED.put("cyan", 0x22E0FF);
		NAMED.put("aqua", 0x2BFFD5);
		NAMED.put("green", 0x39FF6A);
		NAMED.put("lime", 0x9BFF2D);
		NAMED.put("white", 0xFFFFFF);
		NAMED.put("black", 0x101010);
	}

	private NcsvColors() {
	}

	/**
	 * Parses a colour name or a {@code #RRGGBB} hex string.
	 *
	 * @return the packed RGB value or {@code -1} when the input is not a valid colour
	 */
	public static int parse(String input) {
		if (input == null) {
			return -1;
		}

		String value = input.trim().toLowerCase(Locale.ROOT);

		if (value.isEmpty()) {
			return -1;
		}

		Integer named = NAMED.get(value);

		if (named != null) {
			return named;
		}

		if (value.startsWith("#")) {
			value = value.substring(1);
		}

		if (value.length() != 6) {
			return -1;
		}

		try {
			return Integer.parseInt(value, 16) & 0xFFFFFF;
		} catch (NumberFormatException e) {
			return -1;
		}
	}

	/** All colour names understood by {@link #parse(String)}. */
	public static Iterable<String> names() {
		return NAMED.keySet();
	}
}
