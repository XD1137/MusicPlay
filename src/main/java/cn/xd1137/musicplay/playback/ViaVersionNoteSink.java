package cn.xd1137.musicplay.playback;

import cn.xd1137.musicplay.nbs.NbsSong;
import cn.xd1137.musicplay.nbs.NoteSound;
import com.viaversion.viaversion.api.connection.UserConnection;
import com.viaversion.viaversion.api.minecraft.Holder;
import com.viaversion.viaversion.api.minecraft.SoundEvent;
import com.viaversion.viaversion.api.type.Types;
import io.netty.channel.Channel;
import net.raphimc.netminecraft.constants.ConnectionState;
import net.raphimc.viaproxy.proxy.session.ProxyConnection;

import java.util.concurrent.ThreadLocalRandom;

/** Sends vanilla note-block sounds using ViaVersion's runtime packet metadata. */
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
                    + ", closed=" + proxyConnection.isClosed() + ")");
            return;
        }
        Channel channel = user.getChannel();
        if (channel == null || !channel.isActive()
                || channel != proxyConnection.getChannel()) {
            System.err.println("[MusicPlay] Cannot dispatch note: backend channel unavailable"
                    + " (proxyConnection@" + identity(proxyConnection)
                    + ", viaChannelActive=" + (channel != null && channel.isActive())
                    + ", channelMatchesBackend=" + (channel == proxyConnection.getChannel()) + ")");
            return;
        }

        try {
            channel.eventLoop().execute(() -> {
                if (proxyConnection.isClosed() || !channel.isActive()
                        || channel != proxyConnection.getChannel()
                        || proxyConnection.getC2pConnectionState() != ConnectionState.PLAY
                        || proxyConnection.getP2sConnectionState() != ConnectionState.PLAY
                        || user.isPendingDisconnect()) {
                    return;
                }

                Integer trackedEntityId = user.getEntityTrackers().stream()
                        .filter(tracker -> tracker.hasClientEntityId())
                        .map(tracker -> tracker.clientEntityId())
                        .findFirst()
                        .orElse(null);
                if (trackedEntityId == null) {
                    PlayerEntityIdTracker tracker =
                            proxyConnection.getPacketHandler(PlayerEntityIdTracker.class);
                    if (tracker != null) {
                        trackedEntityId = tracker.entityId();
                    }
                }
                if (trackedEntityId == null) {
                    System.err.println("[MusicPlay] Cannot dispatch note: no client entity id is tracked"
                            + " (sameProtocol=" + user.getProtocolInfo().protocolVersion().equals(
                            user.getProtocolInfo().serverProtocolVersion())
                            + ", pipelineHasNonBaseProtocols="
                            + user.getProtocolInfo().getPipeline().hasNonBaseProtocols()
                            + ", serverProtocol=" + user.getProtocolInfo().serverProtocolVersion() + ")");
                    return;
                }
                final int entityId = trackedEntityId;

                long seed = ThreadLocalRandom.current().nextLong();
                try {
                    ViaVersionPacketSender.schedule(proxyConnection, "SOUND_ENTITY", packet -> {
                        packet.write(Types.SOUND_EVENT, Holder.of(new SoundEvent(soundKey, null)));
                        packet.write(Types.VAR_INT, PLAYER_SOUND_SOURCE);
                        packet.write(Types.VAR_INT, entityId);
                        packet.write(Types.FLOAT, volume);
                        packet.write(Types.FLOAT, pitch);
                        packet.write(Types.LONG, seed);
                    });
                } catch (Exception e) {
                    System.err.println("[MusicPlay] Failed to send note (sound="
                            + soundKey + "): " + e.getMessage());
                    e.printStackTrace(System.err);
                }
            });
        } catch (RuntimeException e) {
            System.err.println("[MusicPlay] Could not schedule note on backend event loop: " + e);
            e.printStackTrace(System.err);
        }
    }

    private static String identity(Object object) {
        return Integer.toHexString(System.identityHashCode(object));
    }
}
