package cn.xd1137.musicplay.playback;

import com.viaversion.viaversion.api.connection.UserConnection;
import com.viaversion.viaversion.libs.gson.JsonObject;
import com.viaversion.viaversion.api.type.Types;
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
        JsonObject component = new JsonObject();
        component.addProperty("text", message);
        try {
            ViaVersionPacketSender.schedule(connection, "SYSTEM_CHAT", packet -> {
                packet.write(Types.COMPONENT, component);
                packet.write(Types.BOOLEAN, false);
            });
        } catch (Exception e) {
            System.err.println("[MusicPlay] Failed to send player message (proxyConnection@"
                    + identity(connection)
                    + (user == null ? ", userConnection=null" : ", client="
                    + user.getProtocolInfo().protocolVersion()
                    + ", server=" + user.getProtocolInfo().serverProtocolVersion())
                    + "): " + e.getMessage());
            e.printStackTrace(System.err);
        }
    }

    private static String identity(Object object) {
        return Integer.toHexString(System.identityHashCode(object));
    }
}
