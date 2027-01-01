#version 330
#extension GL_ARB_separate_shader_objects : enable

// SkyGlass's own sky: one clear day, worked out from where you look. No pictures, no clouds, no stars (drafts: tools/dev/sky_drafts.py).
// SKY_DEPTH 0 light, 1 medium, 2 deep. FOOT, the lowest colour, is also the fog's (world/ClearSky.HORIZON).
#ifndef SKY_DEPTH
#define SKY_DEPTH 1
#endif

layout(location = 0) in vec3 look;
layout(location = 0) out vec4 fragColor;

const vec3 SUN = vec3(0.3411, 0.5446, 0.7662); // 24 degrees to the side, 33 up

#if SKY_DEPTH == 0
const vec3 C0 = vec3(0.8392, 0.9412, 0.9725), C1 = vec3(0.6471, 0.8627, 0.9333), C2 = vec3(0.3725, 0.6980, 0.8471), C3 = vec3(0.1647, 0.4235, 0.6510);
const vec3 FOOT = vec3(0.7725, 0.9137, 0.9451);
#elif SKY_DEPTH == 1
const vec3 C0 = vec3(0.7686, 0.9098, 0.9529), C1 = vec3(0.5255, 0.7765, 0.8706), C2 = vec3(0.2471, 0.5333, 0.7059), C3 = vec3(0.0863, 0.2471, 0.4196);
const vec3 FOOT = vec3(0.6863, 0.8667, 0.9216);
#else
const vec3 C0 = vec3(0.6627, 0.8471, 0.9098), C1 = vec3(0.3725, 0.6235, 0.7451), C2 = vec3(0.1529, 0.3451, 0.4980), C3 = vec3(0.0471, 0.1333, 0.2471);
const vec3 FOOT = vec3(0.5647, 0.7725, 0.8549);
#endif

vec3 straight(float h) {
    h = abs(h);
    return h < 0.12 ? mix(C0, C1, h / 0.12) : h < 0.36 ? mix(C1, C2, (h - 0.12) / 0.24) : mix(C2, C3, min((h - 0.36) / 0.59, 1.0));
}

void main() {
    vec3 d = normalize(look);
    float h = max(d.y, 0.0);
    // evenly from one colour to the next, without a band where two meet
    vec3 c = 0.1 * (straight(h - 0.09) + straight(h + 0.09)) + 0.25 * (straight(h - 0.045) + straight(h + 0.045)) + 0.3 * straight(h);
    c = pow(c, vec3(2.2)); // light adds up as light

    // a thin edge of light low in the sky, as of a far world
    float side = atan(d.x, d.z), e = asin(clamp(d.y, -1.0, 1.0)) - 0.1 - 0.035 * cos(side * 1.3 - 0.5), n = (side - 0.38) / 0.75;
    float edge = 0.30 * exp(-e * e / 0.000169) + (e < 0.0 ? 0.30 * exp(e / 0.05) : 0.22 * exp(-e / 0.02));
    c += vec3(0.820, 0.966, 1.0) * (edge * exp(-n * n) * 0.5);

    // the sun
    float a = acos(clamp(dot(d, SUN), -1.0, 1.0));
    c += vec3(0.205, 0.585, 0.892) * (0.5 * exp(-a / 0.1131) + 0.225 * exp(-a / 0.2793));
    c = mix(c, vec3(1.0, 0.983, 0.941) * (1.05 - 0.12 * a / 0.0471), 1.0 - smoothstep(0.0455, 0.0471, a));

    c = mix(c, 1.0 - 0.2 * exp((0.8 - c) / 0.2), step(0.8, c)); // the brightest parts stay soft
    c = pow(c, vec3(1.0 / 2.2));
    c = mix(FOOT, c, smoothstep(0.0, 0.09, d.y)); // the foot of the sky is exactly the fog's colour: the far land melts into it

    // half a step of grain: no rings in the soft parts
    float grain = fract(52.9829189 * fract(dot(gl_FragCoord.xy, vec2(0.06711056, 0.00583715))));
    fragColor = vec4(c + (grain - 0.5) / 255.0, 1.0);
}
