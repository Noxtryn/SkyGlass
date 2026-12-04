#version 330
#extension GL_ARB_separate_shader_objects : require

uniform sampler2D InSampler;
uniform sampler2D SceneDepthSampler;
layout(std140) uniform SkyGlassVisuals {
    vec4 Grade;  // saturation, contrast, exposure in stops, temperature
    vec4 Motion; // horizontal travel, vertical travel, edge protection, quality
    vec4 Detail; // vibrance, vignette, local sharpening, reserved
};

layout(location = 0) in vec2 texCoord;
layout(location = 0) out vec4 fragColor;

const vec3 LUMA = vec3(0.2126, 0.7152, 0.0722);

float edgeWeight(float centerDepth, float sampleDepth, vec3 center, vec3 sampleColor) {
    // Minecraft uses reversed depth. Comparing relative depth keeps this useful over long distances.
    float depthChange = abs(centerDepth - sampleDepth) / max(max(centerDepth, sampleDepth), 0.00002);
    float colorChange = abs(dot(center - sampleColor, LUMA));
    float edge = max(smoothstep(0.025, 0.16, depthChange), 0.7 * smoothstep(0.12, 0.48, colorChange));
    return 1.0 - clamp(Motion.z, 0.0, 1.0) * edge;
}

vec3 cameraFilter(vec3 center, vec2 motion, vec2 pixel) {
    if (length(motion / pixel) < 0.65) return center;
    int pairs = Motion.w < 0.5 ? 2 : Motion.w < 1.5 ? 4 : 6;
    float centerDepth = texture(SceneDepthSampler, texCoord).r;
    vec3 sum = center;
    float weight = 1.0;
    for (int i = 1; i <= pairs; ++i) {
        float offset = float(i) / float(pairs);
        float envelope = exp(-2.2 * offset * offset);
        for (int sign = -1; sign <= 1; sign += 2) {
            vec2 uv = clamp(texCoord + motion * offset * float(sign), pixel * 0.5, 1.0 - pixel * 0.5);
            vec3 color = texture(InSampler, uv).rgb;
            float w = envelope * edgeWeight(centerDepth, texture(SceneDepthSampler, uv).r, center, color);
            sum += color * w;
            weight += w;
        }
    }
    float chroma = max(max(center.r, center.g), center.b) - min(min(center.r, center.g), center.b);
    return mix(sum / weight, center, 0.6 * smoothstep(0.55, 0.9, chroma));
}

void main() {
    vec4 center = texture(InSampler, texCoord);
    vec2 pixel = 1.0 / vec2(textureSize(InSampler, 0));
    vec3 rgb = cameraFilter(center.rgb, Motion.xy, pixel);
    if (Detail.z > 0.001 && length(Motion.xy / pixel) < 1.5) {
        vec3 neighbors = (texture(InSampler, texCoord + vec2(pixel.x, 0)).rgb
                        + texture(InSampler, texCoord - vec2(pixel.x, 0)).rgb
                        + texture(InSampler, texCoord + vec2(0, pixel.y)).rgb
                        + texture(InSampler, texCoord - vec2(0, pixel.y)).rgb) * 0.25;
        rgb += clamp(center.rgb - neighbors, -0.18, 0.18) * Detail.z;
    }

    rgb = clamp(rgb * exp2(Grade.z), 0.0, 1.0);
    rgb = (rgb - 0.5) * Grade.y + 0.5;
    float luma = clamp(dot(rgb, LUMA), 0.0, 1.0);
    // More split tone in shadows and less in highlights, keeping whites neutral.
    rgb += Grade.w * (1.0 - luma) * vec3(0.11, 0.012, -0.11);
    float chroma = clamp(max(max(rgb.r, rgb.g), rgb.b) - min(min(rgb.r, rgb.g), rgb.b), 0.0, 1.0);
    rgb = mix(vec3(dot(rgb, LUMA)), rgb, Grade.x * (1.0 + Detail.x * (1.0 - chroma)));
    vec2 distanceFromCenter = abs(texCoord - 0.5) * 2.0;
    float vignette = smoothstep(0.40, 1.42, length(distanceFromCenter));
    fragColor = vec4(clamp(rgb * (1.0 - Detail.y * vignette), 0.0, 1.0), center.a);
}
