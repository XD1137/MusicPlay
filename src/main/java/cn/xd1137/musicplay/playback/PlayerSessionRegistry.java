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

    @EventHandler
    public void onClientLoggedIn(ClientLoggedInEvent event) {
        ProxyConnection connection = event.getProxyConnection();
        if (connection == null) {
            System.err.println("[MusicPlay] Ignoring login event without ProxyConnection");
            return;
        }

        SongPlayer session = new SongPlayer();
        SongPlayer previous = players.putIfAbsent(connection, session);
        if (previous != null) {
            session.close();
            System.err.println("[MusicPlay] Duplicate login event ignored (proxyConnection@"
                    + identity(connection) + ", sessions=" + players.size() + ")");
            return;
        }

        System.err.println("[MusicPlay] Player session registered (proxyConnection@"
                + identity(connection) + ", sessions=" + players.size()
                + ", closed=" + connection.isClosed()
                + ", c2pActive=" + connection.getC2P().isActive()
                + ", c2pState=" + connection.getC2pConnectionState()
                + ", p2sState=" + connection.getP2sConnectionState() + ")");

        connection.getC2P().closeFuture().addListener(ignored -> {
            SongPlayer removed = players.remove(connection);
            if (removed != null) {
                removed.close();
                System.err.println("[MusicPlay] Player session removed after frontend close"
                        + " (proxyConnection@" + identity(connection)
                        + ", sessions=" + players.size() + ")");
            }
        });
    }

    public boolean hasSession(ProxyConnection connection) {
        return connection != null && players.containsKey(connection);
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

    private static String identity(Object object) {
        return Integer.toHexString(System.identityHashCode(object));
    }
}
