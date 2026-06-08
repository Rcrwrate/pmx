#version 120

attribute vec3 position;
attribute vec3 normal;
attribute vec2 uv0;
attribute vec2 uv1;

varying vec2 texCoord;
varying vec2 lightCoord;
varying vec3 worldNormal;
varying vec3 worldPos;

uniform mat4 projMat;
uniform mat4 modelViewMat;
uniform vec3 lightDirection;

void main() {
    vec4 worldPosition = modelViewMat * vec4(position, 1.0);
    gl_Position = projMat * worldPosition;
    
    texCoord = uv0;
    lightCoord = uv1;
    worldNormal = normalize(mat3(modelViewMat) * normal);
    worldPos = worldPosition.xyz;
}
