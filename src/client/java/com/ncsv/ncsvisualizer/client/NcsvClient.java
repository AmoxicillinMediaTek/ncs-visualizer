package com.ncsv.ncsvisualizer.client;

import com.ncsv.ncsvisualizer.NcsvEntities;
import com.ncsv.ncsvisualizer.NcsvMod;
import com.ncsv.ncsvisualizer.client.audio.NcsvAudioEngine;
import com.ncsv.ncsvisualizer.client.render.NcsvRenderPipelines;
import com.ncsv.ncsvisualizer.client.render.NcsvRingRenderer;
import com.ncsv.ncsvisualizer.util.NcsvPaths;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;

/**
 * Client side entry point of the mod.
 *
 * <p>Rendering and audio playback only exist on the client, the dedicated
 * server never loads this class.
 */
public final class NcsvClient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		NcsvPaths.ensureAudiosFolder();
		NcsvRenderPipelines.bootstrap();

		EntityRendererRegistry.register(NcsvEntities.RING, NcsvRingRenderer::new);

		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			if (client.level == null) {
				NcsvAudioEngine.getInstance().stopAll();
			} else {
				NcsvAudioEngine.getInstance().tick(client);
			}
		});

		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> NcsvAudioEngine.getInstance().stopAll());
		ClientLifecycleEvents.CLIENT_STOPPING.register(client -> NcsvAudioEngine.getInstance().shutdown());

		NcsvMod.LOGGER.info("NCS Visualizer client ready - audio folder {}", NcsvPaths.audiosFolder());
	}
}
