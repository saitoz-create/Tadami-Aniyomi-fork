# Ananda project notes (updated 2 January 2027)

## Vision
One Android app for watching (movies, TV, anime) and reading (manga, novels), built from the owner's fork
`Tadami-Aniyomi-fork` of Tadami (Apache-2.0).
Inspirations: Mihon (library, history), Nuvio (video discovery; do NOT copy its code), LNReader (novels).
Stremio add-on support is core: without it the video side is of little use. Watch should work like Nuvio,
combining streams from installed add-ons. Functionality first, custom design later. No DRM or paywall bypassing.

## Final vision (owner, 2 January 2027; may change)
Five tabs: Home, Library, History, Browse, Settings.
- Home: like Nuvio's home. Recommended movies and series (mainly from Stremio add-ons), plus rows of trending
  manga and novels from extensions. Tap opens the title page. Search button only if it fits
  Home search button searches everything.
- Library and History: as described under "Later plan details".
- Browse layout (agreed): top switch Watch / Read replaces Anime / Manga / Novel.
  Watch = one Nuvio-style search and Discover screen over all add-ons, with a filter to pick one.
  Read = Manga / Novels switch, then the usual Tadami tabs (Sources, Feed, Extensions, Migrate).
  Proposal: anime extensions appear in Watch's filter, managed by a button on that screen.
- Browse: targeted search in chosen extensions or sources, e.g. one exact manga extension.
  Enter an extension, then search. Reuse Tadami's Browse with a reskin, and bring in Nuvio-style search
  (seen in Nuvio: recent searches, results from add-ons, Discover filters by type, catalog and genre).
- Settings: adapt Tadami's many options to the new features.
- Profiles like Nuvio (own settings, sources, extensions, library). Accounts maybe much later.
- Keep achievements. Stats: watch time; for novels something fitting (words or time), not just chapters.
- Updates: no Updates tab. Pull down to refresh the library; per-title refresh on the title page;
  automatic update choice (daily, every 3 days, weekly...).
- Switches: Watch or Read off (at least one on); within Read, Manga or Novels off. With one Read type,
  show no All/Manga/Novels tabs, only that type's categories. Never delete All's categories.

## Working rules
- The assistant plans the order and keeps designs ready for the final vision, to avoid rebuilding.
- Owner is a beginner using only a phone (MIUI 12.5.7, 1080x2340). Short step-by-step instructions, explain new terms.
- Save usage: short replies, inspect only the files needed.
- Explain reasons, use small testable steps, and separate verified facts from assumptions.
- Agree a short plan first. Write code only after the owner says "go".
- Several related changes per patch are fine. Name patches `ananda-stepN.patch`.
- Check that the patch applies. Say clearly what was not built or tested (no Android build possible in chat).
- A fresh ZIP is needed in each new chat, or when files were changed by hand.

## Workflow
1. Upload a fresh ZIP of the fork (GitHub: Code > Download ZIP).
2. Claude gives one patch file.
3. Upload it to the repo (Add file > Upload files > Commit changes).
4. Actions: run "Ananda apply patch", wait for the green tick, then run "Ananda test build".
5. Download `ananda-test-apk`, extract it, install the `.apk` over the test app. Never uninstall (erases the library).
6. Back up first (Settings > Data & Backup) when a patch touches saved data.
The signing key and both workflows are already set up. The build makes an arm64-v8a APK.
If the build fails: screenshot the first lines containing `error` or starting `e:`.
"There was a problem parsing the package": delete the download and download the artifact again.

## Done and confirmed on phone
- Builds through GitHub Actions with a fixed test key
- Four tabs: Library, History, Browse, Settings (Home hidden, code kept)
- Updates button in Library; Ananda name and logo
- Watch / Read tabs; All / Manga / Novels under Read; tabs no longer vanish when empty
- Step 5: "All" view (manga and novels in one grid with type badges)
- Step 6-8: opening screen (dim Ananda picture only, then app); search and menu in All
- Step 8: long press selection in All; "Edit categories" in library and title page menus; category sets
- Adding to library asks for categories (Settings > Library > Default category = Always ask)
- Step 9: "Manga and Novels" wording; rounded category buttons in All, Manga, Novels

## Step 10: done and confirmed on phone (2 January 2027)
Filter icon in All opens Filter (Downloaded, Unread, Started, Completed; tap = show, again = hide, again = off)
and Sort (A-Z, Date added, Last read, Unread count, Total chapters; tap again to reverse).
Old sort buttons removed. "Add to series" for manga-only or novels-only selections.
All's settings are separate from Manga and Novels.

## Steps 11 and 12: Stremio first test (2 January 2027)
Built-in "Stremio add-ons" anime source (`source/anime/StremioSource.kt`) with Cinemeta included.
Add-on links are set in the source's settings. Confirmed on phone: browsing, saving to Library (kept after
restart), video playback, choosing sources in the player. Resume also confirmed. Not confirmed: link pop-up message.
Not yet: add-on subtitles, torrents, downloads, add-on manager, Movie/Series/Anime labels.

## Step 13: confirmed on phone (2 January 2027)
Remembered video source, add-on manager (add, move, remove) and add-on subtitles.

## Test build (step 13b)
`ananda-build.yml` now runs `assemblePreview -Pdisable-code-shrink`, and preview uses the `.localdev` app ID,
so it updates the old test app. Much less laggy than the debug build.

## Category sets
Watch (anime); Shared, shown as "Manga and Novels" (All, Manga, Novels); Manga only; Novels only.
A shared category is a same-named pair in both databases, listed in preference `ananda_shared_categories`.
All's category row shows only shared ones. A new category appears there once it has a title.
Rename or delete shared ones only from All (Tadami's Settings screens would unshare them).

## Main code places
- `app/src/main/java/eu/kanade/tachiyomi/ui/library/anime/`: AnimeLibraryTab.kt (the whole Library screen),
  ReadAllGrid.kt, ReadAllSelectionBar.kt, ReadAllSettings.kt, CategoryChipRow.kt
- `.../presentation/category/components/`: SharedCategories.kt, CategoryEditorDialog.kt, CategoryDialogs.kt
- `.../tachiyomi/ui/main/MainActivity.kt` (opening picture); `res/drawable/ananda_window.xml`, `res/values/themes.xml`
- Android namespace for `R` is `com.tadami.aurora`.

## Known limits in All
Novel search matches titles only. No Display options. Download only for manga-only selections.
Mixed selections cannot migrate or form a series, and can only use shared categories.

## Proposed order from here
1. Done: Stremio first test.
2. NEXT: full Stremio (step 13 done; NEXT step 14: torrents, then 15: type labels).
3. History.
4. Duplicate warning (Replace / Add anyway / Cancel), reusing Tadami's checks.
5. Library extras, section switches, pull to refresh everywhere.
6. Browse.
7. Home.
8. Settings and stats.
9. Profiles. 10. Accounts or sync (needs a server; none now).

## Already in Tadami (seen in code 2 January 2027, not all tested): reuse
Hidden Home screen with discovery (`ui/home/`); show/hide switches for anime, manga, novels (Appearance);
automatic library update intervals; reading and watching duration in stats; pull to refresh in the anime
and manga libraries (not seen in All). No user profile system found.

## Profile readiness (proposal, verify before building)
Give each profile its own copy of the databases and settings, and restart on switch. So new features
should save data only in Tadami's databases and preferences (including the add-on list).

## Stremio architecture (proposed and accepted; confirm details before coding)
- One built-in Stremio source inside Tadami's anime source system, holding a LIST of add-ons.
- Reuse Tadami's player (mpv), torrent server, anime library and history.
- Each title is Movie or Series, with a separate Anime mark.
- Identify titles by a standard ID (e.g. IMDb), not by the add-on, so removing an add-on keeps library and history.
- Metadata: start with Cinemeta, keep a copy in the library, provider replaceable; anime may need a Kitsu add-on.
- Protocol: add-on = manifest.json plus HTTP JSON for catalog, meta, stream, subtitles. No WebView.
- Direct video links first; torrents later, and tell the user peers can see their IP address.
- The first test must be a base for the final design, not throwaway code.
- Checked in code (2 January 2027): the anime table has a `memo` JSON column and `SAnime` has `memo`,
  so type labels can likely go there without a migration. Confirm that it is saved and read back.
- First test is done when: install one add-on by link, open a movie and an episode, save to Library, play a direct video.

## Later plan details
- Library: Watch/Read split is visual (storage may stay separate). "Completed" is title information, not a category.
- History is independent of Library and keeps progress for each media type.
- Library extras: search across Watch and Read; last 5 opened per tab (library titles, one per title,
  tap resumes, long press details, follows All/Manga/Novels). Reuse History's records.
- History: one list grouped by date, newest first; tap resumes, long press details; remove entry;
  add to Library with category choice; search and filter; one entry per title.
- Settings: Appearance (Extras: Achievements, Treasury), Library, Video Player, Reading, Downloads, Tracking,
  Browse & Discovery, Data & Backup, Security, Advanced, About; monochrome Lucide icons in rounded squares.
- Much later: Nuvio plugins, recommendations, custom design.

## Background
Phone-only for now (a laptop and better phone are expected later). No server. No commercial plans yet.

## Undecided
Windows support, distribution.

Mihon and Nuvio source ZIPs are for understanding the vision only. Do not copy Nuvio code (GPL-3.0).
