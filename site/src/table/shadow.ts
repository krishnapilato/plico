/**
 * A lamp has a size, so a shadow is sharp where the paper touches the table and soft where it is lifted. three.js has
 * only shadows of one softness: here, for each point, it first looks how far what stands in the light is.
 */
import { ShaderChunk } from 'three';

export const NEAR = 4;
export const FAR = 40;
/** How wide the lamp is, in world units, and half the tangent of the angle it lights. */
const LAMP = 4.5;
export const ANGLE = 0.62;

const HARD = /float depth = textureLod\( shadowMap, shadowCoord\.xy, 0\.0 \)\.r;[\s\S]*?#endif/;

const SOFT = /* glsl */ `
	// The receiver is tilted to the lamp: along it the depth changes, and that is no shadow.
	vec2 slope = clamp(vec2(dy.y * dx.z - dx.y * dy.z, dx.x * dy.z - dy.x * dx.z) / (dx.x * dy.y - dx.y * dy.x), -2.0, 2.0);
	float spin = fract(52.9829189 * fract(dot(gl_FragCoord.xy, vec2(0.06711056, 0.00583715)))) * 6.2831853;
	float here = lampDepth(shadowCoord.z), above = 0.0, found = 0.0;
	for (int i = 0; i < 12; i++) {
		vec2 off = onLamp(i, 12.0, spin) * 0.014;
		float gap = here - lampDepth(texture2D(shadowMap, shadowCoord.xy + off).r - dot(off, slope));
		if (gap > 0.012) { above += gap; found++; }
	}
	if (found > 0.0) {
		float gap = above / found;
		float wide = clamp(${LAMP.toFixed(1)} * gap / (here - gap) / (here * ${(2 * Math.tan(ANGLE)).toFixed(4)}), 0.0008, 0.014);
		shadow = 0.0;
		for (int i = 0; i < 24; i++) {
			vec2 off = onLamp(i, 24.0, spin) * wide;
			shadow += step(shadowCoord.z + dot(off, slope), texture2D(shadowMap, shadowCoord.xy + off).r) / 24.0;
		}
	}
`;

const HELP = /* glsl */ `
	float lampDepth(float depth) { return ${(NEAR * FAR).toFixed(1)} / (${FAR.toFixed(1)} - depth * ${(FAR - NEAR).toFixed(1)}); }
	vec2 onLamp(int i, float count, float spin) {
		float turn = float(i) * 2.39996323 + spin;
		return vec2(cos(turn), sin(turn)) * sqrt((float(i) + 0.5) / count);
	}
`;

/** Before any material is made. For `BasicShadowMap`, the one that can be asked for a depth. */
export function softenShadows(): void {
	const chunk = ShaderChunk.shadowmap_pars_fragment;
	const basic = chunk.lastIndexOf('float getShadow(', chunk.search(HARD));
	// A new three.js may write it differently: better to know at once than to lose the shadows in silence.
	if (basic < 0) throw new Error('The shadows of three.js have changed');
	ShaderChunk.shadowmap_pars_fragment =
		chunk.slice(0, basic) +
		HELP +
		chunk
			.slice(basic)
			.replace('shadowCoord.xyz /= shadowCoord.w;', '$& vec3 dx = dFdx(shadowCoord.xyz), dy = dFdy(shadowCoord.xyz);')
			.replace(HARD, SOFT);
}
