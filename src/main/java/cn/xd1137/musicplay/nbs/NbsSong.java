package cn.xd1137.musicplay.nbs;

import java.util.List;

/** Immutable, decoded NBS song. Tick values are zero-based. */
public record NbsSong(
        int formatVersion,
        int vanillaInstrumentCount,
        String name,
        String author,
        String originalAuthor,
        String description,
        double tempo,
        int declaredLength,
        List<Note> notes
) {
    public NbsSong {
        notes = List.copyOf(notes);
    }

    public int lengthTicks() {
        return notes.stream().mapToInt(Note::tick).max().orElse(-1) + 1;
    }

    public double durationSeconds() {
        return tempo <= 0 ? 0 : lengthTicks() / tempo;
    }

    public record Note(int tick, int layer, int instrument, int key,
                       int velocity, int panning, int finePitch) { }
}
