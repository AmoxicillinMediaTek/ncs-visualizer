#version 330

uniform sampler2D Sampler0;

in vec4 vertexColor;
in float layerIndex;
in float radialFactor;
in float angleFactor;
in float spectrumRow;
in float timePhase;

out vec4 fragColor;

const float TAU = 6.283185307179586;

const float RIM_INNER = 0.86;
const float RIM_OUTER = 1.00;
const float HALO_OUTER = 1.32;
const float MESH_OUTER = 0.90;

const int BAND_COUNT = 64;
const int COLOR_COLUMN = 64;
const int GLOBAL_COLUMN = 65;

float hash21(vec2 p) {
    p = fract(p * vec2(123.34, 456.21));
    p += dot(p, p + 45.32);
    return fract(p.x * p.y);
}

float radiusOf(float layer, float radial) {
    if (layer < 0.5) {
        return mix(RIM_INNER, RIM_OUTER, radial);
    } else if (layer < 1.5) {
        return mix(RIM_OUTER, HALO_OUTER, radial);
    }

    return radial * MESH_OUTER;
}

/* Sparse sparkles that float around inside of the ring. */
float sparkleField(float angle, float normalizedRadius, float phase, float energy) {
    if (normalizedRadius > 0.88) {
        return 0.0;
    }

    vec2 grid = vec2(angle * 26.0, normalizedRadius * 8.0);
    vec2 cell = floor(grid);
    vec2 local = fract(grid);

    float seed = hash21(cell);

    if (seed < 0.60) {
        return 0.0;
    }

    vec2 center = vec2(hash21(cell + 11.37), hash21(cell + 27.71));
    float distance = length(local - center);
    float twinkle = 0.45 + 0.55 * sin(phase * TAU * 3.0 + seed * 41.0);

    return (1.0 - smoothstep(0.0, 0.11, distance)) * twinkle * (0.35 + energy * 0.85)
        * (1.0 - smoothstep(0.25, 0.92, normalizedRadius));
}

void main() {
    int row = int(spectrumRow);
    vec4 globalData = texelFetch(Sampler0, ivec2(GLOBAL_COLUMN, row), 0);

    float idle = globalData.a;
    float phase = timePhase;

    // The bass makes the whole ring breathe.
    float scale = 1.0 + globalData.r * 0.08;

    vec3 color = vertexColor.rgb;
    float alpha = 0.0;

    if (layerIndex < 0.5) {
        // Bright, thick outer rim.
        float middle = 1.0 - abs(radialFactor * 2.0 - 1.0);
        alpha = 0.62 + 0.38 * middle;
        color *= 1.10 + globalData.r * 0.55;
    } else if (layerIndex < 1.5) {
        // Soft outer halo.
        alpha = pow(1.0 - radialFactor, 2.6) * 0.50;
        color *= 0.85;
    } else {
        // Fine particle mesh with a wavy inner edge.
        float angle = clamp(angleFactor, 0.0, 0.999999);
        int band = int(floor(angle * float(BAND_COUNT)));
        vec4 bandData = texelFetch(Sampler0, ivec2(band, row), 0);

        float wave = 0.0;

        if (idle > 0.5) {
            // Gentle idle animation when nothing is playing.
            wave = 0.09 * (0.5 + 0.5 * (sin(angle * TAU * 3.0 + phase * TAU * 5.0) * 0.65
                + sin(angle * TAU * 7.0 - phase * TAU * 3.0) * 0.35));
        } else {
            // The spectrum pushes the edge in and out.
            wave = 0.05 * bandData.r
                + 0.10 * bandData.b
                + 0.045 * (0.5 + 0.5 * sin(angle * TAU * 5.0 + phase * TAU * 7.0)) * globalData.g;
        }

        // The edge must never reach beyond the mesh geometry.
        wave = clamp(wave, 0.0, 0.30);

        float edgeRadius = MESH_OUTER * scale * (1.0 - wave);
        float radius = radiusOf(layerIndex, radialFactor) * scale;
        float normalized = radius / max(edgeRadius, 0.0001);

        if (normalized > 1.0) {
            discard;
        }

        // Crossing lines and dots of the particle mesh.
        vec2 grid = vec2(angle * 96.0, radialFactor * 24.0);
        vec2 cell = fract(grid);
        vec2 distance = abs(cell - 0.5) * 2.0;
        float lines = max(smoothstep(0.78, 1.0, distance.x), smoothstep(0.78, 1.0, distance.y));
        float dots = 1.0 - smoothstep(0.06, 0.36, length(cell - 0.5) * 2.0);
        float pattern = max(lines * 0.50, dots * 0.90);

        float fade = smoothstep(0.16, 0.92, normalized);
        float energy = mix(0.30, 1.0, bandData.r) * mix(0.50, 1.0, globalData.b);

        alpha = pattern * fade * energy * 0.95;

        float sparkle = sparkleField(angle, normalized, phase, globalData.b);
        alpha = max(alpha, sparkle);
        color *= 1.0 + sparkle * 0.60;
    }

    fragColor = vec4(color * alpha, alpha);
}
