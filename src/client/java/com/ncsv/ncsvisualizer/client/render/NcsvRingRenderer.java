package com.ncsv.ncsvisualizer.client.render;

import com.ncsv.ncsvisualizer.client.audio.NcsvAudioEngine;
import com.ncsv.ncsvisualizer.client.audio.NcsvSpectrum;
import com.ncsv.ncsvisualizer.entity.NcsvRingEntity;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderSetup;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.entity.EntityRenderer;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.render.entity.state.EntityRenderState;
import net.minecraft.client.render.state.CameraRenderState;
import net.minecraft.client.util.math.MatrixStack;

/**
 * Draws a visualizer ring.
 *
 * <p>The ring is a client side billboard: it is rotated so that it always faces
 * the camera of the player that looks at it.
 */
public class NcsvRingRenderer extends EntityRenderer<NcsvRingEntity, NcsvRingRenderState> {
	private final RenderLayer layer;

	public NcsvRingRenderer(EntityRendererFactory.Context context) {
		super(context);

		this.layer = NcsvRenderLayers.of("ncsv_ring", RenderSetup.builder(NcsvRenderPipelines.RING)
				.texture("Sampler0", NcsvSpectrumTexture.IDENTIFIER)
				.translucent()
				.build());
	}

	@Override
	public NcsvRingRenderState createRenderState() {
		return new NcsvRingRenderState();
	}

	@Override
	public void updateRenderState(NcsvRingEntity entity, NcsvRingRenderState state, float tickProgress) {
		super.updateRenderState(entity, state, tickProgress);

		MinecraftClient client = MinecraftClient.getInstance();
		NcsvSpectrum spectrum = null;

		if (client.world != null) {
			spectrum = NcsvAudioEngine.getInstance()
					.sync(entity, client.world.getLevelProperties().getTime(), client);
		}

		state.spectrumRow = NcsvSpectrumTexture.getInstance()
				.update(entity.getId(), entity.getRingColor(), spectrum);

		// A slow, seamless animation phase that is derived from the age of the ring.
		state.phase = (float) ((state.age / 400.0F) % 1.0F);
	}

	@Override
	public void render(NcsvRingRenderState state, MatrixStack matrices, OrderedRenderCommandQueue queue,
			CameraRenderState cameraState) {
		// Billboard: rotate the ring so that it faces the camera.
		matrices.multiply(cameraState.orientation);

		queue.submitCustom(matrices, this.layer, state);

		// Draws the name tag of the ring (if it has one).
		super.render(state, matrices, queue, cameraState);

		NcsvSpectrumTexture.getInstance().flush();
	}
}
