package cn.xd1137.musicplay.playback;

import cn.xd1137.musicplay.nbs.NbsSong;
import net.lenni0451.lambdaevents.EventHandler;
import net.raphimc.viaproxy.plugins.events.ClientLoggedInEvent;
import net.raphimc.viaproxy.proxy.session.ProxyConnection;

import java.util.List;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

/** Owns one playback clock per logged-in frontend player. */
public final class PlayerSessionRegistry {
    private final ConcurrentMap<ProxyConnection, SongPlayer> players = new ConcurrentHashMap<>();

    // Parameter-based handlers infer the event type from the method parameter.
    // The events= attribute is only for virtual (zero-argument) handlers.
    @EventHandler
    public void onClientLoggedIn(ClientLoggedInEvent event) {
        ProxyConnection connection = event.getProxyConnection();
        SongPlayer session = new SongPlayer();
        SongPlayer previous = players.putIfAbsent(connection, session);
        if (previous != null) {
            session.close();
            return;
        }
        connection.getC2P().closeFuture().addListener(ignored -> {
            SongPlayer removed = players.remove(connection);
            if (removed != null) removed.close();
        });
    }

    public boolean play(ProxyConnection connection, NbsSong song) {
        SongPlayer player = players.get(connection);
        if (player == null) return false;
        player.play(song, new ViaVersionNoteSink(connection, song.vanillaInstrumentCount()));
        return true;
    }

    public boolean pause(ProxyConnection connection) {
        SongPlayer player = players.get(connection);
        return player != null && player.pause();
    }

    public boolean resume(ProxyConnection connection) {
        SongPlayer player = players.get(connection);
        return player != null && player.resume();
    }

    public boolean stop(ProxyConnection connection) {
        SongPlayer player = players.get(connection);
        if (player == null) return false;
        player.stop();
        return true;
    }

    public SongPlayer.State state(ProxyConnection connection) {
        SongPlayer player = players.get(connection);
        return player == null ? SongPlayer.State.IDLE : player.state();
    }

    public int currentTick(ProxyConnection connection) {
        SongPlayer player = players.get(connection);
        return player == null ? 0 : player.currentTick();
    }

    public List<ProxyConnection> connections() {
        return List.copyOf(players.keySet());
    }

    public int size() {
        return players.size();
    }

    public void clear() {
        players.values().forEach(SongPlayer::close);
        players.clear();
    }
}
