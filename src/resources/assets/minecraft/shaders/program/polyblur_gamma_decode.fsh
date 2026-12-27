#version 120

uniform sampler2D DiffuseSampler;
uniform float InvGamma;
uniform float Boost;

const float KNEE = 0.75; // display brightness where the boost starts

varying vec2 texCoord;

void main() {
    vec3 c = texture2D(DiffuseSampler, texCoord).rgb / (32768.0 / (1.0 + Boost));
    float m = max(c.r, max(c.g, c.b));
    float knee = pow(KNEE, 1.0 / InvGamma);
    if (Boost > 0.0 && m > knee) {
        float k = Boost / ((1.0 - knee) * (1.0 - knee));
        float back = knee + (sqrt(1.0 + 4.0 * k * (m - knee)) - 1.0) / (2.0 * k);
        c *= back / m;
    }
    gl_FragColor = vec4(pow(c, vec3(InvGamma)), 1.0);
}
