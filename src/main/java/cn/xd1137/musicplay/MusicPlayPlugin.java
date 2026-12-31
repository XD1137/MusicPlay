package cn.xd1137.musicplay;

import cn.xd1137.musicplay.command.MusicCommandHandler;
import cn.xd1137.musicplay.nbs.SongLibrary;
import cn.xd1137.musicplay.playback.PlayerSessionRegistry;
import dev.xd1137.playerkernel.viaproxy.command.CommandAPI;
import dev.xd1137.playerkernel.viaproxy.command.CommandRegistry;
import net.raphimc.viaproxy.ViaProxy;
import net.raphimc.viaproxy.plugins.ViaProxyPlugin;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/** ViaProxy entry point. */
public final class MusicPlayPlugin extends ViaProxyPlugin {
    private SongLibrary songLibrary;
    private MusicCommandHandler commandHandler;
    private PlayerSessionRegistry playerSessions;
    private CommandRegistry.Registration commandRegistration;

    @Override
    public void onEnable() {
        Path songs = getDataFolder().toPath().resolve("songs");
        try {
            Files.createDirectories(songs);
            this.songLibrary = new SongLibrary(songs);
            var errors = this.songLibrary.reload();
            this.playerSessions = new PlayerSessionRegistry();
            ViaProxy.EVENT_MANAGER.register(this.playerSessions);

            this.commandHandler = new MusicCommandHandler(this.songLibrary, this.playerSessions,
                    message -> System.out.println(message));
            this.commandRegistration = CommandAPI.get().commands()
                    .register("MusicPlay", this.commandHandler.commandSpec());
            ViaProxy.EVENT_MANAGER.register(this.commandHandler);

            System.out.println("[MusicPlay] Enabled. Loaded " + this.songLibrary.names().size()
                    + " NBS song(s) from " + songs.toAbsolutePath());
            errors.forEach(error -> System.err.println("[MusicPlay] Skipped " + error));
        } catch (IOException e) {
            throw new IllegalStateException("Failed to initialize MusicPlay song library", e);
        }
    }

    @Override
    public void onDisable() {
        if (this.commandRegistration != null) {
            this.commandRegistration.close();
            this.commandRegistration = null;
        }
        if (this.playerSessions != null) this.playerSessions.clear();
        System.out.println("[MusicPlay] Disabled.");
    }
}
