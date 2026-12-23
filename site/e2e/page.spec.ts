import AxeBuilder from '@axe-core/playwright';
import { expect } from '@playwright/test';
import { go, sit, test } from './visit.ts';

test('the whole visit', async ({ page }) => {
	await sit(page);
	await page.locator('#start').click();
	// The steps lead to one another, to the end.
	for (const id of ['camera', 'list', 'page', 'deliver']) {
		await expect(page.locator('html')).toHaveAttribute('data-scene', id);
		if (id !== 'deliver') await page.locator(`#${id} .next`).click();
	}
	await expect(page.locator('#live')).toHaveText('5 sheets gathered.');
	// The words pass quickly: every one of them is kept, not only those a slow look would find.
	const words = await page.locator('#result').evaluateHandle((element) => {
		const seen: string[] = [];
		new MutationObserver(() => seen.push(element.textContent)).observe(element, { childList: true });
		return seen;
	});
	await page.locator('#write').click();
	await expect(page.locator('#result')).toContainText('5 photos are in it exactly as you took them.');
	expect((await words.jsonValue()).some((text) => /^Page \d of 5$/.test(text))).toBe(true);
	for (const [button, name] of [
		['#save-pdf', 'plico.pdf'],
		['#save-zip', 'plico.zip']
	] as const) {
		const download = page.waitForEvent('download');
		await page.locator(button).click();
		expect((await download).suggestedFilename()).toBe(name);
	}
});

test('order, recipe and shots', async ({ page }) => {
	await sit(page);
	await go(page, 'list');
	await page.getByRole('button', { name: 'Move Shopping list later' }).click();
	await expect(page.locator('#order li').first()).toContainText('Physics notes');
	await go(page, 'page');
	await page.locator('#rotate').click();
	await expect(page.locator('#recipe')).toHaveText('Rotated 90°. Your photo goes in at full quality.');
	await page.locator('#light').fill('20');
	await expect(page.locator('#recipe')).toContainText('The PDF gets a new copy');
	await page.locator('#original').click();
	await expect(page.locator('#original')).toHaveAttribute('aria-pressed', 'true');
	await go(page, 'camera');
	await page.locator('#shutter').click();
	await expect(page.locator('#folio')).toHaveText('2');
});

test('the guide speaks Italian to whoever asks', async ({ page }) => {
	await sit(page);
	await expect(page.locator('html')).toHaveAttribute('lang', 'en');
	await page.getByRole('link', { name: 'Italiano' }).click();
	await expect(page.locator('html')).toHaveAttribute('lang', 'it');
	await expect(page.locator('html')).toHaveClass(/ready/);
	await expect(page.locator('link[hreflang]')).toHaveCount(3);
	await go(page, 'page');
	await page.locator('#light').fill('20');
	await expect(page.locator('#recipe')).toHaveText('Luce 20. Nel PDF va una nuova copia; la tua foto resta.');
	await go(page, 'deliver');
	await page.locator('#write').click();
	await expect(page.locator('#result')).toContainText('4 foto sono dentro proprio come le hai scattate.');
	await expect(page.locator('#result')).toContainText('1 è stata ridisegnata');
	await page.getByRole('link', { name: 'English' }).click();
	await expect(page.locator('html')).toHaveAttribute('lang', 'en');
});

test('a page follows the finger sideways and the next one comes', async ({ page }) => {
	await sit(page);
	await go(page, 'page');
	await expect(page.locator('#page-name')).toHaveText('Shopping list, page 1 of 5');
	const area = await page.locator('.free').boundingBox();
	if (!area) throw new Error('Missing table');
	await page.waitForTimeout(1500);
	const [x, y] = [area.x + area.width / 2, area.y + area.height / 2];
	const swipe = async (by: number): Promise<void> => {
		await page.mouse.move(x, y);
		await page.mouse.down();
		await page.mouse.move(x + by, y, { steps: 5 });
		await page.mouse.up();
	};
	await swipe(-20);
	await expect(page.locator('#page-name')).toContainText('page 1 of 5');
	await swipe(-120);
	await expect(page.locator('#page-name')).toHaveText('Physics notes, page 2 of 5');
});

test('without WebGL the words stand on their own', async ({ page, quiet }) => {
	await page.addInitScript(() => {
		Object.defineProperty(HTMLCanvasElement.prototype, 'getContext', { value: () => null });
	});
	await page.goto('./');
	await expect(page.locator('html')).toHaveClass(/flat/);
	await expect(page.locator('.flat-only')).toBeVisible();
	// Three.js says so in the console, and rightly.
	expect(quiet.splice(0).every((text) => text.includes('WebGL'))).toBe(true);
	await expect(page.locator('#write')).toBeHidden();
	await expect(page.getByRole('heading', { name: 'Hand over one PDF.', exact: true })).toBeVisible();
});

test('search engines read what is true', async ({ page, request }) => {
	await page.goto('./');
	const app = JSON.parse((await page.locator('script[type="application/ld+json"]').textContent()) ?? '') as object;
	expect(app).toMatchObject({ '@type': 'MobileApplication', name: 'Plico' });
	const description = (await page.locator('meta[name=description]').getAttribute('content')) ?? '';
	expect(description.length).toBeLessThanOrEqual(160);
	expect((await page.title()).length).toBeLessThanOrEqual(60);
	const canonical = await page.locator('link[rel=canonical]').getAttribute('href');
	if (process.env.SITE_BASE)
		expect(await (await request.get('./sitemap.xml')).text()).toContain(`<loc>${canonical}</loc>`);
	for (const icon of await page.locator('link[rel*=icon]').all())
		expect((await request.get((await icon.getAttribute('href')) ?? '')).ok()).toBe(true);
});

test('dragging reorders only inside the invisible boundary', async ({ page }) => {
	await page.emulateMedia({ reducedMotion: 'reduce' });
	await sit(page);
	await go(page, 'list');
	const boundary = page.locator('.free');
	await expect(boundary).toBeHidden();
	const firstBadge = page.locator('.badges span.on').first();
	await expect(firstBadge).toBeVisible();
	const first = await firstBadge.boundingBox();
	const area = await boundary.boundingBox();
	// Now: a number under the page one carries is not seen.
	const last = await page.locator('.badges span.on').last().boundingBox();
	if (!first || !area || !last) throw new Error('Missing drag area or page');
	const order = await page.locator('#order li').allTextContents();
	await page.mouse.move(first.x, first.y + first.height);
	await page.mouse.down();
	// It is carried from where the finger took it: it does not jump to have its middle there.
	await page.mouse.move(first.x - 12, first.y + first.height + 4);
	await expect(page.locator('#order li.carrying')).toHaveCount(1);
	const lifted = await firstBadge.boundingBox();
	expect(Math.abs((lifted?.x ?? 0) - first.x)).toBeLessThan(40);
	await page.mouse.move(area.x + area.width + 10, area.y + area.height / 2);
	expect(await page.locator('#order li').allTextContents()).toEqual(order);
	await page.mouse.move(last.x, last.y + last.height);
	await page.mouse.up();
	await expect(page.locator('#order li').last()).toContainText('Shopping list');
	await go(page, 'page');
	await expect(boundary).toBeHidden();
});

test('resetting edits', async ({ page }) => {
	await page.emulateMedia({ reducedMotion: 'reduce' });
	await sit(page);
	await go(page, 'page');
	await expect(page.locator('html')).toHaveAttribute('data-scene', 'page');
	await page.locator('#light').fill('20');
	await page.locator('#rotate').click();
	await page.locator('#reset-edits').click();
	await expect(page.locator('#light')).toHaveValue('0');
	await expect(page.locator('#reset-edits')).toBeDisabled();
	await expect(page.locator('#recipe')).toContainText('No changes');
});

test('the camera keeps what the viewfinder sees', async ({ page }) => {
	await sit(page);
	await go(page, 'camera');
	for (let shot = 1; shot <= 5; shot++) {
		await page.locator('#shutter').click();
		await expect(page.locator('#folio')).toHaveText(String(shot + 1));
	}
	// The oldest go under the pile.
	const photos = page.locator('.shots canvas');
	await expect(photos).toHaveCount(4);
	const shades = await photos.last().evaluate((photo: HTMLCanvasElement) => {
		const data = photo.getContext('2d')?.getImageData(0, 0, photo.width, photo.height).data ?? [];
		return new Set(data).size;
	});
	expect(shades).toBeGreaterThan(20);
});

test('the film starts when one gets there, stops, and starts again', async ({ page }) => {
	await sit(page);
	const video = page.locator('.screen video');
	const at = (): Promise<number> => video.evaluate((film: HTMLVideoElement) => film.currentTime);
	const still = (): Promise<boolean> => video.evaluate((film: HTMLVideoElement) => film.paused);
	// Nothing is downloaded for who never gets there.
	expect(await video.getAttribute('src')).toBeNull();
	await go(page, 'film');
	await expect(video).toHaveAttribute('src', /en-dark\.webm$/);
	await expect.poll(at).toBeGreaterThan(0.3);
	await page.getByRole('button', { name: 'Try to go online' }).click();
	await expect.poll(at).toBeGreaterThan(20);
	await page.locator('#film-again').click();
	await expect.poll(at).toBeLessThan(5);
	await page.locator('#film-pause').click();
	expect(await still()).toBe(true);
	await page.locator('#film-pause').click();
	await expect.poll(still).toBe(false);
	await go(page, 'table');
	await expect.poll(still).toBe(true);
});

test('dark first, light for who asks, on every page', async ({ page }) => {
	await page.emulateMedia({ colorScheme: 'light' });
	await sit(page);
	const back = (): Promise<string> => page.evaluate(() => getComputedStyle(document.body).backgroundColor);
	expect(await back()).toBe('rgb(12, 15, 21)');
	await page.getByRole('button', { name: 'Light look' }).click();
	await expect.poll(back).toBe('rgb(230, 232, 240)');
	await page.goto('./it/privacy/');
	expect(await back()).toBe('rgb(230, 232, 240)');
	await expect(page.locator('.shot .by-light')).toBeVisible();
	await expect(page.locator('.shot .by-dark')).toBeHidden();
	await page.locator('#look').click();
	await expect.poll(back).toBe('rgb(12, 15, 21)');
	expect(await page.evaluate(() => localStorage.length)).toBe(0);
});

test('the promises pass sideways', async ({ page }) => {
	await sit(page);
	await go(page, 'promises');
	const last = page.getByText('Nothing is locked in.');
	await expect(last).not.toBeInViewport();
	await page.evaluate(() => {
		const section = document.querySelector('.promises');
		scrollBy({ top: (section?.getBoundingClientRect().bottom ?? 0) - innerHeight - 4, behavior: 'instant' });
	});
	await expect(last).toBeInViewport({ ratio: 1 });
});

test('the proofs of the privacy page come from the app', async ({ page }) => {
	await page.goto('./privacy/');
	await expect(page.locator('.proofs figure')).toHaveCount(7);
	await expect(page.locator('.proofs pre').first()).toContainText('android.permission.INTERNET');
	await expect(page.locator('#earlier')).toBeDisabled();
	await page.locator('#later').click();
	await expect(page.locator('#earlier')).toBeEnabled();
});

test('the banner steps aside while reading on and comes back', async ({ page }) => {
	await sit(page);
	const bar = page.locator('.banner');
	// No address in the page for bots to find; a person reaching the link gets one.
	expect(await page.content()).not.toMatch(/[\w.]+@[\w.]+\.[a-z]{2,}/i);
	const scroll = (by: number): Promise<void> =>
		page.evaluate((y) => {
			scrollBy({ top: y, behavior: 'instant' });
		}, by);
	await expect(bar).not.toHaveClass(/away/);
	await scroll(900);
	await expect(bar).toHaveClass(/away/);
	await scroll(-200);
	await expect(bar).not.toHaveClass(/away/);
	await scroll(600);
	await expect(bar).toHaveClass(/away/);
	await page.evaluate(() => {
		scrollTo({ top: document.documentElement.scrollHeight, behavior: 'instant' });
	});
	await expect(bar).not.toHaveClass(/away/);
	const mail = bar.getByRole('link', { name: 'Write to me' });
	await mail.focus();
	await expect(mail).toHaveAttribute('href', /^mailto:\S+@\S+\.\S+$/);
});

for (const [path, look] of ['./', './privacy/', './it/', './it/privacy/', './404.html'].flatMap((at) => [
	[at, 'dark'] as const,
	[at, 'light'] as const
]))
	test(`${path} is accessible in the ${look} look, fits the window and refuses what is foreign`, async ({ page }) => {
		await page.emulateMedia({ reducedMotion: 'reduce' });
		await page.addInitScript((chosen) => {
			if (chosen === 'light') localStorage.setItem('look', chosen);
		}, look);
		await page.goto(path);
		const policy = await page.locator('meta[http-equiv=Content-Security-Policy]').getAttribute('content');
		expect(policy).toContain("default-src 'none'");
		expect(policy).not.toMatch(/unsafe|https?:|\*|data:|blob:/);
		expect(await page.evaluate(() => document.documentElement.scrollWidth - innerWidth)).toBeLessThanOrEqual(0);
		const { violations } = await new AxeBuilder({ page }).analyze();
		expect(violations.map(({ id, nodes }) => [id, nodes.map(({ html }) => html)])).toEqual([]);
	});
