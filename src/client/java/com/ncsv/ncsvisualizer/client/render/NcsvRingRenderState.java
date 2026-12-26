package com.ncsv.ncsvisualizer.client.render;

import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.entity.state.EntityRenderState;
import net.minecraft.client.util.math.MatrixStack;

/**
 * Render state of a single visualizer ring.
 *
 * <p>It doubles as the custom draw callback of the ring so that no additional
 * object has to be allocated per frame.
 */
public class NcsvRingRenderState extends EntityRenderState implements OrderedRenderCommandQueue.Custom {
	/** Row of the spectrum texture that belongs to this ring. */
	public int spectrumRow;
	/** Animation phase in the range [0, 1). */
	public float phase;

	@Override
	public void render(MatrixStack.Entry matricesEntry, VertexConsumer vertexConsumer) {
		NcsvRingGeometry.emit(matricesEntry, vertexConsumer, this.spectrumRow, this.phase);
	}
}
