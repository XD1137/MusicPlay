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
    private volatile Integer entityId;
    private volatile int joinGamePacketId = -1;

    public PlayerEntityIdTracker(ProxyConnection proxyConnection) {
        super(proxyConnection);
    }

    @Override
    public boolean handleP2S(Packet packet, List<ChannelFutureListener> listeners) {
        if (!(packet instanceof UnknownPacket unknown)) return true;

        var user = proxyConnection.getUserConnection();
        if (user == null || !user.getProtocolInfo().protocolVersion()
                .equals(user.getProtocolInfo().serverProtocolVersion())
                || user.getProtocolInfo().getPipeline().hasNonBaseProtocols()) {
            return true;
        }

        int packetId = joinGamePacketId;
        if (packetId == -1) {
            try {
                packetId = ViaVersionPacketSender.backendPacketId(user, "LOGIN");
                joinGamePacketId = packetId;
            } catch (RuntimeException ignored) {
                try {
                    packetId = ViaVersionPacketSender.backendPacketId(user, "JOIN_GAME");
                    joinGamePacketId = packetId;
                } catch (RuntimeException unavailable) {
                    return true;
                }
            }
        }

        if (unknown.packetId == packetId && unknown.data != null
                && unknown.data.length >= Integer.BYTES) {
            // Join Game starts with the player's entity id as a 32-bit integer.
            entityId = ByteBuffer.wrap(unknown.data).getInt();
        }
        return true;
    }

    public Integer entityId() {
        return entityId;
    }
}
