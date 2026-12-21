#version 120
// Liquid glass for the tab capsule, modelled on iOS 26.
//
// The surface is treated as a convex glass slab: flat across the middle, curving down to the
// rim over a short bevel. Light passing through the bevel is bent, so content near the edge is
// pulled in from outside the shape (with a little chromatic dispersion), while the centre stays
// clear. Two speculars run along the rim - a bright one where the light falls, a fainter one on
// the opposite side - with a lit bevel band, which is what makes it read as thick glass rather
// than a translucent sticker.
//
// backdrop = 1 draws the frosted track; backdrop = 0 draws the selection lens, which is clear at
// rest and becomes a magnifying droplet while held (dragged).
uniform sampler2D content;
uniform vec2 captureOrigin, captureSize, captureLimit, lensCenter, size;
uniform float radius, magnification, held, appear, pixelsPerUnit;
uniform float backdrop;
uniform vec3 tint;
varying vec2 local;

vec3 scene(vec2 point) {
    // Clamp to the part of the texture this frame actually copied (storage can be larger).
    return texture2D(content, clamp((point - captureOrigin) / captureSize, vec2(0.001), captureLimit - vec2(0.001))).rgb;
}

// 13-tap disc blur: centre plus two hexagonal rings, the outer rotated 30 degrees.
vec3 frosted(vec2 p, float r) {
    vec3 acc = scene(p) * 0.16;
    vec2 a = vec2(0.5 * r, 0.0);
    acc += (scene(p + a) + scene(p - a)) * 0.07;
    acc += (scene(p + vec2(0.25 * r, 0.433 * r)) + scene(p - vec2(0.25 * r, 0.433 * r))) * 0.07;
    acc += (scene(p + vec2(-0.25 * r, 0.433 * r)) + scene(p - vec2(-0.25 * r, 0.433 * r))) * 0.07;
    acc += (scene(p + vec2(0.0, r)) + scene(p - vec2(0.0, r))) * 0.07;
    acc += (scene(p + vec2(0.866 * r, 0.5 * r)) + scene(p - vec2(0.866 * r, 0.5 * r))) * 0.07;
    acc += (scene(p + vec2(-0.866 * r, 0.5 * r)) + scene(p - vec2(-0.866 * r, 0.5 * r))) * 0.07;
    return acc;
}

void main() {
    vec2 hs = size * 0.5;
    vec2 p = (local - 0.5) * size;
    float r = min(radius, min(hs.x, hs.y));

    // Signed distance to the rounded rect, in GUI units (negative inside).
    vec2 q = abs(p) - (hs - vec2(r));
    float d = length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - r;
    float aa = max(fwidth(d), 0.35);
    float coverage = 1.0 - smoothstep(-aa, aa, d);
    if (coverage <= 0.0) discard;

    // Outward normal of the shape (defined everywhere except the exact spine of a capsule).
    vec2 spine = p - clamp(p, -hs + vec2(r), hs - vec2(r));
    float sl = length(spine);
    vec2 n = sl > 0.0001 ? spine / sl : vec2(0.0, sign(p.y + 0.0001));

    // Bevel profile: t = 0 at the rim, 1 once inside the flat top.
    float lens = 1.0 - backdrop;
    float bevel = max(1.0, r * mix(0.55, 0.85, lens));
    float t = clamp(-d / bevel, 0.0, 1.0);
    float curve = pow(1.0 - t, 2.2);

    // Refraction: pull content in from beyond the rim, stronger for the lens and when held.
    float strength = r * mix(0.22, 0.38 + held * 0.55, lens);
    vec2 opt = vec2(n.x, -n.y);                  // GUI y is down, window y is up
    vec2 base = lensCenter + (gl_FragCoord.xy - lensCenter) / magnification;
    vec2 bend = opt * curve * strength * pixelsPerUnit;
    vec2 sp = base + bend;

    vec3 col;
    if (backdrop > 0.5) {
        col = frosted(sp, 2.4 * pixelsPerUnit);
    } else {
        // Clear glass with dispersion on the bevel; a touch of frost only when lifted.
        vec2 disp = opt * curve * r * (0.035 + held * 0.05) * pixelsPerUnit;
        vec3 clear = vec3(scene(sp + disp).r, scene(sp).g, scene(sp - disp).b);
        col = held > 0.01 ? mix(clear, frosted(sp, 0.9 * pixelsPerUnit), 0.25 * (1.0 - held)) : clear;
    }

    // Vibrancy: glass deepens the colour of what is behind it.
    float lum = dot(col, vec3(0.299, 0.587, 0.114));
    col = mix(vec3(lum), col, mix(1.35, 1.15, lens));

    // Body tint: the track takes the theme's panel colour, the lens a faint white.
    col = mix(col, tint, 0.24 * backdrop);
    col = mix(col, vec3(1.0), (0.05 + held * 0.03) * lens);

    // Lighting.
    vec2 L = normalize(vec2(-0.55, -1.0));
    float key = pow(max(dot(n, L), 0.0), 2.5);
    float fill = pow(max(dot(n, -L), 0.0), 3.0);
    float rx = (d + 0.65) / 0.85;                             // pow() of a negative base is undefined
    float rim = exp(-rx * rx);                                // ~1px band just inside the edge
    float band = pow(1.0 - t, 3.0);                           // lit bevel
    float edgeBoost = mix(0.75, 1.0 + held * 0.4, lens);

    col += vec3(rim * (0.07 + key * 0.55 + fill * 0.28) * edgeBoost);
    col += vec3(band * (0.035 + key * 0.06) * edgeBoost);
    col -= vec3(band * 0.05 * max(dot(n, vec2(0.0, 1.0)), 0.0) * lens);   // underside shading
    col += vec3(0.04 * (1.0 - local.y) * smoothstep(0.0, 0.5, t));       // top sheen
    col -= vec3(0.025 * local.y * backdrop);                              // grounded bottom

    gl_FragColor = vec4(clamp(col, 0.0, 1.0), coverage * appear);
}
