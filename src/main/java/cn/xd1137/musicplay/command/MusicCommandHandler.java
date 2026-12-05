package cn.xd1137.musicplay.command;

import cn.xd1137.musicplay.nbs.NbsSong;
import cn.xd1137.musicplay.nbs.SongLibrary;
import cn.xd1137.musicplay.playback.PlayerSessionRegistry;
import cn.xd1137.musicplay.playback.SongPlayer;
import net.lenni0451.lambdaevents.EventHandler;
import net.raphimc.viaproxy.plugins.events.ConsoleCommandEvent;
import net.raphimc.viaproxy.proxy.session.ProxyConnection;

import java.util.Arrays;
import java.util.Locale;
import java.util.function.Consumer;

/** Console and in-game command execution. */
public final class MusicCommandHandler {
    private final SongLibrary library;
    private final PlayerSessionRegistry sessions;
    private final Consumer<String> output;

    public MusicCommandHandler(SongLibrary library, PlayerSessionRegistry sessions, Consumer<String> output) {
        this.library = library;
        this.sessions = sessions;
        this.output = output;
    }

    @EventHandler(events = ConsoleCommandEvent.class)
    public void onConsoleCommand(ConsoleCommandEvent event) {
        if (!event.getCommand().equalsIgnoreCase("music")) return;
        event.setCancelled(true);
        executeConsole(event.getArgs());
    }

    public void executePlayerCommand(ProxyConnection connection, String rawCommand, Consumer<String> reply) {
        String command = rawCommand.strip();
        if (command.startsWith("/")) command = command.substring(1);
        String[] tokens = command.split("\\s+");
        if (tokens.length == 0 || !tokens[0].equalsIgnoreCase("music")) return;
        String[] args = Arrays.copyOfRange(tokens, 1, tokens.length);
        if (args.length == 0 || args[0].equalsIgnoreCase("help")) {
            reply.accept("MusicPlay: /music play <song>, random, pause, resume, stop, status, list");
            return;
        }

        switch (args[0].toLowerCase(Locale.ROOT)) {
            case "play" -> {
                if (args.length < 2) { reply.accept("Usage: /music play <song>"); return; }
                String name = String.join(" ", Arrays.copyOfRange(args, 1, args.length));
                NbsSong song = library.find(name).orElse(null);
                if (song == null) { reply.accept("MusicPlay: song not found: " + name); return; }
                if (sessions.play(connection, song)) reply.accept("Now playing: " + song.name());
                else reply.accept("MusicPlay: player session is not ready.");
            }
            case "random" -> {
                String name = library.randomName().orElse(null);
                if (name == null) { reply.accept("MusicPlay: no NBS songs are loaded."); return; }
                NbsSong song = library.find(name).orElseThrow();
                if (sessions.play(connection, song)) reply.accept("Now playing: " + song.name());
                else reply.accept("MusicPlay: player session is not ready.");
            }
            case "pause" -> reply.accept(sessions.pause(connection)
                    ? "MusicPlay: paused." : "MusicPlay: nothing is playing.");
            case "resume" -> reply.accept(sessions.resume(connection)
                    ? "MusicPlay: resumed." : "MusicPlay: nothing is paused.");
            case "stop" -> reply.accept(sessions.stop(connection)
                    ? "MusicPlay: stopped." : "MusicPlay: player session is not ready.");
            case "status" -> {
                SongPlayer.State state = sessions.state(connection);
                reply.accept("MusicPlay: " + state.name().toLowerCase(Locale.ROOT)
                        + " | tick " + sessions.currentTick(connection));
            }
            case "list" -> {
                var names = library.names();
                reply.accept(names.isEmpty() ? "MusicPlay: no NBS songs are loaded."
                        : "MusicPlay songs (" + names.size() + "): " + String.join(", ", names));
            }
            default -> reply.accept("MusicPlay: unknown subcommand. Use /music help.");
        }
    }

    private void executeConsole(String[] args) {
        if (args.length == 0 || args[0].equalsIgnoreCase("help")) {
            output.accept("MusicPlay commands: /music list | reload | info <song>");
            return;
        }
        switch (args[0].toLowerCase(Locale.ROOT)) {
            case "list" -> {
                var names = library.names();
                if (names.isEmpty()) output.accept("[MusicPlay] No NBS songs found in " + library.directory());
                else output.accept("[MusicPlay] Songs (" + names.size() + "): " + String.join(", ", names));
            }
            case "reload" -> {
                try {
                    var errors = library.reload();
                    output.accept("[MusicPlay] Loaded " + library.names().size() + " song(s).");
                    errors.forEach(error -> output.accept("[MusicPlay] Skipped " + error));
                } catch (Exception e) {
                    output.accept("[MusicPlay] Reload failed: " + e.getMessage());
                }
            }
            case "info" -> {
                if (args.length < 2) { output.accept("Usage: /music info <song>"); return; }
                NbsSong song = library.find(String.join(" ", Arrays.copyOfRange(args, 1, args.length))).orElse(null);
                if (song == null) { output.accept("[MusicPlay] Song not found."); return; }
                output.accept("[MusicPlay] " + song.name() + " — " + song.author());
                output.accept("Tempo: " + song.tempo() + " ticks/s | Notes: " + song.notes().size()
                        + " | Length: " + String.format(Locale.ROOT, "%.2f", song.durationSeconds()) + "s");
            }
            default -> output.accept("[MusicPlay] Unknown subcommand. Use /music help.");
        }
    }
}
