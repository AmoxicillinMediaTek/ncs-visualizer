package com.ncsv.ncsvisualizer.client.render;

import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.util.math.MatrixStack;

/**
 * Static geometry of a visualizer ring.
 *
 * <p>The vertices do not contain final positions. Instead every vertex stores a
 * polar coordinate ({@code radius factor}, {@code angle}) and the layer it
 * belongs to, so that the shader can animate the ring without any CPU work.
 *
 * <p>The geometry is built once and shared by every ring.
 */
public final class NcsvRingGeometry {
	/** Angular resolution of the rim and the halo. */
	private static final int RIM_SEGMENTS = 64;
	/** Angular resolution of the inner mesh, matches the number of bands. */
	private static final int MESH_SEGMENTS = 128;
	/** Radial resolution of the inner mesh. */
	private static final int MESH_RADIAL = 4;

	/** Layer id of the bright outer rim. */
	public static final float LAYER_RIM = 0.0f;
	/** Layer id of the soft outer halo. */
	public static final float LAYER_HALO = 1.0f;
	/** Layer id of the inner particle mesh. */
	public static final float LAYER_MESH = 2.0f;

	private static final float[] POSITIONS;
	private static final int VERTEX_COUNT;

	static {
		int vertexCount = RIM_SEGMENTS * 6 * 2 + MESH_SEGMENTS * MESH_RADIAL * 6;
		float[] positions = new float[vertexCount * 3];
		int cursor = 0;

		// Bright outer rim.
		cursor = appendRing(positions, cursor, RIM_SEGMENTS, LAYER_RIM);
		// Soft outer halo.
		cursor = appendRing(positions, cursor, RIM_SEGMENTS, LAYER_HALO);
		// Inner mesh disc.
		cursor = appendMesh(positions, cursor, MESH_SEGMENTS, MESH_RADIAL);

		POSITIONS = positions;
		VERTEX_COUNT = cursor / 3;
	}

	private NcsvRingGeometry() {
	}

	/** Number of vertices of the ring. */
	public static int vertexCount() {
		return VERTEX_COUNT;
	}

	/**
	 * Writes the ring geometry into the given vertex consumer.
	 *
	 * @param entry    the matrix stack entry that positions the ring in the world
	 * @param consumer the vertex consumer of the current render layer
	 * @param row      the row of the spectrum texture that belongs to this ring
	 * @param phase    animation phase in the range [0, 1)
	 */
	public static void emit(MatrixStack.Entry entry, VertexConsumer consumer, float row, float phase) {
		for (int i = 0; i < VERTEX_COUNT; i++) {
			int p = i * 3;
			consumer.vertex(entry, POSITIONS[p], POSITIONS[p + 1], POSITIONS[p + 2]);
			consumer.texture(row, phase);
		}
	}

	/** Appends a full annulus (two triangles per segment). */
	private static int appendRing(float[] positions, int cursor, int segments, float layer) {
		for (int i = 0; i < segments; i++) {
			float angle0 = i / (float) segments;
			float angle1 = (i + 1) / (float) segments;

			// First triangle.
			cursor = appendVertex(positions, cursor, 0.0f, angle0, layer);
			cursor = appendVertex(positions, cursor, 0.0f, angle1, layer);
			cursor = appendVertex(positions, cursor, 1.0f, angle0, layer);

			// Second triangle.
			cursor = appendVertex(positions, cursor, 1.0f, angle0, layer);
			cursor = appendVertex(positions, cursor, 0.0f, angle1, layer);
			cursor = appendVertex(positions, cursor, 1.0f, angle1, layer);
		}

		return cursor;
	}

	/** Appends the polar grid of the inner mesh. */
	private static int appendMesh(float[] positions, int cursor, int segments, int radialSteps) {
		for (int i = 0; i < segments; i++) {
			float angle0 = i / (float) segments;
			float angle1 = (i + 1) / (float) segments;

			for (int j = 0; j < radialSteps; j++) {
				float radial0 = j / (float) radialSteps;
				float radial1 = (j + 1) / (float) radialSteps;

				cursor = appendVertex(positions, cursor, radial0, angle0, LAYER_MESH);
				cursor = appendVertex(positions, cursor, radial0, angle1, LAYER_MESH);
				cursor = appendVertex(positions, cursor, radial1, angle0, LAYER_MESH);

				cursor = appendVertex(positions, cursor, radial1, angle0, LAYER_MESH);
				cursor = appendVertex(positions, cursor, radial0, angle1, LAYER_MESH);
				cursor = appendVertex(positions, cursor, radial1, angle1, LAYER_MESH);
			}
		}

		return cursor;
	}

	private static int appendVertex(float[] positions, int cursor, float radial, float angle, float layer) {
		positions[cursor++] = radial;
		positions[cursor++] = angle;
		positions[cursor++] = layer;
		return cursor;
	}
}
