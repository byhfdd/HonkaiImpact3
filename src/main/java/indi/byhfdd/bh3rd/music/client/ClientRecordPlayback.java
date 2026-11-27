package indi.byhfdd.bh3rd.music.client;

import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import indi.byhfdd.bh3rd.music.BlockRecordPlayer;
import indi.byhfdd.bh3rd.music.MusicTrack;
import indi.byhfdd.bh3rd.music.TileRecordPlayer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.audio.ISound;
import net.minecraft.client.audio.MovingSound;
import net.minecraft.client.audio.SoundEventAccessorComposite;
import net.minecraft.entity.Entity;

import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.Map;

@SideOnly(Side.CLIENT)
public final class ClientRecordPlayback {

    private static final double HEARING_RADIUS = 32.0;
    private static final Map<TileRecordPlayer, Playback> ACTIVE = new IdentityHashMap<>();

    public static void init() {
        FMLCommonHandler.instance().bus().register(new ClientRecordPlayback());
    }

    public static boolean hasSound(MusicTrack track) {
        SoundEventAccessorComposite event = Minecraft.getMinecraft().getSoundHandler().getSound(track.sound());
        return event != null && event.func_148721_a() > 0;
    }

    public static void sync(TileRecordPlayer tile) {
        Playback previous = ACTIVE.get(tile);
        MusicTrack track = tile.playing();
        if (previous != null && previous.track == track && previous.revision == tile.playbackRevision()) return;
        if (previous != null) previous.stop();
        if (track == null) ACTIVE.remove(tile);
        else ACTIVE.put(tile, new Playback(track, tile.playbackRevision()));
    }

    @SubscribeEvent
    public void onTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END || ACTIVE.isEmpty()) return;
        Minecraft mc = Minecraft.getMinecraft();
        Iterator<Map.Entry<TileRecordPlayer, Playback>> iterator = ACTIVE.entrySet().iterator();
        while (iterator.hasNext()) {
            Map.Entry<TileRecordPlayer, Playback> entry = iterator.next();
            TileRecordPlayer tile = entry.getKey();
            Playback playback = entry.getValue();
            if (mc.theWorld == null || tile.getWorldObj() != mc.theWorld || tile.isInvalid()
                || BlockRecordPlayer.at(mc.theWorld, tile.xCoord, tile.yCoord, tile.zCoord) != tile) {
                playback.stop();
                iterator.remove();
                continue;
            }
            Entity listener = mc.renderViewEntity;
            if (playback.sound == null && listener != null
                && listener.getDistanceSq(tile.xCoord + .5, tile.yCoord + .5, tile.zCoord + .5) < HEARING_RADIUS * HEARING_RADIUS
                && hasSound(playback.track)) {
                playback.sound = new RecordSound(playback.track, tile);
                mc.getSoundHandler().playSound(playback.sound);
            }
        }
    }

    private static final class Playback {

        private final MusicTrack track;
        private final int revision;
        private RecordSound sound;

        private Playback(MusicTrack track, int revision) {
            this.track = track;
            this.revision = revision;
        }

        private void stop() {
            if (sound != null) Minecraft.getMinecraft().getSoundHandler().stopSound(sound);
        }
    }

    private static final class RecordSound extends MovingSound {

        private RecordSound(MusicTrack track, TileRecordPlayer tile) {
            super(track.sound());
            xPosF = tile.xCoord + .5F;
            yPosF = tile.yCoord + .5F;
            zPosF = tile.zCoord + .5F;
            // Apply distance directly because the original music pack contains stereo streams.
            field_147666_i = ISound.AttenuationType.NONE;
            update();
        }

        @Override
        public void update() {
            Entity listener = Minecraft.getMinecraft().renderViewEntity;
            volume = listener == null ? 0.0F : (float) Math.max(0.0,
                1.0 - Math.sqrt(listener.getDistanceSq(xPosF, yPosF, zPosF)) / HEARING_RADIUS);
        }
    }
}
