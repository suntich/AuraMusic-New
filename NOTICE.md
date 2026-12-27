# M3 — Auto Mix implementation notes

The Orchard [Smart Crossfade](https://github.com/SFG5453/Orchard/wiki/Smart-Crossfade) and [Orchard Mobile](https://github.com/SFG5453/Orchard/wiki/Orchard-Mobile) pages were consulted for architecture (ahead-of-time evidence, confidence tiers, bounded overlap, fallback), not as code or model sources.

No new third-party dependency, binary, model weights, or source was incorporated in M3. The renderer uses Android platform MediaCodec and the project's existing stereo AutoMixAudioProcessor. Signalsmith Stretch and Rubber Band are **not** included. Existing optional user-provided/downloaded models are not required for timing, rendering, or fallback. This note is not a license audit of pre-existing dependencies.

## Player materials and lyric interoperability

- Optical sampling: Kyant [AndroidLiquidGlass / Backdrop](https://github.com/Kyant0/AndroidLiquidGlass), Apache-2.0. High-level controls in AuraMusic use Compose gestures.
- TTML interoperability and design reference: [AMLL](https://github.com/amll-dev/applemusic-like-lyrics), AGPL-3.0-only. AuraMusic uses independently written XML, data-model, and Compose rendering code. No AMLL source is distributed.

The personal-page action uses the unmodified LiquidButton, InteractiveHighlight and DragGestureInspector catalog files from Kyant0/AndroidLiquidGlass 2.0.2 (commit e09a0cb02de6d566c9de0070fcd3329d759ea005). Source and upstream Apache-2.0 license: core/liquidglass/src/main/java/com/kyant/backdrop/catalog/. Accessibility fallback is selected by the caller, not a fork of the effect.
The same pinned upstream catalog supplies LiquidBottomTab(s), LiquidToggle, LiquidSlider and DampedDragAnimation byte-for-byte. AndroidFrame.kt is Aura's Android-only binding for the upstream frame-clock expect declaration. App-specific content, accessibility semantics, playback scrub coordination and reduced-effects fallbacks live outside the vendored files.

AMLL and related repositories are behavior and numerical references only. This branch builds with AuraMusic's own renderer and does not bundle these upstream renderers. The public debug workflow also checks the compiled DEX for the private renderer namespace.
