# Decisions

The choices that could have gone the other way, each with what it costs. Product first: what a person holding the phone
notices. Then engineering: what keeps those promises true.

## Product

**Free, and no server.** Nothing to pay and nothing collected, which rules out ads, subscriptions and accounts. The
price is paid in features: no sync, no sharing between devices but by hand. Running it costs nothing either: the page is
static on GitHub Pages and the releases are built, signed and attested on GitHub Actions.

**One table.** Photographs and documents lie in one paged grid. A document wears a band with its name, so it is told
apart at a glance; chips show one kind alone.

**Originals are never written over.** Every change is a recipe on the row, applied when drawing and when exporting. Rotation alone never recompresses: the PDF page carries it.

**Redaction removes pixels from copies, not from the original.** The black box is drawn into the new file, which carries no
metadata. The original stays on the phone, because originals are never written over; the editor says so.

**Two seconds, or the real time.** Making a document only writes a list, so its pages open like a hand of cards, close and get
their band in two seconds. That comes before the list is written, so that cancelling leaves nothing behind. Making the PDF, to share,
save or print it, follows the real work: each page lands on a pile, felt as a light tick, and is counted below it, "Page 4 of 7".
Only then do the words speak of a PDF. Any job shown stays for at least two seconds, by request: a flash only makes one wonder what
it was. A longer one never waits. Photographs that are ready to share within a second show nothing: the sheet that opens is the
answer.

**Sealed.** No network permission, an empty trust store, cleartext off, no backup to the cloud, intents must match a declared
filter, memory tagging on, one exported activity. `checkBudgets` reads the merged manifest and fails if a library changes
any of it. What can still leave: what the user shares, saves or prints through the system.

**The privacy page is a proof.** At a touch it really calls the web page of Plico and shows Android's refusal as it comes. A test asks
the same on a real system, and the build fails if the permission ever appears in the manifest.

**Links open in a tab of the browser, not in a web view.** A web view runs inside the app and needs the internet permission. A
custom tab looks as much a part of it, and it is the browser that goes online.

**One button, two gestures.** A tap on the camera is the camera; held, photographs and PDF files already on the phone come out
of it. The search and the filters stay still while the table scrolls. The camera grows out of its button
and goes back into it: with the cross, the gesture of Android, or pulled down, when it follows the finger.

**Icons are Material Symbols Rounded**, as Google publishes them. Drawn for Plico, solid and round, are only the three
that bring pages in (camera, photographs, PDF) and its mark: a book
page, a magazine page and a notebook sheet on white, drawn by `site/scripts/icon.py`. **Colours** are Google's own hues,
drawn a little towards the blue of Plico and taken at the tones of the dark scheme (`Tones.kt`).

**Dark first, light by choice.** The app starts dark on every phone, whatever the phone does; the settings offer dark, light or
like the phone. The camera stays dark by day, as nothing may shine around a picture. The choice also reaches the background
Android shows at the start (`setSplashScreenTheme`), so a light app does not open on a dark flash.

**The web page shows the real app.** The films on its phone, and the one in the README, are recordings of the demo; the code on the
privacy page is read from the files of the app when the page is built, and the build stops if a proof is no longer there. Nothing
comes from other sites. Lenis and GSAP carry the scroll; with reduced motion the page stands still and says the same.

**No text recognition.** Left out for good, because of its weight: ML Kit adds an 11 MB native library per architecture and does not
list Greek; Tesseract needs 14 to 25 MB of language files.

**English first, Italian by choice.** The app starts in English on every phone; the choice is kept by Android, which shows it in its own
settings too. Texts live only in `values/` and `values-it/`, on the page in `site/src/i18n/`. The activity takes a new language without
starting again, so the old page can dissolve into the new one.

**Licenses are the end credits.** The names roll as after a film and each one opens its whole license, kept in the app.

**No opening.** The splash Android insists on is the bare background of the app: no icon, no name, nothing to wait for. The first frame is held until the table has its rows and pictures, so that it appears whole, and never longer than a second.

**Phones only.** The release APK carries arm64 libraries: the app is for 64-bit phones and tablets.

**Android 16 and up.** Built for Android 17 (compiled against 37.2, targets 37), installable from Android 16, as the web page
promises: the strictest settings of the manifest, such as `intentMatchingFlags`, exist only from 16. Lint's `NewApi` check
keeps newer calls out. Shown running on Android 16 and 17.

## Engineering

**A document is a list.** Gathering photographs writes rows, not files. A file belongs to every row that points to it and
is deleted with the last one. The price: every deletion counts references, in one transaction.

**The editor.** Google publishes the engines, not an editor: strokes are androidx.ink, pixels are AGSL, controls are Material. Only
the stroke, brush and rendering parts of ink are used; its authoring part brings Fragment and Espresso along. The recipe is
one text per row and marks are a file named after their content, so a grid reads neither drawings nor pixels it does not
show. Screen, previews and exports run the same GPU program, a strip at a time, bounded by the memory that is free.

**A PDF opens as pages, on request.** Its pages become pictures in a new document that can be edited and reordered; the
PDF itself stays as it came. Kept sealed by default, because its text can be selected and pictures lose that.

**Own PDF writer.** Two hundred lines that stream JPEG bytes as they are. A library would decode, hold pages in memory,
or both. HEIC, PNG, WebP, CMYK, mirrored and recoloured pages are redrawn at up to 8192 px, JPEG quality 98.
Where the memory holds two at full size, the next page is drawn while the one before it is drawn and written.

**State.** Four owners: Room for what exists, the saved state handle for what was typed and chosen, snapshot state for what
is picked, DataStore for preferences. Selection is outside the list so that picking one tile reads no row. Long jobs run
one at a time in the scope of the app; messages and deliveries are state that is consumed, not events that can be lost.

**No dependency injection framework.** The graph is one class of twelve lines.

**Room 3 on the framework SQLite.** No bundled engine, so no native code of ours and a smaller APK. Version 5 reads the
database of the Flutter app (version 4) and turns it into one table; folder names stay on the items, where search finds
them.

**Coil without network, plus our own previews.** Coil decodes and caches in memory. Previews are made by us because its disk
cache does not keep resized local files.

**Nothing that comes in is trusted.** Files arrive only as `content:` addresses, are copied within a limit, are told apart by
their bytes and not by their name, and are opened once before they are kept. Every photograph is decoded through one
function, which refuses before decoding what would not fit in memory. What the app writes for itself is written aside and
renamed, so it is whole or it is not there.

**One net under everything.** Every job of a screen runs in a scope with the same handler: a full phone, a file that can not
be read or a lack of memory becomes a line on the screen. What is nobody's fault but ours still crashes, to be found.

**The same journeys on the computer and on a phone.** `src/sharedTest` drives the real app, database and files, under
Robolectric at every change and on an emulator before a release. What needs the decoder or the GPU of Android is tried only
there. Coverage has a floor for the whole app and one for each part, so that no part is left out.

**detekt in alpha.** The stable version does not read the Kotlin this is written in. It only checks: nothing of it ships.

**Free space is measured, not reserved by the system.** `getAllocatableBytes` already holds back a margin: with ours on top
the app refused to work on a phone with 350 MB free.

**Lint exceptions.** Three checks about newer dependencies are off, because an old commit must keep building. Two Compose rules
are off in `lint.xml`: view models are forwarded only inside a screen, so each part reads its own state as low as it can;
lists come from flows and are compared by identity. Two compiler warnings are off because only Room's generated code
has them.

**Not there yet.** A generated baseline profile.
