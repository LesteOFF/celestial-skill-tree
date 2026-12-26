#version 150

uniform sampler2D Sampler0;
uniform vec4 ColorModulator;

in vec2 texCoord;
in vec4 soul;

out vec4 fragColor;

const float TONE_STEP = 40.0 / 255.0;

vec3 toneColor(int tone) {
    if (tone == 0) return vec3(6.0, 3.0, 13.0) / 255.0;
    if (tone == 1) return vec3(14.0, 8.0, 29.0) / 255.0;
    if (tone == 2) return vec3(26.0, 16.0, 52.0) / 255.0;
    if (tone == 3) return mix(vec3(26.0, 16.0, 52.0) / 255.0, soul.rgb, 0.32);
    if (tone == 4) return mix(vec3(20.0, 12.0, 40.0) / 255.0, soul.rgb, 0.62);
    if (tone == 5) return mix(soul.rgb, vec3(1.0), 0.1);
    return mix(soul.rgb, vec3(1.0), 0.72);
}

void main() {
    vec4 stored = texture(Sampler0, texCoord);
    if (stored.a == 0.0) {
        discard;
    }
    fragColor = vec4(toneColor(int(stored.r / TONE_STEP + 0.5)), stored.a * soul.a) * ColorModulator;
}
