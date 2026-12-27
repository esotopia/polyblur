#version 120

uniform sampler2D DiffuseSampler;
uniform float Gamma;
uniform float Boost;

const float KNEE = 0.75; // display brightness where the boost starts

varying vec2 texCoord;

void main() {
    vec3 c = pow(texture2D(DiffuseSampler, texCoord).rgb, vec3(Gamma));
    float m = max(c.r, max(c.g, c.b));
    float knee = pow(KNEE, Gamma);
    if (Boost > 0.0 && m > knee) {
        float over = (m - knee) / (1.0 - knee);
        c *= (m + Boost * over * over) / m;
    }
    // the scale keeps the brightest value inside half float range
    gl_FragColor = vec4(c * (32768.0 / (1.0 + Boost)), 1.0);
}
