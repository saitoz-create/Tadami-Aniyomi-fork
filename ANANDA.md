# Ananda notes (updated 1 January 2027)

## Vision
One Android app for watching and reading, built from Tadami (Apache-2.0).
Inspirations: Mihon (library, history), Nuvio (video discovery; do not copy its code), LNReader (novels).
Functionality first, custom design later. Long-term project. No DRM or paywall bypassing.

## Working rules
- Owner is a beginner using only a phone: short steps, explain new terms, a few related changes per patch are fine (patches: `ananda-stepN.patch`).
- Flow: fresh ZIP -> one patch file `ananda-<name>.patch` -> upload -> run "Ananda apply patch" -> run "Ananda test build" -> install over the test app.
- Check the patch applies. Say what was not built or tested.

## Done (confirmed on phone)
- Builds through GitHub Actions with a fixed test key
- Four tabs: Library, History, Browse, Settings (Home hidden, code kept)
- Updates button in Library; Ananda name and logo
- Watch / Read tabs, Manga / Novels under Read
- Read "All" view (step 5)
- Tabs no longer vanish when libraries are empty

## Next
1. Check step 10 on phone: filter icon in All (filter and sort), add to series in All.
2. Next (agreed order): Stremio first test (one add-on, direct video links), full Stremio, History, duplicate warning, Library extras, Browse, Settings.
3. Before Stremio: Movie/Series type with a separate Anime mark; identify titles by IMDb-style ID; one built-in source holding many add-ons.

## Category sets
Watch (anime), Shared (All, Manga, Novels), Manga only, Novels only. A shared category is a same-named pair in both databases, listed in preference `ananda_shared_categories`. Edit shared ones only from All (renaming in Tadami's Settings screens unshares them).

## Later plan
- Library: search across Watch and Read; last 5 opened per tab (library titles, one per title, tap resumes, long press details, follows All/Manga/Novels); Mihon-style duplicate dialog (Replace, Add anyway, Cancel)
- History: one list grouped by date; tap resumes, long press details; add to Library with category choice; remove entry; search and filter; one entry per title
- Browse: search with type filter; separate rows for trending movies, TV, anime, manga, novels; results grouped by type; keep Sources, Feed, Extensions, Migration
- Settings: Appearance (Extras: Achievements, Treasury), Library, Video Player, Reading, Downloads, Tracking, Browse & Discovery, Data & Backup, Security, Advanced, About; monochrome Lucide icons in rounded squares
- Much later: movies, TV and web series, Stremio addons, Nuvio plugins, recommendations

## Undecided
Fifth Universal Search tab, Windows support, distribution.
