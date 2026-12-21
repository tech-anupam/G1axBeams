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

float sdOcta(vec3 p, float s) {
	p = abs(p);
	return (p.x + p.y + p.z - s) * 0.57735027;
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
		float warpWave = sin(ang * 4.0 + d * 0.25 - t * 4.8);
		float spiral = smoothstep(0.32, 0.0, abs(warpWave)) * smoothstep(rMax, 1.0, d);
		float well = smoothstep(14.0, 0.0, d);
		col = mix(col, col * 0.35, well * 0.75);
		col += vec3(0.76, 0.3, 1.0) * (spiral * 1.2 + clamp(0.45 / max(abs(d - rMax), 0.1), 0.0, 2.2) * 0.75);
		col += vec3(1.0, 0.78, 0.34) * smoothstep(0.2, 0.0, abs(sin(ang * 3.0 - d * 0.2 + t * 3.2))) * smoothstep(rMax, 2.0, d) * 0.75;

		float tr = 0.0;
		for (int i = 0; i < 36; i++) {
			vec3 pt = startP + rd * tr - vec3(0.0, 4.0 + sin(t * 3.0) * 0.8, 0.0);
			pt.xz = rot2(t * 2.5) * pt.xz;
			pt.yz = rot2(t * 1.6) * pt.yz;
			float sd = abs(sdOcta(pt, 2.8)) - 0.11;
			if (sd < 0.05 && tr < sceneDist) {
				col = mix(col, vec3(1.0, 0.85, 0.42) * 2.0, 0.92);
				break;
			}
			tr += max(sd, 0.16);
			if (tr > min(sceneDist, 240.0)) break;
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
	if (uAimType == 1) { accent = vec3(0.75, 0.32, 1.0); rMax = 46.0; }
	if (uAimType == 2) { accent = vec3(1.0, 0.84, 0.2); rMax = 42.0; }
	if (uAimType == 3) { accent = vec3(0.16, 0.96, 0.86); rMax = 40.0; }
	if (uAimType == 4) { accent = vec3(0.24, 0.76, 1.0); rMax = 44.0; }
	if (uAimType == 5) { accent = vec3(0.98, 0.44, 0.56); rMax = 34.0; }
	if (uAimType == 6) { accent = vec3(0.86, 0.15, 0.18); rMax = 52.0; }

	vec3 col = original;
	float sr = length(suv);
	if (uAimType == 1) {
		float warp = smoothstep(0.0, 0.4, t) * (0.015 / max(sr + 0.14, 0.14)) * smoothstep(0.85, 0.04, sr);
		vec2 wUv = clamp(uv - normalize(c + vec2(1e-6)) * warp, 0.0, 1.0);
		col = mix(col, texture(uDiffuse, wUv).rgb, 0.9);
	}

	if (uHasDepth > 0.5 && uAimHit > 0.5 && depth < 0.99999) {
		col = renderBlockTarget(col, startP, endP, rd, sceneDist, accent, rMax, t, uAimType);
	}

	float edgePress = smoothstep(0.38, 0.78, sr);
	col *= mix(1.0, 0.62, edgePress * smoothstep(0.0, 0.35, t));

	float corner = step(0.38, abs(c.x)) * step(0.34, abs(c.y));
	float tickH = smoothstep(0.0028, 0.0005, abs(abs(c.y) - 0.39)) * corner;
	float tickV = smoothstep(0.0028, 0.0005, abs(abs(c.x) - 0.42)) * corner;
	col += accent * (tickH + tickV) * 1.1;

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
		float pulse = 0.34 / max(abs(fract(distEnd * 0.07 - t * (1.6 + prog * 2.8)) - 0.5) * 2.0, 0.04);
		float glow = 32.0 / max(distEnd * distEnd + 8.0, 8.0);
		col = original * (mix(1.0, 0.36, prog) + glow * 0.78 + pulse * 0.65 * prog) * mix(vec3(1.0), gold, prog * 0.48);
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
	if (t < imp) {
		float prog = clamp(t / imp, 0.0, 1.0);
		col = mix(col, col * vec3(0.5, 0.28, 0.2), prog * 0.72);
		float fallT = clamp((t - 0.1) / max(imp - 0.1, 0.1), 0.0, 1.0);
		vec3 meteorPos = mix(vec3(58.0, 145.0, -40.0), vec3(0.0, 2.0, 0.0), pow(fallT, 1.35));
		vec3 trailDir = normalize(vec3(58.0, 145.0, -40.0));
		float proj = clamp(dot(meteorPos - ro, rd), 0.0, sceneDist);
		float dM = length((ro + rd * proj) - meteorPos);
		col += mix(orange, gold, exp(-dM * 0.06)) * exp(-max(dM - 9.0, 0.0) * 0.058) * 2.6;
		float travel = max(proj - 52.0, 0.0);
		for (int i = 0; i < 48; i++) {
			vec3 pt = ro + rd * travel;
			vec3 rel = pt - meteorPos;
			float dBody = length(rel) - 18.0 + 2.4 * sin(rel.x * 0.45 + t * 5.0) * cos(rel.y * 0.45) * sin(rel.z * 0.45);
			float h = clamp(dot(rel, trailDir), 0.0, 240.0);
			float dCone = length(rel - trailDir * h) - (16.0 + h * 0.15);
			float d = min(dBody, max(dCone, 0.0));
			if (d < 0.4 && travel < sceneDist) {
				if (dBody < 1.5) {
					float magma = fbm(rel.xy * 0.25 + rel.z * 0.18 + t * 2.5);
					col = mix(red * 0.5, gold * 1.5, smoothstep(0.2, 0.65, magma)) * 2.0;
				} else {
					float fade = 1.0 - h / 240.0;
					col = mix(col, mix(orange, gold, fade * fade) * 1.95, fade * 0.94);
				}
				break;
			}
			travel += max(d * 0.65, 1.4);
			if (travel > min(sceneDist, proj + 250.0)) break;
		}
	} else {
		float post = t - imp;
		float fade = clamp(1.0 - post / 6.0, 0.0, 1.0);
		float dGround = length(endP.xz);
		float w1 = 4.2 / max(abs(dGround - post * 28.0), 0.18);
		float w2 = 3.0 / max(abs(dGround - max(post - 0.35, 0.0) * 19.0), 0.18);
		float w3 = 2.2 / max(abs(dGround - max(post - 0.7, 0.0) * 12.0), 0.18);
		col += mix(orange, gold, 0.45) * clamp(w1 + w2 + w3, 0.0, 4.4) * fade * 0.72;
		float airR = post * 32.0;
		float b = dot(ro, rd);
		float c = dot(ro, ro) - airR * airR;
		float disc = b * b - c;
		if (disc > 0.0 && fade > 0.01) {
			float th = -b - sqrt(disc);
			if (th > 0.0 && th < sceneDist) {
				vec3 hp = ro + rd * th;
				if (hp.y >= -2.0) {
					float fres = pow(max(1.0 - abs(dot(normalize(hp), -rd)), 0.0), 2.1);
					col += mix(orange, gold, fres) * fres * fade * 2.1;
				}
			}
		}
		float plumeH = min(post * 54.0, 118.0);
		float travel = 0.0;
		for (int i = 0; i < 48; i++) {
			vec3 pt = ro + rd * travel;
			float dome = length(pt) - (14.0 + post * 16.0 * exp(-post * 0.4));
			float stem = length(pt.xz) - (11.5 + 11.0 * exp(-post * 0.38));
			float cap = length(pt - vec3(0.0, plumeH, 0.0)) - (24.0 + post * 6.5);
			float d = smoothMin(dome, min(max(stem, pt.y - plumeH), cap), 6.5);
			if (d < 0.45 && travel < sceneDist && fade > 0.01) {
				float heat = fbm(vec2(atan(pt.z, pt.x) * 3.0 + post * 0.8, pt.y * 0.08 - post * 2.2));
				col = mix(col, mix(red * 0.4, gold * 1.3, smoothstep(0.14, 0.72, heat)) * 1.65, fade * 0.9);
				break;
			}
			travel += max(d * 0.68, 1.6);
			if (travel > min(sceneDist, 380.0)) break;
		}
	}
	return col;
}

vec3 renderSingularity(vec3 original, vec2 uv, vec3 ro, vec3 endP, vec3 rd, float sceneDist, float t, float imp) {
	vec3 core = vec3(0.0, 18.0, 0.0);
	vec3 violet = vec3(0.75, 0.24, 1.0);
	vec3 gold = vec3(1.0, 0.82, 0.34);
	vec3 bone = vec3(0.98, 0.94, 1.0);
	vec3 col = original;

	if (t < imp) {
		float prog = clamp(t / imp, 0.0, 1.0);
		float shrinkStart = imp - 1.8;
		float holeR;
		if (t < shrinkStart) {
			holeR = mix(2.0, 11.2, smoothstep(0.0, 1.0, t / max(shrinkStart, 0.1)));
		} else {
			float sp = (t - shrinkStart) / 1.8;
			holeR = mix(11.2, 0.45, sp * sp);
		}
		float aspect = uResolution.x / max(uResolution.y, 1.0);
		float wCore;
		vec2 coreUv = projectUv(core, uStrikeCamOffset, wCore);
		if (wCore > 0.2) {
			vec2 dUv = uv - coreUv;
			vec2 sUv = vec2(dUv.x * aspect, dUv.y);
			float sr = length(sUv);
			float lens = (0.018 + 0.065 * prog) / max(sr * sr + 0.004, 0.004);
			lens = min(lens, 0.22) * smoothstep(0.9, 0.04, sr);
			vec2 warped = clamp(uv - normalize(dUv + vec2(1e-6)) * lens, 0.0, 1.0);
			col = mix(col, texture(uDiffuse, warped).rgb, smoothstep(0.85, 0.04, sr));
			float einstein = exp(-abs(sr - (0.16 * (holeR / 10.0) + 0.03)) * 34.0);
			col += mix(violet, gold, 0.6) * einstein * 1.65;
		}
		col *= mix(1.0, 0.28, prog);
		vec3 toC = core - ro;
		float proj = clamp(dot(toC, rd), 0.0, sceneDist);
		float dCore = length((ro + rd * proj) - core);
		vec3 diskN = normalize(vec3(0.28, 0.9, -0.32));
		float denom = dot(rd, diskN);
		if (abs(denom) > 1e-4) {
			float dt = dot(core - ro, diskN) / denom;
			if (dt > 0.0 && dt < sceneDist) {
				vec3 hp = ro + rd * dt - core;
				float rr = length(hp);
				float outerD = holeR * 4.8 + 4.0;
				if (rr > holeR * 0.9 && rr < outerD) {
					float ang = atan(hp.z, hp.x);
					float spinRate = t >= shrinkStart ? 8.0 : 2.8;
					float swirl = fbm(vec2(rr * 0.45 - t * spinRate, ang * 3.0 + t * 2.2));
					float doppler = 0.35 + 0.65 * cos(ang + t * spinRate);
					float band = smoothstep(outerD, holeR * 1.25, rr) * smoothstep(holeR * 0.85, holeR * 1.35, rr);
					col += mix(violet, gold, doppler * 0.8 + 0.2) * (1.1 + 1.8 * swirl) * band * 1.95;
				}
			}
		}
		if (proj > 0.0 && proj < sceneDist) {
			float halo = exp(-abs(dCore - holeR * 1.36) * 1.15);
			float photon = exp(-abs(dCore - holeR * 1.14) * 1.7);
			float bh = smoothstep(holeR + 0.25, holeR - 0.12, dCore);
			col = mix(col, vec3(0.01, 0.0, 0.02), bh);
			col += mix(gold, violet, 0.38) * (photon * 2.8 + halo * 1.45);
		}
	} else {
		float post = t - imp;
		float fade = clamp(1.0 - post / 4.8, 0.0, 1.0);
		float dG = length(endP.xz);
		float ang = atan(endP.z, endP.x);
		float jitterWave = sin(ang * 18.0 + post * 16.0) * 3.2 + cos(ang * 9.0 - post * 12.0) * 2.2;
		float r1 = post * 38.0 + jitterWave;
		float r2 = max(post - 0.3, 0.0) * 26.0 - jitterWave * 0.8;
		float r3 = max(post - 0.65, 0.0) * 15.0;
		float w1 = 6.2 / max(abs(dG - r1), 0.2);
		float w2 = 4.6 / max(abs(dG - r2), 0.22);
		float w3 = 3.2 / max(abs(dG - r3), 0.25);
		float waveMask = smoothstep(3.2, 0.0, abs(dG - r1));
		col = mix(col, vec3(0.05, 0.0, 0.09), fade * 0.45);
		col += mix(violet, bone, waveMask * 0.85) * (clamp(w1 + w2 + w3, 0.0, 5.0) * 0.85 + waveMask * 1.8) * fade;

		float airR = post * 38.0;
		float b = dot(ro - core, rd);
		float c = dot(ro - core, ro - core) - airR * airR;
		float disc = b * b - c;
		if (disc > 0.0 && fade > 0.01) {
			float th = -b - sqrt(disc);
			if (th > 0.0 && th < sceneDist) {
				vec3 hp = ro + rd * th - core;
				float fres = pow(max(1.0 - abs(dot(normalize(hp), -rd)), 0.0), 1.9);
				float jag = 0.65 + 0.35 * sin(atan(hp.z, hp.x) * 16.0 + post * 22.0);
				col += mix(violet, bone, fres) * fres * jag * fade * 2.6;
			}
		}
		float scareInvert = smoothstep(0.16, 0.0, post);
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
		float domeR = R * smoothstep(0.0, 0.22, prog);
		if (length(endP) < domeR) {
			float gray = dot(col, vec3(0.299, 0.587, 0.114));
			col = mix(col, vec3(gray) * vec3(0.6, 1.14, 1.24), 0.82);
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
	vec3 col = mix(original, original * vec3(0.42, 0.6, 0.94), smoothstep(0.0, 1.0, t) * 0.58 * (1.0 - smoothstep(imp, uStrikeDuration, t)));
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
		float dt = t - hitTimes[i];
		vec3 target = vec3(uTempestOffsets[i].x, 0.0, uTempestOffsets[i].y);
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
	col += mix(rose, gold, exp(-dCore * 0.18)) * exp(-dCore * 0.15) * 2.4;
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
	if (rd.y > 0.015) {
		vec3 bloodSky = mix(vec3(0.05, 0.0, 0.01), redSky * 1.7, smoothstep(0.22, 0.76, cloud));
		col = mix(col, bloodSky, active * smoothstep(0.015, 0.34, rd.y) * 0.9);
	} else {
		float wave = fbm(endP.xz * 0.12 + vec2(t * 0.45, -t * 0.32));
		vec3 mirrorTint = mix(vec3(0.02, 0.08, 0.14), tealPool * 1.45, wave);
		col = mix(col, col * 0.5 + mirrorTint * 0.7, active * 0.65);
	}
	float dG = length(endP.xz);
	col += vec3(0.95, 0.12, 0.16) * clamp(0.65 / max(abs(dG - uStrikeRadius), 0.14), 0.0, 2.6) * active * 0.85;
	col += vec3(0.9, 0.1, 0.12) * exp(-max(dG - 12.0, 0.0) * 0.1) * active * 0.38;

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
