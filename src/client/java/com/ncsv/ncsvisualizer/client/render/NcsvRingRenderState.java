package com.ncsv.ncsvisualizer.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.state.EntityRenderState;

/**
 * Render state of a single visualizer ring.
 *
 * <p>It doubles as the custom draw callback of the ring so that no additional
 * object has to be allocated per frame.
 */
public class NcsvRingRenderState extends EntityRenderState implements SubmitNodeCollector.CustomGeometryRenderer {
	/** Row of the spectrum texture that belongs to this ring. */
	public int spectrumRow;
	/** Animation phase in the range [0, 1). */
	public float phase;

	@Override
	public void render(PoseStack.Pose pose, VertexConsumer vertexConsumer) {
		NcsvRingGeometry.emit(pose, vertexConsumer, this.spectrumRow, this.phase);
	}
}
