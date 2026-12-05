package indi.byhfdd.bh3rd.combat;

import cpw.mods.fml.common.registry.IEntityAdditionalSpawnData;
import indi.byhfdd.bh3rd.network.RangedSkillNetwork;
import io.netty.buffer.ByteBuf;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.entity.projectile.EntityArrow;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.MathHelper;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.Vec3;
import net.minecraft.world.World;
import net.minecraftforge.common.util.ForgeDirection;
import project.studio.manametalmod.battle.AttackType;
import project.studio.manametalmod.battle.WeaponType;
import project.studio.manametalmod.magic.ManaElements;
import project.studio.manametalmod.mob.EntityArrowBase;
import project.studio.manametalmod.spell.SpellType;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/** A short-range fragment from the single rebound of a Crystal Blossom Arrow. */
public final class EntityBowRicochet extends EntityArrow implements IEntityAdditionalSpawnData {

    static final int COUNT = 5;
    private static final int MAX_HITS = 4;
    private static final int FLIGHT_TICKS = 7;
    private static final double SPEED = .8;
    private Volley volley;
    private int steps;

    public EntityBowRicochet(World world) {
        super(world);
    }

    private EntityBowRicochet(Volley volley, Vec3 position, Vec3 heading) {
        this(volley.owner.worldObj);
        this.volley = volley;
        setPosition(position.xCoord, position.yCoord, position.zCoord);
        setHeading(heading.xCoord * SPEED, heading.yCoord * SPEED, heading.zCoord * SPEED);
    }

    static void scatter(EntityPlayerMP owner, EntityArrowBase original, EntityLivingBase primary, Vec3 center,
        Vec3 incoming, Vec3 normal) {
        if (incoming.lengthVector() < .9 || normal.lengthVector() < .9) return;
        Volley volley = new Volley(owner, original, primary);
        Vec3 origin = center.addVector(normal.xCoord * .08, normal.yCoord * .08, normal.zCoord * .08);
        for (int index = 0; index < COUNT; index++) {
            Vec3 heading = direction(incoming, normal, index);
            EntityBowRicochet arrow = new EntityBowRicochet(volley, origin, heading);
            if (owner.worldObj.spawnEntityInWorld(arrow)) {
                RangedSkillNetwork.effect(owner, RangedSkillNetwork.BOW_RICOCHET, origin.xCoord, origin.yCoord,
                    origin.zCoord, origin.xCoord + heading.xCoord, origin.yCoord + heading.yCoord,
                    origin.zCoord + heading.zCoord, arrow.getEntityId());
            }
        }
    }

    static Vec3 outwardNormal(int side, Vec3 incoming) {
        ForgeDirection face = ForgeDirection.getOrientation(side);
        if (face == ForgeDirection.UNKNOWN) {
            return Vec3.createVectorHelper(-incoming.xCoord, -incoming.yCoord, -incoming.zCoord);
        }
        return Vec3.createVectorHelper(face.offsetX, face.offsetY, face.offsetZ);
    }

    static Vec3 direction(Vec3 incoming, Vec3 normal, int index) {
        double incidence = Math.min(0, incoming.dotProduct(normal));
        Vec3 reflected = incoming.addVector(-2 * incidence * normal.xCoord, -2 * incidence * normal.yCoord,
            -2 * incidence * normal.zCoord).normalize();
        Vec3 reference = Math.abs(reflected.yCoord) < .9 ? Vec3.createVectorHelper(0, 1, 0)
            : Vec3.createVectorHelper(1, 0, 0);
        Vec3 right = reflected.crossProduct(reference).normalize();
        Vec3 up = right.crossProduct(reflected);
        double angle = (index + .25) * Math.PI * 2 / COUNT;
        double x = .67 * Math.cos(angle), y = .67 * Math.sin(angle);
        Vec3 result = reflected.addVector(x * right.xCoord + y * up.xCoord, x * right.yCoord + y * up.yCoord,
            x * right.zCoord + y * up.zCoord);
        // Even grazing fragments must start on the open side of the impacted surface.
        double clearance = Math.max(0, .2 - result.dotProduct(normal));
        return result.addVector(clearance * normal.xCoord, clearance * normal.yCoord,
            clearance * normal.zCoord).normalize();
    }

    @Override
    public void onUpdate() {
        super.onEntityUpdate();
        if (steps >= FLIGHT_TICKS || !validMotion() || (!worldObj.isRemote
            && (volley == null || volley.owner.worldObj != worldObj || !BowBloom.canDamage(volley.owner)))) {
            setDead();
            return;
        }
        Vec3 start = Vec3.createVectorHelper(posX, posY, posZ);
        Vec3 end = start.addVector(motionX, motionY, motionZ);
        if (!worldObj.isRemote && collide(start, end)) {
            setDead();
            return;
        }
        steps++;
        setPosition(end.xCoord, end.yCoord, end.zCoord);
    }

    private boolean collide(Vec3 start, Vec3 end) {
        AxisAlignedBB segment = boundingBox.addCoord(motionX, motionY, motionZ);
        if (!worldObj.checkChunksExist(MathHelper.floor_double(segment.minX), MathHelper.floor_double(segment.minY),
            MathHelper.floor_double(segment.minZ), MathHelper.floor_double(segment.maxX),
            MathHelper.floor_double(segment.maxY), MathHelper.floor_double(segment.maxZ))) return true;
        Vec3 blockStart = Vec3.createVectorHelper(start.xCoord, start.yCoord, start.zCoord);
        MovingObjectPosition block = worldObj.func_147447_a(blockStart, end, false, true, false);
        double nearest = block == null ? 1.0000001 : start.distanceTo(block.hitVec) / SPEED;
        EntityLivingBase target = null;
        if (volley.hit.size() < MAX_HITS) {
            for (Object entry : worldObj.getEntitiesWithinAABB(EntityLivingBase.class, segment)) {
                EntityLivingBase candidate = (EntityLivingBase) entry;
                UUID id = candidate.getUniqueID();
                if (id.equals(volley.primary) || volley.hit.contains(id) || !BowBloom.canHit(volley.owner, candidate)) continue;
                AxisAlignedBB box = candidate.boundingBox;
                double contact = KatanaSlashMath.hitFraction(start.xCoord, start.yCoord, start.zCoord, end.xCoord, end.yCoord,
                    end.zCoord, box.minX, box.minY, box.minZ, box.maxX, box.maxY, box.maxZ);
                if (contact >= 0 && contact < nearest) {
                    nearest = contact;
                    target = candidate;
                }
            }
        }
        if (target != null) {
            volley.hit.add(target.getUniqueID());
            target.attackEntityFrom(AttackType.getDamage(volley.owner, volley.element, volley.spell,
                volley.weapon, false, true), volley.damage);
            return true;
        }
        return block != null;
    }

    private void setHeading(double x, double y, double z) {
        motionX = x;
        motionY = y;
        motionZ = z;
        rotationYaw = prevRotationYaw = (float) Math.toDegrees(Math.atan2(x, z));
        rotationPitch = prevRotationPitch = (float) Math.toDegrees(Math.atan2(y, Math.hypot(x, z)));
    }

    private boolean validMotion() {
        double speed = Math.hypot(Math.hypot(motionX, motionY), motionZ);
        return Math.abs(speed - SPEED) < .01;
    }

    @Override
    public boolean writeToNBTOptional(NBTTagCompound tag) { return false; }

    @Override
    public void writeSpawnData(ByteBuf buffer) {
        buffer.writeDouble(motionX);
        buffer.writeDouble(motionY);
        buffer.writeDouble(motionZ);
        buffer.writeByte(steps);
    }

    @Override
    public void readSpawnData(ByteBuf buffer) {
        setHeading(buffer.readDouble(), buffer.readDouble(), buffer.readDouble());
        steps = buffer.readUnsignedByte();
        if (!validMotion() || steps > FLIGHT_TICKS) setDead();
    }

    private static final class Volley {
        final EntityPlayerMP owner;
        final ManaElements element;
        final SpellType spell;
        final WeaponType weapon;
        final UUID primary;
        final float damage;
        final Set<UUID> hit = new HashSet<>();

        Volley(EntityPlayerMP owner, EntityArrowBase original, EntityLivingBase primary) {
            this.owner = owner;
            element = original.elements;
            spell = original.spelltype;
            weapon = original.weapon;
            this.primary = primary == null ? null : primary.getUniqueID();
            damage = (int) original.getDamage();
        }
    }
}
