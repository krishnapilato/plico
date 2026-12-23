/** Dark is the first look, always. Another one is kept only for who asks for it, and only in their browser. */
import { turn } from './turn.ts';

const root = document.documentElement;
export const byDay = (): boolean => root.dataset['look'] === 'light';

function change(): void {
	const day = !byDay();
	root.dataset['look'] = day ? 'light' : 'dark';
	document.querySelector('meta[name=theme-color]')?.setAttribute('content', day ? '#f3f3fa' : '#111318');
	try {
		if (day) localStorage.setItem('look', 'light');
		else localStorage.removeItem('look');
	} catch {
		// Not allowed to remember: it lasts until the page is left.
	}
	dispatchEvent(new Event('look'));
}

/** The new look spreads from the button, as it does in the app. */
export function look(): void {
	const button = document.querySelector<HTMLButtonElement>('#look');
	button?.addEventListener('click', () => {
		const { left, top, width, height } = button.getBoundingClientRect();
		const [x, y] = [left + width / 2, top + height / 2];
		const far = Math.hypot(Math.max(x, innerWidth - x), Math.max(y, innerHeight - y));
		void turn('look', change)?.then(
			() => {
				root.animate(
					{ clipPath: [`circle(0 at ${x}px ${y}px)`, `circle(${far}px at ${x}px ${y}px)`] },
					{ duration: 900, easing: 'cubic-bezier(0.4, 0, 0.1, 1)', pseudoElement: '::view-transition-new(root)' }
				);
			},
			// Pressed again before it was over: the next one has taken its place.
			() => undefined
		);
	});
}
