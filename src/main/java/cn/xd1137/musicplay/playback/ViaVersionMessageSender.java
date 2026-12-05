package cn.xd1137.musicplay.playback;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.viaversion.viaversion.api.Via;
import com.viaversion.viaversion.api.connection.UserConnection;
import com.viaversion.viaversion.api.protocol.packet.VersionedPacketTransformer;
import com.viaversion.viaversion.api.protocol.version.ProtocolVersion;
import com.viaversion.viaversion.api.type.Types;
import com.viaversion.viaversion.protocols.v1_21_9to1_21_11.packet.ClientboundPackets1_21_11;
import net.raphimc.viaproxy.proxy.session.ProxyConnection;

/** Sends system chat feedback using ViaVersion's versioned packet translation. */
public final class ViaVersionMessageSender {
    private static final VersionedPacketTransformer<ClientboundPackets1_21_11, ?> TRANSFORMER =
            Via.getManager().getProtocolManager().createPacketTransformer(
                    ProtocolVersion.v1_21_11, ClientboundPackets1_21_11.class, null);

    private ViaVersionMessageSender() { }

    public static void send(ProxyConnection connection, String message) {
        UserConnection user = connection.getUserConnection();
        if (user == null || !user.isActive() || connection.isClosed()) return;

        JsonElement component = new JsonObject();
        component.addProperty("text", message);
        try {
            TRANSFORMER.scheduleSend(user, ClientboundPackets1_21_11.SYSTEM_CHAT, packet -> {
                packet.write(Types.COMPONENT, component);
                packet.write(Types.BOOLEAN, false);
            });
        } catch (RuntimeException e) {
            System.err.println("[MusicPlay] Failed to send player message: " + e.getMessage());
        }
    }
}
