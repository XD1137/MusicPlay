# MusicPlay

A standalone ViaProxy plugin for playing Note Block Studio (.nbs) songs through vanilla Minecraft note-block sounds. No client mod or resource pack is required for vanilla instruments.

## Requirements

- Java 21 or newer (the current PlayerKernel adapter targets Java 21)
- Gradle 9.1.0+ when building with JDK 21 or JDK 25
- PlayerKernel ViaProxy adapter JAR (runtime dependency)
- ViaProxy 3.5.0 or newer (compiled against ViaProxy 3.5.0)

MusicPlay compiles with `--release 17`, but the PlayerKernel adapter it runs against targets Java 21. Use JDK 21 or newer to build both artifacts.

## Build

Build PlayerKernel's ViaProxy adapter first, then build MusicPlay. PlayerKernel now owns the command runtime and bundles the shared command API. The PlayerKernel JAR is compile-only for MusicPlay and is not bundled into it; ViaProxy loads it as a plugin dependency.

```bash
# In the PlayerKernel checkout (point at the ViaProxy runtime you build against)
gradle -PviaProxyJar=/path/to/ViaProxy.jar :viaproxy-adapter:build

# In the MusicPlay checkout
gradle clean build
```

If the repositories are not sibling directories, pass the PlayerKernel JAR explicitly:

```bash
gradle clean build -PplayerKernelJar=/path/to/PlayerKernel-viaproxy-adapter/build/libs/PlayerKernel-ViaProxy-0.1.0-SNAPSHOT.jar
```

The MusicPlay build defaults to `../PlayerKernel/viaproxy-adapter/build/libs/PlayerKernel-ViaProxy-0.1.0-SNAPSHOT.jar`, which is the adapter output when the repositories are checked out side by side.

The plugin JARs are produced in each project's `build/libs/`. Copy only `PlayerKernel-ViaProxy-0.1.0-SNAPSHOT.jar` and the MusicPlay JAR to ViaProxy's `plugins/` directory. Do not install the legacy standalone ViaProxy-CommandAPI JAR alongside them. MusicPlay declares `PlayerKernel` as a dependency in `viaproxy.yml`, so ViaProxy loads and enables PlayerKernel first.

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
- Shared PlayerKernel command registration for `/music`, including Brigadier command-tree integration and dynamic song-name completion
- Version-translated system chat feedback
- Per-player play, random, pause, resume, stop, status, and list command execution
- Song library with startup loading, reload, listing, and metadata inspection
- Asynchronous drift-corrected playback clock with pause/resume/stop states
- JUnit tests and GitHub Actions build workflow

**Still needs verification:** live end-to-end testing against real ViaProxy backend/client version combinations and automated packet-level integration tests. Command registration, Brigadier tree synchronization, and dynamic song-name completion are handled by PlayerKernel's integrated command runtime; playback remains experimental until verified in a running proxy.

## PlayerKernel command API integration

MusicPlay declares `PlayerKernel` in its `viaproxy.yml` dependency list. PlayerKernel's ViaProxy plugin starts the integrated command runtime when it is enabled and shuts it down when it is disabled. The shared API filters registered command roots against the active player's permission resolver before injecting them into the backend command tree. The in-game `/music` command is registered through that API; MusicPlay no longer installs its own chat-command packet interceptor. Console-only `/music list`, `reload`, and `info` remain handled by ViaProxy's console command event.

Command diagnostics use the `[PlayerKernel][Commands]` log prefix; set the JVM system property `-Dplayerkernel.commands.debug=true` for packet-level command tracing.
