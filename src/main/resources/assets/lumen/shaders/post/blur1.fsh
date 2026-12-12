#version 330
uniform sampler2D InSampler;
uniform sampler2D PrevSampler;
in vec2 texCoord;
out vec4 fragColor;
void main() {
    vec3 now = texture(InSampler, texCoord).rgb;
    vec4 old = texture(PrevSampler, texCoord);
    float k = old.a < 0.5 ? 0.0 : 0.35;
    fragColor = vec4(mix(now, old.rgb, k), 1.0);
}
