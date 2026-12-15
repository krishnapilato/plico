/** Buttons, boxes and sliders. */
import { calm, part, say } from './dom.ts';
import { folio } from './layout.ts';
import { contrast, light } from './panels.ts';
import { choose, showCamera, showLight, showList, showPage } from './scenes.ts';
import { play } from './sound.ts';
import { nameOf, recipe, reorder, stage, state } from './state.ts';
import { t } from './words.ts';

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

function shoot(): void {
	if (!calm.matches) {
		// The blades close and open again: it goes dark for a moment, and no light is made.
		part('.finder').animate([{}, { backgroundColor: 'rgb(0 0 0 / 60%)', scale: 0.985, offset: 0.3 }, {}], 240);
		document.querySelector('#shutter svg')?.animate([{ rotate: '0deg' }, { rotate: '60deg' }], {
			duration: 420,
			easing: 'cubic-bezier(0.3, 1.5, 0.6, 1)'
		});
		part('#folio').animate([{ translate: '0 0.5em', opacity: 0 }, {}], { duration: 260, easing: 'ease-out' });
	}
	play('shutter');
	say(t('kept', { folio: folio(state.shots) }));
	state.shots++;
	showCamera();
	const shot = state.shots;
	setTimeout(() => {
		if (state.scene !== 'camera' || state.shots !== shot) return;
		play('land', -0.4);
		if (!calm.matches) {
			showCamera(true);
			stage.wake();
			setTimeout(() => {
				if (state.scene !== 'camera' || state.shots !== shot) return;
				showCamera();
				stage.wake();
			}, 140);
		}
	}, 420);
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
