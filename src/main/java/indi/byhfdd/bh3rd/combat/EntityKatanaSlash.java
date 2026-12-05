package indi.byhfdd.bh3rd.combat;

import cpw.mods.fml.common.registry.IEntityAdditionalSpawnData;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import io.netty.buffer.ByteBuf;
import indi.byhfdd.bh3rd.network.ServerPlayers;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.monster.IMob;
import net.minecraft.entity.passive.EntityTameable;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.entity.projectile.EntityArrow;
import net.minecraft.entity.projectile.EntityFireball;
import net.minecraft.entity.projectile.EntityThrowable;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.MathHelper;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.Vec3;
import net.minecraft.world.World;

/** One independently tracked, server-collided slash. It never applies damage more than once. */
public final class EntityKatanaSlash extends Entity implements IEntityAdditionalSpawnData {

    public static final double SPEED = 1.1D;
    public static final double RANGE = 30.0D;
    public static final int MAX_AGE = (int) Math.ceil(RANGE / SPEED) + 2;
    public static final double HIT_RADIUS = .75D;
    private EntityPlayerMP owner;
    private ItemStack weapon;
    private int ownerId = -1;
    private int style;
    private float baseDamage;
    private double traveled;

    public EntityKatanaSlash(World world) {
        super(world);
        setSize(2.8F, 2.8F);
        yOffset = 1.4F;
        noClip = true;
        isImmuneToFire = true;
        renderDistanceWeight = 3;
    }

    public EntityKatanaSlash(World world, EntityPlayerMP player, ItemStack weapon, int style) {
        this(world);
        owner = player;
        ownerId = player.getEntityId();
        this.weapon = weapon;
        this.style = Math.floorMod(style, 4);
        baseDamage = KatanaSlashDamage.baseAttack(player, weapon);
        rotationYaw = prevRotationYaw = player.rotationYaw;
        rotationPitch = prevRotationPitch = player.rotationPitch;
        Vec3 look = player.getLookVec();
        double[] velocity = look == null ? null
            : KatanaSlashMath.forwardVelocity(look.xCoord, look.yCoord, look.zCoord, SPEED);
        if (velocity != null) {
            motionX = velocity[0];
            motionY = velocity[1];
            motionZ = velocity[2];
        }
        // Start at the eye rather than beyond it; a wall immediately ahead must still stop this slash.
        setPosition(player.posX, player.posY + player.getEyeHeight() - .1, player.posZ);
        prevPosX = lastTickPosX = posX;
        prevPosY = lastTickPosY = posY;
        prevPosZ = lastTickPosZ = posZ;
        if (baseDamage <= 0 || velocity == null || !finiteMotion()) setDead();
    }

    public int getOwnerId() { return ownerId; }
    public int getStyle() { return style; }
    public int getAge() { return ticksExisted; }

    @Override
    protected void entityInit() {}

    @Override
    public void onUpdate() {
        super.onUpdate();
        if (isDead) return;
        if (ticksExisted >= MAX_AGE || !finiteMotion()
            || (!worldObj.isRemote && !currentOwner())) {
            setDead();
            return;
        }
        double length = Math.sqrt(motionX * motionX + motionY * motionY + motionZ * motionZ);
        double step = KatanaSlashMath.step(traveled, length, RANGE);
        if (step <= 0 || length <= 1.0E-8D) { setDead(); return; }
        double dx = motionX * step / length, dy = motionY * step / length, dz = motionZ * step / length;
        Vec3 start = Vec3.createVectorHelper(posX, posY, posZ);
        Vec3 end = Vec3.createVectorHelper(posX + dx, posY + dy, posZ + dz);
        if (!worldObj.isRemote) {
            if (!loaded(start, end)) { setDead(); return; }
            MovingObjectPosition block = worldObj.func_147447_a(start, end, false, true, false);
            double nearest = block == null ? 1.0000001D : start.distanceTo(block.hitVec) / step;
            Entity contact = null;
            AxisAlignedBB search = AxisAlignedBB.getBoundingBox(Math.min(start.xCoord, end.xCoord),
                Math.min(start.yCoord, end.yCoord), Math.min(start.zCoord, end.zCoord),
                Math.max(start.xCoord, end.xCoord), Math.max(start.yCoord, end.yCoord),
                Math.max(start.zCoord, end.zCoord)).expand(HIT_RADIUS + 1, HIT_RADIUS + 1, HIT_RADIUS + 1);
            for (Object candidate : worldObj.getEntitiesWithinAABBExcludingEntity(this, search)) {
                Entity entity = (Entity) candidate;
                if (entity.isDead || entity == owner || entity.boundingBox == null) continue;
                boolean living = entity instanceof EntityLivingBase
                    && KatanaSlashDamage.canHit(owner, (EntityLivingBase) entity);
                boolean parry = !living && canParry(entity);
                if (!living && !parry) continue;
                AxisAlignedBB box = living ? entity.boundingBox.expand(HIT_RADIUS, HIT_RADIUS, HIT_RADIUS)
                    : entity.boundingBox.addCoord(entity.motionX, entity.motionY, entity.motionZ).expand(.18, .18, .18);
                double fraction = KatanaSlashMath.hitFraction(start.xCoord, start.yCoord, start.zCoord,
                    end.xCoord, end.yCoord, end.zCoord, box.minX, box.minY, box.minZ, box.maxX, box.maxY, box.maxZ);
                if (fraction >= 0 && fraction < nearest && clearContact(start, entity.boundingBox)) {
                    nearest = fraction;
                    contact = entity;
                }
            }
            if (contact != null) {
                setPosition(start.xCoord + dx * nearest, start.yCoord + dy * nearest, start.zCoord + dz * nearest);
                if (contact instanceof EntityLivingBase) KatanaSlashDamage.hit(owner, weapon, (EntityLivingBase) contact, baseDamage);
                else if (canParry(contact)) contact.setDead();
                worldObj.playSoundEffect(posX, posY, posZ, "random.fizz", .35F, 1.65F);
                setDead();
                return;
            }
            if (block != null) { setPosition(block.hitVec.xCoord, block.hitVec.yCoord, block.hitVec.zCoord); setDead(); return; }
        }
        setPosition(end.xCoord, end.yCoord, end.zCoord);
        traveled += step;
        if (traveled >= RANGE) setDead();
    }

    private boolean currentOwner() {
        return owner != null && owner.worldObj == worldObj && ServerPlayers.isOnline(owner)
            && owner.getHeldItem() == weapon && owner.getDistanceSqToEntity(this) < 64 * 64
            && KatanaEnchant.canAct(owner);
    }

    private boolean canParry(Entity projectile) {
        Entity shooter = projectile instanceof EntityArrow ? ((EntityArrow) projectile).shootingEntity
            : projectile instanceof EntityFireball ? ((EntityFireball) projectile).shootingEntity
            : projectile instanceof EntityThrowable ? ((EntityThrowable) projectile).getThrower() : null;
        if (!(shooter instanceof EntityLivingBase) || !(shooter instanceof IMob)
            || shooter.worldObj != worldObj || owner.isOnSameTeam((EntityLivingBase) shooter)
            || ((EntityLivingBase) shooter).isOnSameTeam(owner)) return false;
        // A tameable or player-owned attack is never guessed to be hostile, even if its type implements IMob.
        if (shooter instanceof EntityTameable && ((EntityTameable) shooter).getOwner() != null) return false;
        double speed = projectile.motionX * projectile.motionX + projectile.motionY * projectile.motionY
            + projectile.motionZ * projectile.motionZ;
        return Double.isFinite(speed) && speed > 1.0E-6D;
    }

    private boolean clearContact(Vec3 start, AxisAlignedBB box) {
        Vec3 closest = Vec3.createVectorHelper(clamp(start.xCoord, box.minX, box.maxX),
            clamp(start.yCoord, box.minY, box.maxY), clamp(start.zCoord, box.minZ, box.maxZ));
        return worldObj.func_147447_a(start, closest, false, true, false) == null;
    }

    private boolean loaded(Vec3 start, Vec3 end) {
        return worldObj.checkChunksExist(MathHelper.floor_double(Math.min(start.xCoord, end.xCoord) - HIT_RADIUS), 0,
            MathHelper.floor_double(Math.min(start.zCoord, end.zCoord) - HIT_RADIUS),
            MathHelper.floor_double(Math.max(start.xCoord, end.xCoord) + HIT_RADIUS), 255,
            MathHelper.floor_double(Math.max(start.zCoord, end.zCoord) + HIT_RADIUS));
    }

    private static double clamp(double value, double min, double max) { return Math.max(min, Math.min(max, value)); }

    private boolean finiteMotion() {
        return Double.isFinite(posX) && Double.isFinite(posY) && Double.isFinite(posZ)
            && Double.isFinite(motionX) && Double.isFinite(motionY) && Double.isFinite(motionZ);
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void setPositionAndRotation2(double x, double y, double z, float yaw, float pitch, int increments) {
        if (!Double.isFinite(x) || !Double.isFinite(y) || !Double.isFinite(z)
            || !Float.isFinite(yaw) || !Float.isFinite(pitch)) {
            setDead();
            return;
        }
        // Entity's default packet handler pushes a large bounding box up out of blocks, even for noClip.
        // The server already clips our swept ray; a cosmetic packet correction must never launch it upward.
        setPosition(x, y, z);
        setRotation(yaw, pitch);
    }

    @Override
    public boolean canBeCollidedWith() { return false; }
    @Override
    public boolean canBePushed() { return false; }
    @Override
    protected boolean canTriggerWalking() { return false; }
    @Override
    public boolean writeToNBTOptional(NBTTagCompound nbt) { return false; }
    @Override
    protected void writeEntityToNBT(NBTTagCompound nbt) {}
    @Override
    protected void readEntityFromNBT(NBTTagCompound nbt) { setDead(); }

    @Override
    public void writeSpawnData(ByteBuf buffer) {
        buffer.writeInt(ownerId); buffer.writeByte(style);
        buffer.writeFloat((float) motionX); buffer.writeFloat((float) motionY); buffer.writeFloat((float) motionZ);
        buffer.writeFloat((float) traveled); buffer.writeByte(Math.min(255, ticksExisted));
    }

    @Override
    public void readSpawnData(ByteBuf buffer) {
        ownerId = buffer.readInt(); style = buffer.readUnsignedByte();
        motionX = buffer.readFloat(); motionY = buffer.readFloat(); motionZ = buffer.readFloat();
        traveled = buffer.readFloat(); ticksExisted = buffer.readUnsignedByte();
        if (ownerId < 0 || style > 3 || !finiteMotion() || !Double.isFinite(traveled) || traveled < 0 || traveled >= RANGE) setDead();
    }
}
