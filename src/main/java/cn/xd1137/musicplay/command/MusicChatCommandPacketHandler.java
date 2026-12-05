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

    public MusicChatCommandPacketHandler(ProxyConnection connection, MusicCommandHandler commands) {
        super(connection);
        this.commands = commands;
    }

    @Override
    public boolean handleC2P(Packet packet, List<ChannelFutureListener> listeners) {
        if (proxyConnection.getC2pConnectionState() != ConnectionState.PLAY
                || !(packet instanceof UnknownPacket unknown)
                || unknown.data == null) {
            return true;
        }

        int protocolVersion = proxyConnection.getClientVersion().getVersion();
        boolean chatPacket = unknown.packetId == MCPackets.C2S_CHAT.getId(protocolVersion);
        boolean commandPacket = unknown.packetId == MCPackets.C2S_CHAT_COMMAND.getId(protocolVersion)
                || unknown.packetId == MCPackets.C2S_CHAT_COMMAND_SIGNED.getId(protocolVersion);
        if (!chatPacket && !commandPacket) return true;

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
        if (commandPacket && !normalized.startsWith("/")) normalized = "/" + normalized;
        String lower = normalized.toLowerCase(java.util.Locale.ROOT);
        if (!lower.equals("/music") && !lower.startsWith("/music ")) return true;

        commands.executePlayerCommand(proxyConnection, normalized,
                reply -> ViaVersionMessageSender.send(proxyConnection, reply));
        return false;
    }
}
