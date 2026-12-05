# MusicPlay

A standalone ViaProxy plugin for playing Note Block Studio (.nbs) songs through vanilla Minecraft note-block sounds. No client mod or resource pack is required for vanilla instruments.

## Requirements

- Java 17+
- ViaProxy 3.x (built against ViaProxy 3.4.14)

## Build

```bash
./gradlew build
```

The plugin JAR is produced in `build/libs/`. Copy it to ViaProxy's `plugins/` directory.

## Songs

Place `.nbs` files in the plugin data folder's `songs/` directory. The reader currently supports classic NBS v0 and OpenNBS v1-v6 file headers and note streams. Custom NBS instruments require a resource pack and are intentionally not played in this vanilla-only mode.

## Status

This is the initial project foundation. NBS parsing is implemented; player targeting, sound packet transport, command registration, playback controls, and integration tests are the next implementation stage.
