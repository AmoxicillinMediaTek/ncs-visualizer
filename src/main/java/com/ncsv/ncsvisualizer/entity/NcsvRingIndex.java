package com.ncsv.ncsvisualizer.entity;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;

/**
 * Server side index of all known visualizer rings.
 *
 * <p>Rings register themselves while they tick, which means every ring in a
 * loaded chunk is known. The index is keyed by the running server so that
 * single player worlds and dedicated servers never mix their rings.
 */
public final class NcsvRingIndex {
	private static final Map<MinecraftServer, Map<String, NcsvRingEntity>> BY_SERVER = new WeakHashMap<>();

	private NcsvRingIndex() {
	}

	private static Map<String, NcsvRingEntity> map(MinecraftServer server) {
		return BY_SERVER.computeIfAbsent(server, key -> new HashMap<>());
	}

	/**
	 * Adds the ring to the index. When the name is already taken by a different,
	 * still existing ring the newcomer is renamed so that names stay unique.
	 */
	public static void register(ServerLevel level, NcsvRingEntity ring) {
		MinecraftServer server = level.getServer();

		if (server == null) {
			return;
		}

		Map<String, NcsvRingEntity> rings = map(server);
		String name = ring.getRingName();

		if (name.isEmpty()) {
			name = "ring-" + ring.getId();
			ring.setRingName(name);
		}

		NcsvRingEntity existing = rings.get(name);

		if (existing == ring) {
			return;
		}

		if (existing != null && !existing.isRemoved()) {
			// Two rings with the same name exist (for example because a chunk was
			// unloaded while a second ring was created). Keep both alive but make the
			// names unique again.
			name = name + "-" + ring.getId();
			ring.setRingName(name);

			if (rings.containsKey(name)) {
				return;
			}
		}

		rings.put(name, ring);
	}

	/** Removes the ring from the index. */
	public static void unregister(NcsvRingEntity ring) {
		for (Map<String, NcsvRingEntity> rings : BY_SERVER.values()) {
			rings.values().removeIf(candidate -> candidate == ring);
		}
	}

	/** Finds a ring by its exact name. */
	public static NcsvRingEntity find(MinecraftServer server, String name) {
		Map<String, NcsvRingEntity> rings = BY_SERVER.get(server);

		if (rings == null) {
			return null;
		}

		NcsvRingEntity ring = rings.get(name);

		if (ring != null && ring.isRemoved()) {
			rings.remove(name);
			return null;
		}

		return ring;
	}

	/** Whether a ring with the given name already exists. */
	public static boolean exists(MinecraftServer server, String name) {
		return find(server, name) != null;
	}

	/** All known ring names, sorted alphabetically. */
	public static List<String> names(MinecraftServer server) {
		Map<String, NcsvRingEntity> rings = BY_SERVER.get(server);

		if (rings == null) {
			return List.of();
		}

		List<String> names = new ArrayList<>(rings.keySet());
		Collections.sort(names);
		return names;
	}

	/** Drops every ring of the given server. */
	public static void clear(MinecraftServer server) {
		BY_SERVER.remove(server);
	}
}
