package indi.byhfdd.bh3rd.moon.machine;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.world.World;
import net.minecraft.world.WorldSavedData;

/** Shared lunar base progress and geographically finite salvage, retained when blocks are replaced. */
public class MoonBaseData extends WorldSavedData {

    public static final String DATA_ID = "bh3rd_moon_base";
    public static final int MAX_LEVEL = 5;
    public static final int SALVAGE_LIMIT = 16;
    private static final int[] UPGRADE_LOAD = { 0, 40, 140, 320, 640, 640 };
    private int level = 1;
    private int load;
    private int workshop;
    private NBTTagCompound salvage = new NBTTagCompound();
    private NBTTagCompound players = new NBTTagCompound();

    public MoonBaseData() {
        this(DATA_ID);
    }

    public MoonBaseData(String name) {
        super(name);
    }

    public static MoonBaseData get(World world) {
        MoonBaseData data = (MoonBaseData) world.mapStorage.loadData(MoonBaseData.class, DATA_ID);
        if (data == null) {
            data = new MoonBaseData();
            world.mapStorage.setData(DATA_ID, data);
        }
        return data;
    }

    public int getLevel() {
        return level;
    }

    public int getLoad() {
        return load;
    }

    public int getWorkshopLevel() {
        return workshop;
    }

    public static int upgradeLoad(int level) {
        return UPGRADE_LOAD[Math.max(0, Math.min(MAX_LEVEL, level))];
    }

    public boolean canUpgrade() {
        return level < MAX_LEVEL && load >= upgradeLoad(level);
    }

    public void upgrade() {
        if (canUpgrade()) {
            level++;
            markDirty();
        }
    }

    public boolean canUpgradeWorkshop() {
        return workshop < 4 && workshop + 1 < level;
    }

    public void upgradeWorkshop() {
        if (canUpgradeWorkshop()) {
            workshop++;
            markDirty();
        }
    }

    public void addLoad(int amount) {
        if (amount > 0) {
            load = (int) Math.min(1000000L, (long) load + amount);
            markDirty();
        }
    }

    public static String salvageKey(int dimension, int x, int z) {
        return dimension + ":" + (x >> 6) + ":" + (z >> 6);
    }

    public int salvageRemaining(int dimension, int x, int z) {
        return Math.max(0, SALVAGE_LIMIT - salvage.getInteger(salvageKey(dimension, x, z)));
    }

    public boolean takeSalvage(int dimension, int x, int z) {
        String key = salvageKey(dimension, x, z);
        int used = salvage.getInteger(key);
        if (used >= SALVAGE_LIMIT) return false;
        salvage.setInteger(key, used + 1);
        markDirty();
        return true;
    }

    public int commissionsRemaining(String player, long day) {
        NBTTagCompound state = players.getCompoundTag(player);
        return state.getLong("commissionDay") == day ? Math.max(0, 3 - state.getInteger("commissions")) : 3;
    }

    public void finishCommission(String player, long day) {
        NBTTagCompound state = players.getCompoundTag(player);
        int count = state.getLong("commissionDay") == day ? state.getInteger("commissions") : 0;
        state.setLong("commissionDay", day);
        state.setInteger("commissions", Math.min(3, count + 1));
        players.setTag(player, state);
        markDirty();
    }

    public long challengeReadyAt(String player) {
        return players.getCompoundTag(player).getLong("challengeReady");
    }

    public void reserveChallenge(String player, long until) {
        NBTTagCompound state = players.getCompoundTag(player);
        state.setLong("challengeReady", until);
        players.setTag(player, state);
        markDirty();
    }

    public void bindRobot(String player, String entity) {
        NBTTagCompound state = players.getCompoundTag(player);
        state.setString("robot", entity);
        players.setTag(player, state);
        markDirty();
    }

    public boolean isCurrentRobot(String player, String entity) {
        return entity.equals(players.getCompoundTag(player).getString("robot"));
    }

    @Override
    public void readFromNBT(NBTTagCompound tag) {
        level = Math.max(1, Math.min(MAX_LEVEL, tag.getInteger("level")));
        load = Math.max(0, Math.min(1000000, tag.getInteger("load")));
        workshop = Math.max(0, Math.min(4, tag.getInteger("workshop")));
        salvage = tag.getCompoundTag("salvage");
        players = tag.getCompoundTag("players");
    }

    @Override
    public void writeToNBT(NBTTagCompound tag) {
        tag.setInteger("level", level);
        tag.setInteger("load", load);
        tag.setInteger("workshop", workshop);
        tag.setTag("salvage", salvage);
        tag.setTag("players", players);
    }
}
