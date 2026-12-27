#version 120

uniform sampler2D DiffuseSampler;
uniform sampler2D DepthSampler;

varying vec2 texCoord;

uniform float Reproj00;
uniform float Reproj01;
uniform float Reproj02;
uniform float Reproj10;
uniform float Reproj11;
uniform float Reproj12;
uniform float Reproj20;
uniform float Reproj21;
uniform float Reproj22;
uniform float OffsetX;
uniform float OffsetY;
uniform float OffsetZ;
uniform float DepthScale;
uniform float DepthBias;
uniform float VelScale;
uniform float Intensity;
uniform float MaxSamples;
uniform float Threshold;
uniform float View00;
uniform float View01;
uniform float View02;
uniform float View10;
uniform float View11;
uniform float View12;
uniform float View20;
uniform float View21;
uniform float View22;
uniform float Eye0;
uniform float Eye1;
uniform float Eye2;
uniform float TanX;
uniform float TanY;
uniform float HasPlayer;
uniform float Stage;
uniform float Softness;
uniform float Trail;
uniform float BoxLeft;
uniform float BoxRight;
uniform float BoxBottom;
uniform float BoxTop;

uniform vec2 InSize;

#define Reproj mat3(Reproj00, Reproj10, Reproj20, Reproj01, Reproj11, Reproj21, Reproj02, Reproj12, Reproj22)

// true for pixels that must stay sharp and must not be smeared into their surroundings
bool masked(vec2 uv) {
    if (HasPlayer < 0.5) return false;
    if (uv.x < BoxLeft || uv.x > BoxRight || uv.y < BoxBottom || uv.y > BoxTop) return false;
    float depth = texture2D(DepthSampler, uv).r;
    if (depth >= 1.0) return false;
    float dist = 1.0 / (depth * DepthScale + DepthBias);
    vec3 v = vec3((uv * 2.0 - 1.0) * vec2(TanX, TanY) * dist, -dist) - vec3(Eye0, Eye1, Eye2);
    vec3 w = vec3(dot(vec3(View00, View01, View02), v),
                  dot(vec3(View10, View11, View12), v),
                  dot(vec3(View20, View21, View22), v));
    // a box around the player; it starts just above the feet so the floor still blurs
    return abs(w.x) < 0.65 && abs(w.z) < 0.65 && w.y > 0.02 && w.y < 2.15;
}

void main() {
    vec2 inset = 0.5 / max(InSize, vec2(1.0));
    vec2 ndc = texCoord * 2.0 - 1.0;
    vec3 prev = Reproj * vec3(ndc, 1.0);

    vec3 offset = vec3(OffsetX, OffsetY, OffsetZ);
    if (dot(offset, offset) > 0.0) {
        float depth = texture2D(DepthSampler, texCoord).r;
        // the sky doesn't write depth and is too far away to shift
        if (depth < 1.0) {
            prev += offset * (depth * DepthScale + DepthBias);
        }
    }

    // first and second order of the camera's motion, so trails follow arcs
    vec3 point = vec3(ndc, 1.0);
    vec3 a = prev - point;
    vec3 b = Reproj * a - a;
    vec2 vel = (ndc - prev.xy / max(prev.z, 1e-4)) * VelScale;

    float len = length(vel);
    float pixels = length(vel * InSize);
    float limit = len > Intensity ? Intensity / len : 1.0;
    pixels *= limit;
    // fade in between one and two thresholds so the blur does not pop on and off
    float amount = Threshold > 0.0 ? smoothstep(Threshold, Threshold * 2.0, pixels) : 1.0;
    pixels *= amount;
    if (len < 1e-5 || pixels < 0.5 || masked(texCoord)) {
        gl_FragColor = vec4(texture2D(DiffuseSampler, texCoord).rgb, 1.0);
        return;
    }
    float reach = -2.0 * VelScale * limit * amount;

    // Two passes of about sqrt(length) samples each give one sample per pixel without noise.
    // The first fills the gap between two samples of the second.
    int n = int(clamp(ceil(sqrt(pixels * (1.0 + Trail))) + 1.0, 2.0, MaxSamples));
    vec3 acc = vec3(0.0);
    float total = 0.0;
    for (int i = 0; i < n; i++) {
        float u = (float(i) + 0.5) / float(n) - 0.5;
        float span = 1.0 + Trail; // a fading tail needs more length to read as long
        float w = 1.0;
        float t = u * span / float(n);
        if (Stage > 0.5) {
            float even = clamp((0.5 - abs(u)) / max(0.5 * Softness, 1e-4), 0.0, 1.0);
            float comet = (0.5 - u) * (0.5 - u); // brightest where the thing is now
            w = mix(even, comet, Trail);
            t = u * span + Trail; // slides from centred to entirely behind
        }
        float at = reach * t;
        vec3 q = point + a * at + b * (0.5 * at * at);
        vec2 uv = q.xy / max(q.z, 1e-4) * 0.5 + 0.5;
        // Keep colour and depth taps inside the outer texel centres even on GL_CLAMP.
        uv = clamp(uv, inset, vec2(1.0) - inset);
        if (masked(uv)) continue;
        acc += texture2D(DiffuseSampler, uv).rgb * w;
        total += w;
    }

    gl_FragColor = vec4(total > 0.0 ? acc / total : texture2D(DiffuseSampler, texCoord).rgb, 1.0);
}
