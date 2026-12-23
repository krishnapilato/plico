/** One smooth scroll for the whole page, on the clock of GSAP. With reduced motion Lenis stands aside by itself. */
import gsap from 'gsap';
import { ScrollTrigger } from 'gsap/ScrollTrigger';
import Lenis from 'lenis';
import 'lenis/dist/lenis.css';

gsap.registerPlugin(ScrollTrigger);

const lenis = new Lenis({ lerp: 0.11 });
lenis.on('scroll', () => {
	ScrollTrigger.update();
});
gsap.ticker.add((seconds) => {
	lenis.raf(seconds * 1000);
});
gsap.ticker.lagSmoothing(0);

/** Measured from where the page really is: Lenis counts from where it believes it is, and a touch may have moved it. */
export function glide(to: string): void {
	const target = document.querySelector(to);
	if (target) lenis.scrollTo(target.getBoundingClientRect().top + scrollY);
}

document.addEventListener('click', (event) => {
	const link = event.target instanceof Element ? event.target.closest<HTMLAnchorElement>('a[href^="#"]') : null;
	const target = link && document.querySelector<HTMLElement>(link.hash);
	if (!target) return;
	event.preventDefault();
	history.replaceState(null, '', link.hash);
	// The keyboard goes on from there, as after any link of a page.
	target.tabIndex = -1;
	target.focus({ preventScroll: true });
	glide(link.hash);
});
