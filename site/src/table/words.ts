/** What the table says while one uses it, in the language of the page: only that one is sent. */
import type en from '../i18n/en.json';
import { fill } from '../i18n/fill.ts';
import { part } from './dom.ts';

type Live = (typeof en)['live'];
type Key<K> = K extends `${infer Name}_one` | `${infer Name}_other` ? Name : K;

let words: Readonly<Record<string, string | undefined>>;
let plural: Intl.PluralRules;

/** Again, when the page takes another language. */
export function readWords(): void {
	words = JSON.parse(part('#words').textContent) as typeof words;
	plural = new Intl.PluralRules(document.documentElement.lang);
}
readWords();

/** With a `count`, the form the language wants for that number. */
export function t(key: Key<keyof Live>, values: Readonly<Record<string, string | number>> = {}): string {
	const count = values['count'];
	const form = typeof count === 'number' ? words[`${key}_${plural.select(count)}`] : undefined;
	return fill(form ?? words[`${key}_other`] ?? words[key] ?? key, values);
}

export const number = (value: number, digits: number): string =>
	value.toLocaleString(document.documentElement.lang, { minimumFractionDigits: digits, maximumFractionDigits: digits });
