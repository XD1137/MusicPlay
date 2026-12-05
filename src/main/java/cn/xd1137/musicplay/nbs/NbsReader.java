package cn.xd1137.musicplay.nbs;

import java.io.ByteArrayInputStream;
import java.io.DataInputStream;
import java.io.EOFException;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/** Reader for classic NBS v0 and OpenNBS v1-v6 files. */
public final class NbsReader {
    private static final int MAX_STRING_BYTES = 1_048_576;
    private static final int MAX_NOTES = 2_000_000;

    private NbsReader() { }

    public static NbsSong read(Path path) throws IOException {
        return read(Files.readAllBytes(path));
    }

    public static NbsSong read(byte[] bytes) throws IOException {
        try (DataInputStream in = new DataInputStream(new ByteArrayInputStream(bytes))) {
            int first = u16(in);
            boolean modern = first == 0;
            int version = modern ? u8(in) : 0;
            if (version > 6) throw new IOException("Unsupported NBS version: " + version);
            int vanillaCount = modern ? u8(in) : 10;
            int declaredLength = modern && version >= 3 ? u16(in) : first;
            int layerCount = u16(in);
            String name = string(in);
            String author = string(in);
            String originalAuthor = string(in);
            String description = string(in);
            double tempo = u16(in) / 100.0;
            if (tempo <= 0) throw new IOException("Invalid NBS tempo");

            skipFully(in, 1 + 1 + 1 + 4 + 4 + 4 + 4 + 4);
            string(in); // imported MIDI/schematic filename
            if (modern && version >= 4) skipFully(in, 1 + 1 + 2); // loop settings

            List<NbsSong.Note> notes = new ArrayList<>();
            int tick = -1;
            int noteCount = 0;
            while (true) {
                int jumpTick = u16(in);
                if (jumpTick == 0) break;
                tick = Math.addExact(tick, jumpTick);
                int layer = -1;
                while (true) {
                    int jumpLayer = u16(in);
                    if (jumpLayer == 0) break;
                    layer = Math.addExact(layer, jumpLayer);
                    int instrument = u8(in);
                    int key = u8(in);
                    int velocity = 100;
                    int panning = 100;
                    int finePitch = 0;
                    if (modern && version >= 4) {
                        velocity = u8(in);
                        panning = u8(in);
                        finePitch = s16(in);
                    }
                    if (++noteCount > MAX_NOTES) throw new IOException("NBS contains too many notes");
                    if (key > 87) throw new IOException("Invalid note key: " + key);
                    notes.add(new NbsSong.Note(tick, layer, instrument, key, velocity, panning, finePitch));
                }
            }

            // The layer and custom-instrument sections are not needed for vanilla playback.
            // Consume layer metadata when present so truncated files are still rejected clearly.
            for (int i = 0; i < layerCount && in.available() > 0; i++) {
                string(in);
                skipFully(in, modern ? (version >= 4 ? 3 : version >= 2 ? 2 : 1) : 1);
            }
            return new NbsSong(version, vanillaCount, name, author, originalAuthor,
                    description, tempo, declaredLength, notes);
        } catch (ArithmeticException | EOFException e) {
            throw new IOException("Malformed or truncated NBS file", e);
        }
    }

    private static int u8(DataInputStream in) throws IOException { return in.readUnsignedByte(); }
    private static int u16(DataInputStream in) throws IOException { return u8(in) | (u8(in) << 8); }
    private static int s16(DataInputStream in) throws IOException {
        int value = u16(in);
        return (short) value;
    }

    private static String string(DataInputStream in) throws IOException {
        int length = readIntLE(in);
        if (length < 0 || length > MAX_STRING_BYTES) throw new IOException("Invalid NBS string length: " + length);
        byte[] data = in.readNBytes(length);
        if (data.length != length) throw new EOFException();
        return new String(data, StandardCharsets.UTF_8);
    }

    private static int readIntLE(DataInputStream in) throws IOException {
        return u8(in) | (u8(in) << 8) | (u8(in) << 16) | (u8(in) << 24);
    }

    private static void skipFully(DataInputStream in, int count) throws IOException {
        int remaining = count;
        while (remaining > 0) {
            int skipped = in.skipBytes(remaining);
            if (skipped <= 0) throw new EOFException();
            remaining -= skipped;
        }
    }
}
