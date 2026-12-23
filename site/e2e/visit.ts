import { expect, test as base, type Page } from '@playwright/test';

/** Anything the browser complains about fails the test, and so does any request that leaves the site. */
export const test = base.extend<{ quiet: string[] }>({
	quiet: [
		async ({ page, baseURL }, use): Promise<void> => {
			const complaints: string[] = [];
			const complain = (text: string): void => {
				complaints.push(text);
			};
			page.on('console', (message) => {
				complain(`${message.type()}: ${message.text()}`);
			});
			page.on('pageerror', ({ message }) => {
				complain(message);
			});
			page.on('requestfailed', (request) => {
				if (!request.url().startsWith('blob:')) complain(`failed: ${request.url()}`);
			});
			page.on('request', (request) => {
				const url = request.url();
				if (!url.startsWith(new URL(baseURL ?? '').origin) && !url.startsWith('blob:')) complain(`outside: ${url}`);
			});
			await use(complaints);
			// Without a graphics card the driver reports its own slowness: the page cannot help it.
			expect(complaints.filter((text) => !/GL Driver Message|software WebGL/.test(text))).toEqual([]);
		},
		{ auto: true }
	]
});

export async function sit(page: Page): Promise<void> {
	await page.goto('./');
	await expect(page.locator('html')).toHaveClass(/ready/);
}

export async function go(page: Page, id: string): Promise<void> {
	// A page still gliding goes where it was going.
	await expect(page.locator('html')).not.toHaveClass(/lenis-scrolling/);
	await page.evaluate((name) => {
		document.getElementById(name)?.scrollIntoView({ behavior: 'instant' });
	}, id);
	await expect(page.locator('html')).toHaveAttribute('data-scene', id);
}
