package cn.xd1137.musicplay.playback;

import com.viaversion.viaversion.libs.gson.JsonObject;
import com.viaversion.viaversion.api.connection.UserConnection;
import com.viaversion.viaversion.api.protocol.packet.State;
import com.viaversion.viaversion.api.type.Types;
import io.netty.channel.Channel;
import net.raphimc.viaproxy.proxy.session.ProxyConnection;

/** Sends system chat feedback through the active ViaVersion connection pipeline. */
public final class ViaVersionMessageSender {
    private ViaVersionMessageSender() {
    }

    public static void send(ProxyConnection connection, String message) {
        if (connection == null) {
            System.err.println("[MusicPlay] Cannot send player message: proxy connection is null");
            return;
        }

        UserConnection user = connection.getUserConnection();
        if (user == null) {
            System.err.println("[MusicPlay] Cannot send player message: ViaVersion UserConnection is null"
                    + " (proxyConnection@" + identity(connection)
                    + ", closed=" + connection.isClosed()
                    + ", c2pState=" + connection.getC2pConnectionState()
                    + ", p2sState=" + connection.getP2sConnectionState()
                    + ", c2pChannelActive=" + connection.getC2P().isActive() + ")");
            return;
        }

        Channel viaChannel = user.getChannel();
        boolean proxyClosed = connection.isClosed();
        boolean viaActive = user.isActive();
        boolean channelActive = viaChannel != null && viaChannel.isActive();
        if (proxyClosed || !viaActive || !channelActive) {
            System.err.println("[MusicPlay] Cannot send player message: connection unavailable"
                    + " (proxyConnection@" + identity(connection)
                    + ", proxyClosed=" + proxyClosed
                    + ", viaActive=" + viaActive
                    + ", viaChannelPresent=" + (viaChannel != null)
                    + ", viaChannelActive=" + channelActive
                    + ", c2pChannelActive=" + connection.getC2P().isActive()
                    + ", c2pState=" + connection.getC2pConnectionState()
                    + ", p2sState=" + connection.getP2sConnectionState()
                    + ", clientProtocol=" + user.getProtocolInfo().protocolVersion()
                    + ", serverProtocol=" + user.getProtocolInfo().serverProtocolVersion()
                    + ", clientState=" + user.getProtocolInfo().getClientState()
                    + ", serverState=" + user.getProtocolInfo().getServerState() + ")");
            return;
        }

        if (user.getProtocolInfo().getClientState() != State.PLAY
                || user.getProtocolInfo().getServerState() != State.PLAY) {
            System.err.println("[MusicPlay] Cannot send player message: ViaVersion is not in PLAY"
                    + " (clientState=" + user.getProtocolInfo().getClientState()
                    + ", serverState=" + user.getProtocolInfo().getServerState()
                    + ", clientProtocol=" + user.getProtocolInfo().protocolVersion()
                    + ", serverProtocol=" + user.getProtocolInfo().serverProtocolVersion() + ")");
            return;
        }

        JsonObject component = new JsonObject();
        component.addProperty("text", message);
        try {
            ViaVersionPacketSender.schedule(user, "SYSTEM_CHAT", packet -> {
                packet.write(Types.COMPONENT, component);
                packet.write(Types.BOOLEAN, false);
            });
        } catch (Exception e) {
            System.err.println("[MusicPlay] Failed to send player message (proxyConnection@"
                    + identity(connection) + ", client=" + user.getProtocolInfo().protocolVersion()
                    + ", server=" + user.getProtocolInfo().serverProtocolVersion() + "): "
                    + e.getMessage());
            e.printStackTrace(System.err);
        }
    }

    private static String identity(Object object) {
        return Integer.toHexString(System.identityHashCode(object));
    }
}
