/** The visitor sits down at the table. */
import { banner } from './banner.ts';
import { connect } from './controls.ts';
import { offer, retell } from './deliver.ts';
import { film } from '../scripts/film.ts';
import { byDay } from '../scripts/look.ts';
import { move } from '../scripts/motion.ts';
import { calm, find, part } from './dom.ts';
import { covered, listen } from './hands.ts';
import type { Scene } from './layout.ts';
import { drawAgain, drawAhead, drawBadges, drawChosen } from './panels.ts';
import { invite, layDown, show } from './scenes.ts';
import { Stage } from './stage.ts';
import { readNames, setStage, stage, state, urls } from './state.ts';
import { readWords } from './words.ts';

function badgePlace(index: number): { x: number; y: number } | null {
	const sheet = stage.sheets[index];
	const at = sheet && stage.project(sheet, 0.86, 0.9);
	return at && !covered(sheet, at) ? at : null;
}

/** The section in the middle of the window is the scene. */
function watch(): void {
	const observer = new IntersectionObserver(
		(entries) => {
			for (const { isIntersecting, target } of entries)
				if (isIntersecting && target.id !== state.scene) show(target.id as Scene);
		},
		{ rootMargin: '-48% 0px -48% 0px' }
	);
	for (const section of document.querySelectorAll('main > section')) observer.observe(section);
	let again: ReturnType<typeof setTimeout> | undefined;
	addEventListener('resize', () => {
		stage.resize();
		clearTimeout(again);
		again = setTimeout(() => {
			show(state.scene);
		}, 120);
	});
}

/** Twice at most, and only when nobody has touched anything for a while. */
function inviteWhenIdle(): void {
	let quiet: ReturnType<typeof setTimeout> | undefined;
	let left = 2;
	const again = (): void => {
		clearTimeout(quiet);
		if (left > 0)
			quiet = setTimeout(() => {
				left--;
				invite();
				again();
			}, 4500);
	};
	for (const type of ['pointerdown', 'keydown', 'wheel', 'touchstart'])
		addEventListener(type, again, { passive: true });
	again();
}

async function begin(): Promise<void> {
	const canvas = find('.stage', HTMLCanvasElement);
	setStage(new Stage(canvas, part('.free')));
	stage.still = calm.matches;
	calm.addEventListener('change', () => {
		stage.still = calm.matches;
	});
	stage.day(byDay());
	addEventListener('look', () => {
		stage.day(byDay());
	});
	stage.ondraw = (): void => {
		drawBadges(badgePlace);
	};
	// The table is there at once; the sheets are put down on it when they have come.
	stage.light(stage.area, true);
	document.documentElement.classList.add('lit');
	await Promise.all([stage.load(urls), document.fonts.ready]);
	layDown();
	listen(canvas);
	connect();
	offer();
	watch();
	inviteWhenIdle();
	drawChosen();
	drawAhead();
	addEventListener('language', () => {
		readWords();
		readNames();
		drawAgain();
		retell();
	});
	move();
	document.documentElement.classList.add('ready');
	stage.wake();
}

// The banner works even where the table cannot be drawn.
banner();
film();

begin().catch(() => {
	// No WebGL: the words are still there.
	document.documentElement.classList.add('flat');
});
