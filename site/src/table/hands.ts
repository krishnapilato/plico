/** Fingers and mouse on the sheets. */
import { turnPage } from './controls.ts';
import { pan, part, say } from './dom.ts';
import { glide } from '../scripts/scroll.ts';
import { RATIO, slots } from './layout.ts';
import { choose, showList, showPage } from './scenes.ts';
import { QUICK, type Sheet } from './sheet.ts';
import { play } from './sound.ts';
import { nameOf, reorder, stage, state } from './state.ts';
import { t } from './words.ts';

interface Hold {
	sheet: Sheet;
	x: number;
	y: number;
	/** Where on the sheet the finger is: it is carried from there. */
	grip: { x: number; y: number };
	/** Adding or removing, once the finger has begun to sweep. */
	sweep: boolean | null;
	moved: boolean;
}
let hold: Hold | null = null;
let under: Sheet | null = null;

/** The page one is looking at follows the finger sideways, and the next one comes. */
const turns = (sheet: Sheet): boolean => state.scene === 'page' && state.focus === sheet.index;
const reorders = (sheet: Sheet): boolean => state.scene === 'list' && state.chosen.includes(sheet.index);

function down(event: PointerEvent): void {
	const sheet = event.button === 0 ? stage.pick(event.clientX, event.clientY) : null;
	if (!sheet) return;
	const at = stage.toWorld(event.clientX, event.clientY);
	const { x, y } = sheet.springs;
	hold = {
		sheet,
		x: event.clientX,
		y: event.clientY,
		grip: { x: x.at - at.x, y: y.at - at.y },
		sweep: null,
		moved: false
	};
	if (!reorders(sheet)) return;
	stage.canvas.setPointerCapture(event.pointerId);
	play('lift', pan(event.clientX));
}

function touch(sheet: Sheet | null): void {
	under?.touch(false);
	under = sheet;
	under?.touch(true);
	stage.wake();
}

function hover(event: PointerEvent): void {
	if (event.pointerType !== 'mouse') return;
	const sheet = stage.pick(event.clientX, event.clientY);
	const offered = sheet && (state.scene === 'table' || reorders(sheet) || turns(sheet)) ? sheet : null;
	stage.canvas.style.cursor = offered ? 'grab' : '';
	if (offered !== under) touch(offered);
}

function sweep(held: Hold, event: PointerEvent): void {
	stage.canvas.setPointerCapture(event.pointerId);
	held.sweep ??= !state.chosen.includes(held.sheet.index);
	choose(held.sheet.index, held.sweep);
	const over = stage.pick(event.clientX, event.clientY);
	if (over) choose(over.index, held.sweep);
}

function carry({ sheet, grip }: Hold, event: PointerEvent): void {
	const at = stage.toWorld(event.clientX, event.clientY);
	const area = stage.area;
	const inside = Math.abs(at.x - area.x) <= area.w / 2 && Math.abs(at.y - area.y) <= area.h / 2;
	at.x += grip.x;
	at.y += grip.y;
	const places = slots(area, state.chosen.length);
	const size = (places[0]?.size ?? 1) * 1.04;
	// Keep the carried page inside the table area, including its rotated edges.
	const turn = sheet.mesh.rotation.z;
	const halfWidth = Math.min(area.w / 2, size * (Math.abs(Math.cos(turn)) * RATIO + Math.abs(Math.sin(turn))) * 0.55);
	const halfHeight = Math.min(area.h / 2, size * (Math.abs(Math.sin(turn)) * RATIO + Math.abs(Math.cos(turn))) * 0.55);
	at.x = Math.max(area.x - area.w / 2 + halfWidth, Math.min(area.x + area.w / 2 - halfWidth, at.x));
	at.y = Math.max(area.y - area.h / 2 + halfHeight, Math.min(area.y + area.h / 2 - halfHeight, at.y));
	const far = places.map((place) => Math.hypot(place.x - at.x, place.y - at.y));
	const nearest = far.indexOf(Math.min(...far));
	if (inside && state.chosen.indexOf(sheet.index) !== nearest) {
		reorder(sheet.index, nearest);
		play('land', pan(event.clientX));
	}
	showList(sheet.index);
	part(`#order [data-sheet='${sheet.index}']`).classList.add('carrying');
	stage.canvas.style.cursor = 'grabbing';
	sheet.grip = { x: -grip.x, y: -grip.y };
	sheet.go({ ...at, z: 0.7, size, bow: 0.06, curl: 0.12 }, QUICK);
	stage.wake();
}

function move(event: PointerEvent): void {
	if (!hold) {
		hover(event);
		return;
	}
	hold.moved ||= Math.hypot(event.clientX - hold.x, event.clientY - hold.y) > 8;
	if (!hold.moved) return;
	if (state.scene === 'table') sweep(hold, event);
	else if (reorders(hold.sheet)) carry(hold, event);
	else if (turns(hold.sheet)) {
		stage.canvas.setPointerCapture(event.pointerId);
		hold.sheet.go({ x: stage.toWorld(event.clientX, 0).x + hold.grip.x }, QUICK);
		stage.wake();
	}
}

function tap(index: number): void {
	if (state.scene === 'table') choose(index, !state.chosen.includes(index));
	else if (state.scene === 'list' && state.chosen.includes(index)) {
		state.focus = index;
		glide('#page');
	}
}

function up(event: PointerEvent): void {
	const held = hold;
	hold = null;
	if (held) held.sheet.grip = null;
	stage.canvas.style.cursor = '';
	if (!held) return;
	const { index } = held.sheet;
	if (event.type === 'pointerup' && !held.moved) tap(index);
	else if (reorders(held.sheet)) {
		showList();
		play('land', pan(event.clientX));
		say(t('moved', { name: nameOf(index), page: state.chosen.indexOf(index) + 1 }));
	} else if (held.moved && turns(held.sheet)) {
		const by = event.clientX - held.x;
		if (event.type === 'pointerup' && Math.abs(by) > 48 && state.chosen.length > 1) turnPage(by < 0 ? 1 : -1);
		else showPage(part('#original').ariaPressed === 'true');
	}
	stage.wake();
}

/** Under the sheet in one's hand, as its number is. */
export function covered({ index }: Sheet, at: { x: number; y: number }): boolean {
	return hold?.moved === true && hold.sheet.index !== index && stage.pick(at.x, at.y) === hold.sheet;
}

export function listen(canvas: HTMLCanvasElement): void {
	canvas.addEventListener('pointerdown', down);
	canvas.addEventListener('pointermove', move);
	canvas.addEventListener('pointerup', up);
	canvas.addEventListener('pointercancel', up);
	canvas.addEventListener('pointerleave', () => {
		touch(null);
	});
	canvas.addEventListener('lostpointercapture', up);
	// A long press on a sheet is for the sheet; everywhere else the menu of the browser is the visitor's.
	canvas.addEventListener('contextmenu', (event) => {
		event.preventDefault();
	});
	// A line of the list and its sheet are the same thing: pointing at one lifts the other.
	const order = part('#order');
	const point = ({ target }: Event): void => {
		const line = target instanceof Element ? target.closest<HTMLElement>('li') : null;
		touch(stage.sheets[Number(line?.dataset['sheet'])] ?? null);
	};
	order.addEventListener('pointerover', point);
	order.addEventListener('focusin', point);
	for (const type of ['pointerleave', 'focusout'])
		order.addEventListener(type, () => {
			touch(null);
		});
}
