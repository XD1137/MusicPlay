package cn.xd1137.musicplay.playback;

import cn.xd1137.musicplay.nbs.NbsSong;

@FunctionalInterface
public interface NoteSink {
    void play(NbsSong.Note note);
}
