/** Puts the values in their places: "Step {at} of 4". */
export const fill = (text: string, values: Readonly<Record<string, string | number>>): string =>
	text.replace(/\{(\w+)\}/g, (_, name: string) => String(values[name] ?? ''));
