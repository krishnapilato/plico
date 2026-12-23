import { expect } from '@playwright/test';
import { go, sit, test } from './visit.ts';

test('another language takes its place where one is, and nothing is lost', async ({ page }) => {
	await sit(page);
	await go(page, 'list');
	await page.getByRole('button', { name: 'Move Shopping list later' }).click();
	await go(page, 'camera');
	await page.locator('#shutter').click();
	await page.evaluate(() => {
		document.body.dataset['same'] = 'yes';
	});
	for (const [name, lang, title, first] of [
		['Italiano', 'it', 'Fotografa una pagina dopo l’altra.', 'Appunti di fisica'],
		['English', 'en', 'Photograph page after page.', 'Physics notes']
	] as const) {
		await page.getByRole('link', { name }).click();
		await expect(page.locator('html')).toHaveAttribute('lang', lang);
		await expect(page.locator('#camera h2')).toHaveText(title);
		await expect(page.locator('#order li').first()).toContainText(first);
		await expect(page.locator('html')).not.toHaveAttribute('data-turn');
	}
	await expect(page.locator('html')).toHaveAttribute('data-scene', 'camera');
	await expect(page.locator('#folio')).toHaveText('2');
	await expect(page.locator('body')).toHaveAttribute('data-same', 'yes');
	expect(new URL(page.url()).pathname).not.toContain('/it/');
});

test('the languages and the look are within reach on every scene', async ({ page }) => {
	await sit(page);
	for (const id of ['camera', 'list', 'page', 'deliver', 'film', 'promises', 'open']) {
		await go(page, id);
		await page.locator('#look').click({ trial: true });
		await page.getByRole('link', { name: 'Italiano' }).click({ trial: true });
	}
	// The end of the page is the last scene alone.
	await page.evaluate(() => {
		scrollTo({ top: document.body.scrollHeight, behavior: 'instant' });
	});
	await expect(page.locator('.facts')).not.toBeInViewport();
});

test('the sheets stay when a frame comes with no time gone by', async ({ page }) => {
	// The clock runs ahead of the frames, as it may on a busy computer.
	await page.addInitScript(() => {
		const now = performance.now.bind(performance);
		performance.now = (): number => now() + 40;
	});
	await sit(page);
	await go(page, 'list');
	const canvas = page.locator('.stage');
	// Without a graphics card the paper takes longer to come to rest.
	let before = await canvas.screenshot();
	await expect(async () => {
		const last = before;
		await page.waitForTimeout(1000);
		before = await canvas.screenshot();
		expect(before.equals(last)).toBe(true);
	}).toPass();
	await page.evaluate(() => dispatchEvent(new Event('resize')));
	await page.waitForTimeout(700);
	await expect(async () => {
		expect((await canvas.screenshot()).equals(before)).toBe(true);
	}).toPass({ timeout: 15_000 });
});

test('pages never go through one another while the PDF is written', async ({ page }) => {
	await sit(page);
	await go(page, 'deliver');
	await expect(page.locator('#live')).toHaveText('5 sheets gathered.');
	await page.locator('#write').click();
	// The first page is yellow and lies on top: in its middle nothing else may ever show.
	const seen = await page.evaluate(async () => {
		const canvas = document.querySelector<HTMLCanvasElement>('.stage');
		const free = document.querySelector('.free')?.getBoundingClientRect();
		const spot = document.createElement('canvas');
		spot.width = spot.height = 1;
		const ctx = spot.getContext('2d', { willReadFrequently: true });
		if (!canvas || !free || !ctx) throw new Error('Missing table');
		const scale = canvas.width / canvas.clientWidth;
		const [x, y] = [(free.left + free.width / 2) * scale, (free.top + free.height * 0.68) * scale];
		const others: string[] = [];
		let drawn = 0;
		const until = performance.now() + 2600;
		while (performance.now() < until) {
			await new Promise(requestAnimationFrame);
			ctx.drawImage(canvas, x, y, 24, 24, 0, 0, 1, 1);
			const [r = 0, g = 0, b = 0] = ctx.getImageData(0, 0, 1, 1).data;
			// Between two drawings the canvas is empty.
			if (r + g + b === 0) continue;
			drawn++;
			if (r - b < 50) others.push([r, g, b].join());
		}
		return { others, enough: drawn > 3 };
	});
	expect(seen).toEqual({ others: [], enough: true });
});
