package indi.byhfdd.bh3rd.moon.machine;

import java.util.List;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import indi.byhfdd.bh3rd.moon.MoonContent;
import net.minecraft.block.Block;
import net.minecraft.entity.EntityFlying;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.monster.IMob;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.ChatComponentText;
import net.minecraft.util.DamageSource;
import net.minecraft.util.MathHelper;
import net.minecraft.world.World;

/** A persistent owner-bound exploration drone; combat never targets players or neutral creatures. */
public class EntityMarkTwo extends EntityFlying {

    private String ownerId = "";
    private int offlineTicks;
    private int pulseCooldown;
    private int hintCooldown;

    public EntityMarkTwo(World world) {
        super(world);
        setSize(0.65F, 0.8F);
        isImmuneToFire = true;
        experienceValue = 0;
        func_110163_bv();
        setCustomNameTag("马克兔");
        setAlwaysRenderNameTag(true);
    }

    @Override
    protected void entityInit() {
        super.entityInit();
        dataWatcher.addObject(20, Integer.valueOf(100));
        dataWatcher.addObject(21, Byte.valueOf((byte) 0));
        dataWatcher.addObject(22, "");
    }

    @Override
    protected void applyEntityAttributes() {
        super.applyEntityAttributes();
        getEntityAttribute(SharedMonsterAttributes.maxHealth).setBaseValue(30D);
        getEntityAttribute(SharedMonsterAttributes.movementSpeed).setBaseValue(0.25D);
    }

    public void bindOwner(EntityPlayer player) {
        ownerId = player.getUniqueID().toString();
        MoonBaseData.get(worldObj).bindRobot(ownerId, getUniqueID().toString());
        dataWatcher.updateObject(22, player.getCommandSenderName());
        setLocationAndAngles(player.posX + 1.5D, player.posY + 1.5D, player.posZ + 1.5D, player.rotationYaw, 0F);
        setHealth(getMaxHealth());
        setEnergy(100);
        offlineTicks = 0;
    }

    public boolean isOwner(EntityPlayer player) {
        return player != null && ownerId.equals(player.getUniqueID().toString());
    }

    public String getOwnerName() {
        return dataWatcher.getWatchableObjectString(22);
    }

    public int getEnergy() {
        return dataWatcher.getWatchableObjectInt(20);
    }

    public boolean isScanning() {
        return dataWatcher.getWatchableObjectByte(21) != 0;
    }

    private void setEnergy(int energy) {
        dataWatcher.updateObject(20, Integer.valueOf(Math.max(0, Math.min(100, energy))));
    }

    @Override
    protected boolean canDespawn() {
        return false;
    }

    @Override
    protected void dropFewItems(boolean hitByPlayer, int looting) {}

    @Override
    protected void updateEntityActionState() {
        if (worldObj.isRemote) return;
        if (worldObj.provider.dimensionId != MoonContent.dimensionId) {
            setDead();
            return;
        }
        if (!MoonBaseData.get(worldObj).isCurrentRobot(ownerId, getUniqueID().toString())) {
            setDead();
            return;
        }
        EntityPlayer owner = null;
        for (EntityPlayer player : worldObj.playerEntities) {
            if (isOwner(player)) {
                owner = player;
                break;
            }
        }
        if (owner == null || owner.isDead) {
            if (++offlineTicks > 100) setDead();
            return;
        }
        offlineTicks = 0;
        if (pulseCooldown > 0) pulseCooldown--;
        if (hintCooldown > 0) hintCooldown--;
        if (ticksExisted % 20 == 0) {
            setEnergy(getEnergy() + 3);
            if (getHealth() < getMaxHealth()) heal(1F);
        }
        double targetX = owner.posX + Math.cos(owner.rotationYaw * Math.PI / 180D) * 1.7D;
        double targetY = owner.posY + 1.2D + Math.sin(ticksExisted / 15D) * 0.18D;
        double targetZ = owner.posZ + Math.sin(owner.rotationYaw * Math.PI / 180D) * 1.7D;
        if (getDistanceSqToEntity(owner) > 576D) {
            setPosition(targetX, targetY, targetZ);
            motionX = motionY = motionZ = 0D;
        } else {
            motionX = MathHelper.clamp_double((targetX - posX) * 0.08D, -0.3D, 0.3D);
            motionY = MathHelper.clamp_double((targetY - posY) * 0.08D, -0.22D, 0.22D);
            motionZ = MathHelper.clamp_double((targetZ - posZ) * 0.08D, -0.3D, 0.3D);
            if (isCollidedHorizontally) motionY = 0.2D;
        }
        rotationYaw = owner.rotationYaw;
        renderYawOffset = rotationYaw;
        if (ticksExisted % 80 == 0) scan(owner);
        if (pulseCooldown == 0 && getEnergy() >= 8) defend(owner);
    }

    private void scan(EntityPlayer owner) {
        dataWatcher.updateObject(21, Byte.valueOf((byte) 0));
        if (getEnergy() < 3 || hintCooldown > 0) return;
        int centerX = MathHelper.floor_double(owner.posX);
        int centerY = MathHelper.floor_double(owner.posY);
        int centerZ = MathHelper.floor_double(owner.posZ);
        int nearest = 1000;
        int foundX = 0;
        int foundZ = 0;
        boolean relic = false;
        for (int x = -6; x <= 6; x++) {
            for (int z = -6; z <= 6; z++) {
                for (int y = -3; y <= 3; y++) {
                    int distance = x * x + y * y + z * z;
                    if (distance > 36 || distance >= nearest) continue;
                    Block block = worldObj.getBlock(centerX + x, centerY + y, centerZ + z);
                    if (block == MoonContent.souliumDeposit || block == MoonContent.mediumDeposit
                        || block == MoonContent.relicCache) {
                        nearest = distance;
                        foundX = x;
                        foundZ = z;
                        relic = block == MoonContent.relicCache;
                    }
                }
            }
        }
        if (nearest == 1000) return;
        String direction = Math.abs(foundX) > Math.abs(foundZ) ? foundX >= 0 ? "东侧" : "西侧"
            : foundZ >= 0 ? "南侧" : "北侧";
        owner.addChatMessage(new ChatComponentText("§a[马克兔] §r" + direction + "六格以内发现"
            + (relic ? "旧世遗存" : "魂钢残骸") + "信号。"));
        worldObj.playSoundAtEntity(this, "random.orb", 0.3F, 1.6F);
        dataWatcher.updateObject(21, Byte.valueOf((byte) 1));
        setEnergy(getEnergy() - 3);
        hintCooldown = 400;
    }

    private void defend(EntityPlayer owner) {
        List<EntityLivingBase> candidates = worldObj.getEntitiesWithinAABB(EntityLivingBase.class,
            boundingBox.expand(8D, 5D, 8D));
        EntityLivingBase target = null;
        double nearest = 64D;
        EntityLivingBase revenge = owner.getAITarget();
        for (EntityLivingBase candidate : candidates) {
            if (!(candidate instanceof IMob) || candidate.isDead || candidate.getHealth() <= 0F) continue;
            boolean attackingOwner = candidate instanceof EntityLiving
                && ((EntityLiving) candidate).getAttackTarget() == owner;
            if (!attackingOwner && candidate != revenge) continue;
            double distance = getDistanceSqToEntity(candidate);
            if (distance < nearest && canEntityBeSeen(candidate)) {
                target = candidate;
                nearest = distance;
            }
        }
        if (target == null) return;
        int workshop = MoonBaseData.get(worldObj).getWorkshopLevel();
        if (target.attackEntityFrom(DamageSource.causeIndirectMagicDamage(this, owner), 2F + workshop)) {
            setEnergy(getEnergy() - 8);
            pulseCooldown = Math.max(15, 40 - 5 * workshop);
            worldObj.playSoundAtEntity(this, "random.bow", 0.4F, 1.7F);
            worldObj.setEntityState(this, (byte) 11);
        }
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void handleHealthUpdate(byte event) {
        if (event == 11) {
            for (int i = 0; i < 8; i++) worldObj.spawnParticle("crit", posX, posY + 0.3D, posZ,
                (rand.nextDouble() - 0.5D) * 0.25D, rand.nextDouble() * 0.15D,
                (rand.nextDouble() - 0.5D) * 0.25D);
        } else super.handleHealthUpdate(event);
    }

    @Override
    public void writeEntityToNBT(NBTTagCompound tag) {
        super.writeEntityToNBT(tag);
        tag.setString("moonOwner", ownerId);
        tag.setString("moonOwnerName", getOwnerName());
        tag.setInteger("moonEnergy", getEnergy());
    }

    @Override
    public void readEntityFromNBT(NBTTagCompound tag) {
        super.readEntityFromNBT(tag);
        ownerId = tag.getString("moonOwner");
        dataWatcher.updateObject(22, tag.getString("moonOwnerName"));
        setEnergy(tag.hasKey("moonEnergy") ? tag.getInteger("moonEnergy") : 100);
    }
}
