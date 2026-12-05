package cn.xd1137.musicplay.playback;

import net.lenni0451.lambdaevents.EventHandler;
import net.raphimc.viaproxy.plugins.events.ClientLoggedInEvent;
import net.raphimc.viaproxy.proxy.session.ProxyConnection;

import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/** Tracks active frontend player connections for per-player playback and command routing. */
public final class PlayerSessionRegistry {
    private final Set<ProxyConnection> players = ConcurrentHashMap.newKeySet();

    @EventHandler(events = ClientLoggedInEvent.class)
    public void onClientLoggedIn(ClientLoggedInEvent event) {
        ProxyConnection connection = event.getProxyConnection();
        players.add(connection);
        connection.getC2P().closeFuture().addListener(ignored -> players.remove(connection));
    }

    public List<ProxyConnection> players() {
        return List.copyOf(players);
    }

    public int size() {
        return players.size();
    }

    public void clear() {
        players.clear();
    }
}
