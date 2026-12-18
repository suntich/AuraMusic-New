# M3 — Auto Mix implementation notes

The Orchard [Smart Crossfade](https://github.com/SFG5453/Orchard/wiki/Smart-Crossfade) and [Orchard Mobile](https://github.com/SFG5453/Orchard/wiki/Orchard-Mobile) pages were consulted for architecture (ahead-of-time evidence, confidence tiers, bounded overlap, fallback), not as code or model sources.

No new third-party dependency, binary, model weights, or source was incorporated in M3. The renderer uses Android platform MediaCodec and the project's existing stereo AutoMixAudioProcessor. Signalsmith Stretch and Rubber Band are **not** included. Existing optional user-provided/downloaded models are not required for timing, rendering, or fallback. This note is not a license audit of pre-existing dependencies.
