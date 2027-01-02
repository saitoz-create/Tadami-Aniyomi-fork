# Ananda project notes (updated 2 January 2027)

## Vision
One Android app for watching (movies, TV, anime) and reading (manga, novels), built from the owner's fork
`Tadami-Aniyomi-fork` of Tadami (Apache-2.0).
Inspirations: Mihon (library, history), Nuvio (video discovery; do NOT copy its code), LNReader (novels).
Stremio add-on support is core: without it the video side is of little use. Watch should work like Nuvio,
combining streams from installed add-ons. Functionality first, custom design later. No DRM or paywall bypassing.

## Working rules
- Owner is a beginner using only a phone (MIUI 12.5.7, 1080x2340). Short step-by-step instructions, explain new terms.
- Save usage: short replies, inspect only the files needed.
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

## Step 10: delivered, NOT yet built or tested
`ananda-step10.patch`: filter icon in All opens Filter (Downloaded, Unread, Started, Completed; tap = show,
again = hide, again = off) and Sort (A-Z, Date added, Last read, Unread count, Total chapters; tap again to reverse).
Removes the old sort buttons. Adds "add to series" for manga-only or novels-only selections.
All's settings are separate from Manga and Novels.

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

## Agreed order from here
1. Test step 10, fix anything broken.
2. Plan, then build: Stremio first test.
3. Full Stremio: add-on management (many add-ons, each on/off and configurable), stream choice, subtitles, torrents.
4. History.
5. Duplicate warning (Replace / Add anyway / Cancel). Tadami already has duplicate checks; reuse them.
6. Library extras.
7. Browse search with grouped results, then trending and discovery.
8. Settings reorganisation.

## Stremio architecture (proposed and accepted; confirm details before coding)
- One built-in Stremio source inside Tadami's anime source system, holding a LIST of add-ons.
- Reuse Tadami's player (mpv), torrent server, anime library and history.
- Each title is Movie or Series, with a separate Anime mark.
- Identify titles by a standard ID (e.g. IMDb), not by the add-on, so removing an add-on keeps library and history.
- Metadata: start with Cinemeta, keep a copy in the library, provider replaceable; anime may need a Kitsu add-on.
- Protocol: add-on = manifest.json plus HTTP JSON for catalog, meta, stream, subtitles. No WebView.
- Direct video links first; torrents later, and tell the user peers can see their IP address.
- The first test must be a base for the final design, not throwaway code.
- OPEN: check whether the anime database can store the type labels or needs a migration.
- First test is done when: install one add-on by link, open a movie and an episode, save to Library, play a direct video.

## Later plan details
- Library extras: search across Watch and Read; last 5 opened per tab (library titles, one per title,
  tap resumes, long press details, follows All/Manga/Novels). Reuse History's records.
- History: one list grouped by date, newest first; tap resumes, long press details; remove entry;
  add to Library with category choice; search and filter; one entry per title.
- Browse: search with type filter; rows for trending movies, TV, anime, manga, novels; results grouped by type;
  keep Sources, Feed, Extensions, Migration.
- Settings: Appearance (Extras: Achievements, Treasury), Library, Video Player, Reading, Downloads, Tracking,
  Browse & Discovery, Data & Backup, Security, Advanced, About; monochrome Lucide icons in rounded squares.
- Much later: Nuvio plugins, recommendations, custom design.

## Undecided
Fifth Universal Search tab, Windows support, distribution.
