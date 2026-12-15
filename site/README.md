# The Plico page

The product in four steps one can try: photograph, put in order, adjust, hand over one PDF. English, or Italian under
`/it/`; dark, no menu and no footer: a banner steps aside while you read on and comes back when you turn back. Published at
<https://krishnapilato.github.io/plico/>.

## Run

    npm ci
    npm run dev        # http://localhost:4321
    npm run ci         # types, lint, format, unused code, build, size budgets, browser tests

On GitHub Pages the site lives in a folder: `SITE_BASE=/plico npm run build`.

## What is real, and what is drawn

| Real                                                                     | Drawn                                            |
| ------------------------------------------------------------------------ | ------------------------------------------------ |
| The PDF: the JPEG bytes are copied in, a rotation is only an instruction | The sheets, by a program (`scripts/sheets.html`) |
| The folder: PDF, originals, index.csv, SHA-256 checksums                 | The camera scene: your camera is never used      |
| The order, the recipe of each page, the time shown                       |                                                  |

## Where things are

| File                   | Does one thing                                                           |
| ---------------------- | ------------------------------------------------------------------------ |
| `src/i18n/*.json`      | Every word, one file for each language; a missing one stops `npm run ci` |
| `src/Guide.astro`      | The page, scene by scene, for every language                             |
| `src/styles/app.css`   | Material 3 dark scheme from the app's seed (#4C8DFF), Roboto Flex        |
| `src/table/scenes.ts`  | Where the sheets go when you scroll                                      |
| `src/table/hands.ts`   | Fingers and mouse on the sheets                                          |
| `src/table/sheet.ts`   | A sheet of paper: bending, springs, its shadow                           |
| `src/table/shadow.ts`  | Shadows that soften with height, as under a real lamp                    |
| `src/table/stage.ts`   | The table, the lamp, the band; draws only while something moves          |
| `src/table/deliver.ts` | Writes the PDF and the folder, while the band closes                     |
| `src/table/sound.ts`   | Paper sounds, computed                                                   |
| `src/table/banner.ts`  | The banner that steps aside                                              |
| `src/scripts/mail.ts`  | The address, put together only when a person reaches the link            |

Reduced motion, keyboard and screen readers are supported; without WebGL the words stand on their own. The content
security policy refuses everything that does not come from this site.
