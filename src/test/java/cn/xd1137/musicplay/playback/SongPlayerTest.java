package cn.xd1137.musicplay.playback;

import cn.xd1137.musicplay.nbs.NbsSong;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

class SongPlayerTest {
    @Test
    void dispatchesNotesAndTransitionsToFinished() throws Exception {
        SongPlayer player = new SongPlayer();
        try {
            List<Integer> playedTicks = new CopyOnWriteArrayList<>();
            CountDownLatch played = new CountDownLatch(2);
            NbsSong song = new NbsSong(6, 16, "test", "", "", "",
                    20.0, 2, List.of(
                    new NbsSong.Note(0, 0, 0, 45, 100, 100, 0),
                    new NbsSong.Note(1, 0, 0, 46, 100, 100, 0)
            ));

            player.play(song, note -> {
                playedTicks.add(note.tick());
                played.countDown();
            });

            assertTrue(played.await(2, TimeUnit.SECONDS), "both notes should be dispatched");
            long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(2);
            while (player.state() == SongPlayer.State.PLAYING && System.nanoTime() < deadline) {
                Thread.sleep(5);
            }

            assertEquals(List.of(0, 1), playedTicks);
            assertEquals(SongPlayer.State.FINISHED, player.state());
        } finally {
            player.close();
        }
    }

    @Test
    void stopClearsTheActiveSong() {
        SongPlayer player = new SongPlayer();
        try {
            NbsSong song = new NbsSong(6, 16, "test", "", "", "",
                    20.0, 100, List.of(new NbsSong.Note(100, 0, 0, 45, 100, 100, 0)));
            player.play(song, note -> fail("stopped song must not dispatch notes"));
            player.stop();

            assertEquals(SongPlayer.State.STOPPED, player.state());
            assertEquals(0, player.currentTick());
        } finally {
            player.close();
        }
    }
}
