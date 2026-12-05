package cn.xd1137.musicplay.nbs;

import java.util.List;

/** Vanilla note-block sound mapping for the 16 standard NBS instrument slots. */
public final class NoteSound {
    private static final List<String> INSTRUMENTS = List.of(
            "harp", "bass", "basedrum", "snare", "hat", "guitar", "flute", "bell",
            "chime", "xylophone", "iron_xylophone", "cow_bell", "didgeridoo", "bit", "banjo", "pling"
    );

    private NoteSound() { }

    /**
     * Checks both the file's declared vanilla-instrument range and the instruments
     * this plugin can render with vanilla note-block sounds. Custom NBS instruments
     * are deliberately skipped because they require client-side custom audio.
     */
    public static boolean isVanillaInstrument(int instrument, int vanillaInstrumentCount) {
        return instrument >= 0
                && instrument < vanillaInstrumentCount
                && instrument < INSTRUMENTS.size();
    }

    public static String soundKey(int instrument) {
        if (instrument < 0 || instrument >= INSTRUMENTS.size()) {
            throw new IllegalArgumentException("Unsupported NBS instrument: " + instrument);
        }
        return "minecraft:block.note_block." + INSTRUMENTS.get(instrument);
    }

    /** Converts an NBS key (45 = A4) and fine pitch (cents) to the note-block pitch multiplier. */
    public static float pitch(int key, int finePitch) {
        if (key < 0 || key > 87) throw new IllegalArgumentException("NBS key must be between 0 and 87");
        return (float) Math.pow(2.0, ((key - 45) + finePitch / 100.0) / 12.0);
    }

    /** NBS velocity is a percentage in the range 0..100. */
    public static float volume(int velocity) {
        return Math.max(0, Math.min(100, velocity)) / 100.0f;
    }
}
