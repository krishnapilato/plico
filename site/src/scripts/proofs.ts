/** The arrows of the proofs. The row itself already scrolls with a finger, a wheel or the keyboard. */
const row = document.querySelector<HTMLElement>('.proofs');
const earlier = document.querySelector<HTMLButtonElement>('#earlier');
const later = document.querySelector<HTMLButtonElement>('#later');

if (row && earlier && later) {
	const draw = (): void => {
		earlier.disabled = row.scrollLeft < 8;
		later.disabled = row.scrollLeft > row.scrollWidth - row.clientWidth - 8;
	};
	const go = (by: number): void => {
		const step = (row.firstElementChild?.getBoundingClientRect().width ?? row.clientWidth) + 16;
		const calm = matchMedia('(prefers-reduced-motion: reduce)').matches;
		row.scrollBy({ left: by * step, behavior: calm ? 'instant' : 'smooth' });
	};
	earlier.addEventListener('click', () => {
		go(-1);
	});
	later.addEventListener('click', () => {
		go(1);
	});
	row.addEventListener('scroll', draw, { passive: true });
	addEventListener('resize', draw);
	draw();
}
