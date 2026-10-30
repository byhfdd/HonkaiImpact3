package indi.byhfdd.bh3rd.moon.machine;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

import indi.byhfdd.bh3rd.moon.MoonContent;
import indi.byhfdd.bh3rd.moon.MoonTravel;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.monster.EntitySkeleton;
import net.minecraft.entity.monster.EntitySpider;
import net.minecraft.entity.monster.EntityZombie;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.potion.Potion;
import net.minecraft.potion.PotionEffect;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.ChatComponentText;
import net.minecraft.world.EnumDifficulty;

/** Server-authoritative facilities. Vanilla container buttons carry every interaction. */
public class TileMoonMachine extends TileEntity {

    public static final int CHALLENGE_COOLDOWN = 12000;
    private int ticksLeft;
    private int pendingBlanks;
    private String refiningOwner = "";
    private boolean repaired;
    private long nextUse;
    private String trialId = "";
    private String trialOwner = "";
    private int trialWave;
    private int trialState; // 0 idle, 1 active, 2 reward ready
    private int absentSeconds;
    private long trialStarted;
    private final Set<String> trialMobs = new HashSet<String>();

    public int type() {
        return Math.max(0, Math.min(7, getBlockMetadata()));
    }

    public boolean usable(EntityPlayer player) {
        return worldObj != null && !isInvalid() && worldObj.getTileEntity(xCoord, yCoord, zCoord) == this
            && player.worldObj == worldObj
            && player.getDistanceSq(xCoord + 0.5D, yCoord + 0.5D, zCoord + 0.5D) <= 64.0D;
    }

    public void perform(EntityPlayer player, int action) {
        if (worldObj.isRemote || !usable(player) || action < 0 || action > 2) return;
        if (worldObj.provider.dimensionId != MoonContent.dimensionId) {
            tell(player, "设备需要月球基地网络，请在新亚特拉使用。");
            return;
        }
        MoonBaseData data = MoonBaseData.get(worldObj);
        switch (type()) {
            case 0:
                if (action == 1 && player instanceof EntityPlayerMP) {
                    player.closeScreen();
                    MoonTravel.returnToOrigin((EntityPlayerMP) player);
                    return;
                }
                if (action != 0) return;
                if (!data.canUpgrade()) {
                    tell(player, data.getLevel() >= 5 ? "主控枢纽已达最高等级。"
                        : "负载功率不足：完成委托、精炼或灾异挑战积累基地经验。下一等级需要 "
                            + MoonBaseData.upgradeLoad(data.getLevel()) + " 点。");
                } else if (trade(player, cost(MoonContent.moonDust, 24 * data.getLevel()))) {
                    data.upgrade();
                    tell(player, "基地升级成功！主控枢纽等级 " + data.getLevel());
                }
                break;
            case 1:
                commission(player, data, action);
                break;
            case 2:
                refine(player, data, action);
                break;
            case 3:
                workshop(player, data, action);
                break;
            case 4:
                redeem(player, action);
                break;
            case 5:
                recovery(player, data, action);
                break;
            case 6:
                anchor(player, data, action);
                break;
            case 7:
                challenge(player, data, action);
                break;
            default:
                break;
        }
        markDirty();
    }

    private void commission(EntityPlayer player, MoonBaseData data, int action) {
        long day = worldObj.getTotalWorldTime() / 24000L;
        String owner = player.getUniqueID().toString();
        if (data.commissionsRemaining(owner, day) <= 0) {
            tell(player, "本轮委托已完成（每个游戏日最多三次）。");
            return;
        }
        boolean done;
        if (action == 0) {
            done = trade(player, cost(MoonContent.souliumFragment, 8), stack(MoonContent.moonDust, 12),
                stack(MoonContent.souliumMedium, 2));
        } else if (action == 1) {
            done = trade(player, cost(MoonContent.relicFragment, 4), stack(MoonContent.moonDust, 20),
                stack(MoonContent.salvageCircuit, 1));
        } else {
            done = trade(player, cost(MoonContent.moonDust, 32), stack(MoonContent.souliumFragment, 6));
        }
        if (done) {
            data.finishCommission(owner, day);
            data.addLoad(action == 1 ? 20 : 12);
            tell(player, "委托已完成，资源已入背包。基地负载功率提升。");
        }
    }

    private void refine(EntityPlayer player, MoonBaseData data, int action) {
        if (pendingBlanks > 0) {
            if (!player.getUniqueID().toString().equals(refiningOwner)) {
                tell(player, "该解析序列属于另一位舰长，请等待其领取。");
            } else if (ticksLeft > 0) {
                tell(player, "正在精炼，还需 " + ((ticksLeft + 19) / 20) + " 秒。");
            } else if (trade(player, new ItemStack[0], stack(MoonContent.souliumBlank, pendingBlanks))) {
                data.addLoad(4 * pendingBlanks);
                pendingBlanks = 0;
                refiningOwner = "";
                tell(player, "精炼完成，魂钢素体已入背包。");
            }
            return;
        }
        Item material = action == 0 ? MoonContent.souliumFragment
            : action == 1 ? MoonContent.souliumMedium : MoonContent.souliumVariant;
        int count = action == 0 ? 8 : action == 1 ? 4 : 1;
        if (trade(player, cost(material, count))) {
            pendingBlanks = action == 0 ? 1 : action == 1 ? 2 : 4;
            refiningOwner = player.getUniqueID().toString();
            ticksLeft = 20 * Math.max(5, 20 - 2 * data.getLevel());
            tell(player, "解析序列已启动，完成后再次操作领取。主控等级越高，精炼越快。");
        }
    }

    private void workshop(EntityPlayer player, MoonBaseData data, int action) {
        if (action == 1) {
            for (Entity entity : worldObj.loadedEntityList) {
                if (entity instanceof EntityMarkTwo && ((EntityMarkTwo) entity).isOwner(player) && !entity.isDead) {
                    ((EntityMarkTwo) entity).bindOwner(player);
                    tell(player, "马克兔已返回你的身边。");
                    return;
                }
            }
            if (trade(player, cost(MoonContent.moonDust, 4))) {
                EntityMarkTwo robot = new EntityMarkTwo(worldObj);
                robot.bindOwner(player);
                if (!worldObj.spawnEntityInWorld(robot)) {
                    player.inventory.addItemStackToInventory(stack(MoonContent.moonDust, 4));
                    tell(player, "马克兔暂时无法部署，材料已退回。");
                    return;
                }
                player.addPotionEffect(new PotionEffect(Potion.nightVision.id, 6000, 0));
                player.addPotionEffect(new PotionEffect(Potion.digSpeed.id, 1200, Math.min(2, data.getWorkshopLevel())));
                tell(player, "马克兔已部署！它会跟随、提示附近资源并保护你；附加五分钟夜视、一分钟采掘加速。");
            }
            return;
        }
        if (action != 0) return;
        if (!data.canUpgradeWorkshop()) {
            tell(player, "工坊等级受主控枢纽限制（最高四级），请先升级基地。");
        } else if (trade(player, new ItemStack[] {
            stack(MoonContent.souliumFragment, 4 * (data.getWorkshopLevel() + 1)),
            stack(MoonContent.moonDust, 8 * (data.getWorkshopLevel() + 1)) })) {
            data.upgradeWorkshop();
            tell(player, "工坊升级成功：回收坞每次回收的魂钢残片增加，勘探辅助增强。");
        }
    }

    private void redeem(EntityPlayer player, int action) {
        if (action == 0) {
            trade(player, cost(MoonContent.souliumBlank, 4), new ItemStack(Items.diamond, 2));
        } else if (action == 1) {
            trade(player, cost(MoonContent.souliumBlank, 2), new ItemStack(Items.ender_pearl, 2));
        } else {
            trade(player, new ItemStack[] { stack(MoonContent.souliumBlank, 8), stack(MoonContent.souliumVariant, 2) },
                new ItemStack(Items.nether_star));
        }
    }

    private void recovery(EntityPlayer player, MoonBaseData data, int action) {
        if (action == 2) {
            if (repaired && player instanceof EntityPlayerMP) {
                player.closeScreen();
                MoonTravel.toBase((EntityPlayerMP) player);
            } else tell(player, "回收坞尚未修复。");
            return;
        }
        if (!repaired) {
            if (data.getLevel() < 2) {
                tell(player, "需要主控枢纽二级后才能修复回收坞。");
            } else if (trade(player, cost(MoonContent.moonDust, 16))) {
                repaired = true;
                tell(player, "回收坞已修复。该采区共有十六次回收额度，拆装设备不会恢复资源。");
            }
            return;
        }
        if (worldObj.getTotalWorldTime() < nextUse) {
            tell(player, "回收装置仍在冷却。");
            return;
        }
        if (data.salvageRemaining(worldObj.provider.dimensionId, xCoord, zCoord) <= 0) {
            tell(player, "该采区资源已经耗尽，请探索其他采区。");
            return;
        }
        ItemStack product = action == 1 ? stack(MoonContent.souliumMedium, 1)
            : stack(MoonContent.souliumFragment, 2 + data.getWorkshopLevel());
        if (trade(player, cost(MoonContent.moonDust, 2), product)) {
            data.takeSalvage(worldObj.provider.dimensionId, xCoord, zCoord);
            nextUse = worldObj.getTotalWorldTime() + 100L;
            tell(player, "回收完成。采区剩余额度：" + data.salvageRemaining(worldObj.provider.dimensionId, xCoord, zCoord));
        }
    }

    private void anchor(EntityPlayer player, MoonBaseData data, int action) {
        if (action != 0) return;
        if (!repaired) {
            if (data.getLevel() < 2) tell(player, "主控枢纽达到二级后可修复基站锚点。");
            else if (trade(player, cost(MoonContent.moonDust, 8))) {
                repaired = true;
                tell(player, "锚点修复完成，下一次操作即可返回庇护所。");
            }
        } else if (player instanceof EntityPlayerMP) {
            player.closeScreen();
            MoonTravel.toBase((EntityPlayerMP) player);
        }
    }

    private void challenge(EntityPlayer player, MoonBaseData data, int action) {
        String owner = player.getUniqueID().toString();
        if (trialState != 0) {
            if (!owner.equals(trialOwner)) {
                tell(player, "灾异之碑正由另一位舰长使用。");
            } else if (action == 1 && trialState == 1) {
                cancelTrial();
                tell(player, "挑战已放弃，本轮冷却保留。");
            } else if (trialState == 2 && trade(player, new ItemStack[0], stack(MoonContent.souliumVariant, 1),
                stack(MoonContent.relicFragment, 3), stack(MoonContent.moonDust, 24))) {
                    data.addLoad(40);
                    clearTrial();
                    tell(player, "三轮灾异挑战完成！已获得魂钢变体、旧世遗存与基地经验。");
                } else if (trialState == 1) {
                    tell(player, "挑战进行中：第 " + trialWave + "/3 波，剩余 " + trialMobs.size() + " 个目标。");
                }
            return;
        }
        if (action != 0) return;
        if (worldObj.difficultySetting == EnumDifficulty.PEACEFUL) {
            tell(player, "和平难度无法启动战斗挑战，请在其他难度下挑战。");
            return;
        }
        if (data.getLevel() < 2) {
            tell(player, "灾异挑战需要主控枢纽二级。");
            return;
        }
        long time = worldObj.getTotalWorldTime();
        if (data.challengeReadyAt(owner) > time) {
            tell(player, "灾异之碑冷却中，还需 " + ((data.challengeReadyAt(owner) - time + 19) / 20) + " 秒。");
            return;
        }
        if (trade(player, cost(MoonContent.moonDust, 8))) {
            trialId = UUID.randomUUID().toString();
            trialOwner = owner;
            trialStarted = time;
            trialState = 1;
            trialWave = 0;
            absentSeconds = 0;
            data.reserveChallenge(owner, time + CHALLENGE_COOLDOWN);
            nextWave(player);
        }
    }

    @Override
    public void updateEntity() {
        if (worldObj == null || worldObj.isRemote) return;
        if (ticksLeft > 0) {
            ticksLeft--;
            if (ticksLeft % 20 == 0) markDirty();
        }
        if (trialState == 0 || worldObj.getTotalWorldTime() % 20L != 0L) return;
        EntityPlayer owner = null;
        for (EntityPlayer candidate : worldObj.playerEntities) {
            if (candidate.getUniqueID().toString().equals(trialOwner)) {
                owner = candidate;
                break;
            }
        }
        if (owner == null || owner.isDead || owner.getDistanceSq(xCoord, yCoord, zCoord) > 4096D) absentSeconds++;
        else absentSeconds = 0;
        if (worldObj.difficultySetting == EnumDifficulty.PEACEFUL || absentSeconds >= 30
            || worldObj.getTotalWorldTime() - trialStarted > CHALLENGE_COOLDOWN) {
            cancelTrial();
            if (owner != null) tell(owner, "灾异挑战已结束：离开区域、超时或难度变更。没有发放挑战奖励。");
            return;
        }
        if (trialState == 1 && trialMobs.isEmpty() && owner != null) {
            if (trialWave >= 3) {
                trialState = 2;
                tell(owner, "挑战完成！请返回灾异之碑领取奖励。");
                markDirty();
            } else nextWave(owner);
        }
    }

    private void nextWave(EntityPlayer owner) {
        trialWave++;
        int expected = trialWave + 1;
        for (int i = 0; i < expected; i++) {
            EntityLiving mob = i % 3 == 1 ? new EntitySkeleton(worldObj)
                : i % 3 == 2 ? new EntitySpider(worldObj) : new EntityZombie(worldObj);
            double angle = 2D * Math.PI * i / expected;
            int x = xCoord + (int) Math.round(Math.cos(angle) * 6D);
            int z = zCoord + (int) Math.round(Math.sin(angle) * 6D);
            int y = worldObj.getTopSolidOrLiquidBlock(x, z);
            if (y <= 0 || Math.abs(y - yCoord) > 16) {
                cancelTrial();
                tell(owner, "附近没有安全的挑战地面。请将灾异之碑安置在开阔平台再试。");
                return;
            }
            mob.setLocationAndAngles(x + 0.5D, y + 0.1D, z + 0.5D, 0F, 0F);
            if (!worldObj.getCollidingBoundingBoxes(mob, mob.boundingBox).isEmpty()) {
                cancelTrial();
                tell(owner, "挑战区域被方块阻挡，请清理灾异之碑周围六格的平台。");
                return;
            }
            mob.getEntityAttribute(SharedMonsterAttributes.maxHealth).setBaseValue(16D + 4D * trialWave);
            mob.setHealth(mob.getMaxHealth());
            mob.setCustomNameTag("灾异蜃影 · " + trialWave);
            mob.func_110163_bv();
            mob.setCanPickUpLoot(false);
            mob.setAttackTarget(owner);
            // The lunar surface is skylit. Protect undead trial targets from winning the fight by burning up.
            if (mob instanceof EntityZombie || mob instanceof EntitySkeleton) {
                ItemStack helmet = new ItemStack(Items.iron_helmet);
                NBTTagCompound equipment = new NBTTagCompound();
                equipment.setBoolean("Unbreakable", true);
                helmet.setTagCompound(equipment);
                mob.setCurrentItemOrArmor(4, helmet);
            }
            if (mob instanceof EntitySkeleton) mob.setCurrentItemOrArmor(0, new ItemStack(Items.bow));
            for (int slot = 0; slot < 5; slot++) mob.setEquipmentDropChance(slot, -1F);
            NBTTagCompound tag = mob.getEntityData();
            tag.setString("bh3rdMoonTrial", trialId);
            tag.setInteger("trialX", xCoord);
            tag.setInteger("trialY", yCoord);
            tag.setInteger("trialZ", zCoord);
            if (worldObj.spawnEntityInWorld(mob)) trialMobs.add(mob.getUniqueID().toString());
            else {
                cancelTrial();
                tell(owner, "挑战目标生成失败，本轮没有发放奖励。");
                return;
            }
        }
        tell(owner, "第 " + trialWave + "/3 波灾异蜃影已出现。请留在灾异之碑附近！");
        markDirty();
    }

    public void recordTrialDeath(Entity entity, String id) {
        if (trialState == 1 && trialId.equals(id) && trialMobs.remove(entity.getUniqueID().toString())) markDirty();
    }

    public boolean ownsTrial(String id) {
        return trialState == 1 && trialId.equals(id);
    }

    private void cancelTrial() {
        for (Object object : worldObj.loadedEntityList.toArray()) {
            if (!(object instanceof EntityLiving)) continue;
            EntityLiving mob = (EntityLiving) object;
            if (!trialId.isEmpty() && trialId.equals(mob.getEntityData().getString("bh3rdMoonTrial"))) mob.setDead();
        }
        clearTrial();
    }

    private void clearTrial() {
        trialId = "";
        trialOwner = "";
        trialMobs.clear();
        trialState = 0;
        trialWave = 0;
        markDirty();
    }

    public void onRemoved() {
        if (pendingBlanks > 0) {
            ItemStack refund = ticksLeft <= 0 ? stack(MoonContent.souliumBlank, pendingBlanks)
                : pendingBlanks == 1 ? stack(MoonContent.souliumFragment, 8)
                    : pendingBlanks == 2 ? stack(MoonContent.souliumMedium, 4) : stack(MoonContent.souliumVariant, 1);
            worldObj.spawnEntityInWorld(new EntityItem(worldObj, xCoord + 0.5D, yCoord + 0.5D, zCoord + 0.5D, refund));
            pendingBlanks = 0;
        }
        if (trialState != 0) cancelTrial();
    }

    public int[] status(EntityPlayer player) {
        MoonBaseData data = MoonBaseData.get(worldObj);
        return new int[] { type(), data.getLevel(), Math.min(30000, data.getLoad()), data.getWorkshopLevel(), repaired ? 1 : 0,
            data.salvageRemaining(worldObj.provider.dimensionId, xCoord, zCoord), (ticksLeft + 19) / 20, pendingBlanks,
            trialState, trialWave, trialMobs.size(), data.commissionsRemaining(player.getUniqueID().toString(),
                worldObj.getTotalWorldTime() / 24000L),
            (int) Math.min(30000L,
                Math.max(0L, (data.challengeReadyAt(player.getUniqueID().toString()) - worldObj.getTotalWorldTime()) / 20L)) };
    }

    public void help(EntityPlayer player) {
        tell(player, "右键打开设备终端；按钮从背包中扣除材料，背包空间不足时交易不会扣款。");
        tell(player, "负载功率是基地经验。委托、魂钢精炼和灾异挑战均可推进基地等级。");
    }

    private static ItemStack stack(Item item, int amount) {
        return new ItemStack(item, amount);
    }

    private static ItemStack[] cost(Item item, int amount) {
        return new ItemStack[] { stack(item, amount) };
    }

    private static boolean trade(EntityPlayer player, ItemStack[] costs, ItemStack... rewards) {
        if (MoonInventoryTrade.exchange(player, costs, rewards)) return true;
        tell(player, "材料不足或背包没有足够空间，操作未扣除材料。");
        return false;
    }

    private static void tell(EntityPlayer player, String message) {
        player.addChatMessage(new ChatComponentText("§b[新亚特拉] §r" + message));
    }

    @Override
    public void readFromNBT(NBTTagCompound tag) {
        super.readFromNBT(tag);
        ticksLeft = Math.max(0, Math.min(400, tag.getInteger("ticksLeft")));
        pendingBlanks = Math.max(0, Math.min(4, tag.getInteger("pendingBlanks")));
        refiningOwner = tag.getString("refiningOwner");
        repaired = tag.getBoolean("repaired");
        nextUse = tag.getLong("nextUse");
        trialId = tag.getString("trialId");
        trialOwner = tag.getString("trialOwner");
        trialState = Math.max(0, Math.min(2, tag.getInteger("trialState")));
        trialWave = Math.max(0, Math.min(3, tag.getInteger("trialWave")));
        trialStarted = tag.getLong("trialStarted");
        absentSeconds = Math.max(0, tag.getInteger("absentSeconds"));
        trialMobs.clear();
        NBTTagList list = tag.getTagList("trialMobs", 10);
        for (int i = 0; i < list.tagCount(); i++) trialMobs.add(list.getCompoundTagAt(i).getString("uuid"));
    }

    @Override
    public void writeToNBT(NBTTagCompound tag) {
        super.writeToNBT(tag);
        tag.setInteger("ticksLeft", ticksLeft);
        tag.setInteger("pendingBlanks", pendingBlanks);
        tag.setString("refiningOwner", refiningOwner);
        tag.setBoolean("repaired", repaired);
        tag.setLong("nextUse", nextUse);
        tag.setString("trialId", trialId);
        tag.setString("trialOwner", trialOwner);
        tag.setInteger("trialState", trialState);
        tag.setInteger("trialWave", trialWave);
        tag.setLong("trialStarted", trialStarted);
        tag.setInteger("absentSeconds", absentSeconds);
        NBTTagList list = new NBTTagList();
        for (String uuid : trialMobs) {
            NBTTagCompound entry = new NBTTagCompound();
            entry.setString("uuid", uuid);
            list.appendTag(entry);
        }
        tag.setTag("trialMobs", list);
    }
}
