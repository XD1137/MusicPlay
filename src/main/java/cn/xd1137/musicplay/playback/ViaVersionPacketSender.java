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
import net.raphimc.netminecraft.constants.ConnectionState;
import net.raphimc.viaproxy.proxy.session.ProxyConnection;

import java.util.List;
import java.util.function.Consumer;

/**
 * Sends backend-native clientbound packets through ViaVersion.
 *
 * <p>When both protocol versions are identical and the pipeline contains only
 * base protocols, ViaVersion deliberately marks its UserConnection inactive.
 * Such packets must be written raw: there is no translation to perform.</p>
 */
public final class ViaVersionPacketSender {
    private ViaVersionPacketSender() {
    }

    public static void schedule(ProxyConnection proxyConnection, String packetName,
                                Consumer<PacketWrapper> packetWriter) {
        if (proxyConnection == null || proxyConnection.isClosed()) {
            throw new IllegalStateException("ViaProxy connection is closed");
        }
        if (!proxyConnection.getC2P().isActive()
                || proxyConnection.getC2pConnectionState() != ConnectionState.PLAY
                || proxyConnection.getP2sConnectionState() != ConnectionState.PLAY) {
            throw new IllegalStateException("ViaProxy connection is not in PLAY on both sides ("
                    + proxyConnection.getC2pConnectionState() + "/"
                    + proxyConnection.getP2sConnectionState() + ")");
        }

        UserConnection user = proxyConnection.getUserConnection();
        if (user == null) {
            throw new IllegalStateException("ViaVersion UserConnection is null");
        }
        var channel = user.getChannel();
        if (channel == null || !channel.isActive()
                || channel != proxyConnection.getChannel() || user.isPendingDisconnect()) {
            throw new IllegalStateException("ViaVersion backend channel is unavailable or stale");
        }

        var protocolInfo = user.getProtocolInfo();
        ProtocolVersion clientVersion = protocolInfo.protocolVersion();
        ProtocolVersion serverVersion = protocolInfo.serverProtocolVersion();
        if (clientVersion == null || serverVersion == null) {
            throw new IllegalStateException("ViaVersion protocol versions are not initialized");
        }

        boolean sameProtocol = clientVersion.equals(serverVersion);
        boolean hasTranslationProtocols = protocolInfo.getPipeline().hasNonBaseProtocols();
        boolean directMode = sameProtocol && !hasTranslationProtocols;

        if (!user.isActive() && !directMode) {
            throw new IllegalStateException("ViaVersion connection is inactive while translation is required");
        }
        if (!directMode && (protocolInfo.getClientState() != State.PLAY
                || protocolInfo.getServerState() != State.PLAY)) {
            throw new IllegalStateException("ViaVersion is not in PLAY ("
                    + protocolInfo.getClientState() + "/" + protocolInfo.getServerState() + ")");
        }

        ClientboundPacketType packetType = resolveBackendPacketType(
                clientVersion, serverVersion, packetName);
        PacketWrapper packet = PacketWrapper.create(packetType, user);
        packetWriter.accept(packet);

        if (directMode) {
            // No protocol translation is needed. In particular, do not rely on
            // ViaVersion's frozen LOGIN state after its same-version fast path.
            packet.scheduleSendRaw();
        } else {
            packet.scheduleSend(null, false);
        }
    }

    public static int backendPacketId(UserConnection user, String packetName) {
        if (user == null) {
            throw new IllegalArgumentException("UserConnection is null");
        }
        ProtocolVersion clientVersion = user.getProtocolInfo().protocolVersion();
        ProtocolVersion serverVersion = user.getProtocolInfo().serverProtocolVersion();
        if (clientVersion == null || serverVersion == null) {
            throw new IllegalStateException("ViaVersion protocol versions are not initialized");
        }
        return resolveBackendPacketType(clientVersion, serverVersion, packetName).getId();
    }

    private static ClientboundPacketType resolveBackendPacketType(
            ProtocolVersion clientVersion, ProtocolVersion serverVersion, String packetName) {
        var protocolManager = Via.getManager().getProtocolManager();
        List<ProtocolPathEntry> path =
                protocolManager.getProtocolPath(clientVersion, serverVersion);

        if (path != null && !path.isEmpty()) {
            Protocol<?, ?, ?, ?> endpoint = path.get(path.size() - 1).protocol();
            ClientboundPacketType type = findUnmappedClientboundType(endpoint, packetName);
            if (type != null) {
                return type;
            }
        }

        // Equal-version connections have no translation path. Resolve the
        // backend packet metadata from ViaVersion's registered providers.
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
