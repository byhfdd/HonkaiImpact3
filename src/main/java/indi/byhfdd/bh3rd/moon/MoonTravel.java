package indi.byhfdd.bh3rd.moon;

import net.minecraft.block.Block;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.util.ChunkCoordinates;
import net.minecraft.util.MathHelper;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.world.Teleporter;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.DimensionManager;

/** Portal-free travel with a persisted return address and no destructive arrival platform creation. */
public final class MoonTravel {

    private static final String KEY = "Bh3rdMoonTravel";

    private MoonTravel() {}

    public static void useTerminal(EntityPlayerMP player) {
        if (player.ridingEntity != null || player.riddenByEntity != null) {
            player.addChatMessage(new ChatComponentTranslation("message.bh3rd.moon.dismount"));
            return;
        }
        NBTTagCompound data = data(player);
        long now = MinecraftServer.getServer().worldServerForDimension(0).getTotalWorldTime();
        if (data.hasKey("lastUse") && now >= data.getLong("lastUse") && now - data.getLong("lastUse") < 60) {
            player.addChatMessage(new ChatComponentTranslation("message.bh3rd.moon.cooldown"));
            return;
        }
        data.setLong("lastUse", now);
        if (player.dimension == MoonContent.dimensionId) {
            returnToOrigin(player);
        } else {
            data.setTag("origin", MoonReturnPoint.capture(player.dimension, player.posX, player.posY, player.posZ, player.rotationYaw).write());
            if (toBase(player)) {
                giveFieldGuide(player, data);
                player.addChatMessage(new ChatComponentTranslation("message.bh3rd.moon.welcome"));
            }
        }
    }

    public static boolean toBase(EntityPlayerMP player) {
        WorldServer moon = MinecraftServer.getServer().worldServerForDimension(MoonContent.dimensionId);
        double[] position = findSafe(moon, 0, 81, 0);
        if (position == null) {
            player.addChatMessage(new ChatComponentTranslation("message.bh3rd.moon.noLanding"));
            return false;
        }
        transfer(player, moon, position, -38.0F);
        return true;
    }

    private static void giveFieldGuide(EntityPlayerMP player, NBTTagCompound data) {
        if (data.getBoolean("guideGiven")) return;
        net.minecraft.item.ItemStack book = new net.minecraft.item.ItemStack(net.minecraft.init.Items.written_book);
        NBTTagCompound tag = new NBTTagCompound();
        tag.setString("title", "新亚特拉探索手册");
        tag.setString("author", "月球基地档案");
        net.minecraft.nbt.NBTTagList pages = new net.minecraft.nbt.NBTTagList();
        String[] text = {
            "新亚特拉\\n月球探索手册\\n\\n右键月球终端往返。返程保留出发维度与位置。丢失终端时，可通过主控枢纽返回。\\n\\n月球低重力；本区域按有人造空气处理。请自备工具、食物与武器。",
            "基地设备在北侧。\\n\\n先采集月尘矿砂，再在通告板交付委托。负载功率是基地经验，达到40点后可用24月尘将主控升至二级。\\n\\n精炼：残片Θ×8→素体×1；媒介Ω×4→素体×2。完成后由提交者领取。",
            "勘探与回收\\n\\n庇护所及附近废墟有魂钢节点和旧世遗存。月壤可采集月尘。\\n\\n二级主控可修复回收坞和锚点。每个64格采区有16次回收额度，拆装不会恢复。工坊升级提高回收收益，并可召唤马克兔。",
            "遗迹路线\\n\\n沿东侧发光步道前往(192,63,0)终焉陨坑。西侧楼梯可进入地下遗迹。\\n\\n沿西侧斜向步道前往(-144,81,-96)卵形研究遗迹。\\n\\n灾异碑：主控二级，月尘8，三轮真实战斗。胜利后操作石碑领取稀有变体Ξ。",
            "魂钢封贮库\\n\\n素体4→钻石2\\n素体2→末影珍珠2\\n素体8+变体2→下界之星1\\n\\n设施右键打开终端，潜行右键查看帮助。背包空间不足时不扣材料。\\n\\n本维度为Minecraft玩法改编；具体配方、冷却与等级属于模组平衡。"
        };
        for (String page : text) pages.appendTag(new net.minecraft.nbt.NBTTagString(page.replace("\\n", "\n")));
        tag.setTag("pages", pages);
        book.setTagCompound(tag);
        if (!player.inventory.addItemStackToInventory(book)) player.dropPlayerItemWithRandomChoice(book, false);
        data.setBoolean("guideGiven", true);
    }

    public static void returnToOrigin(EntityPlayerMP player) {
        MoonReturnPoint point = MoonReturnPoint.read(data(player).getCompoundTag("origin"));
        if (point != null && point.dimension != MoonContent.dimensionId && DimensionManager.isDimensionRegistered(point.dimension)) {
            WorldServer target = MinecraftServer.getServer().worldServerForDimension(point.dimension);
            double[] position = findSafe(target, point.x, point.y, point.z);
            if (position != null) {
                transfer(player, target, position, point.yaw);
                player.addChatMessage(new ChatComponentTranslation("message.bh3rd.moon.returned"));
                return;
            }
        }
        WorldServer earth = MinecraftServer.getServer().worldServerForDimension(0);
        ChunkCoordinates spawn = player.getBedLocation(0);
        if (spawn == null) spawn = earth.getSpawnPoint();
        double[] position = findSafe(earth, spawn.posX, spawn.posY, spawn.posZ);
        if (position == null) {
            ChunkCoordinates worldSpawn = earth.getSpawnPoint();
            int top = earth.getTopSolidOrLiquidBlock(worldSpawn.posX, worldSpawn.posZ);
            position = findSafe(earth, worldSpawn.posX, top, worldSpawn.posZ);
        }
        if (position == null) {
            player.addChatMessage(new ChatComponentTranslation("message.bh3rd.moon.noLanding"));
            return;
        }
        transfer(player, earth, position, 0.0F);
        player.addChatMessage(new ChatComponentTranslation("message.bh3rd.moon.returned"));
    }

    private static NBTTagCompound data(EntityPlayer player) {
        NBTTagCompound root = player.getEntityData();
        if (!root.hasKey(EntityPlayer.PERSISTED_NBT_TAG)) root.setTag(EntityPlayer.PERSISTED_NBT_TAG, new NBTTagCompound());
        NBTTagCompound persisted = root.getCompoundTag(EntityPlayer.PERSISTED_NBT_TAG);
        if (!persisted.hasKey(KEY)) persisted.setTag(KEY, new NBTTagCompound());
        return persisted.getCompoundTag(KEY);
    }

    private static double[] findSafe(WorldServer world, double x, double y, double z) {
        int cx = MathHelper.floor_double(x), cz = MathHelper.floor_double(z);
        int cy = MathHelper.clamp_int(MathHelper.floor_double(y), 2, 252);
        for (int radius = 0; radius <= 8; radius++) {
            for (int dx = -radius; dx <= radius; dx++) {
                for (int dz = -radius; dz <= radius; dz++) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != radius) continue;
                    int px = cx + dx, pz = cz + dz;
                    world.getChunkFromBlockCoords(px, pz);
                    for (int delta = 0; delta <= 16; delta++) {
                        int py = cy + (delta % 2 == 0 ? delta / 2 : -(delta + 1) / 2);
                        if (py < 2 || py > 252) continue;
                        Block floor = world.getBlock(px, py - 1, pz);
                        if (floor.getMaterial().blocksMovement() && !floor.getMaterial().isLiquid()
                            && floor != Blocks.cactus && clear(world, px, py, pz) && clear(world, px, py + 1, pz)
                            && world.func_147461_a(AxisAlignedBB.getBoundingBox(px + .2D, py + .05D,
                                pz + .2D, px + .8D, py + 1.85D, pz + .8D)).isEmpty()) {
                            return new double[] { px + 0.5D, py + 0.05D, pz + 0.5D };
                        }
                    }
                }
            }
        }
        return null;
    }

    private static boolean clear(WorldServer world, int x, int y, int z) {
        Block block = world.getBlock(x, y, z);
        return !block.getMaterial().blocksMovement() && !block.getMaterial().isLiquid() && block != Blocks.fire;
    }

    private static void transfer(EntityPlayerMP player, WorldServer target, double[] position, float yaw) {
        player.closeScreen();
        if (player.dimension != target.provider.dimensionId) {
            int oldDimension = player.dimension;
            MinecraftServer.getServer().getConfigurationManager().transferPlayerToDimension(player,
                target.provider.dimensionId, new LandingTeleporter(target, position, yaw));
            // The vanilla End-return branch skips Teleporter.placeInPortal and entity spawning.
            if (oldDimension == 1) {
                player.setLocationAndAngles(position[0], position[1], position[2], yaw, 0.0F);
                target.spawnEntityInWorld(player);
            }
        }
        player.motionX = player.motionY = player.motionZ = 0.0D;
        player.fallDistance = 0.0F;
        player.timeUntilPortal = 100;
        player.playerNetServerHandler.setPlayerLocation(position[0], position[1], position[2], yaw, 0.0F);
    }

    private static final class LandingTeleporter extends Teleporter {

        private final double[] position;
        private final float yaw;

        private LandingTeleporter(WorldServer world, double[] position, float yaw) {
            super(world);
            this.position = position;
            this.yaw = yaw;
        }

        @Override
        public void placeInPortal(Entity entity, double x, double y, double z, float oldYaw) {
            entity.setLocationAndAngles(position[0], position[1], position[2], yaw, 0.0F);
            entity.motionX = entity.motionY = entity.motionZ = 0.0D;
            entity.fallDistance = 0.0F;
        }
    }
}
