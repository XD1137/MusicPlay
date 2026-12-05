package cn.xd1137.musicplay.command;

import cn.xd1137.musicplay.nbs.NbsSong;
import cn.xd1137.musicplay.nbs.SongLibrary;
import net.lenni0451.lambdaevents.EventHandler;
import net.raphimc.viaproxy.plugins.events.ConsoleCommandEvent;

import java.util.Arrays;
import java.util.Locale;
import java.util.function.Consumer;

/** Console command integration. Player chat command routing is added with the packet bridge. */
public final class MusicCommandHandler {
    private final SongLibrary library;
    private final Consumer<String> output;

    public MusicCommandHandler(SongLibrary library, Consumer<String> output) {
        this.library = library;
        this.output = output;
    }

    @EventHandler(events = ConsoleCommandEvent.class)
    public void onConsoleCommand(ConsoleCommandEvent event) {
        if (!event.getCommand().equalsIgnoreCase("music")) return;
        event.setCancelled(true);
        execute(event.getArgs());
    }

    private void execute(String[] args) {
        if (args.length == 0 || args[0].equalsIgnoreCase("help")) {
            output.accept("MusicPlay commands: /music list | reload | info <song>");
            output.accept("Playback commands will be enabled after the ViaProxy sound-packet bridge is complete.");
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
