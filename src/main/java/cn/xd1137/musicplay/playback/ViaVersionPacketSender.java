package cn.xd1137.musicplay.playback;

import com.viaversion.viaversion.api.Via;
import com.viaversion.viaversion.api.connection.UserConnection;
import com.viaversion.viaversion.api.protocol.Protocol;
import com.viaversion.viaversion.api.protocol.ProtocolPathEntry;
import com.viaversion.viaversion.api.protocol.packet.ClientboundPacketType;
import com.viaversion.viaversion.api.protocol.packet.PacketWrapper;
import com.viaversion.viaversion.api.protocol.packet.State;
import com.viaversion.viaversion.api.protocol.packet.provider.PacketTypesProvider;
import com.viaversion.viaversion.api.protocol.version.ProtocolVersion;

import java.util.List;
import java.util.function.Consumer;

/**
 * Creates packets in the connected backend's native protocol and lets the
 * connection's ViaVersion pipeline translate them to the frontend protocol.
 *
 * <p>No Minecraft-version-specific packet enum or transformer is referenced by
 * MusicPlay. Packet types are discovered from ViaVersion's registered protocol
 * metadata for the current connection.</p>
 */
public final class ViaVersionPacketSender {
    private ViaVersionPacketSender() {
    }

    /**
     * Schedules a PLAY clientbound packet through the complete ViaVersion
     * pipeline. The packet type and field writer must describe the backend
     * protocol, not the frontend protocol.
     */
    public static void schedule(UserConnection user, String packetName,
                                Consumer<PacketWrapper> packetWriter) {
        if (user == null) {
            throw new IllegalArgumentException("UserConnection is null");
        }
        if (!user.isActive() || user.getChannel() == null || !user.getChannel().isActive()) {
            throw new IllegalStateException("ViaVersion connection is not active");
        }

        var protocolInfo = user.getProtocolInfo();
        ProtocolVersion clientVersion = protocolInfo.protocolVersion();
        ProtocolVersion serverVersion = protocolInfo.serverProtocolVersion();
        if (clientVersion == null || serverVersion == null) {
            throw new IllegalStateException("ViaVersion protocol versions are not initialized");
        }
        if (protocolInfo.getClientState() != State.PLAY
                || protocolInfo.getServerState() != State.PLAY) {
            throw new IllegalStateException("Cannot send PLAY packet while connection is in "
                    + protocolInfo.getClientState() + "/" + protocolInfo.getServerState());
        }

        ClientboundPacketType packetType = resolveBackendPacketType(
                clientVersion, serverVersion, packetName);
        PacketWrapper packet = PacketWrapper.create(packetType, user);
        packetWriter.accept(packet);

        // A null protocol class means that PacketWrapper applies the complete
        // connection pipeline. This also works when client and backend versions
        // are equal and there is no version-to-version path to transform.
        packet.scheduleSend(null, false);
    }

    private static ClientboundPacketType resolveBackendPacketType(
            ProtocolVersion clientVersion, ProtocolVersion serverVersion, String packetName) {
        var protocolManager = Via.getManager().getProtocolManager();
        List<ProtocolPathEntry> path =
                protocolManager.getProtocolPath(clientVersion, serverVersion);

        // Protocol paths are ordered from the frontend version toward the
        // backend version. The final protocol therefore exposes the backend's
        // unmapped clientbound packet types.
        if (path != null && !path.isEmpty()) {
            Protocol<?, ?, ?, ?> endpoint = path.get(path.size() - 1).protocol();
            ClientboundPacketType type = findUnmappedClientboundType(endpoint, packetName);
            if (type != null) {
                return type;
            }
        }

        // Equal-version connections have no translation path. In that case,
        // obtain the endpoint packet metadata from any registered protocol
        // whose server-side version is the connected backend version.
        for (Protocol<?, ?, ?, ?> protocol : protocolManager.getProtocols()) {
            if (!serverVersion.equals(protocol.getServerVersion())) {
                continue;
            }
            ClientboundPacketType type = findUnmappedClientboundType(protocol, packetName);
            if (type != null) {
                return type;
            }
        }

        throw new IllegalStateException("ViaVersion has no registered backend packet type '"
                + packetName + "' for server protocol " + serverVersion.getName()
                + " (client protocol " + clientVersion.getName() + ")");
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    private static ClientboundPacketType findUnmappedClientboundType(
            Protocol<?, ?, ?, ?> protocol, String packetName) {
        PacketTypesProvider provider = protocol.getPacketTypesProvider();
        return provider == null ? null
                : (ClientboundPacketType) provider.unmappedClientboundType(State.PLAY, packetName);
    }
}
