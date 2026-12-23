/** Buttons, boxes and sliders. */
import { calm, part, say } from './dom.ts';
import { folio } from './layout.ts';
import { contrast, light } from './panels.ts';
import { choose, showCamera, showLight, showList, showPage } from './scenes.ts';
import { play } from './sound.ts';
import { nameOf, recipe, reorder, stage, state } from './state.ts';
import { t } from './words.ts';

/** How many photographs the corner of the viewfinder shows. */
const KEPT = 4;

function pick(i: number, on: boolean): void {
	choose(i, on);
	say(t(on ? 'picked' : 'back', { name: nameOf(i), page: state.chosen.length }));
}

function moveLine(event: Event): void {
	const button = event.target instanceof Element ? event.target.closest('button') : null;
	const index = Number(button?.closest('li')?.dataset['sheet']);
	if (!button || Number.isNaN(index)) return;
	const to = state.chosen.indexOf(index) + Number(button.value);
	reorder(index, to);
	showList();
	play('land');
	stage.wake();
	say(t('moved', { name: nameOf(index), page: to + 1 }));
	part(`#order [data-sheet='${index}'] button:enabled`).focus();
}

/** One leaves on one side, the other comes in from the opposite one: sideways on a phone, upwards beside the words. */
export function turnPage(by: number): void {
	const { chosen, focus } = state;
	state.focus = chosen[(chosen.indexOf(focus) + by + chosen.length) % chosen.length] ?? focus;
	showPage();
	const { area, sheets, view } = stage;
	const [left, came] = [sheets[focus], sheets[state.focus]];
	if (left && came && left !== came) {
		const [x, y] = view.w < view.h ? [by * view.w, 0] : [0, -by * view.h];
		left.go({ x: area.x - x, y: area.y - y });
		Object.assign(came.springs.x, { at: area.x + x, speed: 0 });
		Object.assign(came.springs.y, { at: area.y + y, speed: 0 });
	}
	play('lift');
	stage.wake();
}

function rotate(): void {
	recipe(state.focus).turns++;
	showPage();
	play('lift');
	stage.wake();
}

/** The photograph shrinks from the whole viewfinder to the pile in its corner, and the oldest ones go under. */
function keep(photo: HTMLCanvasElement, finder: HTMLElement): void {
	const pile = part('.shots');
	pile.append(photo);
	while (pile.childElementCount > KEPT) pile.firstElementChild?.remove();
	const turn = Math.sin(state.shots * 9) * 7;
	photo.style.rotate = `${turn}deg`;
	if (calm.matches) return;
	const [from, to] = [finder.getBoundingClientRect(), pile.getBoundingClientRect()];
	const x = from.left + from.width / 2 - to.left - to.width / 2;
	const y = from.top + from.height / 2 - to.top - to.height / 2;
	photo.animate(
		[
			{ translate: `${x}px ${y}px`, scale: from.width / to.width, rotate: '0deg', borderWidth: '0' },
			{ translate: `${x}px ${y}px`, scale: (from.width / to.width) * 0.94, rotate: '0deg', offset: 0.2 },
			{}
		],
		{ duration: 680, easing: 'cubic-bezier(0.3, 0, 0.1, 1)' }
	);
}

/** The lens looks for the new page, goes a little past, and finds it. */
function focus(finder: HTMLElement): void {
	const soft = (blur: number): Keyframe => ({ backdropFilter: `blur(${blur}px)` });
	finder.animate(
		[soft(0), { ...soft(5), offset: 0.35 }, { ...soft(0.4), offset: 0.7 }, { ...soft(1.6), offset: 0.82 }, soft(0)],
		{
			duration: 900,
			delay: 260
		}
	);
}

function shoot(): void {
	const finder = part('.finder');
	keep(stage.photograph(finder.getBoundingClientRect()), finder);
	if (!calm.matches) {
		// The blades close and open again: it goes dark for a moment, and no light is made.
		finder.animate([{}, { backgroundColor: 'rgb(0 0 0 / 60%)', scale: 0.985, offset: 0.3 }, {}], 240);
		focus(finder);
		document.querySelector('#shutter svg')?.animate([{}, { scale: '0.8', offset: 0.3 }, {}], {
			duration: 420,
			easing: 'cubic-bezier(0.3, 1.5, 0.6, 1)'
		});
		part('#folio').animate([{ translate: '0 0.5em', opacity: 0 }, {}], { duration: 260, easing: 'ease-out' });
	}
	play('shutter');
	say(t('kept', { folio: folio(state.shots) }));
	state.shots++;
	showCamera();
	stage.wake();
}

function adjust(key: 'light' | 'contrast', slider: HTMLInputElement): void {
	slider.addEventListener('input', () => {
		recipe(state.focus)[key] = 1 + Number(slider.value) / 100;
		showLight();
	});
}

function onClick(selector: string, act: () => void): void {
	part(selector).addEventListener('click', act);
}

export function connect(): void {
	onClick('#reset-edits', () => {
		Object.assign(recipe(state.focus), { turns: 0, light: 1, contrast: 1 });
		showPage();
		stage.wake();
		say(t('reset'));
	});
	onClick('#rotate', rotate);
	onClick('#shutter', shoot);
	onClick('#previous', () => {
		turnPage(-1);
	});
	onClick('#next', () => {
		turnPage(1);
	});
	onClick('#original', () => {
		showPage(part('#original').ariaPressed !== 'true');
		stage.wake();
	});
	part('#order').addEventListener('click', moveLine);
	for (const [i, box] of document.querySelectorAll<HTMLInputElement>('#pick input').entries())
		box.addEventListener('change', () => {
			pick(i, box.checked);
		});
	adjust('light', light);
	adjust('contrast', contrast);
}
