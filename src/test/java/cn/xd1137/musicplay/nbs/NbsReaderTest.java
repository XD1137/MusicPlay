package cn.xd1137.musicplay.nbs;

import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;

import static org.junit.jupiter.api.Assertions.*;

class NbsReaderTest {
    @Test
    void readsMinimalClassicSong() throws Exception {
        byte[] bytes = classicSong();
        NbsSong song = NbsReader.read(bytes);
        assertEquals(0, song.formatVersion());
        assertEquals("Test", song.name());
        assertEquals(10.0, song.tempo());
        assertEquals(1, song.notes().size());
        assertEquals(0, song.notes().get(0).tick());
        assertEquals(45, song.notes().get(0).key());
    }

    @Test
    void rejectsTruncatedInput() {
        assertThrows(IOException.class, () -> NbsReader.read(new byte[]{1, 0, 0}));
    }

    private static byte[] classicSong() throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        DataOutputStream out = new DataOutputStream(bytes);
        leShort(out, 1); // length
        leShort(out, 1); // layers
        leString(out, "Test"); leString(out, "Author"); leString(out, ""); leString(out, "");
        leShort(out, 1000); // 10 ticks/second
        out.write(new byte[]{0, 1, 4}); // autosave, duration, time signature
        leInt(out, 0); leInt(out, 0); leInt(out, 0); leInt(out, 0); leInt(out, 0);
        leString(out, ""); // imported file
        leShort(out, 1); // one tick jump
        leShort(out, 1); // one layer jump
        out.writeByte(0); out.writeByte(45); // piano, F#4
        leShort(out, 0); // end layer notes
        leShort(out, 0); // end tick stream
        leString(out, "Layer"); out.writeByte(100); // layer metadata
        return bytes.toByteArray();
    }

    private static void leShort(DataOutputStream out, int value) throws IOException {
        out.writeByte(value & 255); out.writeByte((value >>> 8) & 255);
    }
    private static void leInt(DataOutputStream out, int value) throws IOException {
        out.writeByte(value & 255); out.writeByte((value >>> 8) & 255);
        out.writeByte((value >>> 16) & 255); out.writeByte((value >>> 24) & 255);
    }
    private static void leString(DataOutputStream out, String value) throws IOException {
        byte[] data = value.getBytes(java.nio.charset.StandardCharsets.UTF_8);
        leInt(out, data.length); out.write(data);
    }
}
