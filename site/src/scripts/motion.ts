/** What moves with the scroll. One window, one table: the words cross it sideways, the page goes down. */
import gsap from 'gsap';
import { ScrollTrigger } from 'gsap/ScrollTrigger';

const all = (selector: string, within: ParentNode = document): HTMLElement[] => [
	...within.querySelectorAll<HTMLElement>(selector)
];

/** Beside the table: words come from one side, line after line, and leave on the other. */
function cross(): void {
	for (const [i, section] of all('main > section:not(.promises, .table)').entries()) {
		const words = section.querySelector<HTMLElement>('.words');
		if (!words) continue;
		const side = i % 2 === 0 ? -1 : 1;
		gsap.from([...words.children], {
			x: side * 90,
			opacity: 0,
			stagger: 0.08,
			ease: 'power2.out',
			scrollTrigger: { trigger: section, start: 'top 75%', end: 'top 12%', scrub: 0.5 }
		});
	}
	for (const section of all('main > section:not(.promises, .open)'))
		gsap.fromTo(
			section.querySelector('.words'),
			{ x: 0, opacity: 1 },
			{
				x: -120,
				opacity: 0,
				ease: 'power1.in',
				immediateRender: false,
				scrollTrigger: { trigger: section, start: 'bottom 95%', end: 'bottom 45%', scrub: 0.4 }
			}
		);
}

/** The phone is carried in, turns to face who looks, and is carried off. */
function carryPhone(far: number): void {
	const phone = '.phone-body';
	const section = '.film';
	gsap.fromTo(
		phone,
		{ xPercent: far, yPercent: 24, rotation: 14, rotationY: -46, rotationX: 14, transformPerspective: 1400 },
		{
			xPercent: 0,
			yPercent: 0,
			rotation: 0,
			rotationY: 0,
			rotationX: 0,
			ease: 'power2.out',
			scrollTrigger: { trigger: section, start: 'top 85%', end: 'top 5%', scrub: 0.6 }
		}
	);
	gsap.fromTo(
		phone,
		{ yPercent: 0, rotation: 0, rotationX: 0 },
		{
			yPercent: -28,
			rotation: -7,
			rotationX: 22,
			ease: 'power1.in',
			immediateRender: false,
			scrollTrigger: { trigger: section, start: 'bottom 95%', end: 'bottom 15%', scrub: 0.6 }
		}
	);
}

/** Down becomes sideways: the promises pass one by one, and lean with the speed. */
function promises(): void {
	const track = document.querySelector<HTMLElement>('.promises .facts');
	if (!track) return;
	const lean = gsap.quickTo(track.children, 'rotation', { duration: 0.5, ease: 'power3' });
	gsap.to(track, {
		x: () => -Math.max(0, track.scrollWidth - innerWidth),
		ease: 'none',
		scrollTrigger: {
			trigger: '.promises',
			start: 'top top',
			end: 'bottom bottom',
			scrub: 0.6,
			invalidateOnRefresh: true,
			onUpdate: (self) => {
				lean(gsap.utils.clamp(-5, 5, self.getVelocity() / -500));
			},
			onScrubComplete: () => {
				lean(0);
			}
		}
	});
}

export function move(): void {
	const media = gsap.matchMedia();
	media.add('(prefers-reduced-motion: no-preference)', () => {
		document.documentElement.classList.add('moving');
		promises();
		return () => {
			document.documentElement.classList.remove('moving');
		};
	});
	media.add('(prefers-reduced-motion: no-preference) and (width >= 860px)', () => {
		cross();
		carryPhone(120);
	});
	media.add('(prefers-reduced-motion: no-preference) and (width < 860px)', () => {
		carryPhone(40);
	});
	// The list and the result make the page longer or shorter.
	let again: ReturnType<typeof setTimeout> | undefined;
	new ResizeObserver(() => {
		clearTimeout(again);
		again = setTimeout(() => {
			ScrollTrigger.refresh();
		}, 200);
	}).observe(document.body);
}
