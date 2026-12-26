package com.ncsv.ncsvisualizer.client.render;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;

import com.ncsv.ncsvisualizer.NcsvMod;

import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;

/**
 * The render pipeline that draws the visualizer rings.
 *
 * <p>The pipeline is fully translucent and additive, never writes to the depth
 * buffer and is not affected by the world lighting in any way.
 */
public final class NcsvRenderPipelines {
	/**
	 * Pipeline used for the ring geometry.
	 *
	 * <p>{@code RenderPipelines.register(RenderPipeline)} is private in vanilla;
	 * the access widener makes it accessible so that the pipeline is added to
	 * the static pipeline list. That list is what the shader manager compiles
	 * on every resource reload, so the custom shader is loaded together with
	 * the vanilla ones.
	 */
	public static final RenderPipeline RING = RenderPipelines.register(RenderPipeline.builder()
			.withLocation(Identifier.fromNamespaceAndPath(NcsvMod.MOD_ID, "pipeline/ring"))
			.withVertexShader(Identifier.fromNamespaceAndPath(NcsvMod.MOD_ID, "core/ncsv_ring"))
			.withFragmentShader(Identifier.fromNamespaceAndPath(NcsvMod.MOD_ID, "core/ncsv_ring"))
			.withSampler("Sampler0")
			.withVertexFormat(DefaultVertexFormat.POSITION_TEX, VertexFormat.Mode.TRIANGLES)
			.withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST)
			.withDepthWrite(false)
			.withCull(false)
			.withBlend(BlendFunction.ADDITIVE)
			.build());

	private NcsvRenderPipelines() {
	}

	/** Forces the class (and therefore the pipeline) to be initialised. */
	public static void bootstrap() {
		// Touching the field is enough, the pipeline is created in the static initialiser.
		RING.getLocation();
	}
}
