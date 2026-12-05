package cn.xd1137.musicplay.playback;

import cn.xd1137.musicplay.nbs.NbsSong;
import cn.xd1137.musicplay.nbs.NoteSound;
import com.viaversion.viaversion.api.connection.UserConnection;
import com.viaversion.viaversion.api.minecraft.Holder;
import com.viaversion.viaversion.api.minecraft.SoundEvent;
import com.viaversion.viaversion.api.protocol.packet.State;
import com.viaversion.viaversion.api.type.Types;
import io.netty.channel.Channel;
import net.raphimc.netminecraft.constants.ConnectionState;
import net.raphimc.viaproxy.proxy.session.ProxyConnection;

import java.util.concurrent.ThreadLocalRandom;

/**
 * Sends vanilla note-block sounds through ViaVersion's dynamically resolved
 * backend packet types and protocol pipeline.
 */
public final class ViaVersionNoteSink implements NoteSink {
    private static final int PLAYER_SOUND_SOURCE = 7;

    private final ProxyConnection proxyConnection;
    private final int vanillaInstrumentCount;

    public ViaVersionNoteSink(ProxyConnection proxyConnection, int vanillaInstrumentCount) {
        this.proxyConnection = proxyConnection;
        this.vanillaInstrumentCount = vanillaInstrumentCount;
    }

    @Override
    public void play(NbsSong.Note note) {
        if (!NoteSound.isVanillaInstrument(note.instrument(), vanillaInstrumentCount)) return;

        final String soundKey;
        try {
            soundKey = NoteSound.soundKey(note.instrument());
        } catch (IllegalArgumentException ignored) {
            return;
        }
        final float volume = NoteSound.volume(note.velocity());
        final float pitch = NoteSound.pitch(note.key(), note.finePitch());

        UserConnection user = proxyConnection.getUserConnection();
        if (user == null) {
            System.err.println("[MusicPlay] Cannot dispatch note: ViaVersion UserConnection is null"
                    + " (proxyConnection@" + identity(proxyConnection)
                    + ", closed=" + proxyConnection.isClosed()
                    + ", c2pActive=" + proxyConnection.getC2P().isActive()
                    + ", c2pState=" + proxyConnection.getC2pConnectionState()
                    + ", p2sState=" + proxyConnection.getP2sConnectionState() + ")");
            return;
        }
        Channel channel = user.getChannel();
        if (channel == null || !channel.isActive() || !user.isActive()) {
            System.err.println("[MusicPlay] Cannot dispatch note: Via connection unavailable"
                    + " (proxyConnection@" + identity(proxyConnection)
                    + ", proxyClosed=" + proxyConnection.isClosed()
                    + ", userConnection@" + identity(user)
                    + ", viaChannel@" + identity(channel)
                    + ", backendChannel@" + identity(proxyConnection.getChannel())
                    + ", viaChannelMatchesBackend=" + (channel == proxyConnection.getChannel())
                    + ", viaPendingDisconnect=" + user.isPendingDisconnect()
                    + ", viaActive=" + user.isActive()
                    + ", viaChannelPresent=" + (channel != null)
                    + ", viaChannelActive=" + (channel != null && channel.isActive())
                    + ", c2pActive=" + proxyConnection.getC2P().isActive()
                    + ", c2pState=" + proxyConnection.getC2pConnectionState()
                    + ", p2sState=" + proxyConnection.getP2sConnectionState()
                    + ", clientProtocol=" + user.getProtocolInfo().protocolVersion()
                    + ", serverProtocol=" + user.getProtocolInfo().serverProtocolVersion()
                    + ", clientState=" + user.getProtocolInfo().getClientState()
                    + ", serverState=" + user.getProtocolInfo().getServerState()
                    + ", sound=" + soundKey + ")");
            return;
        }

        // Entity trackers are owned by ViaVersion's connection pipeline. Read them
        // on the channel event loop to avoid racing login/respawn packet processing.
        try {
            channel.eventLoop().execute(() -> {
                if (!channel.isActive() || proxyConnection.isClosed()
                        || proxyConnection.getC2pConnectionState() != ConnectionState.PLAY
                        || !user.isActive()
                        || user.getProtocolInfo().getClientState() != State.PLAY
                        || user.getProtocolInfo().getServerState() != State.PLAY) {
                    System.err.println("[MusicPlay] Cannot dispatch note on event loop"
                            + " (proxyConnection@" + identity(proxyConnection)
                            + ", proxyClosed=" + proxyConnection.isClosed()
                            + ", viaActive=" + user.isActive()
                            + ", viaChannelActive=" + channel.isActive()
                            + ", c2pState=" + proxyConnection.getC2pConnectionState()
                            + ", p2sState=" + proxyConnection.getP2sConnectionState()
                            + ", clientProtocol=" + user.getProtocolInfo().protocolVersion()
                            + ", serverProtocol=" + user.getProtocolInfo().serverProtocolVersion()
                            + ", clientState=" + user.getProtocolInfo().getClientState()
                            + ", serverState=" + user.getProtocolInfo().getServerState()
                            + ", sound=" + soundKey + ")");
                    return;
                }

                Integer entityId = user.getEntityTrackers().stream()
                        .filter(tracker -> tracker.hasClientEntityId())
                        .map(tracker -> tracker.clientEntityId())
                        .findFirst()
                        .orElse(null);
                if (entityId == null) {
                    System.err.println("[MusicPlay] Cannot dispatch note: no client entity id is tracked"
                            + " (serverProtocol=" + user.getProtocolInfo().serverProtocolVersion() + ")");
                    return;
                }

                long seed = ThreadLocalRandom.current().nextLong();
                try {
                    ViaVersionPacketSender.schedule(user, "SOUND_ENTITY", packet -> {
                        packet.write(Types.SOUND_EVENT, Holder.of(new SoundEvent(soundKey, null)));
                        packet.write(Types.VAR_INT, PLAYER_SOUND_SOURCE);
                        packet.write(Types.VAR_INT, entityId);
                        packet.write(Types.FLOAT, volume);
                        packet.write(Types.FLOAT, pitch);
                        packet.write(Types.LONG, seed);
                    });
                } catch (Exception e) {
                    System.err.println("[MusicPlay] Failed to send note (client="
                            + user.getProtocolInfo().protocolVersion()
                            + ", server=" + user.getProtocolInfo().serverProtocolVersion()
                            + ", sound=" + soundKey + "): " + e.getMessage());
                    e.printStackTrace(System.err);
                }
            });
        } catch (RuntimeException e) {
            System.err.println("[MusicPlay] Could not schedule note on ViaVersion event loop: " + e);
            e.printStackTrace(System.err);
        }
    }

    private static String identity(Object object) {
        return Integer.toHexString(System.identityHashCode(object));
    }
}