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

vec3 neonRing(vec3 base, float dist, vec3 col, float width) {
	float edge = smoothstep(width, 0.0, abs(dist));
	float halo = clamp(width * 1.6 / max(abs(dist), width * 0.45), 0.0, 1.0) * 0.55;
	return base + col * (edge + halo);
}

vec3 sampleChromaRot(vec2 uv, float strength, float angle) {
	vec2 onePx = vec2(1.0 / max(uResolution.x, 1.0), 1.0 / max(uResolution.y, 1.0));
	float scale = strength * 1350.0;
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
	float cube = 0.12 / max(sdTargetCube(endP), 0.04);
	col += accent * clamp(cube, 0.0, 2.2) * 0.8;

	float travel = 0.0;
	for (int i = 0; i < 40; i++) {
		float safe = sdTargetCube(startP + rd * travel);
		if (safe < 0.015) {
			if (travel <= sceneDist) {
				col = mix(col, accent * 2.0, 0.9);
			}
			break;
		}
		travel += safe;
		if (travel > min(sceneDist, 240.0)) break;
	}

	if (type == 0) {
		float bull = 0.42 / max(min(abs(d - rMax), min(abs(d - 14.0), abs(d - 4.0))), 0.08);
		float pulse = 0.36 / max(abs(d - rMax * fract(-t * 0.95)), 0.08);
		col += accent * (clamp(bull, 0.0, 2.4) * 0.8 + clamp(pulse, 0.0, 2.0) * 0.72 + smoothstep(rMax, rMax - 0.8, d) * 0.18);

		vec3 trajDir = normalize(vec3(0.42, 1.0, -0.28));
		float proj = clamp(dot(-startP, rd), 0.0, sceneDist);
		vec3 hp = startP + rd * proj;
		float h = clamp(dot(hp, trajDir), 0.0, 120.0);
		float dLine = length(hp - trajDir * h);
		float dashes = smoothstep(0.1, 0.85, sin(h * 0.65 + t * 16.0));
		col += vec3(1.0, 0.88, 0.38) * exp(-dLine * 0.52) * dashes * 1.45;
	} else if (type == 1) {
		float ang = atan(endP.z, endP.x);
		float spiral1 = smoothstep(0.28, 0.0, abs(sin(ang * 3.0 + d * 0.28 - t * 4.5))) * smoothstep(rMax, 0.8, d);
		float spiral2 = smoothstep(0.24, 0.0, abs(sin(ang * 4.0 - d * 0.22 + t * 3.2))) * smoothstep(rMax, 1.5, d);
		float rim = 0.42 / max(abs(d - rMax * (1.0 - 0.1 * sin(t * 2.5))), 0.08);
		col += vec3(0.76, 0.3, 1.0) * (spiral1 * 1.1 + clamp(rim, 0.0, 2.2) * 0.8);
		col += vec3(1.0, 0.78, 0.34) * spiral2 * 0.75;

		float tr = 0.0;
		for (int i = 0; i < 36; i++) {
			vec3 pt = startP + rd * tr - vec3(0.0, 2.8 + sin(t * 3.2) * 0.7, 0.0);
			pt.xz = rot2(t * 2.6) * pt.xz;
			pt.yz = rot2(t * 1.7) * pt.yz;
			float sd = abs(sdOcta(pt, 2.4)) - 0.1;
			if (sd < 0.04 && tr < sceneDist) {
				col = mix(col, vec3(1.0, 0.84, 0.42) * 2.0, 0.92);
				break;
			}
			tr += max(sd, 0.15);
			if (tr > min(sceneDist, 220.0)) break;
		}
	} else if (type == 2) {
		vec2 rp = rot2(t * 1.2) * endP.xz;
		float hex = 0.38 / max(abs(sdHex(rp, 20.5)), 0.08);
		float star = smoothstep(0.14, 0.0, abs(sin(atan(rp.y, rp.x) * 3.0))) * smoothstep(rMax, 1.0, d);
		col += accent * (clamp(hex, 0.0, 2.4) * 0.9 + star * 1.1);

		for (int i = 0; i < 6; i++) {
			float a = t * 1.7 + float(i) * 1.0471975;
			vec3 node = vec3(cos(a) * 18.0, 12.0 + sin(t * 3.2 + float(i)) * 2.4, sin(a) * 18.0);
			float op = clamp(dot(node - startP, rd), 0.0, sceneDist);
			float dn = length((startP + rd * op) - node);
			col += vec3(1.0, 0.96, 0.72) * exp(-dn * 0.32) * 1.45;
			vec2 roxz = startP.xz - node.xz;
			float tt = clamp(-dot(roxz, rd.xz) / max(dot(rd.xz, rd.xz), 1e-5), 0.0, sceneDist);
			if (tt > 0.0) {
				vec3 hp = startP + rd * tt;
				if (hp.y > -2.0 && hp.y < node.y) {
					float dShaft = length(hp.xz - node.xz);
					col += accent * exp(-dShaft * 1.35) * 0.85;
				}
			}
		}
	} else if (type == 3) {
		float angF = atan(endP.z, endP.x);
		float dial = 0.38 / max(abs(d - rMax), 0.08);
		float ticks = smoothstep(0.1, 0.0, abs(sin(angF * 6.0))) * step(rMax - 7.0, d) * step(d, rMax);
		float hand = smoothstep(0.35, 0.0, abs(sin(angF + t * 2.4))) * step(d, rMax - 2.0) * step(0.0, cos(angF + t * 2.4));
		col += accent * (clamp(dial, 0.0, 2.2) * 0.85 + ticks * 1.15 + hand * 0.85 + smoothstep(rMax, rMax - 0.6, d) * 0.16);
	} else if (type == 4) {
		float sweepAng = mod(atan(endP.z, endP.x) - t * 4.2, 6.283185);
		float sweep = smoothstep(1.05, 0.0, sweepAng) * smoothstep(rMax, 1.0, d);
		float outer = 0.38 / max(abs(d - rMax), 0.08);
		col += accent * (clamp(outer, 0.0, 2.2) * 0.85 + sweep * 0.65);
		for (int i = 0; i < 5; i++) {
			vec2 off = uTempestOffsets[i];
			float sd = length(endP.xz - off);
			float sr1 = 0.34 / max(abs(sd - 4.4), 0.08);
			float sDot = smoothstep(1.5, 0.2, sd);
			col += vec3(0.86, 0.98, 1.0) * (clamp(sr1, 0.0, 2.2) * 0.95 + sDot * 1.45);
			vec2 roxz = startP.xz - off;
			float tt = clamp(-dot(roxz, rd.xz) / max(dot(rd.xz, rd.xz), 1e-5), 0.0, sceneDist);
			if (tt > 0.0) {
				vec3 hp = startP + rd * tt;
				if (hp.y > -2.0 && hp.y < 85.0) {
					float dp = length(hp.xz - off);
					col += accent * exp(-dp * 1.45) * (0.35 + 0.32 * sin(hp.y * 0.45 - t * 9.0 + float(i)));
				}
			}
		}
	} else if (type == 5) {
		vec2 wp = rot2(t * 0.9) * endP.xz;
		float angW = atan(wp.y, wp.x);
		float outerW = 0.48 / max(abs(d - rMax), 0.09);
		float innerW = 0.34 / max(abs(d - 12.0), 0.09);
		float spokes = smoothstep(0.09, 0.0, abs(sin(angW * 4.0))) * step(d, rMax);
		float tips = 0.0;
		for (int i = 0; i < 8; i++) {
			float a = float(i) * 0.785398;
			tips += smoothstep(2.4, 0.2, length(wp - vec2(cos(a), sin(a)) * (rMax - 1.0)));
		}
		col += vec3(1.0, 0.84, 0.2) * (clamp(outerW + innerW, 0.0, 2.6) * 0.75 + spokes * 1.1 + tips * 1.2);
	} else if (type == 6) {
		float pulse = 0.36 / max(abs(d - rMax * fract(-t * 1.1)), 0.08);
		float rim = 0.36 / max(abs(d - 10.0), 0.08);
		vec3 dirA = normalize(vec3(0.62, 0.8, 0.62));
		float proj = clamp(dot(-startP, rd), 0.0, sceneDist);
		vec3 hp = startP + rd * proj;
		float h = clamp(dot(hp, dirA), 0.0, 95.0);
		float dLine = length(hp - dirA * h);
		float streak = smoothstep(0.1, 0.9, sin(h * 0.7 + t * 18.0));
		col += vec3(0.98, 0.44, 0.56) * (clamp(pulse + rim, 0.0, 2.4) * 0.8 + exp(-dLine * 0.55) * streak * 1.4);
	} else {
		float border = 0.45 / max(abs(d - rMax), 0.09);
		float inner = 0.38 / max(abs(d - 16.0), 0.09);
		float slash = smoothstep(0.1, 0.0, abs(sin(atan(endP.z, endP.x) * 4.0 + t * 1.4))) * step(16.0, d) * step(d, rMax);
		col += vec3(0.92, 0.14, 0.18) * (clamp(border + inner, 0.0, 2.4) * 0.8 + slash * 0.9);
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
	float rMax = 26.0;
	if (uAimType == 1) { accent = vec3(0.75, 0.32, 1.0); rMax = 28.0; }
	if (uAimType == 2) { accent = vec3(1.0, 0.84, 0.2); rMax = 24.0; }
	if (uAimType == 3) { accent = vec3(0.16, 0.96, 0.86); rMax = 32.0; }
	if (uAimType == 4) { accent = vec3(0.24, 0.76, 1.0); rMax = 36.0; }
	if (uAimType == 5) { accent = vec3(0.98, 0.82, 0.16); rMax = 40.0; }
	if (uAimType == 6) { accent = vec3(0.98, 0.44, 0.56); rMax = 30.0; }
	if (uAimType == 7) { accent = vec3(0.86, 0.15, 0.18); rMax = 44.0; }

	vec3 col = original;
	if (uAimType == 1) {
		float sr = length(suv);
		float warp = smoothstep(0.0, 0.45, t) * (0.012 / max(sr + 0.14, 0.14)) * smoothstep(0.85, 0.05, sr);
		vec2 wUv = clamp(uv - normalize(c + vec2(1e-6)) * warp, 0.0, 1.0);
		col = mix(col, texture(uDiffuse, wUv).rgb, 0.85);
	}

	if (uHasDepth > 0.5 && uAimHit > 0.5 && depth < 0.99999) {
		col = renderBlockTarget(col, startP, endP, rd, sceneDist, accent, rMax, t, uAimType);
	}

	float sr = length(suv);
	if (uAimType == 0) {
		col = neonRing(col, sr - 0.39, accent, 0.0028);
		vec2 ruv = rot2(t * 0.65) * suv;
		float ret = min(abs(sr - 0.05), max(min(sdBox2(ruv, vec2(0.0016, 0.085)), sdBox2(ruv, vec2(0.085, 0.0016))), -(sr - 0.028)));
		col = neonRing(col, ret, vec3(1.0, 0.88, 0.38), 0.0022);
	} else if (uAimType == 1) {
		float angS = atan(suv.y, suv.x);
		float swirl1 = sr - (0.34 + 0.048 * sin(angS * 3.0 - t * 3.8));
		float swirl2 = sr - (0.24 + 0.038 * cos(angS * 4.0 + t * 4.6));
		float einstein = sr - (0.092 + 0.014 * sin(t * 6.0));
		col = neonRing(col, swirl1, vec3(0.75, 0.32, 1.0), 0.0038);
		col = neonRing(col, swirl2, vec3(1.0, 0.78, 0.36), 0.003);
		col = neonRing(col, einstein, vec3(1.0, 0.74, 0.62), 0.0032);
	} else if (uAimType == 2) {
		vec2 huv = rot2(0.523598 + sin(t * 0.8) * 0.08) * suv;
		col = neonRing(col, sdHex(huv, 0.36), accent, 0.003);
		col = neonRing(col, sdHex(rot2(-t * 0.65) * suv, 0.095), vec3(1.0, 0.96, 0.76), 0.0022);
		float spike = (exp(-abs(suv.y) * 95.0) * exp(-abs(suv.x) * 4.0) + exp(-abs(suv.x) * 95.0) * exp(-abs(suv.y) * 4.0)) * 0.65;
		col += vec3(1.0, 0.96, 0.75) * spike;
	} else if (uAimType == 3) {
		col = neonRing(col, sr - 0.38, accent, 0.003);
		float ang = atan(suv.y, suv.x);
		float hourTicks = step(0.95, abs(cos(ang * 6.0))) * step(abs(sr - 0.355), 0.018);
		vec2 mRot = rot2(t * 2.2) * suv;
		float secHand = step(abs(mRot.x), 0.002) * step(0.0, mRot.y) * step(mRot.y, 0.14);
		col += vec3(0.84, 1.0, 1.0) * (hourTicks * 1.1 + secHand * 1.0);
	} else if (uAimType == 4) {
		float ang = atan(suv.y, suv.x);
		float radarSweep = smoothstep(0.75, 0.0, mod(ang - t * 3.8, 6.283185)) * step(sr, 0.39) * 0.16;
		col += accent * radarSweep;
		col = neonRing(col, sr - 0.39, accent, 0.003);
		col = neonRing(col, sr - 0.2, accent * 0.65, 0.0018);
	} else if (uAimType == 5) {
		float ang = atan(suv.y, suv.x) + (floor(t / 0.8) + smoothstep(0.0, 0.16, fract(t / 0.8))) * 0.785398;
		float jitter = 0.008 * sin(ang * 19.0 + floor(t * 16.0)) + 0.005 * cos(ang * 31.0 - floor(t * 12.0));
		float rim1 = smoothstep(0.008, 0.001, abs(sr - (0.21 + jitter)));
		float rim2 = smoothstep(0.004, 0.001, abs(sr - (0.228 - jitter * 1.4)));
		float hub = smoothstep(0.055 + jitter, 0.045 + jitter, sr);
		float spoke = smoothstep(0.055, 0.008, abs(sin(ang * 4.0))) * step(sr, 0.34);
		float balls = 0.0;
		for (int i = 0; i < 8; i++) {
			float a = float(i) * 0.785398 - (floor(t / 0.8) + smoothstep(0.0, 0.16, fract(t / 0.8))) * 0.785398;
			vec2 bp = vec2(cos(a), sin(a)) * 0.345;
			float bd = length(suv - bp);
			float bj = 0.005 * sin(atan(suv.y - bp.y, suv.x - bp.x) * 11.0 + float(i) * 2.1);
			balls = max(balls, smoothstep(0.042 + bj, 0.032 + bj, bd));
			balls = max(balls, smoothstep(0.004, 0.001, abs(bd - (0.052 + bj * 1.6))));
		}
		float wheel = clamp(max(max(rim1, rim2), max(max(hub, spoke), balls)), 0.0, 1.0);
		float maskOut = smoothstep(0.42, 0.56, sr);
		col = mix(col, col * vec3(0.18), maskOut * 0.65);
		col = mix(col, vec3(0.98, 0.98, 1.0), wheel * 0.9);
	} else if (uAimType == 6) {
		vec2 ruv = rot2(t * 1.2) * suv;
		col = neonRing(col, sr - 0.28, accent, 0.0028);
		float cross = min(sdBox2(ruv, vec2(0.0016, 0.09)), sdBox2(ruv, vec2(0.09, 0.0016)));
		col = neonRing(col, cross, vec3(1.0, 0.9, 0.6), 0.0022);
	} else {
		col = neonRing(col, sr - 0.36, accent, 0.003);
		float fangs = smoothstep(0.06, 0.0, abs(sin(atan(suv.y, suv.x) * 6.0))) * step(0.32, sr) * step(sr, 0.39);
		col += vec3(0.95, 0.95, 1.0) * fangs * 0.95;
	}
	return col;
}

float sDistHelios(vec3 p, float t, float imp) {
	if (t < imp) {
		float prog = clamp(t / imp, 0.0, 1.0);
		float coreR = mix(1.5, 9.2, smoothstep(0.0, 0.82, prog)) * mix(1.0, 2.0, smoothstep(0.85, 1.0, prog));
		float mainSphere = length(p) - coreR;

		p.xz = rot2(pow(prog, 2.4) * 16.0) * p.xz;
		const float num = 6.2831853 / 6.0;
		float theta = floor(atan(p.z, p.x) / num);
		float c1 = num * theta;
		float c2 = num * (theta + 1.0);
		vec3 p1 = vec3(p.x * cos(c1) - p.z * sin(c1), p.y, p.x * sin(c1) + p.z * cos(c1));
		vec3 p2 = vec3(p.x * cos(c2) - p.z * sin(c2), p.y, p.x * sin(c2) + p.z * cos(c2));

		float offset = mix(uStrikeRadius * 1.15, 8.2, smoothstep(0.0, 0.9, prog));
		p1.x -= offset;
		p2.x -= offset;

		float outerR = mix(2.0, 4.6, prog);
		float outerSpheres = min(length(p1) - outerR, length(p2) - outerR);

		float hTop = 160.0 * smoothstep(0.05, 0.62, prog);
		float beamW = mix(0.65, 1.65, prog);
		float b1 = length(vec3(p1.x, clamp(p1.y, -4.0, hTop) - p1.y, p1.z)) - beamW;
		float b2 = length(vec3(p2.x, clamp(p2.y, -4.0, hTop) - p2.y, p2.z)) - beamW;

		return smoothMin(mainSphere, smoothMin(outerSpheres, min(b1, b2), 2.2), 5.2);
	}
	float post = t - imp;
	float cylR = max(13.5 - post * 2.4, 0.01);
	return length(p.xz) - cylR;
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
		if (safe <= 0.1) {
			hit = true;
			break;
		}
		if (safe <= 0.7) closeSteps++;
		travel += max(safe, 0.22);
		if (travel >= min(sceneDist, 360.0)) break;
	}

	float distEnd = sDistHelios(endP, t, imp);
	vec3 col = original;
	if (t < imp) {
		float prog = clamp(t / imp, 0.0, 1.0);
		float pulse = 0.3 / max(abs(fract(distEnd * 0.075 - t * (1.5 + prog * 2.8)) - 0.5) * 2.0, 0.04);
		float glow = 26.0 / max(distEnd * distEnd + 8.0, 8.0);
		float worldDim = mix(1.0, 0.38, prog);
		col = original * (worldDim + glow * 0.75 + pulse * 0.65 * prog) * mix(vec3(1.0), gold, prog * 0.48);
		col += gold * clamp(glow * 0.55, 0.0, 2.0);
	} else {
		float post = t - imp;
		float fade = clamp(4.2 / max(post + 0.4, 0.4) - 0.35, 0.0, 1.0);
		float w1 = 4.5 / max(abs(length(endP.xz) - post * 54.0), 0.24);
		float w2 = 2.8 / max(abs(length(endP.xz) - post * 30.0), 0.24);
		float w3 = 1.6 / max(abs(length(endP.xz) - post * 16.0), 0.24);
		float ang = atan(endP.z, endP.x);
		float fissures = smoothstep(0.16, 0.0, abs(sin(ang * 3.0))) * smoothstep(uStrikeRadius * 2.4, 1.0, length(endP.xz)) * fade;
		col = original * (0.65 + fade * 0.9) + mix(gold, hot, 0.55) * (clamp(w1 + w2 + w3, 0.0, 4.0) * fade * 0.8 + fissures * 1.9);

		float tt = clamp(-dot(ro.xz, rd.xz) / max(dot(rd.xz, rd.xz), 1e-5), 0.0, sceneDist);
		vec3 hp = ro + rd * tt;
		if (tt > 0.0 && hp.y > -6.0) {
			float rHelix = max(13.5 - post * 1.8, 3.0);
			float h1 = length(hp.xz - vec2(cos(hp.y * 0.22 + post * 14.0), sin(hp.y * 0.22 + post * 14.0)) * rHelix);
			float h2 = length(hp.xz - vec2(cos(hp.y * 0.22 - post * 14.0 + 3.14159), sin(hp.y * 0.22 - post * 14.0 + 3.14159)) * rHelix);
			float h3 = length(hp.xz - vec2(cos(hp.y * 0.14 + post * 9.0 + 1.57), sin(hp.y * 0.14 + post * 9.0 + 1.57)) * (rHelix + 4.5));
			col += mix(orange, hot, exp(-min(h1, h2) * 0.45)) * (exp(-h1 * 0.4) + exp(-h2 * 0.4) + exp(-h3 * 0.45) * 0.8) * fade * 2.2;
		}
		float speedLine = smoothstep(0.08, 0.0, abs(fract(atan(uv.y - 0.5, uv.x - 0.5) * 6.0) - 0.5)) * length(uv - 0.5) * exp(-post * 1.6);
		col += hot * speedLine * 0.85;
	}

	if (hit && travel <= sceneDist) {
		float rim = smoothstep(2.0, 9.0, float(closeSteps));
		vec3 bodyCol = t < imp ? mix(gold, hot, 0.45 + 0.35 * sin(t * 11.0)) : mix(hot, gold, clamp((t - imp) * 0.3, 0.0, 1.0));
		col = mix(col, bodyCol * (1.35 + rim * 1.1), t < imp ? 0.95 : clamp(1.0 - (t - imp) / 4.4, 0.0, 1.0));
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
		col = mix(col, col * vec3(0.55, 0.32, 0.22), prog * 0.72);
		vec2 rp = rot2(pow(prog, 2.5) * 12.0) * endP.xz;
		float ringR = mix(uStrikeRadius * 1.4, uStrikeRadius, prog);
		float dLock = max(max(length(endP.xz) - ringR, -(length(endP.xz) - ringR * 0.82)), -min(sdBox2(rp, vec2(0.55, ringR)), sdBox2(rp, vec2(ringR, 0.55))));
		float lockGlow = 0.85 / max(abs(dLock), 0.12);
		float pulse = 0.3 / max(abs(fract(length(endP.xz) * 0.08 - t * 2.5) - 0.5) * 2.0, 0.05);
		col += orange * (clamp(lockGlow, 0.0, 2.8) * 0.8 + pulse * prog * 0.55);

		float fallT = clamp((t - 0.1) / max(imp - 0.1, 0.1), 0.0, 1.0);
		vec3 meteorPos = mix(vec3(54.0, 132.0, -36.0), vec3(0.0, 2.0, 0.0), pow(fallT, 1.35));
		vec3 trailDir = normalize(vec3(54.0, 132.0, -36.0));
		float proj = clamp(dot(meteorPos - ro, rd), 0.0, sceneDist);
		float dM = length((ro + rd * proj) - meteorPos);
		col += mix(orange, gold, exp(-dM * 0.07)) * exp(-max(dM - 7.5, 0.0) * 0.068) * 2.4;

		float travel = max(proj - 44.0, 0.0);
		for (int i = 0; i < 48; i++) {
			vec3 pt = ro + rd * travel;
			vec3 rel = pt - meteorPos;
			float dBody = length(rel) - 15.2 + 2.1 * sin(rel.x * 0.55 + t * 5.0) * cos(rel.y * 0.5) * sin(rel.z * 0.55);
			float h = clamp(dot(rel, trailDir), 0.0, 200.0);
			float dCone = length(rel - trailDir * h) - (13.4 + h * 0.14);
			float d = min(dBody, max(dCone, 0.0));
			if (d < 0.35 && travel < sceneDist) {
				if (dBody < 1.2) {
					float magma = fbm(rel.xy * 0.28 + rel.z * 0.18 + t * 2.5);
					col = mix(red * 0.55, gold * 1.45, smoothstep(0.22, 0.68, magma)) * 1.95;
				} else {
					float fade = 1.0 - h / 200.0;
					col = mix(col, mix(orange, gold, fade * fade) * 1.9, fade * 0.94);
				}
				break;
			}
			travel += max(d * 0.65, 1.2);
			if (travel > min(sceneDist, proj + 210.0)) break;
		}
	} else {
		float post = t - imp;
		float fade = clamp(1.0 - post / 5.4, 0.0, 1.0);
		float dGround = length(endP.xz);
		float waveR1 = post * 26.0;
		float waveR2 = max(post - 0.35, 0.0) * 18.0;
		float waveR3 = max(post - 0.7, 0.0) * 11.0;
		float w1 = 3.2 / max(abs(dGround - waveR1), 0.18);
		float w2 = 2.4 / max(abs(dGround - waveR2), 0.18);
		float w3 = 1.8 / max(abs(dGround - waveR3), 0.18);
		float rim1 = smoothstep(2.8, 0.0, abs(dGround - waveR1)) * 1.4;
		float rim2 = smoothstep(2.2, 0.0, abs(dGround - waveR2)) * 1.1;
		col += mix(orange, gold, 0.45) * (clamp(w1 + w2 + w3, 0.0, 3.8) * 0.65 + rim1 + rim2) * fade;

		float airR = post * 28.0;
		float b = dot(ro, rd);
		float c = dot(ro, ro) - airR * airR;
		float disc = b * b - c;
		if (disc > 0.0 && fade > 0.01) {
			float th = -b - sqrt(disc);
			if (th > 0.0 && th < sceneDist) {
				vec3 hp = ro + rd * th;
				if (hp.y >= -2.0) {
					vec3 n = normalize(hp);
					float fres = pow(max(1.0 - abs(dot(n, -rd)), 0.0), 2.2);
					col += mix(orange, gold, fres) * fres * fade * 1.85;
				}
			}
		}

		float plumeH = min(post * 48.0, 96.0);
		float travel = 0.0;
		for (int i = 0; i < 48; i++) {
			vec3 pt = ro + rd * travel;
			float dome = length(pt) - (11.0 + post * 14.0 * exp(-post * 0.42));
			float stem = length(pt.xz) - (9.5 + 9.0 * exp(-post * 0.4));
			float cap = length(pt - vec3(0.0, plumeH, 0.0)) - (19.0 + post * 5.0);
			float d = smoothMin(dome, min(max(stem, pt.y - plumeH), cap), 5.5);
			if (d < 0.4 && travel < sceneDist && fade > 0.01) {
				float heat = fbm(vec2(atan(pt.z, pt.x) * 3.0 + post * 0.8, pt.y * 0.08 - post * 2.2));
				vec3 pCol = mix(red * 0.45, gold * 1.25, smoothstep(0.14, 0.72, heat));
				col = mix(col, pCol * 1.55, fade * 0.88);
				break;
			}
			travel += max(d * 0.68, 1.5);
			if (travel > min(sceneDist, 360.0)) break;
		}
		float speedLine = smoothstep(0.07, 0.0, abs(fract(atan(uv.y - 0.5, uv.x - 0.5) * 6.0) - 0.5)) * length(uv - 0.5) * exp(-post * 1.8);
		col += gold * speedLine * 0.75;
	}
	return col;
}

vec3 renderSingularity(vec3 original, vec2 uv, vec3 ro, vec3 endP, vec3 rd, float sceneDist, float t, float imp) {
	vec3 core = vec3(0.0, 11.0, 0.0);
	vec3 violet = vec3(0.75, 0.28, 1.0);
	vec3 gold = vec3(1.0, 0.82, 0.34);
	vec3 col = original;

	if (t < imp) {
		float prog = clamp(t / imp, 0.0, 1.0);
		float holeR = mix(1.6, 8.2, smoothstep(0.0, 0.84, prog)) * mix(1.0, 0.1, smoothstep(0.92, 1.0, prog));
		float aspect = uResolution.x / max(uResolution.y, 1.0);

		float wCore;
		vec2 coreUv = projectUv(core, uStrikeCamOffset, wCore);
		if (wCore > 0.2) {
			vec2 dUv = uv - coreUv;
			vec2 sUv = vec2(dUv.x * aspect, dUv.y);
			float sr = length(sUv);
			float lens = (0.015 + 0.048 * prog) / max(sr * sr + 0.005, 0.005);
			lens = min(lens, 0.18) * smoothstep(0.85, 0.05, sr);
			vec2 warped = clamp(uv - normalize(dUv + vec2(1e-6)) * lens, 0.0, 1.0);
			col = mix(col, texture(uDiffuse, warped).rgb, smoothstep(0.8, 0.04, sr));
			float einstein = exp(-abs(sr - 0.14 * (0.45 + prog)) * 38.0);
			col += mix(violet, gold, 0.65) * einstein * 1.45;
		}

		col *= mix(1.0, 0.42, prog);
		float shrink = uStrikeRadius * (1.0 - prog * 0.7);
		float gRing = 0.65 / max(abs(length(endP.xz) - shrink), 0.12);
		float gWave = 0.3 / max(abs(fract(length(endP.xz) * 0.085 + t * 2.1) - 0.5) * 2.0, 0.05);
		col += violet * (clamp(gRing, 0.0, 2.4) * 0.8 + gWave * 0.5 * prog);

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
				float outerD = holeR * 4.8;
				if (rr > holeR * 1.0 && rr < outerD) {
					float ang = atan(hp.z, hp.x);
					float swirl = fbm(vec2(rr * 0.48 - t * 2.4, ang * 2.8 + t * 1.8));
					float doppler = 0.4 + 0.6 * cos(ang + t * 3.2);
					float band = smoothstep(outerD, holeR * 1.3, rr) * smoothstep(holeR * 0.95, holeR * 1.35, rr);
					col += mix(violet, gold, doppler * 0.8 + 0.2) * (1.0 + 1.6 * swirl) * band * 1.75;
				}
			}
		}

		if (proj > 0.0 && proj < sceneDist) {
			float haloTop = exp(-abs(dCore - holeR * 1.38) * 1.25);
			float photon = exp(-abs(dCore - holeR * 1.15) * 1.8);
			float bh = smoothstep(holeR + 0.25, holeR - 0.15, dCore);
			col = mix(col, vec3(0.01, 0.0, 0.025), bh);
			col += mix(gold, violet, 0.38) * (photon * 2.6 + haloTop * 1.25);
		}
	} else {
		float post = t - imp;
		float fade = clamp(1.0 - post / 4.2, 0.0, 1.0);
		float w1 = 4.6 / max(abs(length(endP - core) - post * 54.0), 0.24);
		float w2 = 2.8 / max(abs(length(endP - core) - post * 28.0), 0.24);
		col = original * (0.65 + fade * 0.8) + mix(violet, gold, 0.48) * clamp(w1 + w2, 0.0, 4.0) * fade * 0.9;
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
			col = mix(col, vec3(gray) * vec3(0.62, 1.12, 1.22), 0.8);
		}

		float angFloor = atan(endP.z, endP.x);
		float spokes = smoothstep(0.07, 0.0, abs(sin(angFloor * 6.0 - t * 0.6))) * smoothstep(domeR, 1.0, length(endP.xz));
		float ringFloor = 0.55 / max(abs(length(endP.xz) - domeR), 0.12);
		col += teal * (clamp(ringFloor, 0.0, 2.2) * 0.8 + spokes * 0.65);

		float b = dot(ro, rd);
		float c = dot(ro, ro) - domeR * domeR;
		float disc = b * b - c;
		if (disc > 0.0) {
			float th = -b - sqrt(disc);
			if (th > 0.0 && th < sceneDist) {
				vec3 hp = ro + rd * th;
				if (hp.y >= -1.0) {
					vec3 n = normalize(hp);
					float fres = pow(max(1.0 - abs(dot(n, -rd)), 0.0), 2.0);
					float grid = smoothstep(0.18, 0.0, abs(sin(atan(hp.z, hp.x) * 10.0 + t * 0.9)) * abs(sin(hp.y * 0.7 - t * 1.4)));
					col += mix(teal, ice, fres) * (fres * 1.9 + grid * 0.75 + 0.16);
				}
			}
		}

		for (int i = 0; i < 3; i++) {
			float tilt = i == 0 ? 0.42 : (i == 1 ? -0.52 : 0.85);
			float spin = t * (i == 0 ? 1.8 : (i == 1 ? -2.1 : 2.6));
			vec3 nr = normalize(vec3(sin(spin) * sin(tilt), cos(tilt), cos(spin) * sin(tilt)));
			float denom = dot(rd, nr);
			if (abs(denom) > 1e-4) {
				float rt = -dot(ro - vec3(0.0, 3.0, 0.0), nr) / denom;
				if (rt > 0.0 && rt < sceneDist) {
					vec3 hp = ro + rd * rt - vec3(0.0, 3.0, 0.0);
					float rr = abs(length(hp) - domeR * (1.06 + float(i) * 0.14));
					col += mix(teal, ice, 0.65) * exp(-rr * 0.9) * 1.5;
				}
			}
		}
	} else {
		float post = t - imp;
		float fade = clamp(1.0 - post / 3.4, 0.0, 1.0);
		float ring = clamp(4.2 / max(abs(length(endP) - post * 52.0), 0.22), 0.0, 3.6) * fade;
		float shard = smoothstep(0.06, 0.0, abs(sin(atan(endP.z, endP.x) * 16.0 + post * 2.8))) * fade;
		col = original * (0.7 + fade * 0.7) + mix(teal, ice, 0.65) * (ring * 0.9 + shard * 1.5);
	}
	return col;
}

vec3 renderTempest(vec3 original, vec3 ro, vec3 endP, vec3 rd, float sceneDist, float t, float imp) {
	vec3 blue = vec3(0.22, 0.74, 1.0);
	vec3 white = vec3(0.92, 0.98, 1.0);
	vec3 col = mix(original, original * vec3(0.45, 0.62, 0.92), smoothstep(0.0, 1.0, t) * 0.55 * (1.0 - smoothstep(imp, uStrikeDuration, t)));

	if (abs(rd.y) > 1e-4) {
		float rt = (78.0 - ro.y) / rd.y;
		if (rt > 0.0 && rt < sceneDist) {
			vec3 hp = ro + rd * rt;
			float rr = abs(length(hp.xz) - 24.0);
			float satFade = 1.0 - smoothstep(imp, uStrikeDuration, t);
			col += mix(blue, white, 0.4) * exp(-rr * 0.25) * (0.8 + 0.55 * sin(atan(hp.z, hp.x) * 6.0 + t * 5.0)) * satFade * 1.8;
		}
	}

	float hitTimes[5] = float[5](2.0, 3.1, 4.2, 5.3, 6.4);
	for (int i = 0; i < 5; i++) {
		float dt = t - hitTimes[i];
		vec3 target = vec3(uTempestOffsets[i].x, 0.0, uTempestOffsets[i].y);
		if (dt > -1.0 && dt < 0.0) {
			float warn = 0.48 / max(abs(length(endP.xz - target.xz) - 4.4), 0.1);
			col += blue * clamp(warn, 0.0, 2.2) * 0.9;
		} else if (dt >= 0.0 && dt < 1.6) {
			float fade = exp(-dt * 1.9);
			vec2 roxz = ro.xz - target.xz;
			vec2 rdxz = rd.xz;
			float tt = clamp(-dot(roxz, rdxz) / max(dot(rdxz, rdxz), 1e-5), 0.0, sceneDist);
			vec3 hp = ro + rd * tt - target;
			if (tt > 0.0 && hp.y > -6.0 && hp.y < 160.0) {
				float jitter = sin(hp.y * 0.52 + t * 44.0 + float(i) * 4.0) * 2.1 + sin(hp.y * 1.4 - t * 30.0) * 0.75;
				float branch = sin(hp.y * 0.35 - t * 35.0 + float(i)) * 4.2;
				float dBolt = length(vec2(hp.x - jitter, hp.z + jitter * 0.6));
				float dBranch = length(vec2(hp.x - branch, hp.z + jitter));
				col += mix(blue, white, exp(-dBolt * 0.65)) * (exp(-dBolt * 0.24) * 3.0 + exp(-dBranch * 0.55) * 1.4) * fade;
			}
			float emp = clamp(3.4 / max(abs(length(endP.xz - target.xz) - dt * 36.0), 0.2), 0.0, 3.6) * fade;
			col += blue * emp * 0.95;
		}
	}
	return col;
}

vec3 renderAdaptation(vec3 original, vec3 ro, vec3 endP, vec3 rd, float sceneDist, float t, float imp) {
	float fadeIn = smoothstep(0.0, 0.45, t);
	float fadeOut = 1.0 - smoothstep(imp + 1.2, imp + 3.2, t);
	float active = fadeIn * fadeOut;

	float stepPhase = t / 0.72;
	float snapAngle = (floor(stepPhase) + smoothstep(0.0, 0.15, fract(stepPhase))) * 0.78539816;
	float tickLocal = fract(stepPhase);
	float blink = step(tickLocal, 0.065) * step(0.25, t) * step(t, imp);

	float aspect = uResolution.x / max(uResolution.y, 1.0);
	vec2 suv = vec2((vTexCoord.x - 0.5) * aspect, vTexCoord.y - 0.5);
	float sr = length(suv);
	float inkFlicker = floor(t * 20.0);

	float targetDist = length(endP.xz);
	float spotlight = smoothstep(uStrikeRadius * 0.92, uStrikeRadius * 0.25, targetDist);
	float luma = dot(original, vec3(0.299, 0.587, 0.114));
	vec3 inkWorld = vec3(smoothstep(0.18, 0.68, luma)) * vec3(0.92, 0.95, 1.0);
	vec3 blackout = mix(vec3(0.0), inkWorld, spotlight * 0.72);
	vec3 col = mix(original, blackout, active * 0.96);

	if (active > 0.01) {
		float wAng = atan(suv.y, suv.x) + snapAngle;
		float edgeNoise = 0.011 * sin(wAng * 17.0 + inkFlicker) + 0.006 * cos(wAng * 29.0 - inkFlicker * 1.3);
		float rMain = 0.22 + edgeNoise;
		float ring1 = smoothstep(0.016, 0.003, abs(sr - rMain));
		float ring2 = smoothstep(0.008, 0.002, abs(sr - (0.246 - edgeNoise * 1.2)));
		float ring3 = smoothstep(0.005, 0.001, abs(sr - (0.196 + edgeNoise * 1.4)));
		float hub = smoothstep(0.068 + edgeNoise * 1.1, 0.052 + edgeNoise * 1.1, sr);
		float spokeRaw = abs(sin(wAng * 4.0));
		float spoke = smoothstep(0.068 + 0.015 * sin(sr * 52.0 + inkFlicker), 0.012, spokeRaw) * step(sr, 0.365);

		float balls = 0.0;
		float scratches = 0.0;
		for (int i = 0; i < 8; i++) {
			float a = float(i) * 0.78539816 - snapAngle;
			vec2 bp = vec2(cos(a), sin(a)) * 0.365;
			vec2 dv = suv - bp;
			float bd = length(dv);
			float ba = atan(dv.y, dv.x);
			float bj = 0.008 * sin(ba * 9.0 + float(i) * 2.3 + inkFlicker) + 0.005 * cos(ba * 17.0 - float(i));
			float orb = smoothstep(0.056 + bj, 0.044 + bj, bd);
			float speck = smoothstep(0.009, 0.003, length(dv - vec2(0.012, -0.008))) * step(0.4, hash21(vec2(float(i), inkFlicker)));
			balls = max(balls, max(0.0, orb - speck));
			scratches = max(scratches, smoothstep(0.0055, 0.0015, abs(bd - (0.068 + bj * 1.7))));
			scratches = max(scratches, smoothstep(0.004, 0.001, abs(bd - (0.079 - bj * 1.9))));
		}

		float frameNoise = step(0.985, hash21(floor(suv * 80.0) + inkFlicker)) * 0.45 * step(sr, 0.48);
		float wheel = clamp(max(max(max(ring1, ring2), max(ring3, hub)), max(spoke, max(balls, scratches))) - frameNoise, 0.0, 1.0);
		float outerRim = smoothstep(0.009, 0.002, abs(sr - (0.47 + 0.012 * sin(wAng * 13.0))));
		vec3 wheelCol = vec3(1.0);
		float wheelAlpha = active * (0.95 - 0.15 * sin(t * 26.0));
		col = mix(col, wheelCol, clamp(wheel * wheelAlpha + outerRim * active * 0.35, 0.0, 1.0));
	}

	if (t < imp) {
		float pulse = 0.45 / max(abs(targetDist - fract(stepPhase) * uStrikeRadius), 0.16);
		col += vec3(1.0) * clamp(pulse, 0.0, 2.2) * 0.72 * active;
	} else {
		float post = t - imp;
		float fade = clamp(1.0 - post / 4.2, 0.0, 1.0);
		float angG = atan(endP.z, endP.x);
		float slash = smoothstep(0.09, 0.0, abs(sin(angG * 4.0))) * smoothstep(uStrikeRadius * 1.5, 1.0, targetDist);
		float w1 = 4.6 / max(abs(targetDist - post * 38.0), 0.22);
		col += vec3(1.0, 0.96, 0.85) * (slash * 2.4 + clamp(w1, 0.0, 3.2) * 0.9) * fade;
	}

	if (blink > 0.5) {
		col = vec3(1.0) - col;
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
		arrowPos = vec3(bx * 62.0 * (1.0 - fp), 78.0 * (1.0 - fp) + 1.0, bz * 62.0 * (1.0 - fp));
		dir = normalize(vec3(-bx * 62.0, -78.0, -bz * 62.0));
	} else {
		float dp = clamp((t - imp) / 4.8, 0.0, 1.0);
		arrowPos = vec3(-bx * dp * 28.0, -dp * 62.0, -bz * dp * 28.0);
		dir = normalize(vec3(-bx * 28.0, -62.0, -bz * 28.0));
	}

	vec3 projPt = ro + rd * clamp(dot(arrowPos - ro, rd), 0.0, sceneDist);
	float dCore = length(projPt - arrowPos);
	col += mix(rose, gold, exp(-dCore * 0.2)) * exp(-dCore * 0.18) * 2.2;

	float hTrail = clamp(dot(projPt - arrowPos, -dir), 0.0, 56.0);
	vec3 tClosest = arrowPos - dir * hTrail;
	float dTrail = length(projPt - tClosest);
	float helix = sin(hTrail * 1.15 - t * 28.0) * 1.4;
	float ringWave = abs(fract(hTrail * 0.22 - t * 4.5) - 0.5);
	float tailFade = 1.0 - hTrail / 56.0;
	col += mix(rose, white, exp(-dTrail * 0.6)) * exp(-max(dTrail - 1.2 - ringWave * 1.5, 0.0) * 0.45) * tailFade * 1.75;
	col += gold * exp(-abs(dTrail - abs(helix)) * 1.2) * tailFade * 1.1;

	float boreT = t - imp;
	if (boreT > 0.0 && boreT < 5.2) {
		float w = 3.8 / max(abs(length(endP.xz - arrowPos.xz) - fract(boreT * 2.4) * 18.0), 0.2);
		col += mix(rose, gold, 0.4) * clamp(w, 0.0, 2.8) * 0.7;
	}
	if (boreT >= 4.8) {
		float ep = boreT - 4.8;
		float fade = clamp(1.0 - ep / 2.6, 0.0, 1.0);
		float wEnd = 5.0 / max(abs(length(endP - arrowPos) - ep * 38.0), 0.25);
		col += mix(rose, white, 0.5) * clamp(wEnd, 0.0, 3.6) * fade;
	}
	return col;
}

vec3 renderCursedShrine(vec3 original, vec2 uv, vec3 ro, vec3 endP, vec3 rd, float sceneDist, float t, float imp) {
	float active = smoothstep(0.0, 0.8, t) * (1.0 - smoothstep(uStrikeDuration - 1.2, uStrikeDuration, t));
	vec3 redSky = vec3(0.55, 0.03, 0.04);
	vec3 tealPool = vec3(0.06, 0.36, 0.44);
	float cloud = fbm(vec2(rd.x * 3.5 + t * 0.15, rd.z * 3.5 - t * 0.1));
	vec3 col = original;

	if (rd.y > 0.02) {
		vec3 bloodSky = mix(vec3(0.05, 0.0, 0.01), redSky * 1.6, smoothstep(0.25, 0.78, cloud));
		col = mix(col, bloodSky, active * smoothstep(0.02, 0.38, rd.y) * 0.88);
	} else {
		float wave = fbm(endP.xz * 0.12 + vec2(t * 0.4, -t * 0.3));
		vec3 mirrorTint = mix(vec3(0.02, 0.08, 0.12), tealPool * 1.35, wave);
		col = mix(col, col * 0.55 + mirrorTint * 0.65, active * 0.62);
	}

	float dG = length(endP.xz);
	float boundary = 0.55 / max(abs(dG - uStrikeRadius), 0.14);
	col += vec3(0.95, 0.12, 0.16) * clamp(boundary, 0.0, 2.4) * active * 0.85;

	float glowShrine = exp(-max(length(endP.xz) - 10.0, 0.0) * 0.12);
	col += vec3(0.85, 0.1, 0.12) * glowShrine * active * 0.32;

	if (t >= imp && t < uStrikeDuration - 1.0) {
		float slashTick = floor(t * 14.0);
		float sAng = hash21(vec2(slashTick, 1.3)) * 3.14159;
		vec2 sCenter = vec2(hash21(vec2(slashTick, 2.7)) - 0.5, hash21(vec2(slashTick, 4.1)) - 0.5) * 0.55;
		vec2 p = rot2(sAng) * (uv - 0.5 - sCenter);
		float cut = smoothstep(0.008, 0.001, abs(p.y)) * smoothstep(0.45, 0.02, abs(p.x));
		col = mix(col, vec3(1.0, 0.96, 0.96), cut * 0.95);

		float sAng2 = hash21(vec2(slashTick + 7.0, 5.9)) * 3.14159;
		vec2 sCenter2 = vec2(hash21(vec2(slashTick + 7.0, 8.2)) - 0.5, hash21(vec2(slashTick + 7.0, 3.4)) - 0.5) * 0.6;
		vec2 p2 = rot2(sAng2) * (uv - 0.5 - sCenter2);
		float cut2 = smoothstep(0.007, 0.001, abs(p2.y)) * smoothstep(0.42, 0.02, abs(p2.x));
		col = mix(col, vec3(1.0, 0.14, 0.18), cut2 * 0.92);

		float post = t - imp;
		float ringWave = 3.8 / max(abs(dG - fract(post * 0.8) * uStrikeRadius), 0.22);
		col += vec3(1.0, 0.16, 0.2) * clamp(ringWave, 0.0, 2.4) * 0.55;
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
		if (uStrikeType == 5) col = renderAdaptation(col, ro, endP, rd, sceneDist, uStrikeTime, uStrikeImpact);
		if (uStrikeType == 6) col = renderTunnelArrow(col, ro, endP, rd, sceneDist, uStrikeTime, uStrikeImpact);
		if (uStrikeType == 7) col = renderCursedShrine(col, uv, ro, endP, rd, sceneDist, uStrikeTime, uStrikeImpact);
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
