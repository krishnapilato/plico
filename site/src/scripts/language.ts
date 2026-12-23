/**
 * The other language takes the place of this one without leaving the page: the table, the sheets and what was chosen stay
 * as they are. Both pages come from the same template, so their words stand at the same places. If they ever do not, the
 * link opens the other page, as any link does.
 */
import { turn } from './turn.ts';

const root = document.documentElement;
const SPOKEN = ['lang', 'aria-label', 'title', 'alt', 'href', 'content'];
const KEPT = ['data-film', 'data-night', 'data-day', 'data-none'];
/** What the visitor's own doing has written: whoever wrote it says it again. */
const WRITTEN = '#live, #start, #folio, #order, #page-name, #recipe, #result, output, .badges, .shots';

function attributes(mine: Element, theirs: Element): void {
	if (mine.matches('meta[name=theme-color]')) return;
	const names = mine instanceof HTMLImageElement ? [...SPOKEN, 'src'] : [...SPOKEN, ...KEPT];
	if (mine.matches('.languages a')) names.push('aria-current');
	for (const name of names) {
		const value = theirs.getAttribute(name);
		if (value === null) mine.removeAttribute(name);
		else if (value !== mine.getAttribute(name)) mine.setAttribute(name, value);
	}
}

/** Collects what has to change; false if the two pages are not built alike. */
function compare(mine: Element, theirs: Element, changes: (() => void)[]): boolean {
	if (mine.tagName !== theirs.tagName) return false;
	changes.push(() => {
		attributes(mine, theirs);
	});
	if (mine.matches(WRITTEN)) return true;
	const [here, there] = [[...mine.childNodes], [...theirs.childNodes]];
	return (
		here.length === there.length &&
		here.every((node, i) => {
			const other = there[i];
			if (node instanceof Element)
				return other?.nodeType === Node.ELEMENT_NODE && compare(node, other as Element, changes);
			if (node.nodeType !== other?.nodeType) return false;
			if (node.nodeValue !== other.nodeValue)
				changes.push(() => {
					node.nodeValue = other.nodeValue;
				});
			return true;
		})
	);
}

/** Parsed by the browser as it arrives: nothing here turns text into a page. */
const read = (address: string): Promise<Document | null> =>
	new Promise((done) => {
		const request = new XMLHttpRequest();
		request.open('GET', address);
		request.responseType = 'document';
		request.onloadend = (): void => {
			done(request.status === 200 ? request.responseXML : null);
		};
		request.send();
	});

async function speak(link: HTMLAnchorElement): Promise<void> {
	const address = link.href;
	const theirs = await read(address);
	const changes: (() => void)[] = [];
	if (!theirs || !compare(root, theirs.documentElement, changes)) {
		location.assign(address);
		return;
	}
	await turn('language', () => {
		for (const change of changes) change();
		history.replaceState(null, '', address + location.hash);
		dispatchEvent(new Event('language'));
	})?.catch(() => undefined);
}

export function language(): void {
	document.querySelector('.languages')?.addEventListener('click', (event) => {
		const link = event.target instanceof Element ? event.target.closest<HTMLAnchorElement>('a') : null;
		if (!link || !(event instanceof MouseEvent) || event.ctrlKey || event.metaKey || event.shiftKey) return;
		event.preventDefault();
		if (link.ariaCurrent !== 'true') void speak(link);
	});
}
