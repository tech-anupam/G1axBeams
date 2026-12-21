#version 330 core

layout(location = 0) in vec3 aPos;
layout(location = 1) in vec3 aNormal;
layout(location = 2) in vec2 aUv;

uniform mat4 uViewProj;
uniform vec3 uWorldOffset;
uniform float uScale;
uniform float uYaw;
uniform float uAnimTime;
uniform float uStrikeTime;
uniform int uPoseMode;

out vec2 vUv;
out vec3 vNormal;
out vec3 vLocalPos;
out float vEnergy;

void main() {
	vec3 p = aPos;
	float h = clamp(p.y, 0.0, 1.0);
	float energy = 0.0;

	if (uPoseMode == 2) {
		float t = uStrikeTime;
		float emerge = smoothstep(0.0, 1.1, t);
		float signPhase = smoothstep(0.95, 1.65, t) * (1.0 - smoothstep(2.5, 3.3, t));
		float hover = smoothstep(2.2, 3.8, t) * (1.0 - smoothstep(8.2, 9.8, t));
		float slashPhase = smoothstep(6.8, 7.2, t);

		float upper = smoothstep(0.32, 0.9, h);
		float chest = smoothstep(0.42, 0.72, h) * (1.0 - smoothstep(0.76, 0.92, h));
		float robe = 1.0 - smoothstep(0.08, 0.44, h);
		float handZone = smoothstep(0.02, 0.11, p.z) * chest;
		float armSpread = smoothstep(0.06, 0.18, abs(p.x)) * chest;

		float lean = (1.0 - emerge) * 0.24 - signPhase * 0.18 + sin(t * 2.4) * 0.04 * hover;
		float lunge = slashPhase * sin(t * 14.0) * 0.12 * upper;
		float twist = sin(t * 1.4) * 0.16 * upper + slashPhase * cos(t * 9.0) * 0.28 * upper;

		float ct = cos(twist);
		float st = sin(twist);
		p.xz = vec2(p.x * ct - p.z * st, p.x * st + p.z * ct);

		p.z += lean * (h - 0.35) + handZone * (0.09 + 0.05 * sin(t * 18.0)) * signPhase + lunge;
		p.x *= 1.0 - armSpread * 0.16 * signPhase;

		float billow = (0.045 + 0.05 * signPhase + 0.04 * hover) * sin(t * 7.5 + p.x * 16.0 + p.y * 10.0) * robe;
		float billowOut = (0.03 + 0.06 * signPhase + 0.035 * hover) * robe;
		p.z -= abs(billow) + billowOut * (0.5 + 0.5 * cos(t * 5.0 + p.x * 12.0));
		p.x += sign(p.x) * billowOut * 0.75 * (0.6 + 0.4 * sin(t * 9.0 + p.z * 14.0));

		float tremor = sin(t * 42.0 + p.y * 28.0) * (0.006 + 0.012 * signPhase) * upper;
		p.x += tremor;
		p.y += hover * (0.09 + 0.025 * sin(t * 2.8)) + sin(t * 3.8) * 0.018 * upper;

		energy = clamp(signPhase * (0.6 + 0.9 * handZone) + hover * 0.35 + slashPhase * 0.55 * abs(sin(t * 14.0)), 0.0, 1.5);
	} else if (uPoseMode == 1) {
		p.y += sin(uAnimTime * 2.8) * 0.018;
		float robe = 1.0 - smoothstep(0.08, 0.44, h);
		p.z += sin(uAnimTime * 5.5 + p.x * 12.0) * 0.02 * robe;
		energy = 0.65;
	} else {
		float upper = smoothstep(0.28, 0.95, h);
		float robe = 1.0 - smoothstep(0.05, 0.42, h);
		float stride = sin(uAnimTime * 6.0);
		float sw = stride * 0.06 * upper;
		float cs = cos(sw);
		float sn = sin(sw);
		p.xz = vec2(p.x * cs - p.z * sn, p.x * sn + p.z * cs);
		p.y += abs(stride) * 0.028 * upper;
		p.z -= (0.025 + 0.02 * cos(uAnimTime * 6.0 + p.x * 10.0)) * robe;
		energy = 0.25 + 0.15 * sin(uAnimTime * 5.0);
	}

	float c = cos(uYaw);
	float s = sin(uYaw);
	vec3 rp = vec3(p.x * c + p.z * s, p.y, -p.x * s + p.z * c) * uScale + uWorldOffset;
	vec3 rn = vec3(aNormal.x * c + aNormal.z * s, aNormal.y, -aNormal.x * s + aNormal.z * c);

	vUv = aUv;
	vNormal = normalize(rn);
	vLocalPos = p;
	vEnergy = energy;
	gl_Position = uViewProj * vec4(rp, 1.0);
}
