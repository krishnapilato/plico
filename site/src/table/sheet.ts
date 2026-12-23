/** A sheet of paper: a bent plane that casts its real shadow, springs that carry it, and its own weight and air. */
import * as THREE from 'three';
import { RATIO, type Pose } from './layout.ts';

const KEYS = ['x', 'y', 'z', 'turn', 'size', 'bow', 'curl', 'touch', 'light', 'contrast', 'dim'] as const;
type Key = (typeof KEYS)[number];

interface Spring {
	at: number;
	speed: number;
	goal: number;
}

/** Material 3 Expressive, "slow spatial": a hint of overshoot, like paper finding its place. */
export interface Feel {
	stiffness: number;
	damping: number;
	/** How much it flies and bends on its way; all of it, unless told. */
	air?: number;
}
export const CALM: Feel = { stiffness: 62, damping: 0.86 };
export const QUICK: Feel = { stiffness: 320, damping: 0.8 };
/** Pages in a hand: they slide on one another, stay in their order and do not fly. */
export const HAND: Feel = { stiffness: 120, damping: 1, air: 0 };

/** How a free sheet answers air and inertia: it bends easily and flutters a little before it is quiet. */
const FLUTTER = { stiffness: 150, damping: 0.2 };
/** Held by a corner, the rest of it swings after the hand. */
const SWING = { stiffness: 85, damping: 0.32 };
const MOST_WIND = 0.24;
const MOST_SWING = 0.32;

/** Below this height a falling sheet meets the air it pushes out, in world units. */
const CUSHION = 0.08;

/**
 * The sky and the room light a table from everywhere, so even a sheet lying flat darkens it a little all around, and
 * one held up darkens a wider, paler patch. The lamp's shadow cannot do that: this patch can.
 */
let blur: THREE.CanvasTexture | undefined;
function softPatch(): THREE.CanvasTexture {
	if (blur) return blur;
	const canvas = document.createElement('canvas');
	canvas.width = canvas.height = 128;
	const ctx = canvas.getContext('2d');
	if (ctx) {
		ctx.filter = 'blur(9px)';
		ctx.fillStyle = '#000';
		ctx.fillRect(22, 22, 84, 84);
	}
	blur = new THREE.CanvasTexture(canvas);
	return blur;
}

/** How dark that patch is: by day the light comes from more sides. */
export const patch = { dark: 0.42 };

/** Paper bends and does not stretch, and it never creases by itself: nowhere is there a line where the lifting begins. */
const BEND = /* glsl */ `
	uniform float uBow, uCurl, uSeed;
	uniform float uAbove;
	uniform vec2 uCorner, uWind;
	float lift(vec2 p) {
		float t = 0.5 + dot(p * uCorner, vec2(0.48, 0.64));
		float wave = sin(p.y * 6.0 + uSeed) * sin(p.x * 5.0 + uSeed * 1.7);
		// The side that meets the air rises, the one behind trails, and in between it bows along the way it goes.
		float along = dot(p, uWind);
		float up = uBow * (p.y * p.y * 1.6 + p.x * p.x * 0.9 + wave * 0.12) + uCurl * (t * t * t * t + 0.3 * (1.0 - t) * (1.0 - t) * (1.0 - t) * (1.0 - t))
			+ along + 1.4 * along * along / max(0.02, length(uWind));
		// It never goes through what it lies on.
		return 0.5 * (up - uAbove + sqrt((up + uAbove) * (up + uAbove) + 0.000001));
	}
	vec2 slope(vec2 p) {
		vec2 e = vec2(0.01, 0.0);
		return vec2(lift(p + e.xy) - lift(p - e.xy), lift(p + e.yx) - lift(p - e.yx)) * 50.0;
	}
	// What goes up is taken from the length. And it was cut by hand: the edges are not quite straight.
	vec3 paper(vec2 p) {
		float up = lift(p);
		return vec3(p - 0.2 * up * slope(p) + 0.0013 * sin(p.yx * vec2(19.0, 23.0) + uSeed), up);
	}
`;

type Uniforms = Record<'uBow' | 'uCurl' | 'uSeed' | 'uLight' | 'uContrast' | 'uDim' | 'uAbove', { value: number }> & {
	uCorner: { value: THREE.Vector2 };
	uWind: { value: THREE.Vector2 };
};

function bend(material: THREE.Material, uniforms: Uniforms, look: boolean): void {
	material.onBeforeCompile = (shader) => {
		Object.assign(shader.uniforms, uniforms);
		shader.vertexShader = shader.vertexShader
			.replace('#include <common>', `#include <common>\n${BEND}`)
			.replace('#include <beginnormal_vertex>', 'vec3 objectNormal = normalize(vec3(-slope(position.xy), 1.0));')
			.replace('#include <begin_vertex>', 'vec3 transformed = paper(position.xy);');
		if (!look) return;
		// A lifted corner is nearer to the eye, and at the side of the window that would pull it out of its sheet.
		shader.vertexShader = shader.vertexShader.replace(
			'#include <project_vertex>',
			`#include <project_vertex>
			mvPosition.xy *= mix(1.0, mvPosition.z / (modelViewMatrix * vec4(position, 1.0)).z, 0.8);
			gl_Position = projectionMatrix * mvPosition;
			// Which sheet hides which is decided by where they lie, not by how they bend: paper never goes through paper.
			vec4 lying = projectionMatrix * modelViewMatrix * vec4(position.xy, uSeed * 0.00005, 1.0);
			gl_Position.z = lying.z / lying.w * gl_Position.w;`
		);
		shader.fragmentShader = shader.fragmentShader
			.replace('#include <common>', '#include <common>\nuniform float uLight, uContrast, uDim;')
			.replace(
				'#include <map_fragment>',
				// The sliders work on what one sees, so on display values: as the canvas that writes the file does.
				`#include <map_fragment>
				vec3 seen = pow(max(diffuseColor.rgb, 0.0), vec3(1.0 / 2.2));
				seen = clamp((seen * uLight - 0.5) * uContrast + 0.5, 0.0, 1.0);
				vec2 rim = min(vMapUv, 1.0 - vMapUv) / fwidth(vMapUv);
				// The cut of the paper catches the light.
				diffuseColor.rgb = pow(seen, vec3(2.2)) * uDim * (1.0 + 0.4 * (1.0 - smoothstep(0.6, 1.8, min(rim.x, rim.y))));`
			);
	};
}

/** Pulp, seen from close by: the lamp comes from the side and shows it. The same for every sheet. */
let pulp: THREE.CanvasTexture | undefined;
function fibres(): THREE.CanvasTexture {
	if (pulp) return pulp;
	const canvas = document.createElement('canvas');
	canvas.width = canvas.height = 256;
	const ctx = canvas.getContext('2d');
	if (ctx) {
		ctx.fillStyle = '#808080';
		ctx.fillRect(0, 0, 256, 256);
		for (let i = 0; i < 5200; i++) {
			const [x, y, a, l] = [Math.random() * 256, Math.random() * 256, Math.random() * 6.28, 2 + Math.random() * 7];
			ctx.strokeStyle = Math.random() < 0.5 ? 'rgb(255 255 255 / 9%)' : 'rgb(0 0 0 / 9%)';
			ctx.beginPath();
			ctx.moveTo(x, y);
			ctx.quadraticCurveTo(
				x + Math.cos(a) * l,
				y + Math.sin(a) * l,
				x + Math.cos(a + 0.5) * l * 2,
				y + Math.sin(a + 0.5) * l * 2
			);
			ctx.stroke();
		}
	}
	pulp = new THREE.CanvasTexture(canvas);
	pulp.wrapS = pulp.wrapT = THREE.RepeatWrapping;
	pulp.repeat.set(3, 4);
	pulp.anisotropy = 4;
	return pulp;
}

function pull(spring: Spring, { stiffness, damping }: Feel, dt: number): void {
	spring.speed += ((spring.goal - spring.at) * stiffness - spring.speed * 2 * Math.sqrt(stiffness) * damping) * dt;
	spring.at += spring.speed * dt;
}

/** Near enough to where it goes, it is there. */
function quiet(spring: Spring): boolean {
	if (Math.abs(spring.goal - spring.at) > 0.0004 || Math.abs(spring.speed) > 0.002) return false;
	spring.at = spring.goal;
	spring.speed = 0;
	return true;
}

export class Sheet {
	readonly mesh: THREE.Mesh;
	/** What it darkens around itself on the table. */
	readonly shade: THREE.Mesh<THREE.PlaneGeometry, THREE.MeshBasicMaterial>;
	readonly springs: Record<Key, Spring>;
	private readonly uniforms: Uniforms = {
		uBow: { value: 0 },
		uCurl: { value: 0 },
		uSeed: { value: 0 },
		uAbove: { value: 0 },
		uCorner: { value: new THREE.Vector2(1, -1) },
		uWind: { value: new THREE.Vector2() },
		uLight: { value: 1 },
		uContrast: { value: 1 },
		uDim: { value: 1 }
	};
	private wait = 0;
	private feel: Feel = CALM;
	/** Called once, when it has flown and touches down. */
	private landed: (() => void) | undefined;
	/** Who flies over whom: the order they will lie in, so they never cross. */
	over: number;
	/** Under a finger it bends as it is carried. */
	private carried = 0;
	/** Held away from its middle, it turns around the finger; carried sideways, it hangs back. */
	private readonly swing: Spring = { at: 0, speed: 0, goal: 0 };
	private readonly wind: Record<'x' | 'y', Spring> = {
		x: { at: 0, speed: 0, goal: 0 },
		y: { at: 0, speed: 0, goal: 0 }
	};
	/** From its middle to the finger that holds it. */
	grip: { x: number; y: number } | null = null;

	constructor(
		readonly index: number,
		texture: THREE.Texture,
		geometry: THREE.PlaneGeometry
	) {
		this.over = index * 0.5;
		// No two sheets bend alike. Mostly the corner that is turned most lifts: the lower one, outside.
		this.uniforms.uSeed.value = index * 2.4;
		this.uniforms.uCorner.value.set(index % 3 === 1 ? -1 : 1, index % 4 === 3 ? 1 : -1);
		const material = new THREE.MeshStandardMaterial({
			map: texture,
			roughness: 0.9,
			bumpMap: fibres(),
			bumpScale: 0.35,
			side: THREE.DoubleSide
		});
		bend(material, this.uniforms, true);
		const depth = new THREE.MeshDepthMaterial({ depthPacking: THREE.RGBADepthPacking, side: THREE.DoubleSide });
		bend(depth, this.uniforms, false);
		this.mesh = new THREE.Mesh(geometry, material);
		this.mesh.customDepthMaterial = depth;
		this.mesh.castShadow = this.mesh.receiveShadow = true;
		this.mesh.userData['sheet'] = this;
		// The patch is wider than the sheet by its blur, so that its edge is the edge of the sheet.
		this.shade = new THREE.Mesh(
			new THREE.PlaneGeometry(RATIO * 1.52, 1.52),
			new THREE.MeshBasicMaterial({ map: softPatch(), color: 0x000000, transparent: true, depthWrite: false })
		);
		const one = (value: number): Spring => ({ at: value, speed: 0, goal: value });
		this.springs = Object.fromEntries(
			KEYS.map((key) => [key, one(key === 'size' || key === 'light' || key === 'contrast' || key === 'dim' ? 1 : 0)])
		) as Record<Key, Spring>;
	}

	go(pose: Partial<Record<Key, number>> & Partial<Pose>, feel = CALM, wait = 0, landed?: () => void): void {
		for (const key of KEYS) {
			const value = pose[key];
			if (value !== undefined) this.springs[key].goal = value;
		}
		this.feel = feel;
		this.wait = wait;
		this.landed = landed;
	}

	/** Under the mouse it offers its corner. */
	touch(on: boolean): void {
		this.springs.touch.goal = on ? 1 : 0;
	}

	/** The visitor is scrolling fast: it goes where it is going without waiting, and briskly. */
	hurry(): void {
		this.feel = QUICK;
		this.wait = Math.min(this.wait, 0.04);
	}

	jump(): void {
		this.wait = 0;
		for (const key of KEYS) Object.assign(this.springs[key], { at: this.springs[key].goal, speed: 0 });
		for (const spring of [this.wind.x, this.wind.y, this.swing]) Object.assign(spring, { at: 0, speed: 0 });
		this.carried = 0;
		this.landed?.();
		this.landed = undefined;
	}

	/** True while it moves. */
	step(seconds: number): boolean {
		// The first frame after a rest can come with no time gone by: nothing divided by nothing would lose the sheet.
		if (seconds <= 0) return true;
		if (this.wait > 0) {
			this.wait -= seconds;
			return true;
		}
		const before = this.mesh.position.z;
		const steps = Math.max(1, Math.ceil(seconds * 120));
		const dt = seconds / steps;
		for (let i = 0; i < steps; i++) {
			const { x, y } = this.springs;
			const was = { x: x.speed, y: y.speed };
			for (const key of KEYS) pull(this.springs[key], this.feel, dt);
			this.flutter({ x: (x.speed - was.x) / dt, y: (y.speed - was.y) / dt }, dt);
		}
		let moving = false;
		for (const spring of [...KEYS.map((key) => this.springs[key]), this.wind.x, this.wind.y, this.swing])
			moving = !quiet(spring) || moving;
		// Falling onto the table it lands on a cushion of air: the middle swells a moment, then it lies.
		const { z, bow } = this.springs;
		if (before > CUSHION && z.at <= CUSHION && z.speed < -0.4) bow.speed += Math.min(0.9, -z.speed * 0.3);
		if (this.landed && this.away() < 0.08) {
			this.landed();
			this.landed = undefined;
		}
		return moving;
	}

	/** The air it meets and its own inertia, in the directions of the sheet. Lying down, the table holds it. */
	private flutter(push: { x: number; y: number }, dt: number): void {
		const { x, y, z, turn, size } = this.springs;
		const { wind, swing, grip } = this;
		const { air: thin = 1 } = this.feel;
		const free = 0.16 + 0.84 * Math.min(1, (Math.max(0, z.at - z.goal * 0.5) + this.carried * 0.75) / 0.35);
		const [cos, sin] = [Math.cos(turn.at + swing.at), Math.sin(turn.at + swing.at)];
		const across = x.speed * 0.016 + push.x * 0.0011;
		const up = y.speed * 0.016 + push.y * 0.0011;
		const most = Math.max(1, Math.hypot(across, up) / MOST_WIND) / free / Math.max(0.05, thin);
		wind.x.goal = (across * cos + up * sin) / most;
		wind.y.goal = (up * cos - across * sin) / most;
		const torque = grip ? ((grip.y * push.x - grip.x * push.y) / size.at ** 2) * 0.05 : x.speed * -0.012 * thin;
		swing.goal = Math.max(-MOST_SWING, Math.min(MOST_SWING, torque));
		pull(wind.x, FLUTTER, dt);
		pull(wind.y, FLUTTER, dt);
		pull(swing, SWING, dt);
		// What flies is carried in an arc and bends with the air.
		const air = Math.min(1, Math.hypot(x.speed, y.speed) / 10) * Math.min(1, this.away() / 0.7) * thin;
		this.carried += (air - this.carried) * (1 - Math.exp(-dt * 17));
	}

	private away(): number {
		const { x, y } = this.springs;
		return Math.hypot(x.goal - x.at, y.goal - y.at);
	}

	place(): void {
		const { x, y, z, turn, size, bow, curl, touch, light, contrast, dim } = this.springs;
		this.mesh.position.set(x.at, y.at, Math.max(0.004, z.at) + this.carried * (0.75 + this.over * 0.13));
		this.mesh.rotation.z = turn.at + this.swing.at;
		this.mesh.scale.setScalar(size.at);
		// Higher, the patch spreads and pales, and slides away from the lamp, which is up and to the left.
		const high = this.mesh.position.z;
		this.shade.position.set(x.at + high * 0.22, y.at - high * 0.3, 0.002);
		this.shade.rotation.z = this.mesh.rotation.z;
		this.shade.scale.setScalar(size.at * (1 + high * 0.32));
		this.shade.material.opacity = patch.dark / (1 + high * 2.4);
		this.uniforms.uBow.value = Math.max(0, bow.at) + this.carried * 0.17;
		this.uniforms.uCurl.value = Math.max(0, curl.at) + touch.at * 0.13 + this.carried * 0.12;
		this.uniforms.uWind.value.set(this.wind.x.at, this.wind.y.at);
		this.uniforms.uAbove.value = Math.max(0, high - z.goal) / size.at;
		this.uniforms.uLight.value = light.at;
		this.uniforms.uContrast.value = contrast.at;
		this.uniforms.uDim.value = dim.at;
	}
}

export const sheetGeometry = (): THREE.PlaneGeometry => new THREE.PlaneGeometry(RATIO, 1, 24, 32);
