/** Every word of the site, one file for each language. What is missing in one of them stops the build. */
import en from './en.json';
import it from './it.json';

export const LANGUAGES = { en: 'English', it: 'Italiano' } as const;
export type Language = keyof typeof LANGUAGES;
type Words = typeof en;

const words: Record<Language, Words> = { en, it };

export const languageOf = (locale: string | undefined): Language => (locale === 'it' ? 'it' : 'en');
export const wordsIn = (language: Language): Words => words[language];
