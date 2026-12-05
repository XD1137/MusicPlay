package cn.xd1137.musicplay.command;

import net.lenni0451.lambdaevents.EventHandler;
import net.raphimc.viaproxy.plugins.events.ProxySessionCreationEvent;
import net.raphimc.viaproxy.proxy.session.ProxyConnection;

/** Installs the chat command interceptor on each normal Java proxy session. */
public final class MusicCommandBridge {
    private final MusicCommandHandler commands;

    public MusicCommandBridge(MusicCommandHandler commands) {
        this.commands = commands;
    }

    @EventHandler(events = ProxySessionCreationEvent.class)
    public void onProxySessionCreated(ProxySessionCreationEvent<?> event) {
        if (event.isLegacyPassthrough()) return;
        if (event.getProxySession() instanceof ProxyConnection connection) {
            connection.getPacketHandlers().add(new MusicChatCommandPacketHandler(connection, commands));
        }
    }
}
