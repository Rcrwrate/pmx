#version 120

uniform vec3 outlineColor;
uniform float alphaThreshold;

void main() {
    gl_FragColor = vec4(outlineColor, 1.0);
}
