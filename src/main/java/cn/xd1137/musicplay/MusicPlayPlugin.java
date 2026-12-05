package cn.xd1137.musicplay;

import net.raphimc.viaproxy.plugins.ViaProxyPlugin;

import java.io.IOException;
import java.nio.file.Files;

/** ViaProxy entry point. Playback transport and command registration are wired in the next layer. */
public final class MusicPlayPlugin extends ViaProxyPlugin {
    @Override
    public void onEnable() {
        try {
            Files.createDirectories(getDataFolder().toPath().resolve("songs"));
            System.out.println("[MusicPlay] Enabled. Put .nbs songs in: "
                    + getDataFolder().toPath().resolve("songs").toAbsolutePath());
        } catch (IOException e) {
            System.err.println("[MusicPlay] Failed to create songs directory: " + e.getMessage());
            e.printStackTrace();
        }
    }

    @Override
    public void onDisable() {
        System.out.println("[MusicPlay] Disabled.");
    }
}
