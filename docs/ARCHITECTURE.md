# OS Player — Architecture notes

## Current implementation slice
`MainActivity` currently wires:
- Android Storage Access Framework document pickers for video and subtitle files
- Media3 ExoPlayer lifecycle and PlayerView rendering
- Direct HTTP(S) media URI playback
- External subtitle configuration attached to a MediaItem
- Cinematic OS Player home UI in Jetpack Compose

## Planned module boundaries
- `playback`: player abstraction, media sources, playback state and error mapping
- `library`: indexed local media, metadata, history and resume position
- `subtitles`: import, format validation, search adapters, track selection and synchronization
- `translation`: provider interface, batching, retries, glossary and fidelity checks
- `speech`: speech-to-text jobs and subtitle export
- `data`: Room database, preferences and repositories
- `network`: authorized remote media and subtitle service adapters

## Current constraints
- The online input accepts direct HTTP(S) media URLs, not arbitrary video-site pages.
- Supported streaming formats depend on Media3 source inference, server MIME/headers, codecs and device support.
- Local subtitle selection is external-track attachment; subtitle discovery, offset control and translation UI are not implemented yet.
- The current home screen has received a visual redesign; responsive layout, accessibility and playback behavior still require physical-device QA.

## Security
Do not put translation-provider secrets in the Android package. Any paid or private provider must be called through a controlled backend. Do not attempt to bypass DRM or access controls.
