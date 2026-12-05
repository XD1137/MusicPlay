package cn.xd1137.musicplay.command;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import io.netty.channel.ChannelFutureListener;
import net.raphimc.netminecraft.constants.ConnectionState;
import net.raphimc.netminecraft.constants.MCPackets;
import net.raphimc.netminecraft.packet.Packet;
import net.raphimc.netminecraft.packet.PacketTypes;
import net.raphimc.netminecraft.packet.UnknownPacket;
import net.raphimc.viaproxy.proxy.packethandler.PacketHandler;
import net.raphimc.viaproxy.proxy.session.ProxyConnection;
import cn.xd1137.musicplay.playback.ViaVersionMessageSender;

import java.util.List;

/** Intercepts only /music chat messages and leaves all other chat untouched. */
public final class MusicChatCommandPacketHandler extends PacketHandler {
    private final MusicCommandHandler commands;
    private final int chatPacketId;

    public MusicChatCommandPacketHandler(ProxyConnection connection, MusicCommandHandler commands) {
        super(connection);
        this.commands = commands;
        this.chatPacketId = MCPackets.C2S_CHAT.getId(connection.getClientVersion().getVersion());
    }

    @Override
    public boolean handleC2P(Packet packet, List<ChannelFutureListener> listeners) {
        if (proxyConnection.getC2pConnectionState() != ConnectionState.PLAY
                || !(packet instanceof UnknownPacket unknown)
                || unknown.packetId != chatPacketId
                || unknown.data == null) {
            return true;
        }

        String message;
        ByteBuf input = Unpooled.wrappedBuffer(unknown.data);
        try {
            message = PacketTypes.readString(input, 256);
        } catch (RuntimeException malformed) {
            return true;
        } finally {
            input.release();
        }

        String normalized = message.strip();
        if (!normalized.equalsIgnoreCase("/music")
                && !normalized.toLowerCase(java.util.Locale.ROOT).startsWith("/music ")) {
            return true;
        }

        commands.executePlayerCommand(proxyConnection, normalized,
                reply -> ViaVersionMessageSender.send(proxyConnection, reply));
        return false;
    }
}
