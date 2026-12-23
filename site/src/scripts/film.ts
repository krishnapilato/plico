/** The phone and its film: it starts when one gets there, stops when one leaves, and speaks and looks like the page. */
import { calm, find, part } from '../table/dom.ts';
import { byDay } from './look.ts';
import { glide } from './scroll.ts';

export function film(): void {
	const video = find('.screen video', HTMLVideoElement);
	const phone = part('.phone');
	const pause = part('#film-pause');
	const steps = [...document.querySelectorAll<HTMLButtonElement>('.steps button')];
	const start = (step: HTMLElement): number =>
		Number((byDay() ? step.dataset['day'] : step.dataset['night']) ?? step.dataset['night']);
	let near = false;
	// Someone who stopped it does not want it to start again by itself.
	let stopped = calm.matches;

	const load = (): void => {
		const name = `${video.dataset['film'] ?? ''}-${byDay() ? 'light' : 'dark'}`;
		video.poster = `${name}.jpg`;
		if (near) video.src = `${name}.webm`;
	};
	const run = (): void => {
		// Refused, for example to save the battery: the button is there.
		if (near && !stopped) video.play().catch(() => undefined);
	};
	const from = (seconds: number): void => {
		video.currentTime = seconds;
		stopped = false;
		run();
		// On a small screen the buttons are below the phone: one is taken back to look.
		if (phone.getBoundingClientRect().bottom < innerHeight * 0.6) glide('.phone');
	};
	const draw = (): void => {
		pause.ariaPressed = String(video.paused);
		const now = steps.findLast((step) => video.currentTime >= start(step) - 0.05) ?? steps[0];
		for (const step of steps) {
			step.ariaCurrent = String(step === now);
			const next = steps[steps.indexOf(step) + 1];
			const end = next ? start(next) : video.duration;
			const done = (video.currentTime - start(step)) / (end - start(step));
			step.style.setProperty('--done', String(Math.max(0, Math.min(1, done || 0))));
		}
	};

	load();
	draw();
	new IntersectionObserver(
		([entry]) => {
			if (!entry) return;
			if (!entry.isIntersecting) {
				video.pause();
				return;
			}
			const first = !near;
			near = true;
			if (first) load();
			else if (!stopped) video.currentTime = 0;
			run();
		},
		{ rootMargin: '-35% 0px' }
	).observe(part('.film'));
	for (const type of ['look', 'language'])
		addEventListener(type, () => {
			const at = video.currentTime;
			load();
			video.currentTime = at;
			run();
		});
	for (const type of ['timeupdate', 'play', 'pause', 'seeked']) video.addEventListener(type, draw);
	for (const step of steps)
		step.addEventListener('click', () => {
			from(start(step));
		});
	part('#film-again').addEventListener('click', () => {
		from(0);
		if (!calm.matches)
			document.querySelector('#film-again svg')?.animate([{ rotate: '0deg' }, { rotate: '-360deg' }], {
				duration: 700,
				easing: 'cubic-bezier(0.3, 1.3, 0.5, 1)'
			});
	});
	pause.addEventListener('click', () => {
		stopped = !video.paused;
		if (stopped) video.pause();
		else run();
	});
}
