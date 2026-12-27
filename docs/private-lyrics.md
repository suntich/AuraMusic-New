# Public distribution lyric renderer

The current distribution route is the self-contained AuraMusic renderer in
`core/lyrics-ttml` and `app/src/standardLyrics`. `refs/amll-android` is kept as a
read-only reference checkout and no source from it is linked or vendored.

Behavioral and numerical references are recorded in `docs/np-spec.md` and
`docs/credits.md`. The public build stays on the existing API 24 minimum and
does not expose a private renderer build switch.
