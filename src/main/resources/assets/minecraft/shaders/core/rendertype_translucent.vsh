#version 150

#moj_import <light.glsl>
#moj_import <fog.glsl>

in vec3 Position;
in vec4 Color;
in vec2 UV0;
in ivec2 UV2;
in vec3 Normal;

uniform sampler2D Sampler2;
uniform mat4 ModelViewMat;
uniform mat4 ProjMat;
uniform vec3 ChunkOffset;
uniform int FogShape;
uniform float GameTime;
uniform float WaveHeight;
uniform float WaveSpeed;

out float vertexDistance;
out vec4 vertexColor;
out vec2 texCoord0;
out vec4 normal;

const float TAU = 6.2831853;

void main() {
    vec3 pos = Position + ChunkOffset;
    float shade = 1.0;

    float h = fract(Position.y);
    if (h > 0.8 && h < 0.95) {
        float k = TAU / 16.0;
        float t = GameTime * TAU * WaveSpeed;
        float a = sin(k * (Position.x + Position.z) + t * 100.0);
        float b = sin(k * (2.0 * Position.x - Position.z) + t * 170.0);
        float c = sin(k * (Position.x + 3.0 * Position.z) + t * 230.0);
        float wave = a * 0.5 + b * 0.3 + c * 0.2;
        pos.y += wave * WaveHeight;
        shade = 1.0 + wave * min(WaveHeight, 0.6) * 0.6;
    }

    gl_Position = ProjMat * ModelViewMat * vec4(pos, 1.0);
    vertexDistance = fog_distance(pos, FogShape);
    vertexColor = Color * minecraft_sample_lightmap(Sampler2, UV2);
    vertexColor.rgb *= shade;
    texCoord0 = UV0;
    normal = ProjMat * ModelViewMat * vec4(Normal, 0.0);
}
