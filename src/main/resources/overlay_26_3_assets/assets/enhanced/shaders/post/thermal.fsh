#version 330
#extension GL_ARB_separate_shader_objects : require

uniform sampler2D InSampler;

layout(location = 0) in vec2 texCoord;

layout(std140) uniform SamplerInfo {
    vec2 OutSize;
    vec2 InSize;
};

layout(location = 0) out vec4 fragColor;

#define SAMPLER InSampler
// (Enhanced 3.27.2, Yuval: "the thermal vision to look exactly like real thermal vision") A thermal camera's picture:
// every pixel's heat shown in the ironbow palette (cold black and deep blue, purple, magenta, orange, yellow, white-hot).
// The world is cold (its heat from how bright it is, kept in the lower, blue-purple part of the palette); fire, lava and
// torches are hot; warm bodies are drawn by ThermalVision in a key colour (magenta, its green the heat) and come out
// orange to white-hot, glowing a little into the cold round them; a camera's grain and vignette over all of it.

float heatOf(vec3 c) {
    if (c.r > 0.82 && c.b > 0.82 && c.g < 0.66) {
        return 0.60 + c.g * 0.6;
    }
    float lum = dot(c, vec3(0.3, 0.59, 0.11));
    float h = 0.03 + lum * 0.28;
    if (c.r > 0.85 && c.g > 0.42 && c.b < 0.42 && lum > 0.55) {
        h = max(h, 0.64 + (c.g - 0.42) * 0.6);
    }
    return h;
}

vec3 ironbow(float t) {
    vec3 c0 = vec3(0.00, 0.00, 0.02);
    vec3 c1 = vec3(0.10, 0.02, 0.36);
    vec3 c2 = vec3(0.42, 0.02, 0.56);
    vec3 c3 = vec3(0.80, 0.08, 0.40);
    vec3 c4 = vec3(0.98, 0.42, 0.06);
    vec3 c5 = vec3(1.00, 0.82, 0.16);
    vec3 c6 = vec3(1.00, 1.00, 0.92);
    if (t < 0.18) return mix(c0, c1, t / 0.18);
    if (t < 0.36) return mix(c1, c2, (t - 0.18) / 0.18);
    if (t < 0.54) return mix(c2, c3, (t - 0.36) / 0.18);
    if (t < 0.70) return mix(c3, c4, (t - 0.54) / 0.16);
    if (t < 0.86) return mix(c4, c5, (t - 0.70) / 0.16);
    return mix(c5, c6, clamp((t - 0.86) / 0.14, 0.0, 1.0));
}

vec3 thermal(vec2 uv, vec2 texel, vec2 size) {
    float h = heatOf(texture(SAMPLER, uv).rgb);
    float glow = 0.0;
    for (int i = 0; i < 8; i++) {
        float a = float(i) * 0.785398;
        vec2 o = vec2(cos(a), sin(a)) * texel * 3.0;
        glow = max(glow, heatOf(texture(SAMPLER, uv + o).rgb));
    }
    if (glow > 0.6 && glow > h) {
        h = mix(h, glow, 0.6);
    }
    float n = fract(sin(dot(floor(uv * size), vec2(12.9898, 78.233))) * 43758.5453);
    h += (n - 0.5) * 0.03;
    vec2 d = uv - 0.5;
    float vignette = 1.0 - dot(d, d) * 0.7;
    return ironbow(clamp(h, 0.0, 1.0)) * vignette;
}

void main() {
    fragColor = vec4(thermal(texCoord, 1.0 / InSize, InSize), 1.0);
}
