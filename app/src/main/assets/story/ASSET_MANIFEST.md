# Honey's Gambit story audio asset manifest

Place licensed audio files in `app/src/main/res/raw/`. Android resource filenames must be lowercase, use underscores, and omit extensions in code.

## Music stems / chapter segments

The player looks for these AAC-LC files:

- `story_music_ch01.m4a` — intimate piano, sighting motif
- `story_music_ch02.m4a` — sparse piano, unresolved motif
- `story_music_ch03.m4a` — piano with first quiet strings
- `story_music_ch04.m4a` — sustained piano, held-breath arrangement
- `story_music_ch05.m4a` — near-silence, queen-sacrifice climax
- `story_music_ch06.m4a` — warm string resolution, motif returns
- `story_music_ch07.m4a` — full romantic theme, celesta and sustained final piano

These must be edits of ONE continuous composition. Supply matching 650ms musical overlaps at each chapter boundary. Tempo 60–70 BPM; D major or F major.

## Ambient loops

- `story_ambience_ch01.m4a` — rain on stone, distant soft thunder, eaves and wet leaves
- `story_ambience_ch02.m4a` — tapering rain, wind and page turns
- `story_ambience_ch03.m4a` — rain on window, warm hostel room tone, distant friends
- `story_ambience_ch04.m4a` — nearly silent room with one slow clock tick
- `story_ambience_ch05.m4a` — near-silence / very low room tone
- `story_ambience_ch06.m4a` — quiet room tone and final wooden piece settle
- `story_ambience_ch07.m4a` — restrained warm room tone

Make each loop seamless; test loop boundaries with headphones.

## One-shot effects

- `story_sfx_queen_slide.m4a`
- `story_sfx_queen_capture_chime.m4a` — honey-drop motif, Chapter 5 only
- `story_sfx_gentle_exhale.m4a`
- `story_sfx_honey_drop.m4a` — title-card motif, Chapter 7 only
- Optional additional effects: `story_sfx_page_turn.m4a`, `story_sfx_wood_click.m4a`, `story_sfx_clock_stop.m4a`, `story_sfx_final_piece.m4a`

The two honey-drop cues are intentionally separate from ordinary UI sounds. Do not reuse them in other chapters.

## Encoding and rights

- Music: AAC-LC, 96–128 kbps, 44.1 or 48 kHz.
- Ambience: AAC-LC, about 64 kbps; mono where stereo adds no meaningful spatial information.
- One-shots: AAC-LC, trimmed tightly with clean fades.
- Keep source masters outside the APK; include only compressed delivery files.
- Obtain written rights covering commercial Android distribution, in-app synchronization, editing, looping, crossfading, and future updates. Keep the licence/commission agreement in the project records.

## Current integration status

The ExoPlayer controller, separate music and ambience buses, volume/mute preferences, caption ducking, lifecycle pause/resume, next-track preloading and 600ms exit fade are implemented. **The audio files listed above have not yet been supplied or commissioned**, so the player deliberately handles missing resources without crashing and will remain silent until the licensed files are added.
