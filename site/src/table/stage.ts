/** The table: a lamp, a wool top, and the sheets on it. Draws only while something moves. */
import * as THREE from 'three';
import { RATIO, untidy, type Area } from './layout.ts';
import { ANGLE, FAR as LAMP_FAR, NEAR as LAMP_NEAR, softenShadows } from './shadow.ts';
import { patch, Sheet, sheetGeometry } from './sheet.ts';

/** How many world units tall the window is. */
const TALL = 10;
const FOV = 24;
const FAR = TALL / 2 / Math.tan(THREE.MathUtils.degToRad(FOV / 2));

function wool(): THREE.CanvasTexture {
	const canvas = document.createElement('canvas');
	canvas.width = canvas.height = 512;
	const ctx = canvas.getContext('2d');
	if (ctx) {
		const image = ctx.createImageData(512, 512);
		for (let i = 0; i < 512 * 512; i++) {
			const value = 104 + Math.random() * 46;
			image.data.set([value, value, value * 1.02, 255], i * 4);
		}
		ctx.putImageData(image, 0, 0);
		// Short fibres in every direction, lighter and darker: felted wool, not fabric.
		for (let i = 0; i < 9000; i++) {
			const [x, y, a, l] = [Math.random() * 512, Math.random() * 512, Math.random() * 6.28, 4 + Math.random() * 11];
			ctx.strokeStyle = Math.random() < 0.5 ? 'rgb(255 255 255 / 7%)' : 'rgb(0 0 0 / 9%)';
			ctx.beginPath();
			ctx.moveTo(x, y);
			ctx.lineTo(x + Math.cos(a) * l, y + Math.sin(a) * l);
			ctx.stroke();
		}
	}
	const texture = new THREE.CanvasTexture(canvas);
	texture.wrapS = texture.wrapT = THREE.RepeatWrapping;
	texture.repeat.set(16, 11);
	texture.colorSpace = THREE.SRGBColorSpace;
	texture.anisotropy = 4;
	return texture;
}

/** The strip of blue paper that closes a gathering, with its shelfmark. */
function strip(): THREE.CanvasTexture {
	const canvas = document.createElement('canvas');
	canvas.width = 1024;
	canvas.height = 160;
	const ctx = canvas.getContext('2d');
	if (ctx) {
		ctx.fillStyle = '#33518c';
		ctx.fillRect(0, 0, 1024, 160);
		for (let i = 0; i < 2600; i++) {
			ctx.fillStyle = Math.random() < 0.5 ? 'rgb(255 255 255 / 4%)' : 'rgb(0 0 20 / 5%)';
			ctx.fillRect(Math.random() * 1024, Math.random() * 160, 2 + Math.random() * 14, 1.4);
		}
		ctx.fillStyle = '#efe8d6';
		ctx.fillRect(380, 30, 264, 100);
		ctx.fillStyle = '#2a2a2e';
		ctx.font = '500 46px "Roboto Flex Variable", sans-serif';
		ctx.textAlign = 'center';
		ctx.textBaseline = 'middle';
		ctx.fillText('Plico', 512, 82);
	}
	const texture = new THREE.CanvasTexture(canvas);
	texture.colorSpace = THREE.SRGBColorSpace;
	return texture;
}

export class Stage {
	readonly sheets: Sheet[] = [];
	private readonly renderer: THREE.WebGLRenderer;
	private readonly scene = new THREE.Scene();
	private readonly camera = new THREE.PerspectiveCamera(FOV, 1, 1, 60);
	private readonly lamp = new THREE.SpotLight(0xfff4e6, 2.7, 0, ANGLE, 1, 0);
	private readonly lampGoal = new THREE.Vector3();
	private readonly band: THREE.Mesh;
	private readonly wool: THREE.MeshStandardMaterial;
	/** One white dot. With no picture at all the graphics card would have to be taught again, and the page would halt. */
	private readonly pale = new THREE.DataTexture(new Uint8Array([255, 255, 255, 255]), 1, 1);
	private readonly sky = new THREE.HemisphereLight(0xd5def2, 0x20232c, 0.95);
	private bandAt = 0;
	private bandGoal = 0;
	private bandPlace: Area & { z: number } = { x: 0, y: 0, w: 1, h: 1, z: 0 };
	private frame = 0;
	private last = 0;
	/** Called after every drawing, with the sheets where they are now. */
	ondraw: (() => void) | undefined;
	still = false;
	/** Seen through a phone held in a hand: never quite steady. */
	live = false;
	private held = 0;
	private clock = 0;

	constructor(
		readonly canvas: HTMLCanvasElement,
		private readonly free: HTMLElement
	) {
		softenShadows();
		this.renderer = new THREE.WebGLRenderer({ canvas, antialias: true, powerPreference: 'high-performance' });
		this.renderer.setPixelRatio(Math.min(devicePixelRatio, 1.75));
		this.renderer.shadowMap.enabled = true;
		this.renderer.shadowMap.type = THREE.BasicShadowMap;
		this.renderer.toneMapping = THREE.NeutralToneMapping;
		this.camera.position.z = FAR;
		const top = wool();
		this.pale.colorSpace = THREE.SRGBColorSpace;
		this.pale.needsUpdate = true;
		this.wool = new THREE.MeshStandardMaterial({ map: top, bumpMap: top, bumpScale: 2.2, roughness: 1 });
		const desk = new THREE.Mesh(new THREE.PlaneGeometry(60, 40), this.wool);
		desk.receiveShadow = true;
		this.lamp.castShadow = true;
		this.lamp.shadow.mapSize.set(2048, 2048);
		this.lamp.shadow.bias = -0.0006;
		this.lamp.shadow.normalBias = 0.02;
		this.lamp.shadow.camera.near = LAMP_NEAR;
		this.lamp.shadow.camera.far = LAMP_FAR;
		this.band = new THREE.Mesh(
			new THREE.PlaneGeometry(1, 1),
			new THREE.MeshStandardMaterial({ map: strip(), roughness: 0.85 })
		);
		this.band.castShadow = true;
		this.band.visible = false;
		this.scene.add(desk, this.lamp, this.lamp.target, this.band, this.sky);
		// A phone takes the graphics card back in the background: once it returns, the table is drawn again.
		canvas.addEventListener('webglcontextrestored', () => {
			this.wake();
		});
		this.resize();
	}

	async load(urls: readonly string[]): Promise<void> {
		const loader = new THREE.TextureLoader();
		const geometry = sheetGeometry();
		await Promise.all(
			urls.map(async (url, i) => {
				const texture = await loader.loadAsync(url);
				texture.colorSpace = THREE.SRGBColorSpace;
				texture.anisotropy = 8;
				const sheet = new Sheet(i, texture, geometry);
				this.sheets[i] = sheet;
				this.scene.add(sheet.mesh, sheet.shade);
			})
		);
	}

	private get unit(): number {
		return this.canvas.clientHeight / TALL;
	}

	get view(): Area {
		return { x: 0, y: 0, w: this.canvas.clientWidth / this.unit, h: TALL };
	}

	toWorld(x: number, y: number): { x: number; y: number } {
		return {
			x: (x - this.canvas.clientWidth / 2) / this.unit,
			y: (this.canvas.clientHeight / 2 - y) / this.unit
		};
	}

	/** The part of the window the words leave free. */
	get area(): Area {
		const rect = this.free.getBoundingClientRect();
		return {
			...this.toWorld(rect.left + rect.width / 2, rect.top + rect.height / 2),
			w: rect.width / this.unit,
			h: rect.height / this.unit
		};
	}

	resize(): void {
		const { clientWidth, clientHeight } = this.canvas;
		this.renderer.setSize(clientWidth, clientHeight, false);
		this.camera.aspect = clientWidth / Math.max(1, clientHeight);
		this.camera.updateProjectionMatrix();
		this.wake();
	}

	/** The same table in the evening or by day: other wool, and more sky in the shadows. */
	day(on: boolean): void {
		patch.dark = on ? 0.13 : 0.42;
		for (const sheet of this.sheets) sheet.place();
		this.renderer.setClearColor(on ? 0xe6e8f0 : 0x0c0f15);
		// By day the wool is pale and even: only its relief shows.
		this.wool.map = on ? this.pale : this.wool.bumpMap;
		this.wool.bumpScale = on ? 0.8 : 2.2;
		this.wool.color.set(on ? 0xdfe4f0 : 0x8494b4);
		this.sky.color.set(on ? 0xf2f5ff : 0xd5def2);
		this.sky.groundColor.set(on ? 0x9aa0ad : 0x20232c);
		this.sky.intensity = on ? 1.7 : 0.95;
		this.renderer.render(this.scene, this.camera);
	}

	/** What the camera sees at this moment, as a photograph. */
	photograph({ left, top, width, height }: DOMRect): HTMLCanvasElement {
		const photo = document.createElement('canvas');
		photo.width = 360;
		photo.height = Math.round((360 * height) / width);
		const scale = this.canvas.width / this.canvas.clientWidth;
		// Drawn now: a moment later the picture on the graphics card is gone.
		this.renderer.render(this.scene, this.camera);
		photo
			.getContext('2d')
			?.drawImage(
				this.canvas,
				left * scale,
				top * scale,
				width * scale,
				height * scale,
				0,
				0,
				photo.width,
				photo.height
			);
		return photo;
	}

	light(area: Area, jump: boolean): void {
		this.lampGoal.set(area.x, area.y, 0);
		if (jump) this.lamp.target.position.copy(this.lampGoal);
		this.wake();
	}

	/** Closes a pile with its band, or takes it off. */
	bind(on: boolean, pile?: { x: number; y: number; size: number; z: number }): void {
		this.bandGoal = on ? 1 : 0;
		if (pile) this.bandPlace = { x: pile.x, y: pile.y, w: pile.size * RATIO * 1.012, h: pile.size * 0.12, z: pile.z };
		if (this.still) this.bandAt = this.bandGoal;
		this.wake();
	}

	pick(x: number, y: number): Sheet | null {
		const ray = new THREE.Raycaster();
		ray.setFromCamera(
			new THREE.Vector2((x / this.canvas.clientWidth) * 2 - 1, 1 - (y / this.canvas.clientHeight) * 2),
			this.camera
		);
		const [hit] = ray.intersectObjects(this.sheets.map(({ mesh }) => mesh));
		return (hit?.object.userData['sheet'] as Sheet | undefined) ?? null;
	}

	/** Where a corner of a sheet is on the screen. */
	project(sheet: Sheet, across: number, up: number): { x: number; y: number } {
		const point = new THREE.Vector3((across * RATIO) / 2, up / 2, 0);
		sheet.mesh.updateMatrixWorld();
		sheet.mesh.localToWorld(point).project(this.camera);
		return { x: ((point.x + 1) / 2) * this.canvas.clientWidth, y: ((1 - point.y) / 2) * this.canvas.clientHeight };
	}

	wake(): void {
		if (this.frame) return;
		this.last = performance.now();
		this.frame = requestAnimationFrame(this.tick);
	}

	private readonly tick = (now: number): void => {
		const seconds = Math.min(0.05, Math.max(0, now - this.last) / 1000);
		this.last = now;
		let moving = false;
		for (const sheet of this.sheets) {
			if (this.still) sheet.jump();
			else if (sheet.step(seconds)) moving = true;
			sheet.place();
		}
		moving = this.follow(seconds) || moving;
		moving = this.hold(seconds) || moving;
		this.renderer.render(this.scene, this.camera);
		this.ondraw?.();
		this.frame = moving ? requestAnimationFrame(this.tick) : 0;
	};

	/** A hand breathes and drifts, slowly and never twice the same. Put down, the view comes back level. */
	private hold(seconds: number): boolean {
		const goal = this.live && !this.still ? 1 : 0;
		this.held += (goal - this.held) * (1 - Math.exp(-seconds * 3));
		if (goal === 0 && this.held < 0.004) this.held = 0;
		this.clock += seconds;
		const [t, much] = [this.clock, this.held];
		const x = (Math.sin(t * 0.83) * 0.045 + Math.sin(t * 2.17 + 1) * 0.014 + Math.sin(t * 5.3) * 0.003) * much;
		const y = (Math.sin(t * 0.61 + 2) * 0.05 + Math.sin(t * 1.73) * 0.016 + Math.sin(t * 6.1 + 1) * 0.003) * much;
		this.camera.position.set(x, y, FAR + Math.sin(t * 0.47) * 0.12 * much);
		// The wrist turns a little against the arm.
		this.camera.rotation.set(-y * 0.018, x * 0.018, Math.sin(t * 0.71 + 0.6) * 0.0055 * much);
		return this.held > 0;
	}

	/** Lamp and band. */
	private follow(seconds: number): boolean {
		const near = 1 - Math.exp(-seconds * (this.still ? 1000 : 2.6));
		const target = this.lamp.target.position;
		target.lerp(this.lampGoal, near);
		this.lamp.position.set(target.x - 5.5, target.y + 7.5, 15);
		this.bandAt += (this.bandGoal - this.bandAt) * (1 - Math.exp(-seconds * 7));
		if (Math.abs(this.bandGoal - this.bandAt) < 0.002) this.bandAt = this.bandGoal;
		const { x, y, w, h, z } = this.bandPlace;
		this.band.visible = this.bandAt > 0.004;
		this.band.scale.set(Math.max(0.001, w * this.bandAt), h, 1);
		// It comes round from the left.
		this.band.position.set(x - (w * (1 - this.bandAt)) / 2, y - h * 0.9 + untidy(3) * 0.004, z + 0.03);
		return target.distanceTo(this.lampGoal) > 0.004 || this.bandAt !== this.bandGoal;
	}
}
