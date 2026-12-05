package cn.xd1137.musicplay.nbs;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class NoteSoundTest {
    @Test
    void mapsStandardNbsInstrumentsToVanillaSounds() {
        assertEquals("minecraft:block.note_block.harp", NoteSound.soundKey(0));
        assertEquals("minecraft:block.note_block.iron_xylophone", NoteSound.soundKey(10));
        assertEquals("minecraft:block.note_block.pling", NoteSound.soundKey(15));
        assertThrows(IllegalArgumentException.class, () -> NoteSound.soundKey(16));
    }

    @Test
    void convertsNbsKeysAndFinePitch() {
        assertEquals(1.0f, NoteSound.pitch(45, 0), 0.0001f);
        assertEquals(2.0f, NoteSound.pitch(57, 0), 0.0001f);
        assertEquals(0.5f, NoteSound.pitch(33, 0), 0.0001f);
        assertEquals((float) Math.pow(2, 1.0 / 12.0), NoteSound.pitch(45, 100), 0.0001f);
    }

    @Test
    void clampsVelocity() {
        assertEquals(0.0f, NoteSound.volume(-10));
        assertEquals(0.5f, NoteSound.volume(50));
        assertEquals(1.0f, NoteSound.volume(200));
    }
}
