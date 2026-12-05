# MusicPlay

A standalone ViaProxy plugin for playing Note Block Studio (.nbs) songs through vanilla Minecraft note-block sounds. No client mod or resource pack is required for vanilla instruments.

## Requirements

- Java 17+
- Gradle 8.10.2+
- ViaProxy 3.x (compiled against ViaProxy 3.4.14)

## Build

Run from the project root:

```bash
gradle build
```

The plugin JAR is produced in `build/libs/`. Copy it to ViaProxy's `plugins/` directory.

## Songs

Place `.nbs` files in the plugin data folder's `songs/` directory. The reader supports classic NBS v0 and OpenNBS v1-v6 headers and note streams. Custom NBS instruments require a resource pack and are intentionally outside the vanilla-only playback scope.

## Current implementation

- ViaProxy plugin entry point and data directory setup
- NBS v0-v6 parser for vanilla note events
- Asynchronous drift-corrected playback clock with pause, resume, and stop states
- Java 17 CI build and parser unit tests

Player command registration, per-player targeting, and ViaProxy sound-packet transport are not wired yet. The playback core currently exposes a `NoteSink` interface so packet delivery can be implemented and tested separately.
