#version 330 core

uniform sampler2D uAlbedo;
uniform float uAnimTime;
uniform int uPoseMode;
uniform float uAlpha;
uniform vec3 uCamDir;

in vec2 vUv;
in vec3 vNormal;
in vec3 vLocalPos;
in float vEnergy;

out vec4 fragColor;

void main() {
	vec3 base = texture(uAlbedo, vUv).rgb;
	vec3 n = normalize(vNormal);
	vec3 lightDir = normalize(vec3(0.45, 0.85, 0.35));
	float diff = 0.44 + 0.56 * max(dot(n, lightDir), 0.0);
	float rim = pow(clamp(1.0 - abs(dot(n, normalize(uCamDir))), 0.0, 1.0), 2.1);

	vec3 crimson = vec3(1.0, 0.12, 0.16);
	vec3 hot = vec3(1.0, 0.42, 0.24);
	vec3 col = base * diff;

	if (uPoseMode == 2) {
		float pulse = 0.65 + 0.35 * sin(uAnimTime * 11.0 + vLocalPos.y * 10.0);
		col = mix(col, col * vec3(1.26, 0.88, 0.9), 0.42);
		col += mix(crimson, hot, clamp(vEnergy * 0.6, 0.0, 1.0)) * rim * (1.85 * pulse + vEnergy * 0.9);
		if (vLocalPos.y > 0.40 && vLocalPos.y < 0.78 && vLocalPos.z > 0.025) {
			col += hot * (0.28 + 0.35 * vEnergy) * pulse;
		}
		if (vLocalPos.y > 0.82 && vLocalPos.z > 0.02) {
			col += crimson * (0.28 + 0.2 * sin(uAnimTime * 12.0));
		}
		fragColor = vec4(clamp(col, 0.0, 1.0), uAlpha);
	} else if (uPoseMode == 1) {
		float scan = 0.65 + 0.35 * sin(vLocalPos.y * 42.0 - uAnimTime * 9.0);
		col = mix(base * 0.58, crimson * 1.45, 0.44 + rim * 0.48) * scan;
		fragColor = vec4(clamp(col, 0.0, 1.0), uAlpha * (0.56 + rim * 0.36));
	} else {
		col += crimson * rim * (0.68 + 0.4 * vEnergy);
		fragColor = vec4(clamp(col, 0.0, 1.0), uAlpha);
	}
}
