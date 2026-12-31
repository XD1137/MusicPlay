package cn.xd1137.musicplay.command;

import cn.xd1137.musicplay.nbs.NbsSong;
import cn.xd1137.musicplay.nbs.SongLibrary;
import cn.xd1137.musicplay.playback.PlayerSessionRegistry;
import cn.xd1137.musicplay.playback.SongPlayer;
import cn.xd1137.musicplay.playback.ViaVersionMessageSender;
import dev.xd1137.playerkernel.viaproxy.command.ArgumentKind;
import dev.xd1137.playerkernel.viaproxy.command.CommandContext;
import dev.xd1137.playerkernel.viaproxy.command.CommandSpec;
import net.lenni0451.lambdaevents.EventHandler;
import net.raphimc.viaproxy.plugins.events.ConsoleCommandEvent;
import net.raphimc.viaproxy.proxy.session.ProxyConnection;

import java.util.Arrays;
import java.util.Locale;
import java.util.function.Consumer;

/** Console commands plus the PlayerKernel command tree for players. */
public final class MusicCommandHandler {
    private final SongLibrary library;
    private final PlayerSessionRegistry sessions;
    private final Consumer<String> output;

    public MusicCommandHandler(SongLibrary library, PlayerSessionRegistry sessions, Consumer<String> output) {
        this.library = library;
        this.sessions = sessions;
        this.output = output;
    }

    public CommandSpec commandSpec() {
        return CommandSpec.command("music")
                .executes(context -> reply(context, help()))
                .literal("help", helpNode -> helpNode.executes(context -> reply(context, help())))
                .literal("play", play -> play.argument("song", ArgumentKind.GREEDY_STRING, song ->
                        song.suggests(context -> this.library.names())
                                .executes(context -> play(context, context.requireArgument("song")))))
                .literal("random", random -> random.executes(context -> random(context)))
                .literal("pause", pause -> pause.executes(context -> {
                    ProxyConnection connection = playerConnection(context);
                    if (connection == null) return;
                    reply(context, this.sessions.pause(connection)
                            ? "MusicPlay: paused." : "MusicPlay: nothing is playing.");
                }))
                .literal("resume", resume -> resume.executes(context -> {
                    ProxyConnection connection = playerConnection(context);
                    if (connection == null) return;
                    reply(context, this.sessions.resume(connection)
                            ? "MusicPlay: resumed." : "MusicPlay: nothing is paused.");
                }))
                .literal("stop", stop -> stop.executes(context -> {
                    ProxyConnection connection = playerConnection(context);
                    if (connection == null) return;
                    reply(context, this.sessions.stop(connection)
                            ? "MusicPlay: stopped." : "MusicPlay: player session is not ready.");
                }))
                .literal("status", status -> status.executes(context -> {
                    ProxyConnection connection = playerConnection(context);
                    if (connection == null) return;
                    SongPlayer.State state = this.sessions.state(connection);
                    reply(context, "MusicPlay: " + state.name().toLowerCase(Locale.ROOT)
                            + " | tick " + this.sessions.currentTick(connection));
                }))
                .literal("list", list -> list.executes(context -> {
                    var names = this.library.names();
                    reply(context, names.isEmpty() ? "MusicPlay: no NBS songs are loaded."
                            : "MusicPlay songs (" + names.size() + "): " + String.join(", ", names));
                }))
                .build();
    }

    private void play(CommandContext context, String name) {
        ProxyConnection connection = playerConnection(context);
        if (connection == null) return;
        NbsSong song = this.library.find(name).orElse(null);
        if (song == null) {
            reply(context, "MusicPlay: song not found: " + name);
            return;
        }
        reply(context, this.sessions.play(connection, song)
                ? "Now playing: " + song.name() : "MusicPlay: player session is not ready.");
    }

    private void random(CommandContext context) {
        ProxyConnection connection = playerConnection(context);
        if (connection == null) return;
        String name = this.library.randomName().orElse(null);
        if (name == null) {
            reply(context, "MusicPlay: no NBS songs are loaded.");
            return;
        }
        NbsSong song = this.library.find(name).orElseThrow();
        reply(context, this.sessions.play(connection, song)
                ? "Now playing: " + song.name() : "MusicPlay: player session is not ready.");
    }

    private ProxyConnection playerConnection(CommandContext context) {
        if (context.sender() instanceof ProxyConnection connection) {
            if (!this.sessions.hasSession(connection)) {
                System.err.println("[MusicPlay] Command sender has no playback session"
                        + " (senderType=" + connection.getClass().getName()
                        + ", proxyConnection@" + identity(connection)
                        + ", sessions=" + this.sessions.size()
                        + ", closed=" + connection.isClosed()
                        + ", c2pActive=" + connection.getC2P().isActive()
                        + ", c2pState=" + connection.getC2pConnectionState()
                        + ", p2sState=" + connection.getP2sConnectionState() + ")");
            }
            return connection;
        }
        System.err.println("[MusicPlay] Command sender is not a ProxyConnection (senderType="
                + (context.sender() == null ? "null" : context.sender().getClass().getName()) + ")");
        reply(context, "MusicPlay: player session is not ready.");
        return null;
    }

    private static void reply(CommandContext context, String message) {
        ProxyConnection connection = context.sender() instanceof ProxyConnection sender ? sender : null;
        if (connection != null && message != null) ViaVersionMessageSender.send(connection, message);
    }

    private static String identity(Object object) {
        return Integer.toHexString(System.identityHashCode(object));
    }

    private static String help() {
        return "MusicPlay: /music play <song>, random, pause, resume, stop, status, list";
    }

    @EventHandler
    public void onConsoleCommand(ConsoleCommandEvent event) {
        if (!event.getCommand().equalsIgnoreCase("music")) return;
        event.setCancelled(true);
        executeConsole(event.getArgs());
    }

    private void executeConsole(String[] args) {
        if (args.length == 0 || args[0].equalsIgnoreCase("help")) {
            this.output.accept("MusicPlay commands: /music list | reload | info <song>");
            return;
        }
        switch (args[0].toLowerCase(Locale.ROOT)) {
            case "list" -> {
                var names = this.library.names();
                if (names.isEmpty()) this.output.accept("[MusicPlay] No NBS songs found in " + this.library.directory());
                else this.output.accept("[MusicPlay] Songs (" + names.size() + "): " + String.join(", ", names));
            }
            case "reload" -> {
                try {
                    var errors = this.library.reload();
                    this.output.accept("[MusicPlay] Loaded " + this.library.names().size() + " song(s).");
                    errors.forEach(error -> this.output.accept("[MusicPlay] Skipped " + error));
                } catch (Exception e) {
                    this.output.accept("[MusicPlay] Reload failed: " + e.getMessage());
                }
            }
            case "info" -> {
                if (args.length < 2) { this.output.accept("Usage: /music info <song>"); return; }
                NbsSong song = this.library.find(String.join(" ", Arrays.copyOfRange(args, 1, args.length))).orElse(null);
                if (song == null) { this.output.accept("[MusicPlay] Song not found."); return; }
                this.output.accept("[MusicPlay] " + song.name() + " — " + song.author());
                this.output.accept("Tempo: " + song.tempo() + " ticks/s | Notes: " + song.notes().size()
                        + " | Length: " + String.format(Locale.ROOT, "%.2f", song.durationSeconds()) + "s");
            }
            default -> this.output.accept("[MusicPlay] Unknown subcommand. Use /music help.");
        }
    }
}
