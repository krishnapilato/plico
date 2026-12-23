// Before anything is drawn, so that the page never shows the other look first.
try {
	if (localStorage.getItem('look') === 'light') document.documentElement.dataset.look = 'light';
} catch {
	// Not allowed to remember: dark, as always the first time.
}
