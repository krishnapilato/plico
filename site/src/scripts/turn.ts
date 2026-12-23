/** One picture of the page gives way to the next. Where the browser cannot, or one asked for calm, it simply changes. */
const root = document.documentElement;
let latest: ViewTransition | undefined;

export function turn(kind: 'look' | 'language', act: () => void): Promise<void> | undefined {
	if (!('startViewTransition' in document) || matchMedia('(prefers-reduced-motion: reduce)').matches) {
		act();
		return undefined;
	}
	// The stylesheet moves other things for each kind.
	root.dataset['turn'] = kind;
	const mine = document.startViewTransition(act);
	latest = mine;
	void mine.finished.finally(() => {
		if (latest === mine) delete root.dataset['turn'];
	});
	return mine.ready;
}
