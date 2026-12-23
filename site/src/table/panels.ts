/** What is written beside the table. */
import { calm, find, part } from './dom.ts';
import { nameOf, names, plain, readyMade, recipe, state, toned, type Recipe } from './state.ts';
import { t } from './words.ts';

/**
 * Before anything is chosen, the list and the page show what the button would gather. Otherwise they would fill in
 * while the visitor scrolls, and the page would grow under the finger.
 */
export function drawAhead(): void {
	const { chosen } = state;
	readyMade();
	drawOrder();
	drawPage();
	state.chosen = chosen;
}

export const light = find('#light', HTMLInputElement);
export const contrast = find('#contrast', HTMLInputElement);

export function drawChosen(): void {
	const { chosen } = state;
	const count = chosen.length;
	part('#start').textContent = count === 0 ? (part('#start').dataset['none'] ?? '') : t('start', { count });
	for (const [i, box] of document.querySelectorAll<HTMLInputElement>('#pick input').entries())
		box.checked = chosen.includes(i);
}

function line(index: number, at: number): HTMLElement {
	const copy = document.importNode(find('#order-line', HTMLTemplateElement).content, true);
	const item = copy.querySelector('li');
	if (!item) throw new Error('Missing a line');
	item.dataset['sheet'] = String(index);
	item.querySelector('span')?.append(nameOf(index));
	for (const button of item.querySelectorAll('button')) {
		const to = at + Number(button.value);
		button.disabled = to < 0 || to >= state.chosen.length;
		button.ariaLabel = t(button.value === '1' ? 'later' : 'earlier', { name: nameOf(index) });
	}
	return item;
}

/** The spring of the stylesheet. */
const SPRING = getComputedStyle(document.documentElement).getPropertyValue('--spring');
let written = '';

/** A line that changes place slides there from where it was, as its sheet does on the table. */
export function drawOrder(): void {
	const order = part('#order');
	const lines = (): HTMLElement[] => [...order.querySelectorAll('li')];
	if (written === state.chosen.join()) {
		for (const item of lines()) item.classList.remove('carrying');
		return;
	}
	written = state.chosen.join();
	const before = new Map(lines().map((item) => [item.dataset['sheet'], item.getBoundingClientRect().top]));
	order.replaceChildren(...state.chosen.map(line));
	if (calm.matches) return;
	for (const item of lines()) {
		const by = (before.get(item.dataset['sheet']) ?? NaN) - item.getBoundingClientRect().top;
		if (by) item.animate([{ translate: `0 ${by}px` }, {}], { duration: 420, easing: SPRING });
	}
}

function words(made: Recipe): string {
	if (plain(made)) return t('plain');
	const steps = [
		made.turns % 4 === 0 ? '' : t('rotate', { value: (made.turns % 4) * 90 }),
		made.light === 1 ? '' : t('light', { value: light.value }),
		made.contrast === 1 ? '' : t('contrast', { value: contrast.value })
	].filter((step) => step !== '');
	return t('changes', { steps: steps.join(', '), cost: t(toned(made) ? 'redrawn' : 'intact') });
}

function paintSlider(slider: HTMLInputElement): void {
	const [min, max] = [Number(slider.min), Number(slider.max)];
	slider.style.setProperty('--at', String((Number(slider.value) - min) / (max - min)));
	part(`#${slider.id}-value`).textContent = Number(slider.value) > 0 ? `+${slider.value}` : slider.value;
}

export function drawPage(): void {
	const { focus, chosen } = state;
	const made = recipe(focus);
	find('#reset-edits', HTMLButtonElement).disabled = plain(made);
	light.value = String(Math.round((made.light - 1) * 100));
	contrast.value = String(Math.round((made.contrast - 1) * 100));
	for (const slider of [light, contrast]) paintSlider(slider);
	part('#page-name').textContent = t('leaf', {
		name: nameOf(focus),
		page: chosen.indexOf(focus) + 1,
		count: chosen.length
	});
	part('#recipe').textContent = words(made);
}

/** The same, in the language the page has just taken. */
export function drawAgain(): void {
	written = '';
	drawAhead();
	drawChosen();
}

/** Numbers on the sheets. */
export function drawBadges(place: (index: number) => { x: number; y: number } | null): void {
	const badges = part('.badges');
	const numbered = state.scene === 'table' || state.scene === 'list';
	while (badges.childElementCount < names.length) badges.append(document.createElement('span'));
	for (const [i, badge] of [...badges.children].entries()) {
		const at = state.chosen.indexOf(i);
		const spot = at < 0 ? null : place(i);
		badge.classList.toggle('on', numbered && spot !== null);
		if (!spot || !(badge instanceof HTMLElement)) continue;
		badge.textContent = String(at + 1);
		badge.style.translate = `${spot.x}px ${spot.y}px`;
	}
}
