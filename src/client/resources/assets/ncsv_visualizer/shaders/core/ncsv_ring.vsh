#version 330

#moj_import <minecraft:dynamictransforms.glsl>
#moj_import <minecraft:projection.glsl>

in vec3 Position;
in vec2 UV0;

uniform sampler2D Sampler0;

out vec4 vertexColor;
out float layerIndex;
out float radialFactor;
out float angleFactor;
out float spectrumRow;
out float timePhase;

const float TAU = 6.283185307179586;

const float RIM_INNER = 0.86;
const float RIM_OUTER = 1.00;
const float HALO_OUTER = 1.32;
const float MESH_OUTER = 0.90;

const int COLOR_COLUMN = 64;
const int GLOBAL_COLUMN = 65;

float radiusOf(float layer, float radial) {
    if (layer < 0.5) {
        return mix(RIM_INNER, RIM_OUTER, radial);
    } else if (layer < 1.5) {
        return mix(RIM_OUTER, HALO_OUTER, radial);
    }

    return radial * MESH_OUTER;
}

void main() {
    float radial = Position.x;
    float angle = Position.y;
    float layer = Position.z;
    float row = UV0.x;

    spectrumRow = row;
    layerIndex = layer;
    radialFactor = radial;
    angleFactor = angle;
    timePhase = UV0.y;

    vec4 colorData = texelFetch(Sampler0, ivec2(COLOR_COLUMN, int(row)), 0);
    vec4 globalData = texelFetch(Sampler0, ivec2(GLOBAL_COLUMN, int(row)), 0);

    // The bass makes the whole ring breathe.
    float scale = 1.0 + globalData.r * 0.08;

    float radius = radiusOf(layer, radial) * scale;
    float a = angle * TAU;

    vec3 position = vec3(cos(a) * radius, sin(a) * radius, 0.0);

    gl_Position = ProjMat * ModelViewMat * vec4(position, 1.0);

    vertexColor = colorData * ColorModulator;
}
