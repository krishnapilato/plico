/** The proofs of the privacy page are the files of the app, read when the page is built: they cannot say otherwise. */
import { readFileSync } from 'node:fs';

const MANIFEST = 'app/src/main/AndroidManifest.xml';
const FILES = 'app/src/main/kotlin/com/khovakrishnapilato/pixelpaper/data/files/FileStore.kt';

interface Proof {
	file: string;
	code: readonly Word[];
}

interface Word {
	/** The class that colours it; none for what is only punctuation or a name. */
	kind: string | undefined;
	text: string;
}

/** Enough for the few lines shown here, XML and Kotlin: comments, strings, tags and attributes, words of the language. */
const WORDS =
	/(?<note><!--[\s\S]*?-->|\/\/.*)|(?<string>"[^"]*")|(?<tag><\/?[\w.-]+|\/?>)|(?<key>\b(?:val|private|fun|it)\b|[\w:]+(?==))/g;

const KINDS = ['note', 'string', 'tag', 'key'];

function colour(code: string): Word[] {
	const words: Word[] = [];
	let from = 0;
	for (const match of code.matchAll(WORDS)) {
		if (match.index > from) words.push({ kind: undefined, text: code.slice(from, match.index) });
		const kind = KINDS.find((name) => match.groups?.[name]);
		words.push({ kind, text: match[0] });
		from = match.index + match[0].length;
	}
	return [...words, { kind: undefined, text: code.slice(from) }];
}

/** The lines from the one that holds `from` to the next one that holds `to`, without their common margin. */
function proof(file: string, from: string, to: string): Proof {
	const lines = readFileSync(`../${file}`, 'utf8').split(/\r?\n/);
	const first = lines.findIndex((line) => line.includes(from));
	const last = lines.findIndex((line, i) => i >= first && line.includes(to));
	// Better no page than a page with a proof that is no longer there.
	if (first < 0 || last < 0) throw new Error(`No longer in ${file}: ${from}`);
	const taken = lines.slice(first, last + 1);
	const margin = Math.min(...taken.filter((line) => line.trim() !== '').map((line) => line.search(/\S/)));
	return { file, code: colour(taken.map((line) => line.slice(margin)).join('\n')) };
}

/** In the order of the words. */
export const proofs: readonly Proof[] = [
	proof(MANIFEST, 'No library may bring the network in', 'ACCESS_NETWORK_STATE'),
	proof(MANIFEST, 'The only permission', 'android.permission.CAMERA'),
	proof('app/build.gradle.kts', '(asked - permissions.get())', '(open - exported.get())'),
	proof('app/src/main/res/xml/data_extraction_rules.xml', '<cloud-backup>', '</cloud-backup>'),
	proof(
		'app/src/main/res/xml/network_security_config.xml',
		'There is no network permission',
		'</network-security-config>'
	),
	proof(FILES, 'val originals', 'val drafts')
];
