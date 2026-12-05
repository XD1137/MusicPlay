package cn.xd1137.musicplay.playback;

import io.netty.channel.ChannelFutureListener;
import net.raphimc.netminecraft.packet.Packet;
import net.raphimc.netminecraft.packet.UnknownPacket;
import net.raphimc.viaproxy.proxy.packethandler.PacketHandler;
import net.raphimc.viaproxy.proxy.session.ProxyConnection;

import java.nio.ByteBuffer;
import java.util.List;

/**
 * Tracks the local player's entity id from the backend's Join Game packet.
 * ViaVersion has no entity tracker when the connection needs no translation.
 */
public final class PlayerEntityIdTracker extends PacketHandler {
    private static final int UNRESOLVED = Integer.MIN_VALUE;
    private static final int UNAVAILABLE = -1;

    private volatile Integer entityId;
    // Cache both success and failure. UnknownPacket may represent most packets
    // on protocol versions newer than ViaProxy's packet registry.
    private volatile int joinGamePacketId = UNRESOLVED;

    public PlayerEntityIdTracker(ProxyConnection proxyConnection) {
        super(proxyConnection);
    }

    @Override
    public boolean handleP2S(Packet packet, List<ChannelFutureListener> listeners) {
        if (!(packet instanceof UnknownPacket unknown)) return true;

        int packetId = joinGamePacketId;
        if (packetId == UNRESOLVED) {
            var user = proxyConnection.getUserConnection();
            if (user == null) return true;

            if (!user.getProtocolInfo().protocolVersion()
                    .equals(user.getProtocolInfo().serverProtocolVersion())
                    || user.getProtocolInfo().getPipeline().hasNonBaseProtocols()) {
                joinGamePacketId = UNAVAILABLE;
                return true;
            }

            packetId = resolveJoinGamePacketId(user);
            // A missing packet name is a stable metadata result for this
            // connection. Do not repeat provider scans/exceptions per packet.
            joinGamePacketId = packetId;
        }

        if (packetId >= 0 && unknown.packetId == packetId
                && unknown.data != null && unknown.data.length >= Integer.BYTES) {
            // Join Game starts with the player's entity id as a 32-bit integer.
            entityId = ByteBuffer.wrap(unknown.data).getInt();
        }
        return true;
    }

    private static int resolveJoinGamePacketId(
            com.viaversion.viaversion.api.connection.UserConnection user) {
        try {
            return ViaVersionPacketSender.backendPacketId(user, "LOGIN");
        } catch (RuntimeException ignored) {
            try {
                return ViaVersionPacketSender.backendPacketId(user, "JOIN_GAME");
            } catch (RuntimeException unavailable) {
                return UNAVAILABLE;
            }
        }
    }

    public Integer entityId() {
        return entityId;
    }
}
