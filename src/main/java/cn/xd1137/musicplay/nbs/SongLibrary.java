package cn.xd1137.musicplay.nbs;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/** Loads and caches NBS files from the plugin songs directory. */
public final class SongLibrary {
    private final Path songsDirectory;
    private final ConcurrentHashMap<String, NbsSong> songs = new ConcurrentHashMap<>();

    public SongLibrary(Path songsDirectory) {
        this.songsDirectory = songsDirectory;
    }

    public synchronized List<String> reload() throws IOException {
        Files.createDirectories(songsDirectory);
        songs.clear();
        List<String> errors = new ArrayList<>();
        try (var files = Files.list(songsDirectory)) {
            for (Path file : files.filter(Files::isRegularFile)
                    .filter(p -> p.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".nbs"))
                    .sorted(Comparator.comparing(p -> p.getFileName().toString().toLowerCase(Locale.ROOT)))
                    .toList()) {
                String id = stripExtension(file.getFileName().toString());
                try {
                    songs.put(id.toLowerCase(Locale.ROOT), NbsReader.read(file));
                } catch (IOException | RuntimeException e) {
                    errors.add(file.getFileName() + ": " + e.getMessage());
                }
            }
        }
        return List.copyOf(errors);
    }

    public List<String> names() {
        return songs.keySet().stream().sorted().toList();
    }

    public Optional<NbsSong> find(String name) {
        if (name == null) return Optional.empty();
        return Optional.ofNullable(songs.get(name.toLowerCase(Locale.ROOT)));
    }

    public Optional<String> randomName() {
        List<String> names = names();
        if (names.isEmpty()) return Optional.empty();
        return Optional.of(names.get(java.util.concurrent.ThreadLocalRandom.current().nextInt(names.size())));
    }

    public Path directory() { return songsDirectory; }

    private static String stripExtension(String name) {
        return name.substring(0, name.length() - 4);
    }
}
