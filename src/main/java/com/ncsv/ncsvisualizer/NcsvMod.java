package com.ncsv.ncsvisualizer;

import com.ncsv.ncsvisualizer.command.NcsvCommand;
import com.ncsv.ncsvisualizer.util.NcsvPaths;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.core.registries.BuiltInRegistries;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Common (client + dedicated server) entry point of the mod.
 *
 * <p>Everything that has to run on both sides lives here. Rendering and audio
 * playback are strictly client side and live in the {@code client} source set.
 */
public final class NcsvMod implements ModInitializer {
	public static final String MOD_ID = "ncsv_visualizer";
	public static final Logger LOGGER = LoggerFactory.getLogger("NCS Visualizer");

	@Override
	public void onInitialize() {
		// Touching the entity type class registers it with the vanilla registry.
		BuiltInRegistries.ENTITY_TYPE.getId(NcsvEntities.RING);

		CommandRegistrationCallback.EVENT.register((dispatcher, registry, environment) -> NcsvCommand.register(dispatcher));

		ServerLifecycleEvents.SERVER_STARTED.register(server -> {
			NcsvPaths.ensureAudiosFolder();
			NcsvMod.LOGGER.info("NCS Visualizer ready - place audio files in {}", NcsvPaths.audiosFolder());
		});
	}
}
