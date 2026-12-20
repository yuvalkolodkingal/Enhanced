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
// orange to white-hot (3.27.7, Yuval: just the shapes, no strange effects: no grain, glow or vignette).

float heatOf(vec3 c) {
    // the warm key (magenta, its green the heat), by its proportions: some versions draw it a little dimmer
    if (c.r > 0.45 && c.b > 0.45 && abs(c.r - c.b) < 0.08 && c.g < c.r * 0.8) {
        return 0.60 + (c.g / c.r) * 0.6;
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
    vec3 c = texture(SAMPLER, uv).rgb;
    if (c.r < 0.15 && c.g > 0.45 && abs(c.g - c.b) < 0.08) {
        // (3.27.7) the cold key: a spirit out of its body shows as an icy shape
        return vec3(0.42, 0.82, 1.0);
    }
    float h = heatOf(c);
    if (h >= 0.6) {
        // a warm body: hottest in its middle, a little cooler at its edge (as a body is on a real thermal camera)
        float sum = 0.0;
        for (int i = 0; i < 8; i++) {
            float a = float(i) * 0.785398;
            vec2 o = vec2(cos(a), sin(a)) * texel * 2.5;
            sum += heatOf(texture(SAMPLER, uv + o).rgb);
        }
        h = mix(h, sum / 8.0, 0.5);
    }
    return ironbow(clamp(h, 0.0, 1.0));
}

void main() {
    fragColor = vec4(thermal(texCoord, 1.0 / InSize, InSize), 1.0);
}
