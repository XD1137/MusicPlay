package cn.xd1137.musicplay.playback;

import cn.xd1137.musicplay.nbs.NbsSong;

import java.util.List;
import java.util.Objects;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;

/** Drift-corrected asynchronous playback clock. The sink must be thread-safe. */
public final class SongPlayer implements AutoCloseable {
    public enum State { IDLE, PLAYING, PAUSED, STOPPED, FINISHED }

    private final ScheduledExecutorService clock = Executors.newSingleThreadScheduledExecutor(r -> {
        Thread thread = new Thread(r, "MusicPlay-clock");
        thread.setDaemon(true);
        return thread;
    });
    private NbsSong song;
    private NoteSink sink;
    private List<NbsSong.Note> notes = List.of();
    private ScheduledFuture<?> task;
    private State state = State.IDLE;
    private long startedAtNanos;
    private long pausedAtNanos;
    private int nextNote;
    private int currentTick;

    public synchronized void play(NbsSong song, NoteSink sink) {
        stopTask();
        this.song = Objects.requireNonNull(song, "song");
        this.sink = Objects.requireNonNull(sink, "sink");
        this.notes = song.notes().stream().sorted(java.util.Comparator.comparingInt(NbsSong.Note::tick)).toList();
        this.nextNote = 0;
        this.currentTick = 0;
        this.startedAtNanos = System.nanoTime();
        this.state = State.PLAYING;
        this.task = clock.scheduleAtFixedRate(this::pulse, 0, 1, TimeUnit.MILLISECONDS);
    }

    public synchronized boolean pause() {
        if (state != State.PLAYING) return false;
        currentTick = elapsedTicks(System.nanoTime());
        pausedAtNanos = System.nanoTime();
        stopTask();
        state = State.PAUSED;
        return true;
    }

    public synchronized boolean resume() {
        if (state != State.PAUSED) return false;
        startedAtNanos = System.nanoTime() - ticksToNanos(currentTick);
        state = State.PLAYING;
        task = clock.scheduleAtFixedRate(this::pulse, 0, 1, TimeUnit.MILLISECONDS);
        return true;
    }

    public synchronized void stop() {
        stopTask();
        state = State.STOPPED;
        song = null;
        sink = null;
        notes = List.of();
        nextNote = 0;
        currentTick = 0;
    }

    public synchronized State state() { return state; }
    public synchronized int currentTick() { return currentTick; }

    private void pulse() {
        synchronized (this) {
            if (state != State.PLAYING || song == null) return;
            currentTick = elapsedTicks(System.nanoTime());
            while (nextNote < notes.size() && notes.get(nextNote).tick() <= currentTick) {
                NbsSong.Note note = notes.get(nextNote++);
                try { sink.play(note); }
                catch (RuntimeException e) { System.err.println("[MusicPlay] Note dispatch failed: " + e.getMessage()); }
            }
            if (nextNote >= notes.size() && currentTick >= song.lengthTicks()) {
                stopTask();
                state = State.FINISHED;
            }
        }
    }

    private int elapsedTicks(long now) {
        long elapsed = Math.max(0, now - startedAtNanos);
        return (int) Math.min(Integer.MAX_VALUE, (elapsed / 1_000_000_000.0) * song.tempo());
    }

    private long ticksToNanos(int ticks) {
        return (long) (ticks / song.tempo() * 1_000_000_000.0);
    }

    private void stopTask() {
        if (task != null) { task.cancel(false); task = null; }
    }

    @Override
    public void close() {
        stop();
        clock.shutdownNow();
    }
}
