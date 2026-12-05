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

/**
 * Sends vanilla note-block sounds through the active ViaVersion protocol
 * pipeline. Packet ids are resolved from the connected backend protocol.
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
        // Custom instruments (and instruments not declared vanilla by older NBS
        // formats) have no equivalent vanilla sound and must not crash playback.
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
            System.err.println("[MusicPlay] Cannot dispatch note: ViaVersion UserConnection is null");
            return;
        }
        Channel channel = user.getChannel();
        if (channel == null || !channel.isActive()) {
            System.err.println("[MusicPlay] Cannot dispatch note: ViaVersion channel is inactive");
            return;
        }

        // Entity trackers are owned by ViaVersion's connection pipeline. Read them
        // on the channel event loop to avoid racing login/respawn packet processing.
        channel.eventLoop().execute(() -> {
            if (!channel.isActive() || proxyConnection.isClosed()
                    || proxyConnection.getC2pConnectionState() != ConnectionState.PLAY
                    || !user.isActive()) {
                return;
            }

            Integer entityId = user.getEntityTrackers().stream()
                    .filter(tracker -> tracker.hasClientEntityId())
                    .map(tracker -> tracker.clientEntityId())
                    .findFirst()
                    .orElse(null);
            if (entityId == null) {
                System.err.println("[MusicPlay] Cannot dispatch note: no client entity id is tracked");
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
    }
}
