#version 150

// Iron Colossi cinematic look: colour grade (filmic S-curve, teal shadows / warm highlights), soft bloom on bright
// areas, chromatic aberration kicks on big impacts, vignette, desaturation and a red edge pulse when the hull is
// failing, and a little film grain.

uniform sampler2D DiffuseSampler;
uniform vec2 InSize;
uniform float Time;
uniform float Grade;
uniform float Vignette;
uniform float Aberration;
uniform float Desat;
uniform float Danger;
uniform float Grain;
uniform float Bloom;

in vec2 texCoord;
in vec2 oneTexel;

out vec4 fragColor;

float hash(vec2 p) { return fract(sin(dot(p, vec2(12.9898, 78.233))) * 43758.5453); }
float luma(vec3 c) { return dot(c, vec3(0.299, 0.587, 0.114)); }

void main() {
    vec2 uv = texCoord;
    vec2 c = uv - 0.5;
    float r2 = dot(c, c);

    vec2 off = c * Aberration * 0.014 * (0.25 + r2 * 4.0);
    vec3 col = vec3(texture(DiffuseSampler, uv + off).r, texture(DiffuseSampler, uv).g, texture(DiffuseSampler, uv - off).b);

    if (Bloom > 0.001) {                       // cheap bloom: a wide tap ring around the pixel, bright parts only
        vec3 acc = vec3(0.0);
        for (int i = 0; i < 8; i++) {
            float a = float(i) * 0.785398;
            vec2 d = vec2(cos(a), sin(a)) * oneTexel * 6.0;
            vec3 s1 = texture(DiffuseSampler, uv + d).rgb;
            vec3 s2 = texture(DiffuseSampler, uv + d * 2.5).rgb;
            acc += max(s1 - 0.62, 0.0) + max(s2 - 0.62, 0.0) * 0.6;
        }
        col += acc / 12.0 * Bloom * 2.2;
    }

    vec3 g = col;
    g = mix(g, g * g * (3.0 - 2.0 * g), 0.4);                                   // filmic contrast
    float l = luma(g);
    g *= mix(vec3(0.90, 1.00, 1.10), vec3(1.10, 1.00, 0.88), smoothstep(0.15, 0.85, l));   // teal / orange split
    g = mix(vec3(luma(g)), g, 1.12);                                            // a touch more saturation
    col = mix(col, g, Grade);

    col = mix(col, vec3(luma(col)), Desat);

    float v = smoothstep(0.12, 0.72, r2 * 2.2);
    col *= 1.0 - Vignette * v * 0.8;
    float pulse = 0.6 + 0.4 * sin(Time * 6.2831 * 4.0);
    col = mix(col, col * vec3(1.5, 0.35, 0.3) + vec3(0.08, 0.0, 0.0), Danger * v * 0.7 * pulse);

    float n = hash(uv * InSize + fract(Time * 7.0) * vec2(97.0, 131.0)) - 0.5;
    col += n * Grain * 0.07;

    fragColor = vec4(clamp(col, 0.0, 1.0), 1.0);
}
