#version 120

varying vec2 texCoord;
varying vec2 lightCoord;
varying vec3 worldNormal;
varying vec3 worldPos;

uniform sampler2D sampler0;
uniform vec3 lightDirection;
uniform float lightIntensity;
uniform float toonLevels;
uniform float rimLight;
uniform vec3 shadowColor;
uniform float specularIntensity;
uniform float alphaThreshold;

void main() {
    vec4 texColor = texture2D(sampler0, texCoord);
    
    // Discard fully transparent fragments
    if (texColor.a < alphaThreshold) {
        discard;
    }
    
    // Half-Lambert lighting
    vec3 lightDir = normalize(lightDirection);
    vec3 normal = normalize(worldNormal);
    float NdotL = dot(normal, lightDir);
    float halfLambert = NdotL * 0.5 + 0.5;
    
    // Toon shading - posterize lighting into discrete levels
    float toonShade = floor(halfLambert * toonLevels) / toonLevels;
    toonShade = toonShade * 0.7 + 0.3; // Keep some ambient
    
    // Rim light
    vec3 viewDir = normalize(-worldPos);
    float rim = 1.0 - max(0.0, dot(normal, viewDir));
    rim = pow(rim, 3.0) * rimLight;
    
    // Combine
    vec3 litColor = texColor.rgb * lightIntensity;
    vec3 shadedColor = litColor * toonShade;
    vec3 rimColor = litColor * rim;
    
    // Specular (simple)
    float spec = 0.0;
    if (NdotL > 0.0) {
        vec3 halfVec = normalize(lightDir + viewDir);
        spec = pow(max(0.0, dot(normal, halfVec)), 32.0) * specularIntensity;
    }
    
    vec3 finalColor = shadedColor + rimColor + spec * litColor;
    
    // Shadow at low light
    if (toonShade < 0.4) {
        finalColor = mix(shadowColor * texColor.rgb, finalColor, toonShade / 0.4);
    }
    
    gl_FragColor = vec4(finalColor, texColor.a);
}
