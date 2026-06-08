#version 120

attribute vec3 position;
attribute vec3 normal;

uniform mat4 projMat;
uniform mat4 modelViewMat;
uniform float outlineWidth;

// MMD-style outline: push vertex along normal scaled by W-coordinate depth
void main() {
    vec4 worldPos = modelViewMat * vec4(position, 1.0);
    vec3 worldNormal = normalize(mat3(modelViewMat) * normal);
    
    // Scale outline by distance for consistent on-screen width
    vec4 clipPos = projMat * worldPos;
    float depthScale = clipPos.w;
    
    // Push outward along normal
    vec3 offset = worldNormal * outlineWidth * depthScale;
    vec4 outlinePos = worldPos + vec4(offset, 0.0);
    
    gl_Position = projMat * outlinePos;
}
