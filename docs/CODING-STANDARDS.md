# Standards for this initial release

- Native Android Java 8 source compatibility, SDK 26–35; no runtime network dependency or unnecessary permission. Use Android's media session, audio focus and foreground playback lifecycle. Do not autonomously restart except for a user-scheduled alarm.
- Keep audio catalog/licensing auditable; only included audio with verified provenance is playable: licensed nature/noise recordings or independently composed offline music. Never present an absent audio asset as a valid layer. No unsupported medical claims, proprietary visual assets, branding or copyrighted music.
- Keep UI and playback responsibilities separate. UI must remain responsive and be safe on rotation, service disconnection or process restart. No unrequested global volume changes.
- Use monotonic time for durations, local civil time for daypart and wake alarm; all audio level changes smooth and bounded, no clipping. Validate externally supplied arguments, handle missing assets and audio interruption visibly.
- Test behavior at public boundaries with deterministic clocks first. For Android system behaviors distinguish source-level checks, host logic tests, emulator checks and manually observed physical tests. Do not label unrun tests as passed.
- Reproducible standalone build; no keys, private files, caches, generated APKs or machine-specific paths committed. The source bundle contains complete code, docs and the licensed audio assets.
