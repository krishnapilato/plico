<h1><img src="docs/logo.svg" width="28" alt="" align="top"> Plico</h1>

Every page you photograph, on one table, and one tidy PDF out of it. An Android app with no account, no cloud and no
internet permission.

[![Release](https://img.shields.io/github/v/release/krishnapilato/plico?label=Release&logo=github&style=flat-square&labelColor=1a1b20&color=2b4678&logoColor=adc6ff)](https://github.com/krishnapilato/plico/releases/latest)
[![Checks](https://img.shields.io/github/actions/workflow/status/krishnapilato/plico/android.yml?branch=main&label=Checks&logo=githubactions&style=flat-square&labelColor=1a1b20&logoColor=adc6ff)](https://github.com/krishnapilato/plico/actions)
![Android](https://img.shields.io/badge/Android-16%2B-2b4678?style=flat-square&labelColor=1a1b20&logo=android&logoColor=adc6ff)

<p>
  <img src="docs/screenshots/table.webp" width="190" alt="The table, with photographs and documents together">
  <img src="docs/screenshots/gather.webp" width="190" alt="Picking sheets in order">
  <img src="docs/screenshots/crop.webp" width="190" alt="Cropping a page">
  <img src="docs/screenshots/paper.webp" width="190" alt="A page made clean and white">
</p>
<p>
  <img src="docs/screenshots/draw.webp" width="190" alt="Pen, highlighter and arrows">
  <img src="docs/screenshots/document.webp" width="190" alt="The pages of a document">
  <img src="docs/screenshots/storage.webp" width="190" alt="Free up space">
  <img src="docs/screenshots/settings.webp" width="190" alt="Settings">
</p>

**[Try it on the web](https://krishnapilato.github.io/plico/)** ·
**[Download the demo](https://github.com/krishnapilato/plico/releases/latest/download/Plico-demo.apk)**, with
sample sheets already on the table · **[Download the app](https://github.com/krishnapilato/plico/releases/latest)**.
Android 16 or later, 64-bit.

## Why it exists

The idea is Stefano Pilato's. He photographs pages: documents, books, papers from archives. Two things kept
going wrong.

- **The pages got lost.** They ended up in the gallery between holidays and screenshots, and turning ten of them into
  one PDF, in the right order, meant going back and forth between apps.
- **The scanner apps asked too much.** An account, a cloud, a subscription or ads, in exchange for documents that are
  often the most private things on a phone.

Plico answers both with one idea: **a table**. Loose photographs and finished documents lie together, you pick sheets in
order with one finger, and the PDF is written only when you hand it over. Nothing leaves the phone unless you share it.

Designed on paper and built by [Khova Krishna Pilato](https://www.linkedin.com/in/khovakrishnapilato/): product,
design, Android, the web page and the release pipeline. Every choice that could have gone the other way is in
[DECISIONS.md](DECISIONS.md).

## What you can hold it to

- **Originals are never written over.** Cropped, turned or brightened, the file you shot is still there.
- **No internet permission.** No account, no cloud, nothing measured. The privacy page in the app proves it, by
  asking Android to go online and showing the refusal.
- **One permission: the camera.** To lock the exposure and keep the flash off.
- **What you hide does not leave.** A redacted name is removed from every copy you share or save; the original keeps
  it.

## What it costs

**To run: nothing.** There is no server, so there is no bill, no database to secure and no account to leak. The web
page is static on GitHub Pages; builds, checks, signing and releases run on GitHub Actions; every release is
attested, so anyone can check where a file was built.

**To the people who use it: nothing**, and no data. That is the condition the product was built around, and it
rules out the usual ways to pay for an app: ads, a subscription, or selling what is learned about its users.

**What was left out, and what it would have cost:**

| Left out | Why | What it costs the user |
| --- | --- | --- |
| Cloud and sync | A server, accounts and someone else's copy of private pages | Moving to a new phone is a share or a save, by hand |
| Text recognition | 11 MB of native code per architecture (ML Kit), no Greek; or 14–25 MB of language files (Tesseract) | PDFs hold pictures of text, not text |
| iPhone | A second app to build and keep, for a team of one | Android only |
| Phones older than Android 16 | The strictest settings of the manifest exist only from 16 | Older phones cannot install it |

## How it works

- **One table.** Photographs and documents lie in one paged grid; a document wears a band with its name.
- **A document is a list.** Gathering sheets writes rows, not files: instant, and nothing is copied.
- **An edit is a recipe.** Crop, light and marks are kept beside the original and drawn by one GPU program, on screen
  and in every copy that leaves.
- **A PDF is written when it is handed over**, one page at a time, so a long one never sits in memory:

```mermaid
flowchart LR
    A["A list of photographs"] --> X{"Does the page change pixels?"}
    X -- "no" --> J["JPEG bytes copied as they are"]
    X -- "yes" --> R["Redrawn once, one page at a time"]
    J --> PDF["Streamed PDF"]
    R --> PDF
```

## Measured

Before 1.0, a stress test sent 20 photographs of 50 megapixels through the same code as the app: previews, four pages
cropped, lightened and cleaned, then one PDF of all twenty. It ran on an **emulator** (Android 17, 4 GB of RAM, the GPU
of a desktop), not yet on a phone, and was removed from the demo once it had done its job.

| | |
| --- | --- |
| Photographs | 20 × 50 MP, 454 MB |
| PDF | 20 pages, 423 MB, in 21 s |
| A page copied as it is | 66–96 ms |
| A page redrawn at full size, because it was edited | 2.1 s (9 s before it was drawn in one GPU pass) |
| Peak memory of the app | 350 MB of 3.9 GB (before: 419–621 MB) |
| Scrolling the table | 6 % late frames, 17 ms at the median (Android's own Settings: 3 %, 17 ms) |
| Errors, OutOfMemoryError | none |

## Held in place

Any compiler warning, any lint warning, anything unused, any file out of format and any budget fails the build:

| Budget | Limit |
| --- | --- |
| Release APK, with the sample sheets | 9 MB |
| Lines the tests go through | 76% of the app, 45% of each part; camera and editor are tried on a phone |
| Permissions | the camera |
| Components open to other apps | the launcher, and the profile installer guarded by `DUMP` |
| PDF of 30 photographs of 8 MB | 4 s |
| Preview cache | 96 MB on disk, 20% of the heap in memory |
| Space always left free | 128 MB |

```sh
./gradlew :app:assembleDebug       # to develop
./gradlew :app:assemblePreview     # release code, installed next to the real app
./gradlew :app:assembleDemo        # the same, with sample sheets on the table
./gradlew check spotlessCheck      # rules, tests, coverage, pictures of the screens, lint, budgets, format
./gradlew :app:connectedDebugAndroidTest   # the same journeys on a phone, and PDFs read back by Android
```

| Where | What |
| --- | --- |
| `app/` | The app |
| `benchmark/` | Macrobenchmarks and the baseline profile |
| `site/` | The web page, with its own [README](site/README.md) |

## License

Proprietary: all rights reserved. The code is here to be read, not reused; see [LICENSE](LICENSE). Third-party
libraries and fonts keep their own licences.
