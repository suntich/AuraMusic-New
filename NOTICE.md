# M3 — Auto Mix implementation notes

The Orchard [Smart Crossfade](https://github.com/SFG5453/Orchard/wiki/Smart-Crossfade) and [Orchard Mobile](https://github.com/SFG5453/Orchard/wiki/Orchard-Mobile) pages were consulted for architecture (ahead-of-time evidence, confidence tiers, bounded overlap, fallback), not as code or model sources.

No new third-party dependency, binary, model weights, or source was incorporated in M3. The renderer uses Android platform MediaCodec and the project's existing stereo AutoMixAudioProcessor. Signalsmith Stretch and Rubber Band are **not** included. Existing optional user-provided/downloaded models are not required for timing, rendering, or fallback. This note is not a license audit of pre-existing dependencies.

## Player materials and lyric interoperability

- Optical sampling: Kyant [AndroidLiquidGlass / Backdrop](https://github.com/Kyant0/AndroidLiquidGlass), Apache-2.0. High-level controls in AuraMusic use Compose gestures.
- TTML interoperability and design reference: [AMLL](https://github.com/amll-dev/applemusic-like-lyrics), AGPL-3.0-only. The Android player uses its native XML adapter and native Compose renderer, not a bundled copy of the web packages.
