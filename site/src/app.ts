/** The app this page is about. */

const HOME = 'https://krishnapilato.github.io/plico/';
export const demo = 'https://github.com/krishnapilato/plico/releases/latest/download/Plico-demo.apk';

/** What search engines read. Only what is true and written on the page: no ratings, no reviews. */
export const about = (description: string, url: string, language: string): object => ({
	'@context': 'https://schema.org',
	'@type': 'MobileApplication',
	name: 'Plico',
	description,
	inLanguage: language,
	url,
	image: `${HOME}plico-card.jpg`,
	operatingSystem: 'Android 16 or later',
	applicationCategory: 'ProductivityApplication',
	downloadUrl: 'https://github.com/krishnapilato/plico/releases/latest',
	permissions: 'Camera',
	offers: { '@type': 'Offer', price: 0, priceCurrency: 'EUR' },
	author: {
		'@type': 'Person',
		name: 'Khova Krishna Pilato',
		url: 'https://www.linkedin.com/in/khovakrishnapilato/'
	}
});
