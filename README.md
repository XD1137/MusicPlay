# MusicPlay

A standalone ViaProxy plugin for playing Note Block Studio (.nbs) songs through vanilla Minecraft note-block sounds. No client mod or resource pack is required for vanilla instruments.

## Requirements

- Java 17+
- Gradle 8.10.2+
- ViaProxy 3.x (compiled against ViaProxy 3.4.14)

## Build

```bash
gradle build
```

The plugin JAR is produced in `build/libs/`. Copy it to ViaProxy's `plugins/` directory.

## Songs

Place `.nbs` files in `plugins/MusicPlay/songs/`. The plugin creates this directory automatically and loads NBS files on startup. Use `/music reload` to rescan it.

The parser supports classic NBS v0 and OpenNBS v1-v6 headers and note streams. Vanilla instrument IDs map to the corresponding `minecraft:block.note_block.*` sound events. Custom NBS instruments require a resource pack and are outside the vanilla-only playback scope.

## Available console commands

- `/music help`
- `/music list`
- `/music reload`
- `/music info <song>`

## Current implementation

- ViaProxy plugin entry point and lifecycle
- NBS v0-v6 parser for vanilla note events
- Vanilla note-block instrument, pitch, and velocity mapping
- ViaVersion 1.21.11-based clientbound sound packet transport with automatic translation to the connected client protocol
- Logged-in ViaProxy player session tracking with disconnect cleanup
- Song library with startup loading, reload, listing, and metadata inspection
- Asynchronous drift-corrected playback clock with pause/resume/stop states
- JUnit tests and GitHub Actions build workflow

**Not implemented yet:** connecting the sound transport to managed player playback sessions, player chat command routing, and the public `/music play|pause|resume|stop|random|status` commands. The packet transport exists as an isolated playback sink, but end-to-end in-game playback is not ready until session and command integration is complete.
