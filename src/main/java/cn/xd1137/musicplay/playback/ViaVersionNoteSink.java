package cn.xd1137.musicplay.playback;

import cn.xd1137.musicplay.nbs.NbsSong;
import cn.xd1137.musicplay.nbs.NoteSound;
import com.viaversion.viaversion.api.Via;
import com.viaversion.viaversion.api.connection.UserConnection;
import com.viaversion.viaversion.api.minecraft.Holder;
import com.viaversion.viaversion.api.minecraft.SoundEvent;
import com.viaversion.viaversion.api.protocol.packet.VersionedPacketTransformer;
import com.viaversion.viaversion.api.protocol.version.ProtocolVersion;
import com.viaversion.viaversion.api.type.Types;
import com.viaversion.viaversion.protocols.v1_21_9to1_21_11.packet.ClientboundPackets1_21_11;
import net.raphimc.netminecraft.constants.ConnectionState;
import net.raphimc.viaproxy.proxy.session.ProxyConnection;

import java.util.concurrent.ThreadLocalRandom;

/**
 * Sends vanilla note-block sounds through ViaVersion's protocol translator.
 *
 * The synthetic packet is authored in the 1.21.11 server protocol and translated
 * to each connected player's client protocol by ViaVersion.
 */
public final class ViaVersionNoteSink implements NoteSink {
    private static final int PLAYER_SOUND_SOURCE = 7;
    private static final VersionedPacketTransformer<ClientboundPackets1_21_11, ?> TRANSFORMER =
            Via.getManager().getProtocolManager().createPacketTransformer(
                    ProtocolVersion.v1_21_11, ClientboundPackets1_21_11.class, null);

    private final ProxyConnection proxyConnection;

    public ViaVersionNoteSink(ProxyConnection proxyConnection) {
        this.proxyConnection = proxyConnection;
    }

    @Override
    public void play(NbsSong.Note note) {
        if (proxyConnection.isClosed()
                || proxyConnection.getC2pConnectionState() != ConnectionState.PLAY) {
            return;
        }

        UserConnection user = proxyConnection.getUserConnection();
        if (user == null || !user.isActive()) {
            return;
        }

        Integer entityId = user.getEntityTrackers().stream()
                .filter(tracker -> tracker.hasClientEntityId())
                .map(tracker -> tracker.clientEntityId())
                .findFirst()
                .orElse(null);
        if (entityId == null) {
            return;
        }

        String soundKey = NoteSound.soundKey(note.instrument());
        float volume = NoteSound.volume(note.velocity());
        float pitch = NoteSound.pitch(note.key(), note.finePitch());
        long seed = ThreadLocalRandom.current().nextLong();

        TRANSFORMER.scheduleSend(user, ClientboundPackets1_21_11.SOUND_ENTITY, packet -> {
            packet.write(Types.SOUND_EVENT, Holder.of(new SoundEvent(soundKey, null)));
            packet.write(Types.VAR_INT, PLAYER_SOUND_SOURCE);
            packet.write(Types.VAR_INT, entityId);
            packet.write(Types.FLOAT, volume);
            packet.write(Types.FLOAT, pitch);
            packet.write(Types.LONG, seed);
        });
    }
}
