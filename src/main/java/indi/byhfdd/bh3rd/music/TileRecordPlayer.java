package indi.byhfdd.bh3rd.music;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import indi.byhfdd.bh3rd.Main;
import indi.byhfdd.bh3rd.item.DiscCore;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.nbt.NBTTagString;
import net.minecraft.network.NetworkManager;
import net.minecraft.network.Packet;
import net.minecraft.network.play.server.S35PacketUpdateTileEntity;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.ChatComponentTranslation;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

public final class TileRecordPlayer extends TileEntity {

    private static final int CLIENT_START_GRACE_TICKS = 5;
    private final RecordLibrary library = new RecordLibrary();
    private List<MusicTrack> tracks = Collections.emptyList();
    private MusicTrack playing;
    private long playbackEndsAt;
    private int playbackRevision;

    public List<MusicTrack> tracks() { return tracks; }
    public MusicTrack playing() { return playing; }
    public int playbackRevision() { return playbackRevision; }

    boolean canUse(EntityPlayer player) {
        return worldObj != null && !isInvalid() && player.isEntityAlive() && player.worldObj == worldObj
            && player.getDistanceSq(xCoord + .5, yCoord + .5, zCoord + .5) <= 64.0
            && worldObj.blockExists(xCoord, yCoord, zCoord) && worldObj.getTileEntity(xCoord, yCoord, zCoord) == this;
    }

    void insert(EntityPlayer player, ItemStack held) {
        if (!canUse(player) || worldObj.isRemote || held != player.getHeldItem()) return;
        MusicTrack track = DiscCore.trackOf(held);
        if (track == null || held.stackSize <= 0) return;
        if (!library.store(held)) {
            player.addChatComponentMessage(new ChatComponentTranslation("message.bh3rd.record_player.duplicate"));
            return;
        }
        if (!player.capabilities.isCreativeMode) {
            if (--held.stackSize == 0) player.inventory.setInventorySlotContents(player.inventory.currentItem, null);
            player.inventory.markDirty();
        }
        tracks = Collections.unmodifiableList(library.tracks());
        markDirty();
        updateClients();
        player.addChatComponentMessage(new ChatComponentTranslation("message.bh3rd.record_player.added",
            new ChatComponentTranslation(track.titleKey())));
    }

    boolean play(int index) {
        if (index < 0 || index >= tracks.size()) return false;
        MusicTrack next = tracks.get(index);
        if (playing != next) {
            playing = next;
            playbackEndsAt = worldObj.getTotalWorldTime() + next.durationTicks() + CLIENT_START_GRACE_TICKS;
            playbackRevision++;
            updateClients();
        }
        return true;
    }

    void stop() {
        if (playing == null) return;
        playing = null;
        playbackRevision++;
        updateClients();
    }

    @Override
    public void updateEntity() {
        if (!worldObj.isRemote && playing != null && worldObj.getTotalWorldTime() >= playbackEndsAt) stop();
    }

    void dropDiscs() {
        for (ItemStack disc : library.removeAll()) {
            EntityItem dropped = new EntityItem(worldObj, xCoord + .5, yCoord + .5, zCoord + .5, disc);
            dropped.delayBeforeCanPickup = 10;
            worldObj.spawnEntityInWorld(dropped);
        }
        tracks = Collections.emptyList();
    }

    private void updateClients() {
        worldObj.markBlockForUpdate(xCoord, yCoord, zCoord);
    }

    @Override
    public void writeToNBT(NBTTagCompound tag) {
        super.writeToNBT(tag);
        tag.setTag("Discs", library.serialize());
    }

    @Override
    public void readFromNBT(NBTTagCompound tag) {
        super.readFromNBT(tag);
        library.deserialize(tag.getTagList("Discs", 10));
        tracks = Collections.unmodifiableList(library.tracks());
        playing = null;
    }

    @Override
    public Packet getDescriptionPacket() {
        NBTTagCompound tag = new NBTTagCompound();
        NBTTagList ids = new NBTTagList();
        for (MusicTrack track : tracks) ids.appendTag(new NBTTagString(track.id()));
        tag.setTag("Tracks", ids);
        if (playing != null) tag.setString("Playing", playing.id());
        tag.setInteger("PlaybackRevision", playbackRevision);
        return new S35PacketUpdateTileEntity(xCoord, yCoord, zCoord, 0, tag);
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void onDataPacket(NetworkManager net, S35PacketUpdateTileEntity packet) {
        NBTTagCompound tag = packet.func_148857_g();
        if (tag == null) return;
        NBTTagList ids = tag.getTagList("Tracks", 8);
        List<MusicTrack> received = new ArrayList<>();
        Set<MusicTrack> seen = EnumSet.noneOf(MusicTrack.class);
        for (int i = 0; i < ids.tagCount(); i++) {
            MusicTrack track = MusicTrack.byId(ids.getStringTagAt(i));
            if (track != null && seen.add(track)) received.add(track);
        }
        tracks = Collections.unmodifiableList(received);
        MusicTrack current = MusicTrack.byId(tag.getString("Playing"));
        playing = seen.contains(current) ? current : null;
        playbackRevision = tag.getInteger("PlaybackRevision");
        Main.proxy.onRecordPlayerChanged(this);
    }
}
