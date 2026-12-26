#version 150

const int DIRECTIONS = 24;
const float TURN = 6.2831853;

uniform sampler2D Silhouette;
uniform float Unit;
uniform float Thickness;
uniform float Rim;
uniform vec2 Feet;
uniform float Span;
uniform float Share;
uniform float Born;
uniform float Heat;
uniform float Smoke;
uniform float Shake;
uniform vec3 Vein;

out vec4 fragColor;

float grain(vec2 cell) {
    vec3 mixed = fract(vec3(cell.xyx) * 0.1031);
    mixed += dot(mixed, mixed.yzx + 33.33);
    return fract((mixed.x + mixed.y) * mixed.z);
}

float patchwork(vec2 point) {
    vec2 cell = floor(point);
    vec2 share = fract(point);
    share = share * share * (3.0 - 2.0 * share);
    return mix(mix(grain(cell), grain(cell + vec2(1.0, 0.0)), share.x),
            mix(grain(cell + vec2(0.0, 1.0)), grain(cell + vec2(1.0, 1.0)), share.x), share.y);
}

float cloud(vec2 point) {
    return patchwork(point) * 0.55 + patchwork(point * 2.1 + vec2(9.0, 4.0)) * 0.3 + patchwork(point * 4.3 + vec2(21.0, 13.0)) * 0.15;
}

vec4 silhouetteAt(vec2 pixel) {
    return texelFetch(Silhouette, clamp(ivec2(pixel), ivec2(0), textureSize(Silhouette, 0) - 1), 0);
}

vec3 darkness(float smoke) {
    vec3 tone = vec3(3.0, 2.0, 7.0);
    tone = smoke > 0.38 ? vec3(10.0, 6.0, 19.0) : tone;
    tone = smoke > 0.5 ? vec3(20.0, 13.0, 36.0) : tone;
    tone = smoke > 0.6 ? vec3(35.0, 25.0, 61.0) : tone;
    tone = smoke > 0.7 ? vec3(54.0, 41.0, 92.0) : tone;
    return tone / 255.0;
}

void main() {
    vec2 here = gl_FragCoord.xy - vec2(Shake, 0.0);
    if (silhouetteAt(here).a > 0.0) {
        discard;
    }
    float reach = ceil(Thickness * 1.3 + Rim);
    float far = reach + 1.0;
    float height = 0.0;
    for (int turn = 0; turn < DIRECTIONS; turn++) {
        float angle = float(turn) * TURN / float(DIRECTIONS);
        vec2 direction = vec2(cos(angle), sin(angle));
        for (float walked = 1.0; walked < far; walked += 1.0) {
            vec4 found = silhouetteAt(here + direction * walked);
            if (found.a > 0.0) {
                far = walked;
                height = found.r;
                break;
            }
        }
    }
    vec2 point = floor((here - Feet) / Unit) * Unit / Span;
    float slow = cloud(vec2(point.x * 6.0, point.y * 5.0 - Smoke * 0.7) + 100.0);
    float level = -0.066 + Share * 1.285;
    float climbed = (Share >= 1.0 ? 1.0 : clamp((level - height + (slow - 0.5) * 0.176) / 0.165, 0.0, 1.0)) * Born;
    float thick = Thickness * (0.7 + 0.6 * slow) * mix(0.4, 1.0, climbed);
    if (climbed <= 0.0 || far > thick + Rim) {
        discard;
    }
    if (far > thick) {
        float fade = 1.0 - (far - thick) / (Rim + 1.0);
        fragColor = vec4(Vein, fade * climbed * min(1.0, 0.5 + slow * 0.5 + Heat * 0.3));
        return;
    }
    float smoke = cloud(vec2(point.x * 17.0 + 40.0, point.y * 8.0 - Smoke * 1.1) + 100.0);
    float vein = 1.0 - abs(cloud(vec2(point.x * 8.0 + 70.0, point.y * 7.0 + Smoke * 0.35) + 100.0) * 2.0 - 1.0);
    bool lit = vein > 0.93 - Heat * 0.03;
    fragColor = vec4(lit ? mix(darkness(0.65), Vein, min(1.0, 0.55 + Heat * 0.4)) : darkness(smoke), 1.0);
}
