#version 330 core

uniform sampler2D uAlbedo;
uniform float uAnimTime;
uniform int uPoseMode;
uniform float uAlpha;
uniform vec3 uCamDir;

in vec2 vUv;
in vec3 vNormal;
in vec3 vLocalPos;

out vec4 fragColor;

void main() {
	vec3 base = texture(uAlbedo, vUv).rgb;
	vec3 n = normalize(vNormal);
	vec3 lightDir = normalize(vec3(0.45, 0.85, 0.35));
	float diff = 0.42 + 0.58 * max(dot(n, lightDir), 0.0);
	float rim = pow(clamp(1.0 - abs(dot(n, normalize(uCamDir))), 0.0, 1.0), 2.4);

	vec3 crimson = vec3(1.0, 0.14, 0.18);
	vec3 col = base * diff;

	if (uPoseMode == 2) {
		float pulse = 0.7 + 0.3 * sin(uAnimTime * 9.0 + vLocalPos.y * 10.0);
		col = mix(col, col * vec3(1.28, 0.88, 0.92), 0.48);
		col += crimson * rim * (1.95 * pulse);
		if (vLocalPos.y > 0.42 && vLocalPos.y < 0.76 && vLocalPos.z > 0.03) {
			col += vec3(1.0, 0.32, 0.22) * (0.28 + 0.2 * sin(uAnimTime * 15.0));
		}
		if (vLocalPos.y > 0.83 && vLocalPos.z > 0.02) {
			col += vec3(1.0, 0.12, 0.14) * (0.22 + 0.16 * sin(uAnimTime * 11.0));
		}
		fragColor = vec4(clamp(col, 0.0, 1.0), uAlpha);
	} else if (uPoseMode == 1) {
		float scan = 0.65 + 0.35 * sin(vLocalPos.y * 42.0 - uAnimTime * 8.0);
		col = mix(base * 0.6, crimson * 1.45, 0.48 + rim * 0.45) * scan;
		fragColor = vec4(clamp(col, 0.0, 1.0), uAlpha * (0.58 + rim * 0.35));
	} else {
		col += crimson * rim * 0.62;
		fragColor = vec4(clamp(col, 0.0, 1.0), uAlpha);
	}
}
