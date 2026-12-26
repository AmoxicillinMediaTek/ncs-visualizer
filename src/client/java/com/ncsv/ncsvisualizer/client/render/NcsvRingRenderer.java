package com.ncsv.ncsvisualizer.client.render;

import com.mojang.blaze3d.vertex.PoseStack;

import com.ncsv.ncsvisualizer.client.audio.NcsvAudioEngine;
import com.ncsv.ncsvisualizer.client.audio.NcsvSpectrum;
import com.ncsv.ncsvisualizer.entity.NcsvRingEntity;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.state.CameraRenderState;

/**
 * Draws a visualizer ring.
 *
 * <p>The ring is a client side billboard: it is rotated so that it always faces
 * the camera of the player that looks at it.
 */
public class NcsvRingRenderer extends EntityRenderer<NcsvRingEntity, NcsvRingRenderState> {
	private final RenderType layer;

	public NcsvRingRenderer(EntityRendererProvider.Context context) {
		super(context);

		this.layer = RenderType.create("ncsv_ring", RenderSetup.builder(NcsvRenderPipelines.RING)
				.withTexture("Sampler0", NcsvSpectrumTexture.IDENTIFIER)
				.bufferSize(262144)
				.createRenderSetup());
	}

	@Override
	public NcsvRingRenderState createRenderState() {
		return new NcsvRingRenderState();
	}

	@Override
	public void extractRenderState(NcsvRingEntity entity, NcsvRingRenderState state, float partialTick) {
		super.extractRenderState(entity, state, partialTick);

		Minecraft client = Minecraft.getInstance();
		NcsvSpectrum spectrum = null;

		if (client.level != null) {
			spectrum = NcsvAudioEngine.getInstance()
					.sync(entity, client.level.getLevelData().getGameTime(), client);
		}

		state.spectrumRow = NcsvSpectrumTexture.getInstance()
				.update(entity.getId(), entity.getRingColor(), spectrum);

		// A slow, seamless animation phase that is derived from the age of the ring.
		state.phase = (float) ((state.ageInTicks / 400.0F) % 1.0F);
	}

	@Override
	public void submit(NcsvRingRenderState state, PoseStack poseStack, SubmitNodeCollector collector,
			CameraRenderState cameraState) {
		// Billboard: rotate the ring so that it faces the camera.
		poseStack.pushPose();
		poseStack.mulPose(cameraState.orientation);
		collector.submitCustomGeometry(poseStack, this.layer, state);
		poseStack.popPose();

		// Draws the name tag of the ring (if it has one).
		super.submit(state, poseStack, collector, cameraState);

		NcsvSpectrumTexture.getInstance().flush();
	}
}
