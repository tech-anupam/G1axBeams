#version 330 core

uniform sampler2D uDiffuse;
uniform sampler2D uDepth;
uniform float uHasDepth;
uniform mat4 uInvProj;
uniform mat4 uInvView;
uniform mat4 uViewProj;
uniform vec2 uResolution;
uniform vec3 uAimCamOffset;
uniform float uAimActive;
uniform float uAimTime;
uniform int uAimType;
uniform float uAimHit;
uniform float uAimLocked;
uniform float uAimDanger;
uniform vec3 uStrikeCamOffset;
uniform float uStrikeActive;
uniform float uStrikeTime;
uniform float uStrikeDuration;
uniform float uStrikeImpact;
uniform int uStrikeType;
uniform float uStrikeRadius;
uniform vec2 uTempestOffsets[5];
uniform float uFlash;
uniform float uImpactFrame;
uniform float uCinemaBars;
uniform float uChroma;
uniform float uGlobalTime;
uniform float uStrikeVariant;

in vec2 vTexCoord;
out vec4 fragColor;

float hash21(vec2 p) {
	p = fract(p * vec2(123.34, 456.21));
	p += dot(p, p + 45.32);
	return fract(p.x * p.y);
}

float noise2(vec2 p) {
	vec2 i = floor(p);
	vec2 f = fract(p);
	f = f * f * (3.0 - 2.0 * f);
	return mix(
		mix(hash21(i), hash21(i + vec2(1.0, 0.0)), f.x),
		mix(hash21(i + vec2(0.0, 1.0)), hash21(i + vec2(1.0, 1.0)), f.x),
		f.y
	);
}

float fbm(vec2 p) {
	float v = 0.0;
	float a = 0.5;
	mat2 m = mat2(0.8, 0.6, -0.6, 0.8);
	for (int i = 0; i < 4; i++) {
		v += a * noise2(p);
		p = m * p * 2.05;
		a *= 0.5;
	}
	return v;
}

mat2 rot2(float a) {
	float c = cos(a);
	float s = sin(a);
	return mat2(c, -s, s, c);
}

float smoothMin(float a, float b, float k) {
	float diff = a - b;
	return 0.5 * (a + b - sqrt(diff * diff + k * k));
}

float sdBox2(vec2 p, vec2 s) {
	p = abs(p) - s;
	return length(max(p, 0.0)) + min(max(p.x, p.y), 0.0);
}

float sdHex(vec2 p, float r) {
	const vec3 k = vec3(-0.866025404, 0.5, 0.577350269);
	p = abs(p);
	p -= 2.0 * min(dot(k.xy, p), 0.0) * k.xy;
	p -= vec2(clamp(p.x, -k.z * r, k.z * r), r);
	return length(p) * sign(p.y);
}

float sdTargetCube(vec3 p) {
	p = abs(p) - vec3(0.52);
	float e = 0.035;
	vec3 q = abs(p + e) - e;
	return min(min(
		length(max(vec3(p.x, q.y, q.z), 0.0)) + min(max(p.x, max(q.y, q.z)), 0.0),
		length(max(vec3(q.x, p.y, q.z), 0.0)) + min(max(q.x, max(p.y, q.z)), 0.0)),
		length(max(vec3(q.x, q.y, p.z), 0.0)) + min(max(q.x, max(q.y, p.z)), 0.0));
}

vec3 worldRelCam(vec2 uv, float depth) {
	vec4 ndc = vec4(uv * 2.0 - 1.0, depth * 2.0 - 1.0, 1.0);
	vec4 viewPos = uInvProj * ndc;
	float w = abs(viewPos.w) < 1e-6 ? 1e-6 : viewPos.w;
	return (uInvView * vec4(viewPos.xyz / w, 1.0)).xyz;
}

vec2 projectUv(vec3 targetRelPos, vec3 camOffset, out float wOut) {
	vec4 clip = uViewProj * vec4(targetRelPos - camOffset, 1.0);
	wOut = clip.w;
	float w = abs(clip.w) < 1e-5 ? 1e-5 : clip.w;
	return (clip.xy / w) * 0.5 + 0.5;
}

vec3 sampleChromaRot(vec2 uv, float strength, float angle) {
	vec2 onePx = vec2(1.0 / max(uResolution.x, 1.0), 1.0 / max(uResolution.y, 1.0));
	float scale = strength * 1450.0;
	vec2 dR = rot2(-angle) * onePx * scale;
	vec2 dG = rot2(-angle + 2.0943951) * onePx * scale;
	vec2 dB = rot2(-angle + 4.1887902) * onePx * scale;
	float r = texture(uDiffuse, clamp(uv + dR, 0.0, 1.0)).r;
	float g = texture(uDiffuse, clamp(uv + dG, 0.0, 1.0)).g;
	float b = texture(uDiffuse, clamp(uv + dB, 0.0, 1.0)).b;
	float mask = clamp(2.0 * length(uv - vec2(0.5)), 0.0, 1.0);
	return mix(texture(uDiffuse, uv).rgb, vec3(r, g, b), mask);
}

vec3 renderBlockTarget(vec3 col, vec3 startP, vec3 endP, vec3 rd, float sceneDist, vec3 accent, float rMax, float t, int type) {
	float d = length(endP.xz);
	vec3 lockCol = uAimLocked > 0.5 ? vec3(1.0, 0.22, 0.22) : accent;
	float cube = (uAimLocked > 0.5 ? 0.24 : 0.14) / max(sdTargetCube(endP), 0.04);
	col += lockCol * clamp(cube, 0.0, 2.8) * (uAimLocked > 0.5 ? 1.05 + 0.35 * sin(t * 16.0) : 0.8);

	if (type == 0) {
		float bull = 0.55 / max(min(abs(d - rMax), min(abs(d - 22.0), abs(d - 7.0))), 0.1);
		float pulse = 0.45 / max(abs(d - rMax * fract(-t * 0.85)), 0.1);
		col += accent * (clamp(bull, 0.0, 2.6) * 0.72 + clamp(pulse, 0.0, 2.2) * 0.65);

		vec3 trajDir = normalize(vec3(0.4, 1.0, -0.28));
		float proj = clamp(dot(-startP, rd), 0.0, sceneDist);
		vec3 hp = startP + rd * proj;
		float h = clamp(dot(hp, trajDir), 0.0, 145.0);
		float dLine = length(hp - trajDir * h);
		float dashes = smoothstep(0.08, 0.82, sin(h * 0.55 + t * 18.0));
		col += vec3(1.0, 0.9, 0.42) * exp(-dLine * 0.45) * dashes * 1.55;
	} else if (type == 1) {
		float ang = atan(endP.z, endP.x);
		float warpWave = sin(ang * 4.0 + d * 0.2 - t * 4.5);
		float spiral = smoothstep(0.28, 0.0, abs(warpWave)) * smoothstep(rMax, 2.0, d);
		float innerShaft = clamp(0.65 / max(abs(d - 30.0), 0.12), 0.0, 2.6);
		float outerRim = clamp(0.75 / max(abs(d - rMax), 0.14), 0.0, 2.8);
		col += vec3(0.76, 0.3, 1.0) * (spiral * 0.95 + outerRim * 0.95);
		col += vec3(1.0, 0.78, 0.34) * (innerShaft * 0.95 + smoothstep(0.18, 0.0, abs(sin(ang * 3.0 - d * 0.16 + t * 3.2))) * smoothstep(rMax, 4.0, d) * 0.6);

		vec3 previewCore = vec3(0.0, 8.0 + sin(t * 2.2) * 0.7, 0.0);
		float pProj = clamp(dot(previewCore - startP, rd), 0.0, sceneDist);
		if (pProj > 1.5 && pProj < sceneDist) {
			float dOrb = length((startP + rd * pProj) - previewCore);
			float orb = smoothstep(2.6, 2.25, dOrb);
			float photon = exp(-abs(dOrb - 2.95) * 2.4);
			col = mix(col, vec3(0.01, 0.0, 0.02), orb * 0.96);
			col += mix(vec3(0.76, 0.3, 1.0), vec3(1.0, 0.82, 0.34), exp(-abs(dOrb - 2.75) * 3.0)) * photon * 2.2;
		}
		vec3 diskN = normalize(vec3(0.25, 0.92, -0.28));
		float denom = dot(rd, diskN);
		if (abs(denom) > 1e-4) {
			float dt = dot(previewCore - startP, diskN) / denom;
			if (dt > 1.5 && dt < sceneDist) {
				vec3 hp = startP + rd * dt - previewCore;
				float rr = length(hp);
				if (rr > 2.6 && rr < 9.5) {
					float da = atan(hp.z, hp.x);
					float ring = smoothstep(9.5, 3.8, rr) * smoothstep(2.5, 3.5, rr);
					float swirl = 0.55 + 0.45 * sin(da * 4.0 - rr * 0.9 + t * 4.8);
					col += mix(vec3(0.78, 0.3, 1.0), vec3(1.0, 0.8, 0.32), swirl) * ring * swirl * 1.15;
				}
			}
		}
	} else if (type == 2) {
		vec2 rp = rot2(t * 1.1) * endP.xz;
		float hex = 0.42 / max(abs(sdHex(rp, 28.0)), 0.1);
		float rays = smoothstep(0.12, 0.0, abs(sin(atan(rp.y, rp.x) * 3.0))) * smoothstep(rMax, 2.0, d);
		col += accent * (clamp(hex, 0.0, 2.4) * 0.85 + rays * 1.2);

		for (int i = 0; i < 6; i++) {
			float a = t * 1.5 + float(i) * 1.0471975;
			vec3 node = vec3(cos(a) * 24.0, 16.0 + sin(t * 3.0 + float(i)) * 2.5, sin(a) * 24.0);
			vec2 roxz = startP.xz - node.xz;
			float tt = clamp(-dot(roxz, rd.xz) / max(dot(rd.xz, rd.xz), 1e-5), 0.0, sceneDist);
			if (tt > 0.0) {
				vec3 hp = startP + rd * tt;
				if (hp.y > -2.0 && hp.y < node.y + 4.0) {
					float dShaft = length(hp.xz - node.xz);
					col += mix(accent, vec3(1.0, 0.98, 0.82), exp(-dShaft * 0.9)) * exp(-dShaft * 1.15) * 1.2;
				}
			}
		}
	} else if (type == 3) {
		float gray = dot(col, vec3(0.299, 0.587, 0.114));
		col = mix(col, vec3(gray) * vec3(0.65, 1.08, 1.2), smoothstep(rMax, rMax - 6.0, d) * 0.72);
		float angF = atan(endP.z, endP.x);
		float ticks = smoothstep(0.08, 0.0, abs(sin(angF * 6.0))) * step(rMax - 8.0, d) * step(d, rMax);
		float rim = 0.42 / max(abs(d - rMax), 0.1);
		col += accent * (clamp(rim, 0.0, 2.2) * 0.8 + ticks * 1.1);
	} else if (type == 4) {
		float outer = 0.42 / max(abs(d - rMax), 0.1);
		col += accent * clamp(outer, 0.0, 2.2) * 0.75;
		for (int i = 0; i < 5; i++) {
			vec2 off = uTempestOffsets[i];
			float sd = length(endP.xz - off);
			float sr1 = 0.36 / max(abs(sd - 4.8), 0.08);
			float sDot = smoothstep(1.8, 0.2, sd);
			col += vec3(0.86, 0.98, 1.0) * (clamp(sr1, 0.0, 2.2) * 0.95 + sDot * 1.45);
			vec2 roxz = startP.xz - off;
			float tt = clamp(-dot(roxz, rd.xz) / max(dot(rd.xz, rd.xz), 1e-5), 0.0, sceneDist);
			if (tt > 0.0) {
				vec3 hp = startP + rd * tt;
				if (hp.y > -2.0 && hp.y < 95.0) {
					float dp = length(hp.xz - off);
					col += accent * exp(-dp * 1.35) * (0.4 + 0.3 * sin(hp.y * 0.45 - t * 9.0 + float(i)));
				}
			}
		}
	} else if (type == 5) {
		float pulse = 0.4 / max(abs(d - rMax * fract(-t * 1.1)), 0.09);
		vec3 dirA = normalize(vec3(0.62, 0.8, 0.62));
		float proj = clamp(dot(-startP, rd), 0.0, sceneDist);
		vec3 hp = startP + rd * proj;
		float h = clamp(dot(hp, dirA), 0.0, 105.0);
		float dLine = length(hp - dirA * h);
		float streak = smoothstep(0.08, 0.88, sin(h * 0.7 + t * 20.0));
		col += vec3(0.98, 0.44, 0.56) * (clamp(pulse, 0.0, 2.2) * 0.75 + exp(-dLine * 0.52) * streak * 1.5);
	} else {
		float boxEdge = abs(sdBox2(endP.xz, vec2(8.0, 8.0)));
		float border = 0.52 / max(abs(d - rMax), 0.1);
		float shrineFoot = 0.42 / max(boxEdge, 0.08);
		float door = smoothstep(1.2, 0.1, length(endP.xz - vec2(0.0, 7.0)));
		col += vec3(0.92, 0.12, 0.16) * (clamp(border, 0.0, 2.4) * 0.8 + clamp(shrineFoot, 0.0, 2.4) * 0.9);
		col += vec3(1.0, 0.95, 0.95) * door * 1.2;
	}
	return col;
}

vec3 applyAim(vec3 original, vec2 uv, float depth) {
	vec3 startP = worldRelCam(uv, 0.0) + uAimCamOffset;
	vec3 endP = worldRelCam(uv, depth) + uAimCamOffset;
	vec3 rd = normalize(endP - startP);
	float sceneDist = length(endP - startP);
	vec2 c = uv - vec2(0.5);
	float aspect = uResolution.x / max(uResolution.y, 1.0);
	vec2 suv = vec2(c.x * aspect, c.y);
	float t = uAimTime;

	vec3 accent = vec3(1.0, 0.46, 0.1);
	float rMax = 46.0;
	if (uAimType == 1) { accent = vec3(0.75, 0.32, 1.0); rMax = 64.0; }
	if (uAimType == 2) { accent = vec3(1.0, 0.84, 0.2); rMax = 42.0; }
	if (uAimType == 3) { accent = vec3(0.16, 0.96, 0.86); rMax = 40.0; }
	if (uAimType == 4) { accent = vec3(0.24, 0.76, 1.0); rMax = 44.0; }
	if (uAimType == 5) { accent = vec3(0.98, 0.44, 0.56); rMax = 34.0; }
	if (uAimType == 6) { accent = vec3(0.86, 0.15, 0.18); rMax = 56.0; }

	vec3 col = original;
	float sr = length(suv);

	if (uHasDepth > 0.5 && uAimHit > 0.5 && depth < 0.99999) {
		col = renderBlockTarget(col, startP, endP, rd, sceneDist, accent, rMax, t, uAimType);
	}

	if (uAimDanger > 0.01) {
		float beat = 0.55 + 0.45 * sin(t * (7.0 + uAimDanger * 9.0));
		float dangerEdge = smoothstep(0.24, 0.76, sr) * uAimDanger * beat;
		col = mix(col, vec3(0.95, 0.06, 0.08), dangerEdge * 0.62);
		float dWarn = length(endP.xz);
		if (uHasDepth > 0.5 && uAimHit > 0.5 && depth < 0.99999) {
			float warnRing = clamp(0.85 / max(abs(dWarn - rMax), 0.16), 0.0, 3.0) * beat;
			col += vec3(1.0, 0.1, 0.12) * warnRing * uAimDanger;
		}
	}

	float edgePress = smoothstep(0.38, 0.78, sr);
	col *= mix(1.0, 0.62, edgePress * smoothstep(0.0, 0.35, t));

	float corner = step(0.38, abs(c.x)) * step(0.34, abs(c.y));
	float tickH = smoothstep(0.0028, 0.0005, abs(abs(c.y) - 0.39)) * corner;
	float tickV = smoothstep(0.0028, 0.0005, abs(abs(c.x) - 0.42)) * corner;
	col += (uAimDanger > 0.01 ? vec3(1.0, 0.12, 0.12) : accent) * (tickH + tickV) * 1.1;

	if (uAimType == 2) {
		float glare = exp(-abs(suv.y) * 140.0) * exp(-abs(suv.x) * 3.8) * 0.48;
		col += vec3(1.0, 0.96, 0.76) * glare;
	} else if (uAimType == 5) {
		float chev = smoothstep(0.002, 0.0004, abs(suv.y + 0.035)) * step(abs(suv.x), 0.028)
			+ smoothstep(0.002, 0.0004, abs(suv.y + 0.068)) * step(abs(suv.x), 0.018);
		col += accent * chev * 1.2;
	} else if (uAimType == 6) {
		col = mix(col, col * vec3(1.08, 0.86, 0.86), 0.25);
	}
	return col;
}

float sDistHelios(vec3 p, float t, float imp) {
	if (t < imp) {
		float prog = clamp(t / imp, 0.0, 1.0);
		float coreR = mix(2.0, 11.5, smoothstep(0.0, 0.82, prog)) * mix(1.0, 2.0, smoothstep(0.85, 1.0, prog));
		float mainSphere = length(p) - coreR;
		p.xz = rot2(pow(prog, 2.4) * 16.0) * p.xz;
		const float num = 6.2831853 / 6.0;
		float theta = floor(atan(p.z, p.x) / num);
		float c1 = num * theta;
		float c2 = num * (theta + 1.0);
		vec3 p1 = vec3(p.x * cos(c1) - p.z * sin(c1), p.y, p.x * sin(c1) + p.z * cos(c1));
		vec3 p2 = vec3(p.x * cos(c2) - p.z * sin(c2), p.y, p.x * sin(c2) + p.z * cos(c2));
		float offset = mix(uStrikeRadius * 1.1, 10.0, smoothstep(0.0, 0.9, prog));
		p1.x -= offset;
		p2.x -= offset;
		float outerR = mix(2.4, 5.4, prog);
		float outerSpheres = min(length(p1) - outerR, length(p2) - outerR);
		float hTop = 180.0 * smoothstep(0.05, 0.62, prog);
		float beamW = mix(0.85, 2.1, prog);
		float b1 = length(vec3(p1.x, clamp(p1.y, -4.0, hTop) - p1.y, p1.z)) - beamW;
		float b2 = length(vec3(p2.x, clamp(p2.y, -4.0, hTop) - p2.y, p2.z)) - beamW;
		return smoothMin(mainSphere, smoothMin(outerSpheres, min(b1, b2), 2.5), 6.0);
	}
	float post = t - imp;
	return length(p.xz) - max(16.5 - post * 2.6, 0.01);
}

vec3 renderHelios(vec3 original, vec2 uv, vec3 ro, vec3 endP, vec3 rd, float sceneDist, float t, float imp) {
	vec3 gold = vec3(1.0, 0.82, 0.22);
	vec3 hot = vec3(1.0, 0.98, 0.82);
	vec3 orange = vec3(1.0, 0.42, 0.08);
	float travel = 0.0;
	int closeSteps = 0;
	bool hit = false;
	for (int i = 0; i < 64; i++) {
		float safe = sDistHelios(ro + rd * travel, t, imp);
		if (safe <= 0.12) { hit = true; break; }
		if (safe <= 0.8) closeSteps++;
		travel += max(safe, 0.25);
		if (travel >= min(sceneDist, 380.0)) break;
	}
	float distEnd = sDistHelios(endP, t, imp);
	vec3 col = original;
	if (t < imp) {
		float prog = clamp(t / imp, 0.0, 1.0);
		col = mix(col, col * vec3(1.16, 0.94, 0.62), prog * 0.42);
		col += vec3(0.95, 0.68, 0.18) * exp(-abs(rd.y) * 10.0) * prog * 0.32;
		if (rd.y > 0.05) {
			vec3 eclDir = normalize(vec3(0.0, 0.65, -0.75));
			float dSun = length(rd - eclDir);
			float eclipse = smoothstep(0.14, 0.11, dSun);
			float corona = exp(-abs(dSun - 0.13) * 28.0) * (1.2 + 0.5 * sin(atan(rd.x, rd.z) * 8.0 + t * 5.0));
			col = mix(col, vec3(0.04, 0.02, 0.0), eclipse * prog * 0.85);
			col += mix(gold, hot, 0.5) * corona * prog * 1.85;
		}
		float pulse = 0.34 / max(abs(fract(distEnd * 0.07 - t * (1.6 + prog * 2.8)) - 0.5) * 2.0, 0.04);
		float glow = 32.0 / max(distEnd * distEnd + 8.0, 8.0);
		col = col * (mix(1.0, 0.36, prog) + glow * 0.78 + pulse * 0.65 * prog) * mix(vec3(1.0), gold, prog * 0.48);
		col += gold * clamp(glow * 0.58, 0.0, 2.2);
	} else {
		float post = t - imp;
		float fade = clamp(4.5 / max(post + 0.4, 0.4) - 0.32, 0.0, 1.0);
		float w1 = 5.4 / max(abs(length(endP.xz) - post * 44.0), 0.24);
		float w2 = 3.2 / max(abs(length(endP.xz) - post * 24.0), 0.24);
		float ang = atan(endP.z, endP.x);
		float fissures = smoothstep(0.18, 0.0, abs(sin(ang * 3.0))) * smoothstep(uStrikeRadius * 2.6, 1.0, length(endP.xz)) * fade;
		col = original * (0.65 + fade * 0.9) + mix(gold, hot, 0.55) * (clamp(w1 + w2, 0.0, 4.4) * fade * 0.85 + fissures * 2.1);
		float tt = clamp(-dot(ro.xz, rd.xz) / max(dot(rd.xz, rd.xz), 1e-5), 0.0, sceneDist);
		vec3 hp = ro + rd * tt;
		if (tt > 0.0 && hp.y > -6.0) {
			float rHelix = max(16.5 - post * 1.9, 3.0);
			float h1 = length(hp.xz - vec2(cos(hp.y * 0.22 + post * 14.0), sin(hp.y * 0.22 + post * 14.0)) * rHelix);
			float h2 = length(hp.xz - vec2(cos(hp.y * 0.22 - post * 14.0 + 3.14159), sin(hp.y * 0.22 - post * 14.0 + 3.14159)) * rHelix);
			float h3 = length(hp.xz - vec2(cos(hp.y * 0.14 + post * 9.0 + 1.57), sin(hp.y * 0.14 + post * 9.0 + 1.57)) * (rHelix + 5.5));
			col += mix(orange, hot, exp(-min(h1, h2) * 0.4)) * (exp(-h1 * 0.36) + exp(-h2 * 0.36) + exp(-h3 * 0.42) * 0.9) * fade * 2.4;
		}
	}
	if (hit && travel <= sceneDist) {
		float rim = smoothstep(2.0, 9.0, float(closeSteps));
		vec3 bodyCol = t < imp ? mix(gold, hot, 0.45 + 0.35 * sin(t * 11.0)) : mix(hot, gold, clamp((t - imp) * 0.3, 0.0, 1.0));
		col = mix(col, bodyCol * (1.4 + rim * 1.15), t < imp ? 0.95 : clamp(1.0 - (t - imp) / 4.6, 0.0, 1.0));
	}
	return col;
}

vec3 renderStarfall(vec3 original, vec2 uv, vec3 ro, vec3 endP, vec3 rd, float sceneDist, float t, float imp) {
	vec3 orange = vec3(1.0, 0.44, 0.08);
	vec3 gold = vec3(1.0, 0.9, 0.38);
	vec3 red = vec3(0.95, 0.18, 0.05);
	vec3 col = original;
	if (t < 6.5) {
		float aspect = uResolution.x / max(uResolution.y, 1.0);
		vec2 p = vec2((uv.x - 0.5) * aspect, uv.y - 0.5);
		float mp = clamp(t / 6.5, 0.0, 1.0);
		float hitE = clamp((t - 3.6) / 2.9, 0.0, 1.0);
		vec2 shakeOff = hitE > 0.0 ? vec2(sin(t * 62.0), cos(t * 53.0)) * 0.014 * hitE : vec2(0.0);
		vec2 pan = vec2(-0.18 * mp, -0.08 * mp) + vec2(0.12 * hitE, -0.14 * hitE);
		vec3 sRd = normalize(vec3(p + shakeOff + pan, -1.2 - mp * 0.25 - hitE * 0.45));
		vec3 sRo = vec3(0.25 * (1.0 - mp), 0.15 * (1.0 - mp), 3.1 - mp * 0.35 - hitE * 0.55);
		float starCell = hash21(floor(uv * vec2(260.0, 150.0)));
		float twinkle = 0.65 + 0.35 * sin(t * 9.0 + starCell * 90.0);
		vec3 spaceCol = vec3(0.008, 0.01, 0.025) + vec3(step(0.996, starCell) * twinkle * vec3(0.9, 0.95, 1.0));
		vec3 sunDir = normalize(vec3(-0.75, 0.42, -0.5));
		float sunGlow = exp(-max(1.0 - dot(sRd, sunDir), 0.0) * 18.0);
		spaceCol += vec3(1.0, 0.84, 0.55) * sunGlow * 0.9;

		vec3 earthC = vec3(-0.18, -1.78, -0.4);
		float earthR = 1.92;
		vec3 oc = sRo - earthC;
		float b = dot(oc, sRd);
		float c = dot(oc, oc) - earthR * earthR;
		float disc = b * b - c;
		vec3 impactPt = normalize(vec3(0.14, 0.96, 0.24));
		if (disc > 0.0) {
			float th = -b - sqrt(disc);
			if (th > 0.0) {
				vec3 hp = sRo + sRd * th;
				vec3 n = normalize(hp - earthC);
				float diff = max(dot(n, sunDir), 0.0);
				float cont = fbm(vec2(n.x * 4.5 + t * 0.05, n.z * 4.5 - n.y * 2.0));
				float cloud = fbm(vec2(n.x * 7.5 + t * 0.09, n.y * 5.0 - n.z * 3.5));
				vec3 ocean = mix(vec3(0.02, 0.12, 0.42), vec3(0.05, 0.34, 0.68), smoothstep(0.1, 0.8, cont));
				vec3 land = mix(vec3(0.12, 0.38, 0.12), vec3(0.56, 0.46, 0.24), smoothstep(0.58, 0.82, cont));
				vec3 surf = mix(ocean, land, smoothstep(0.46, 0.54, cont));
				surf = mix(surf, vec3(0.95, 0.97, 1.0), smoothstep(0.54, 0.78, cloud) * 0.78);
				float fres = pow(1.0 - max(dot(n, -sRd), 0.0), 3.0);
				spaceCol = surf * (0.1 + 1.15 * diff) + vec3(0.24, 0.64, 1.0) * fres * (0.55 + 0.9 * diff);
				if (hitE > 0.0) {
					float dImp = length(n - impactPt);
					float ringR = hitE * 0.75;
					float shock = exp(-abs(dImp - ringR) * 24.0) * (1.0 - hitE * 0.3);
					float shock2 = exp(-abs(dImp - max(hitE - 0.18, 0.0) * 0.55) * 28.0);
					float magmaCore = exp(-dImp * (12.0 - hitE * 5.0));
					float crack = smoothstep(0.14, 0.0, abs(sin(atan(n.x - impactPt.x, n.z - impactPt.z) * 7.0 + dImp * 12.0))) * exp(-dImp * 3.5) * hitE;
					spaceCol += mix(orange, gold, magmaCore) * (magmaCore * 2.6 * hitE + (shock + shock2) * 2.2 + crack * 1.8);
				}
			}
		} else {
			float dLimb = abs(length(oc - sRd * (-b)) - earthR);
			spaceCol += vec3(0.22, 0.62, 1.0) * exp(-dLimb * 12.0) * 1.1;
		}

		float flyP = clamp(t / 3.8, 0.0, 1.0);
		vec2 mPos = mix(vec2(0.76, 0.44), vec2(0.05, -0.10), flyP * flyP);
		vec2 mDir = normalize(vec2(-0.71, -0.54));
		vec2 mRel = p - mPos;
		float dm = length(mRel);
		float hAlong = clamp(-dot(mRel, mDir), 0.0, 0.95);
		float dTail = length(mRel + mDir * hAlong);
		float tailGlow = exp(-dTail * (28.0 - hAlong * 16.0)) * (1.0 - hAlong / 0.95) * (1.0 - hitE * 0.65);
		float rockR = mix(0.024, 0.075, flyP) * (1.0 - smoothstep(0.0, 0.55, hitE) * 0.7);
		float rockMask = smoothstep(rockR, rockR * 0.78, dm) * (1.0 - smoothstep(0.35, 0.75, hitE));
		float burn = exp(-max(dm - rockR * 0.6, 0.0) * 16.0) * (1.0 - smoothstep(0.45, 0.9, hitE));
		vec3 meteorCol = mix(vec3(0.32, 0.14, 0.08), gold * 1.5, smoothstep(0.2, 0.85, fbm(mRel * 38.0 + t * 4.0)));
		spaceCol += mix(orange, vec3(1.0, 0.96, 0.78), clamp(burn * 0.8, 0.0, 1.0)) * (burn * 1.9 + tailGlow * 2.15);
		spaceCol = mix(spaceCol, meteorCol * 1.45, rockMask);

		float entryFlash = smoothstep(5.85, 6.5, t);
		spaceCol += vec3(1.0, 0.72, 0.28) * entryFlash * 1.35;
		float cutBlend = smoothstep(0.0, 0.2, t) * (1.0 - smoothstep(6.25, 6.5, t));
		return mix(original, spaceCol, cutBlend);
	}
	if (t < imp) {
		float prog = clamp((t - 6.5) / max(imp - 6.5, 0.1), 0.0, 1.0);
		col = mix(col, col * vec3(1.18, 0.64, 0.36), 0.38 + prog * 0.24);
		col += mix(orange, red, 0.5) * exp(-abs(rd.y) * 8.0) * (0.3 + prog * 0.45);
		if (rd.y > 0.02) {
			float skyCloud = fbm(vec2(rd.x * 3.2 + t * 0.35, rd.z * 3.2 - t * 0.25));
			vec3 ashSky = mix(vec3(0.18, 0.04, 0.02), vec3(0.95, 0.32, 0.06), smoothstep(0.2, 0.8, skyCloud));
			col = mix(col, ashSky, (0.35 + prog * 0.65) * smoothstep(0.02, 0.4, rd.y) * 0.78);
		}
		float dGround = length(endP.xz);
		col += mix(red, orange, 0.45) * clamp(0.6 / max(abs(dGround - uStrikeRadius), 0.16), 0.0, 2.4) * (0.4 + 0.6 * prog);
		vec3 meteorPos = mix(vec3(68.0, 165.0, -48.0), vec3(0.0, 2.0, 0.0), pow(prog, 1.32));
		vec3 trailDir = normalize(vec3(68.0, 165.0, -48.0));
		float proj = clamp(dot(meteorPos - ro, rd), 0.0, sceneDist);
		float dM = length((ro + rd * proj) - meteorPos);
		col += mix(orange, gold, exp(-dM * 0.055)) * exp(-max(dM - 10.0, 0.0) * 0.052) * 2.9;
		float travel = max(proj - 58.0, 0.0);
		for (int i = 0; i < 48; i++) {
			vec3 pt = ro + rd * travel;
			vec3 rel = pt - meteorPos;
			float dBody = length(rel) - 21.0 + 2.8 * sin(rel.x * 0.45 + t * 5.0) * cos(rel.y * 0.45) * sin(rel.z * 0.45);
			float h = clamp(dot(rel, trailDir), 0.0, 260.0);
			float dCone = length(rel - trailDir * h) - (18.0 + h * 0.16);
			float d = min(dBody, max(dCone, 0.0));
			if (d < 0.4 && travel < sceneDist) {
				if (dBody < 1.6) {
					float magma = fbm(rel.xy * 0.25 + rel.z * 0.18 + t * 2.5);
					col = mix(red * 0.5, gold * 1.5, smoothstep(0.2, 0.65, magma)) * 2.1;
				} else {
					float fade = 1.0 - h / 260.0;
					col = mix(col, mix(orange, gold, fade * fade) * 2.05, fade * 0.94);
				}
				break;
			}
			travel += max(d * 0.65, 1.4);
			if (travel > min(sceneDist, proj + 260.0)) break;
		}
	} else {
		float post = t - imp;
		float fade = clamp(1.0 - post / 6.5, 0.0, 1.0);
		col = mix(col, col * vec3(1.16, 0.72, 0.46), fade * 0.45);
		col += orange * exp(-abs(rd.y) * 7.5) * fade * 0.38;
		float dGround = length(endP.xz);
		float w1 = 5.0 / max(abs(dGround - post * 32.0), 0.18);
		float w2 = 3.8 / max(abs(dGround - max(post - 0.3, 0.0) * 22.0), 0.18);
		float w3 = 2.8 / max(abs(dGround - max(post - 0.65, 0.0) * 14.0), 0.18);
		float w4 = 2.0 / max(abs(dGround - max(post - 1.0, 0.0) * 8.0), 0.18);
		col += mix(orange, gold, 0.48) * clamp(w1 + w2 + w3 + w4, 0.0, 5.2) * fade * 0.78;
		float airR = post * 36.0;
		float b = dot(ro, rd);
		float c = dot(ro, ro) - airR * airR;
		float disc = b * b - c;
		if (disc > 0.0 && fade > 0.01) {
			float th = -b - sqrt(disc);
			if (th > 0.0 && th < sceneDist) {
				vec3 hp = ro + rd * th;
				if (hp.y >= -2.0) {
					float fres = pow(max(1.0 - abs(dot(normalize(hp), -rd)), 0.0), 2.0);
					col += mix(orange, gold, fres) * fres * fade * 2.35;
				}
			}
		}
		float plumeH = min(post * 58.0, 136.0);
		float travel = 0.0;
		for (int i = 0; i < 48; i++) {
			vec3 pt = ro + rd * travel;
			float dome = length(pt) - (16.0 + post * 18.0 * exp(-post * 0.4));
			float stem = length(pt.xz) - (12.5 + 12.0 * exp(-post * 0.38));
			float cap = length(pt - vec3(0.0, plumeH, 0.0)) - (28.0 + post * 7.5);
			float d = smoothMin(dome, min(max(stem, pt.y - plumeH), cap), 7.0);
			if (d < 0.45 && travel < sceneDist && fade > 0.01) {
				float heat = fbm(vec2(atan(pt.z, pt.x) * 3.0 + post * 0.8, pt.y * 0.08 - post * 2.2));
				col = mix(col, mix(red * 0.4, gold * 1.35, smoothstep(0.14, 0.72, heat)) * 1.75, fade * 0.92);
				break;
			}
			travel += max(d * 0.68, 1.6);
			if (travel > min(sceneDist, 400.0)) break;
		}
	}
	return col;
}

vec3 renderSingularity(vec3 original, vec2 uv, vec3 ro, vec3 endP, vec3 rd, float sceneDist, float t, float imp) {
	vec3 core = vec3(0.0, 22.0, 0.0);
	vec3 violet = vec3(0.78, 0.24, 1.0);
	vec3 gold = vec3(1.0, 0.82, 0.34);
	vec3 bone = vec3(0.98, 0.94, 1.0);
	vec3 col = original;

	if (t < imp) {
		float prog = clamp(t / imp, 0.0, 1.0);
		float shrinkStart = imp - 2.1;
		float holeR;
		if (t < shrinkStart) {
			holeR = mix(2.5, 14.5, smoothstep(0.0, 1.0, t / max(shrinkStart, 0.1)));
		} else {
			float sp = (t - shrinkStart) / 2.1;
			holeR = mix(14.5, 0.5, sp * sp);
		}
		float aspect = uResolution.x / max(uResolution.y, 1.0);
		float wCore;
		vec2 coreUv = projectUv(core, uStrikeCamOffset, wCore);
		if (wCore > 0.2) {
			vec2 dUv = uv - coreUv;
			vec2 sUv = vec2(dUv.x * aspect, dUv.y);
			float sr = length(sUv);
			float lens = (0.022 + 0.075 * prog) / max(sr * sr + 0.004, 0.004);
			lens = min(lens, 0.25) * smoothstep(0.92, 0.04, sr);
			vec2 warped = clamp(uv - normalize(dUv + vec2(1e-6)) * lens, 0.0, 1.0);
			col = mix(col, texture(uDiffuse, warped).rgb, smoothstep(0.88, 0.04, sr));
			float einstein = exp(-abs(sr - (0.18 * (holeR / 11.0) + 0.03)) * 32.0);
			col += mix(violet, gold, 0.65) * einstein * 1.9;
		}
		col *= mix(1.0, 0.24, prog);
		vec3 toC = core - ro;
		float proj = clamp(dot(toC, rd), 0.0, sceneDist);
		float dCore = length((ro + rd * proj) - core);
		float jetProj = clamp(-dot(ro.xz, rd.xz) / max(dot(rd.xz, rd.xz), 1e-5), 0.0, sceneDist);
		if (jetProj > 0.0) {
			vec3 jp = ro + rd * jetProj - core;
			float dJet = length(jp.xz);
			float jetPulse = smoothstep(0.25, 0.95, prog) * (t >= shrinkStart ? 2.4 : 1.15);
			float jetBeam = exp(-dJet * (0.45 - 0.12 * sin(jp.y * 0.25 - t * 18.0))) * smoothstep(140.0, 10.0, abs(jp.y));
			col += mix(violet, bone, exp(-dJet * 0.9)) * jetBeam * jetPulse;
		}
		for (int dIdx = 0; dIdx < 2; dIdx++) {
			vec3 diskN = dIdx == 0 ? normalize(vec3(0.28, 0.9, -0.32)) : normalize(vec3(-0.36, 0.72, 0.58));
			float denom = dot(rd, diskN);
			if (abs(denom) > 1e-4) {
				float dt = dot(core - ro, diskN) / denom;
				if (dt > 0.0 && dt < sceneDist) {
					vec3 hp = ro + rd * dt - core;
					float rr = length(hp);
					float outerD = holeR * (dIdx == 0 ? 5.2 : 3.9) + 5.0;
					if (rr > holeR * 0.88 && rr < outerD) {
						float ang = atan(hp.z, hp.x);
						float spinRate = (t >= shrinkStart ? 9.5 : 3.2) * (dIdx == 0 ? 1.0 : -1.35);
						float swirl = fbm(vec2(rr * 0.42 - t * spinRate, ang * 3.0 + t * 2.4));
						float doppler = 0.35 + 0.65 * cos(ang + t * spinRate);
						float band = smoothstep(outerD, holeR * 1.2, rr) * smoothstep(holeR * 0.85, holeR * 1.35, rr);
						col += mix(violet, gold, doppler * 0.8 + 0.2) * (1.2 + 1.9 * swirl) * band * (dIdx == 0 ? 2.1 : 1.35);
					}
				}
			}
		}
		if (proj > 0.0 && proj < sceneDist) {
			float halo = exp(-abs(dCore - holeR * 1.38) * 1.05);
			float photon = exp(-abs(dCore - holeR * 1.14) * 1.6);
			float bh = smoothstep(holeR + 0.25, holeR - 0.12, dCore);
			col = mix(col, vec3(0.01, 0.0, 0.02), bh);
			col += mix(gold, violet, 0.38) * (photon * 3.2 + halo * 1.75);
		}
	} else {
		float post = t - imp;
		float fade = clamp(1.0 - post / 5.2, 0.0, 1.0);
		float dG = length(endP.xz);
		float ang = atan(endP.z, endP.x);
		float jitterWave = sin(ang * 18.0 + post * 16.0) * 4.5 + cos(ang * 9.0 - post * 12.0) * 3.0;
		float r1 = post * 52.0 + jitterWave;
		float r2 = max(post - 0.3, 0.0) * 36.0 - jitterWave * 0.8;
		float r3 = max(post - 0.65, 0.0) * 20.0;
		float w1 = 7.4 / max(abs(dG - r1), 0.2);
		float w2 = 5.4 / max(abs(dG - r2), 0.22);
		float w3 = 3.8 / max(abs(dG - r3), 0.25);
		float waveMask = smoothstep(3.8, 0.0, abs(dG - r1));
		col = mix(col, vec3(0.04, 0.0, 0.08), fade * 0.48);
		col += mix(violet, bone, waveMask * 0.85) * (clamp(w1 + w2 + w3, 0.0, 5.5) * 0.92 + waveMask * 2.1) * fade;

		float airR = post * 52.0;
		float b = dot(ro - core, rd);
		float c = dot(ro - core, ro - core) - airR * airR;
		float disc = b * b - c;
		if (disc > 0.0 && fade > 0.01) {
			float th = -b - sqrt(disc);
			if (th > 0.0 && th < sceneDist) {
				vec3 hp = ro + rd * th - core;
				float fres = pow(max(1.0 - abs(dot(normalize(hp), -rd)), 0.0), 1.9);
				float jag = 0.6 + 0.4 * sin(atan(hp.z, hp.x) * 18.0 + post * 22.0);
				col += mix(violet, bone, fres) * fres * jag * fade * 2.9;
			}
		}
		float scareInvert = smoothstep(0.18, 0.0, post);
		if (scareInvert > 0.05) {
			float lu = dot(col, vec3(0.299, 0.587, 0.114));
			col = mix(col, vec3(step(0.36, lu)) * mix(violet, bone, 0.7), scareInvert);
		}
	}
	return col;
}

vec3 renderChrono(vec3 original, vec3 ro, vec3 endP, vec3 rd, float sceneDist, float t, float imp) {
	vec3 teal = vec3(0.14, 0.96, 0.84);
	vec3 ice = vec3(0.84, 1.0, 1.0);
	vec3 col = original;
	float R = uStrikeRadius;
	if (t < imp) {
		float prog = clamp(t / imp, 0.0, 1.0);
		if (rd.y > 0.02) {
			float dial = smoothstep(0.05, 0.0, abs(sin(atan(rd.z, rd.x) * 6.0))) * smoothstep(0.02, 0.35, rd.y);
			col = mix(col, mix(vec3(0.02, 0.14, 0.18), vec3(0.08, 0.48, 0.56), dial), smoothstep(0.0, 0.18, prog) * 0.62);
		}
		float domeR = R * smoothstep(0.0, 0.22, prog);
		if (length(endP) < domeR) {
			float gray = dot(col, vec3(0.299, 0.587, 0.114));
			col = mix(col, vec3(gray) * vec3(0.55, 1.18, 1.28), 0.84);
			float gDist = length(endP.xz);
			float clockHand1 = smoothstep(0.9, 0.0, abs(sin(atan(endP.z, endP.x) - 0.8)) * gDist) * step(gDist, domeR * 0.92);
			float clockHand2 = smoothstep(0.65, 0.0, abs(sin(atan(endP.z, endP.x) + 1.2)) * gDist) * step(gDist, domeR * 0.62);
			col += mix(teal, ice, 0.7) * (clockHand1 + clockHand2) * 0.55;
		}
		float b = dot(ro, rd);
		float c = dot(ro, ro) - domeR * domeR;
		float disc = b * b - c;
		if (disc > 0.0) {
			float th = -b - sqrt(disc);
			if (th > 0.0 && th < sceneDist) {
				vec3 hp = ro + rd * th;
				if (hp.y >= -1.0) {
					float fres = pow(max(1.0 - abs(dot(normalize(hp), -rd)), 0.0), 2.0);
					float grid = smoothstep(0.18, 0.0, abs(sin(atan(hp.z, hp.x) * 10.0 + t * 0.9)) * abs(sin(hp.y * 0.7 - t * 1.4)));
					col += mix(teal, ice, fres) * (fres * 2.0 + grid * 0.8 + 0.18);
				}
			}
		}
		for (int i = 0; i < 3; i++) {
			float tilt = i == 0 ? 0.42 : (i == 1 ? -0.52 : 0.85);
			float spin = t * (i == 0 ? 1.8 : (i == 1 ? -2.1 : 2.6));
			vec3 nr = normalize(vec3(sin(spin) * sin(tilt), cos(tilt), cos(spin) * sin(tilt)));
			float denom = dot(rd, nr);
			if (abs(denom) > 1e-4) {
				float rt = -dot(ro - vec3(0.0, 4.0, 0.0), nr) / denom;
				if (rt > 0.0 && rt < sceneDist) {
					vec3 hp = ro + rd * rt - vec3(0.0, 4.0, 0.0);
					float rr = abs(length(hp) - domeR * (1.06 + float(i) * 0.14));
					col += mix(teal, ice, 0.65) * exp(-rr * 0.85) * 1.65;
				}
			}
		}
	} else {
		float post = t - imp;
		float fade = clamp(1.0 - post / 3.8, 0.0, 1.0);
		float ring = clamp(4.8 / max(abs(length(endP) - post * 48.0), 0.22), 0.0, 4.0) * fade;
		float shard = smoothstep(0.06, 0.0, abs(sin(atan(endP.z, endP.x) * 16.0 + post * 2.8))) * fade;
		col = original * (0.7 + fade * 0.7) + mix(teal, ice, 0.65) * (ring * 0.9 + shard * 1.65);
	}
	return col;
}

vec3 renderTempest(vec3 original, vec3 ro, vec3 endP, vec3 rd, float sceneDist, float t, float imp) {
	vec3 blue = vec3(0.22, 0.74, 1.0);
	vec3 white = vec3(0.92, 0.98, 1.0);
	vec3 col = mix(original, original * vec3(0.36, 0.54, 0.92), smoothstep(0.0, 1.0, t) * 0.64 * (1.0 - smoothstep(imp, uStrikeDuration, t)));
	if (rd.y > 0.02) {
		float sc = fbm(vec2(rd.x * 4.2 + t * 0.55, rd.z * 4.2 - t * 0.4));
		float flashSheet = step(0.92, sin(t * 17.0) * cos(t * 7.3));
		vec3 stormSky = mix(vec3(0.04, 0.08, 0.18), vec3(0.28, 0.56, 0.95) * (1.0 + flashSheet * 1.4), smoothstep(0.25, 0.78, sc));
		col = mix(col, stormSky, smoothstep(0.0, 1.0, t) * (1.0 - smoothstep(imp, uStrikeDuration, t)) * smoothstep(0.02, 0.3, rd.y) * 0.78);
	}
	if (abs(rd.y) > 1e-4) {
		float rt = (84.0 - ro.y) / rd.y;
		if (rt > 0.0 && rt < sceneDist) {
			vec3 hp = ro + rd * rt;
			float rr = abs(length(hp.xz) - 30.0);
			float satFade = 1.0 - smoothstep(imp, uStrikeDuration, t);
			col += mix(blue, white, 0.4) * exp(-rr * 0.22) * (0.85 + 0.55 * sin(atan(hp.z, hp.x) * 6.0 + t * 5.0)) * satFade * 2.0;
		}
	}
	float hitTimes[5] = float[5](2.0, 3.1, 4.2, 5.3, 6.4);
	for (int i = 0; i < 5; i++) {
		vec3 target = vec3(uTempestOffsets[i].x, 0.0, uTempestOffsets[i].y);
		if (i > 0) {
			vec3 prevT = vec3(uTempestOffsets[i - 1].x, 0.0, uTempestOffsets[i - 1].y);
			vec2 seg = target.xz - prevT.xz;
			float segLen2 = max(dot(seg, seg), 1e-4);
			float segProj = clamp(dot(endP.xz - prevT.xz, seg) / segLen2, 0.0, 1.0);
			float dArc = length(endP.xz - (prevT.xz + seg * segProj));
			float arcFade = 1.0 - smoothstep(imp, uStrikeDuration, t);
			col += blue * exp(-dArc * 0.9) * (0.55 + 0.45 * sin(segProj * 18.0 - t * 14.0)) * arcFade * 0.85;
		}
		float dt = t - hitTimes[i];
		if (dt > -1.0 && dt < 0.0) {
			col += blue * clamp(0.5 / max(abs(length(endP.xz - target.xz) - 4.8), 0.1), 0.0, 2.4) * 0.9;
		} else if (dt >= 0.0 && dt < 1.65) {
			float fade = exp(-dt * 1.8);
			vec2 roxz = ro.xz - target.xz;
			float tt = clamp(-dot(roxz, rd.xz) / max(dot(rd.xz, rd.xz), 1e-5), 0.0, sceneDist);
			vec3 hp = ro + rd * tt - target;
			if (tt > 0.0 && hp.y > -6.0 && hp.y < 165.0) {
				float jitter = sin(hp.y * 0.52 + t * 44.0 + float(i) * 4.0) * 2.3 + sin(hp.y * 1.4 - t * 30.0) * 0.8;
				float branch = sin(hp.y * 0.35 - t * 35.0 + float(i)) * 4.8;
				float dBolt = length(vec2(hp.x - jitter, hp.z + jitter * 0.6));
				float dBranch = length(vec2(hp.x - branch, hp.z + jitter));
				col += mix(blue, white, exp(-dBolt * 0.6)) * (exp(-dBolt * 0.2) * 3.2 + exp(-dBranch * 0.5) * 1.6) * fade;
			}
			col += blue * clamp(3.8 / max(abs(length(endP.xz - target.xz) - dt * 36.0), 0.2), 0.0, 4.0) * fade * 0.95;
		}
	}
	return col;
}

vec3 renderTunnelArrow(vec3 original, vec3 ro, vec3 endP, vec3 rd, float sceneDist, float t, float imp) {
	vec3 rose = vec3(1.0, 0.36, 0.52);
	vec3 gold = vec3(1.0, 0.88, 0.42);
	vec3 white = vec3(1.0, 0.96, 0.96);
	float yawBase = uStrikeVariant * 2.0943951;
	float bx = cos(yawBase);
	float bz = sin(yawBase);
	vec3 col = original;
	vec3 arrowPos;
	vec3 dir;
	if (t < imp) {
		float p = clamp(t / max(imp, 0.1), 0.0, 1.0);
		float fp = p * p;
		arrowPos = vec3(bx * 68.0 * (1.0 - fp), 84.0 * (1.0 - fp) + 1.0, bz * 68.0 * (1.0 - fp));
		dir = normalize(vec3(-bx * 68.0, -84.0, -bz * 68.0));
	} else {
		float dp = clamp((t - imp) / 5.2, 0.0, 1.0);
		arrowPos = vec3(-bx * dp * 34.0, -dp * 72.0, -bz * dp * 34.0);
		dir = normalize(vec3(-bx * 34.0, -72.0, -bz * 34.0));
	}
	vec3 projPt = ro + rd * clamp(dot(arrowPos - ro, rd), 0.0, sceneDist);
	float dCore = length(projPt - arrowPos);
	col += mix(rose, gold, exp(-dCore * 0.18)) * exp(-dCore * 0.15) * 2.6;
	float hCone = clamp(dot(projPt - arrowPos, -dir), 0.0, 14.0);
	float dCone = abs(length(projPt - (arrowPos - dir * hCone)) - (0.8 + hCone * 0.48));
	col += mix(gold, white, 0.4) * exp(-dCone * 1.4) * (1.0 - hCone / 14.0) * 1.45;
	float hTrail = clamp(dot(projPt - arrowPos, -dir), 0.0, 68.0);
	vec3 tClosest = arrowPos - dir * hTrail;
	float dTrail = length(projPt - tClosest);
	float helix = sin(hTrail * 1.15 - t * 30.0) * 1.7;
	float ringWave = abs(fract(hTrail * 0.22 - t * 5.0) - 0.5);
	float tailFade = 1.0 - hTrail / 68.0;
	col += mix(rose, white, exp(-dTrail * 0.55)) * exp(-max(dTrail - 1.4 - ringWave * 1.6, 0.0) * 0.42) * tailFade * 1.9;
	col += gold * exp(-abs(dTrail - abs(helix)) * 1.1) * tailFade * 1.25;
	float boreT = t - imp;
	if (boreT > 0.0 && boreT < 5.6) {
		float w = 4.2 / max(abs(length(endP.xz - arrowPos.xz) - fract(boreT * 2.5) * 22.0), 0.2);
		col += mix(rose, gold, 0.4) * clamp(w, 0.0, 3.2) * 0.75;
	}
	if (boreT >= 5.2) {
		float ep = boreT - 5.2;
		float fade = clamp(1.0 - ep / 2.8, 0.0, 1.0);
		float wEnd = 5.6 / max(abs(length(endP - arrowPos) - ep * 42.0), 0.24);
		col += mix(rose, white, 0.5) * clamp(wEnd, 0.0, 4.0) * fade;
	}
	return col;
}

vec3 renderCursedShrine(vec3 original, vec2 uv, vec3 ro, vec3 endP, vec3 rd, float sceneDist, float t, float imp) {
	float active = smoothstep(0.0, 0.85, t) * (1.0 - smoothstep(uStrikeDuration - 1.2, uStrikeDuration, t));
	vec3 redSky = vec3(0.62, 0.03, 0.04);
	vec3 tealPool = vec3(0.06, 0.4, 0.48);
	float cloud = fbm(vec2(rd.x * 3.8 + t * 0.18, rd.z * 3.8 - t * 0.12));
	vec3 col = original;
	col = mix(col, col * vec3(1.18, 0.56, 0.58), active * 0.46);
	col += vec3(0.86, 0.08, 0.12) * exp(-abs(rd.y) * 8.5) * active * 0.48;
	if (rd.y > 0.015) {
		vec3 bloodSky = mix(vec3(0.05, 0.0, 0.01), redSky * 1.95, smoothstep(0.2, 0.74, cloud));
		vec3 moonDir = normalize(vec3(0.0, 0.36, -1.0));
		float moon = exp(-length(rd - moonDir) * 9.5);
		float moonCore = smoothstep(0.11, 0.08, length(rd - moonDir));
		bloodSky += vec3(1.0, 0.16, 0.18) * moon * 1.4 + vec3(1.0, 0.85, 0.78) * moonCore * 1.1;
		col = mix(col, bloodSky, active * smoothstep(0.015, 0.32, rd.y) * 0.92);
	} else {
		float wave = fbm(endP.xz * 0.12 + vec2(t * 0.45, -t * 0.32));
		vec3 mirrorTint = mix(vec3(0.02, 0.08, 0.14), tealPool * 1.55, wave);
		col = mix(col, col * 0.45 + mirrorTint * 0.75, active * 0.68);
	}
	float dG = length(endP.xz);
	float dFeet = length(endP.xz - vec2(0.0, 14.5));
	float spreadWave = clamp(4.8 / max(abs(dFeet - clamp((t - 0.18) * 28.0, 0.0, 66.0)), 0.18), 0.0, 3.8) * step(t, 3.0);
	float signPulse = clamp(3.6 / max(abs(dFeet - fract(max(t - 0.9, 0.0) * 0.9) * 54.0), 0.2), 0.0, 3.2) * step(0.9, t) * step(t, 4.2);
	float rune = smoothstep(0.12, 0.0, abs(sin(atan(endP.z - 14.5, endP.x) * 8.0 + t * 2.0))) * step(dFeet, 24.0) * smoothstep(2.0, 8.0, dFeet) * step(t, 4.5);
	col += vec3(1.0, 0.14, 0.18) * (clamp(0.75 / max(abs(dG - uStrikeRadius), 0.14), 0.0, 2.8) * 0.9 + spreadWave * 1.05 + signPulse * 0.95 + rune * 0.9) * active;
	col += vec3(0.95, 0.1, 0.12) * exp(-max(dG - 14.0, 0.0) * 0.085) * active * 0.46;

	if (t >= imp && t < uStrikeDuration - 0.8) {
		float st = floor(t * 18.0);
		for (int i = 0; i < 4; i++) {
			float sAng = hash21(vec2(st + float(i) * 11.0, 1.3 + float(i))) * 3.14159;
			vec2 sC = vec2(hash21(vec2(st + float(i) * 5.0, 2.7)) - 0.5, hash21(vec2(st + float(i) * 5.0, 4.1)) - 0.5) * 0.65;
			vec2 p = rot2(sAng) * (uv - 0.5 - sC);
			float cut = smoothstep(0.008, 0.001, abs(p.y)) * smoothstep(0.46, 0.02, abs(p.x));
			vec3 sCol = i % 2 == 0 ? vec3(1.0, 0.96, 0.96) : vec3(1.0, 0.12, 0.16);
			col = mix(col, sCol, cut * 0.95);
		}
		float post = t - imp;
		col += vec3(1.0, 0.16, 0.2) * clamp(4.6 / max(abs(dG - fract(post * 0.85) * uStrikeRadius), 0.2), 0.0, 3.0) * 0.6;
	}
	return col;
}

void main() {
	vec2 uv = vTexCoord;
	float depth = uHasDepth > 0.5 ? texture(uDepth, uv).r : 1.0;
	vec3 col = uChroma > 0.0001 ? sampleChromaRot(uv, uChroma, uGlobalTime * 5.0) : texture(uDiffuse, uv).rgb;

	if (uStrikeActive > 0.5 && uHasDepth > 0.5) {
		vec3 ro = worldRelCam(uv, 0.0) + uStrikeCamOffset;
		vec3 endP = worldRelCam(uv, depth) + uStrikeCamOffset;
		vec3 rd = normalize(endP - ro);
		float sceneDist = length(endP - ro);

		if (uStrikeType == 0) col = renderStarfall(col, uv, ro, endP, rd, sceneDist, uStrikeTime, uStrikeImpact);
		if (uStrikeType == 1) col = renderSingularity(col, uv, ro, endP, rd, sceneDist, uStrikeTime, uStrikeImpact);
		if (uStrikeType == 2) col = renderHelios(col, uv, ro, endP, rd, sceneDist, uStrikeTime, uStrikeImpact);
		if (uStrikeType == 3) col = renderChrono(col, ro, endP, rd, sceneDist, uStrikeTime, uStrikeImpact);
		if (uStrikeType == 4) col = renderTempest(col, ro, endP, rd, sceneDist, uStrikeTime, uStrikeImpact);
		if (uStrikeType == 5) col = renderTunnelArrow(col, ro, endP, rd, sceneDist, uStrikeTime, uStrikeImpact);
		if (uStrikeType == 6) col = renderCursedShrine(col, uv, ro, endP, rd, sceneDist, uStrikeTime, uStrikeImpact);
	}

	if (uAimActive > 0.5) {
		col = applyAim(col, uv, depth);
	}

	if (uImpactFrame > 0.45) {
		float luma = dot(col, vec3(0.299, 0.587, 0.114));
		col = vec3(step(0.42, luma));
	}

	if (uFlash > 0.001) {
		col = mix(col, vec3(1.0, 0.99, 0.96), clamp(uFlash, 0.0, 1.0));
	}

	if (uCinemaBars > 0.001) {
		float bar = 0.095 * uCinemaBars;
		if (uv.y < bar || uv.y > 1.0 - bar) {
			col = vec3(0.0);
		}
	}

	fragColor = vec4(clamp(col, 0.0, 1.0), 1.0);
}
