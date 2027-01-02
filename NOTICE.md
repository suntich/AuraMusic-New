# M3 — Auto Mix implementation notes

The Orchard [Smart Crossfade](https://github.com/SFG5453/Orchard/wiki/Smart-Crossfade) and [Orchard Mobile](https://github.com/SFG5453/Orchard/wiki/Orchard-Mobile) pages were consulted for architecture (ahead-of-time evidence, confidence tiers, bounded overlap, fallback), not as code or model sources.

No new third-party dependency, binary, model weights, or source was incorporated in M3. The renderer uses Android platform MediaCodec and the project's existing stereo AutoMixAudioProcessor. Signalsmith Stretch and Rubber Band are **not** included. Existing optional user-provided/downloaded models are not required for timing, rendering, or fallback. This note is not a license audit of pre-existing dependencies.

## Player materials and lyric interoperability

- Optical sampling: Kyant [AndroidLiquidGlass / Backdrop](https://github.com/Kyant0/AndroidLiquidGlass), Apache-2.0. High-level controls in AuraMusic use Compose gestures.
- TTML interoperability and design reference: [AMLL](https://github.com/amll-dev/applemusic-like-lyrics), AGPL-3.0-only. The Android player uses its native XML adapter and native Compose renderer, not a bundled copy of the web packages.

The personal-page action uses the unmodified LiquidButton, InteractiveHighlight and DragGestureInspector catalog files from Kyant0/AndroidLiquidGlass 2.0.2 (commit e09a0cb02de6d566c9de0070fcd3329d759ea005). Source and upstream Apache-2.0 license: core/liquidglass/src/main/java/com/kyant/backdrop/catalog/. Accessibility fallback is selected by the caller, not a fork of the effect.
The same pinned upstream catalog supplies LiquidBottomTab(s), LiquidToggle, LiquidSlider and DampedDragAnimation byte-for-byte. AndroidFrame.kt is Aura's Android-only binding for the upstream frame-clock expect declaration. App-specific content, accessibility semantics, playback scrub coordination and reduced-effects fallbacks live outside the vendored files.

Private Route A builds only: YAQMC/amll-android, revision 1a3e2c413af96001b0e2c01684e60437ba1438c2, is treated as AGPL-3.0-only per its LICENSE-NOTICE.md. Retain the complete external checkout and attribution; this repository does not redistribute its sources. Ordinary builds do not link the private renderer. Do not publish or share the private binary without a separate licensing review.

Optional on-device model downloads (not bundled): Bilingual translation weights from mozilla/firefox-translations-models (revision e7957fc) and the bundled browsermt/bergamot-translator 0.4.9 runtime use MPL-2.0. The WebView adapter modifies translator-worker.js to load the glue script in a local document; license copies accompany the runtime. UVR-MDX-NET-Voc_FT is distributed in k2-fsa/sherpa-onnx's source-separation-models release; inference uses ONNX Runtime and JTransforms (BSD-2-Clause). Model downloads are initiated by the user.
