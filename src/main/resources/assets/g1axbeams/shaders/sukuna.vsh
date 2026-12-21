#version 330 core

layout(location = 0) in vec3 aPos;
layout(location = 1) in vec3 aNormal;
layout(location = 2) in vec2 aUv;

uniform mat4 uViewProj;
uniform vec3 uWorldOffset;
uniform float uScale;
uniform float uYaw;
uniform float uAnimTime;
uniform int uPoseMode;

out vec2 vUv;
out vec3 vNormal;
out vec3 vLocalPos;

void main() {
	vec3 p = aPos;
	float h = clamp(p.y, 0.0, 1.0);
	if (uPoseMode == 2) {
		float breathe = sin(uAnimTime * 3.0) * 0.014 * smoothstep(0.35, 0.85, h);
		float tremor = sin(uAnimTime * 28.0 + p.y * 18.0) * 0.004 * smoothstep(0.45, 0.9, h);
		p.y += breathe;
		p.x += tremor;
		p.z += sin(uAnimTime * 2.2) * 0.01 * smoothstep(0.2, 0.9, h);
	} else if (uPoseMode == 1) {
		p.y += sin(uAnimTime * 2.4) * 0.012;
	} else {
		p.y += sin(uAnimTime * 4.5) * 0.016 * smoothstep(0.2, 1.0, h);
	}

	float c = cos(uYaw);
	float s = sin(uYaw);
	vec3 rp = vec3(p.x * c + p.z * s, p.y, -p.x * s + p.z * c) * uScale + uWorldOffset;
	vec3 rn = vec3(aNormal.x * c + aNormal.z * s, aNormal.y, -aNormal.x * s + aNormal.z * c);

	vUv = aUv;
	vNormal = normalize(rn);
	vLocalPos = p;
	gl_Position = uViewProj * vec4(rp, 1.0);
}
