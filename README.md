# MusicPlay

A standalone ViaProxy plugin for playing Note Block Studio (.nbs) songs through vanilla Minecraft note-block sounds. No client mod or resource pack is required for vanilla instruments.

## Requirements

- Java 17 or newer
- Gradle 8.10.2+ when building with JDK 17
- Gradle 9.1.0+ when building with JDK 25
- NekoGateChat plugin with its embedded CommandsAPI
- ViaProxy 3.5.0 or newer (compiled against ViaProxy 3.5.0)

The build uses the JDK that runs Gradle and compiles with `--release 17`. You do not need to install a separate JDK 17 toolchain when building with JDK 25; the resulting plugin remains compatible with Java 17+ runtimes.

## Build

Build the NekoGate plugin first. MusicPlay compiles against the NekoGate plugin JAR; the CommandsAPI classes are provided by NekoGate at runtime and are not bundled into MusicPlay.

```bash
# In the Minecraft-Tunnel-Local checkout
gradle -p viaproxy-plugin clean build --no-daemon

# In the MusicPlay checkout
gradle clean build -PnekogatePluginJar=../Minecraft-Tunnel-Local/viaproxy-plugin/build/libs/nekogate-viaproxy-plugin.jar
```

If the repositories are not sibling directories, pass the absolute path to the NekoGate plugin JAR with `-PnekogatePluginJar=...`.

The MusicPlay plugin JAR is produced in `build/libs/`. Copy both `nekogate-viaproxy-plugin.jar` and the MusicPlay JAR to ViaProxy's `plugins/` directory. MusicPlay declares `NekoGateChat` as a plugin dependency, so ViaProxy loads NekoGate first. Do not copy a separate CommandsAPI JAR.

## Songs

Place `.nbs` files in `plugins/MusicPlay/songs/`. The plugin creates this directory automatically and loads NBS files on startup. Use `/music reload` to rescan it.

The parser supports classic NBS v0 and OpenNBS v1-v6 headers and note streams. Vanilla instrument IDs map to the corresponding `minecraft:block.note_block.*` sound events. Custom NBS instruments require a resource pack and are outside the vanilla-only playback scope.

## Available console commands

- `/music help`
- `/music list`
- `/music reload`
- `/music info <song>`

## In-game commands

- `/music play <song>`
- `/music random`
- `/music pause`
- `/music resume`
- `/music stop`
- `/music status`
- `/music list`

## Current implementation

- ViaProxy plugin entry point and lifecycle
- NBS v0-v6 parser for vanilla note events
- Vanilla note-block instrument, pitch, and velocity mapping
- ViaVersion 1.21.11-based clientbound sound packet transport with automatic translation to the connected client protocol
- Logged-in ViaProxy player session tracking with disconnect cleanup
- Shared command registration for `/music` through the CommandsAPI embedded in NekoGateChat, including Brigadier command-tree integration and dynamic song-name completion
- Version-translated system chat feedback
- Per-player play, random, pause, resume, stop, status, and list command execution
- Song library with startup loading, reload, listing, and metadata inspection
- Asynchronous drift-corrected playback clock with pause/resume/stop states
- JUnit tests and GitHub Actions build workflow

**Still needs verification:** live end-to-end testing against real ViaProxy backend/client version combinations and automated packet-level integration tests. Command registration, Brigadier tree synchronization, and dynamic song-name completion are provided by NekoGateChat's embedded CommandsAPI; playback remains experimental until verified in a running proxy.

## Command API integration

MusicPlay registers its `/music` command through `CommandAPI.get()` supplied by NekoGateChat. Its plugin descriptor declares `NekoGateChat` as a dependency, ensuring that the host plugin initializes the embedded CommandsAPI before MusicPlay is enabled.

The CommandsAPI is no longer a separately installed ViaProxy plugin. Do not build, copy, or declare a dependency on `ViaProxy-CommandAPI`.
