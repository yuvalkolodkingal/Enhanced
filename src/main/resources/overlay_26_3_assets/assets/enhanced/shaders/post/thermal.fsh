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

bool isKey(vec3 c) {
    return c.r > 0.3 && c.b > 0.3 && abs(c.r - c.b) < 0.08 && c.g < c.r * 0.82;
}

// (3.28.9, Yuval: real temperatures, each thing its own) how hot a pixel is, 0 (coldest) to 1 (hottest)
float heatOf(vec3 c) {
    // a creature, drawn in the key colour (magenta; its green over its red is its own temperature, ThermalVision)
    if (isKey(c)) {
        return clamp((c.g / c.r) / 0.8, 0.0, 1.0);
    }
    float lum = dot(c, vec3(0.3, 0.59, 0.11));
    // fire, lava, glowing things: the hottest
    if (c.r > 0.8 && c.g > 0.35 && c.b < 0.42 && lum > 0.5) {
        return 0.82 + clamp((c.g - 0.35) * 0.5, 0.0, 0.18);
    }
    // snow, ice, water and the sky (blue or white): cold
    float blue = c.b - max(c.r, c.g);
    if (lum > 0.6 && c.b >= c.r - 0.02 && max(c.r, max(c.g, c.b)) - min(c.r, min(c.g, c.b)) < 0.12) {
        return 0.03 + (1.0 - lum) * 0.08;
    }
    if (blue > 0.04) {
        return clamp(0.12 - blue * 0.15, 0.03, 0.12) + lum * 0.04;
    }
    // the rest of the world: as warm as the day leaves it (darker things a little warmer, in the sun or not)
    return 0.2 + lum * 0.12;
}

vec3 ironbow(float t) {
    // (3.28.12, Yuval: like a real thermal camera) the ironbow palette: the coldest black, then deep indigo, purple,
    // red, orange, yellow and white-hot. Cold things (snow, ice, water, the undead, Iceman) come out darker than the world.
    vec3 c0 = vec3(0.00, 0.00, 0.03);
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
    if (isKey(c)) {
        // a body: its own heat in its middle, a little nearer its surroundings' at its edge (as on a real thermal camera)
        float sum = 0.0;
        for (int i = 0; i < 8; i++) {
            float a = float(i) * 0.785398;
            vec2 o = vec2(cos(a), sin(a)) * texel * 2.5;
            sum += heatOf(texture(SAMPLER, uv + o).rgb);
        }
        h = mix(h, sum / 8.0, 0.35);
    } else {
        // (3.28.12) the world's shapes stay readable, as on a real thermal camera: edges a touch warmer than flat faces
        float l = dot(c, vec3(0.3, 0.59, 0.11));
        float lx = dot(texture(SAMPLER, uv + vec2(texel.x, 0.0)).rgb, vec3(0.3, 0.59, 0.11));
        float ly = dot(texture(SAMPLER, uv + vec2(0.0, texel.y)).rgb, vec3(0.3, 0.59, 0.11));
        h += clamp((abs(lx - l) + abs(ly - l)) * 0.25, 0.0, 0.05);
    }
    return ironbow(clamp(h, 0.0, 1.0));
}

void main() {
    fragColor = vec4(thermal(texCoord, 1.0 / InSize, InSize), 1.0);
}
