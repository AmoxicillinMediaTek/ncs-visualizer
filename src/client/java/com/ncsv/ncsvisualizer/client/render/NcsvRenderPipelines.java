package com.ncsv.ncsvisualizer.client.render;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.vertex.VertexFormat;

import com.ncsv.ncsvisualizer.NcsvMod;

import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.util.Identifier;

/**
 * The render pipeline that draws the visualizer rings.
 *
 * <p>The pipeline is fully translucent and additive, never writes to the depth
 * buffer and is not affected by the world lighting in any way.
 */
public final class NcsvRenderPipelines {
	/** Pipeline used for the ring geometry. */
	public static final RenderPipeline RING = RenderPipeline.builder()
			.withLocation(Identifier.of(NcsvMod.MOD_ID, "pipeline/ring"))
			.withVertexShader(Identifier.of(NcsvMod.MOD_ID, "core/ncsv_ring"))
			.withFragmentShader(Identifier.of(NcsvMod.MOD_ID, "core/ncsv_ring"))
			.withSampler("Sampler0")
			.withVertexFormat(VertexFormats.POSITION_TEXTURE, VertexFormat.DrawMode.TRIANGLES)
			.withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST)
			.withDepthWrite(false)
			.withCull(false)
			.withBlend(com.mojang.blaze3d.pipeline.BlendFunction.ADDITIVE)
			.build();

	private NcsvRenderPipelines() {
	}

	/** Forces the class (and therefore the pipeline) to be initialised. */
	public static void bootstrap() {
		// Touching the field is enough, the pipeline is created in the static initialiser.
		RenderPipelines.getAll();
	}
}
