package indi.byhfdd.bh3rd.combat;

import indi.byhfdd.bh3rd.weapon.HammerCore;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.attributes.AttributeModifier;
import net.minecraft.entity.ai.attributes.IAttributeInstance;
import net.minecraft.entity.monster.EntityMob;
import net.minecraft.entity.monster.IMob;
import net.minecraft.entity.passive.EntityTameable;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;
import net.minecraft.network.play.server.S12PacketEntityVelocity;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.MathHelper;
import net.minecraft.world.World;
import project.studio.manametalmod.MMM;
import project.studio.manametalmod.ManaMetalAPI;
import project.studio.manametalmod.battle.AttackType;
import project.studio.manametalmod.battle.EntityDamageSourceElement;
import project.studio.manametalmod.card.UseWeaponResult;
import project.studio.manametalmod.core.CareerCore;
import project.studio.manametalmod.entity.nbt.ManaMetalModRoot;
import project.studio.manametalmod.entity.nbt.NbtSpecialization;
import project.studio.manametalmod.magic.ManaElements;
import project.studio.manametalmod.spell.EventSpell;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

/** Normal-damage lance thrusts and collision-checked velocity, never teleports or direct position changes. */
public final class LanceRushStrike {

    public static final float MULTIPLIER = 1.0F;
    public static final double RANGE = 3.2D;
    public static final double HALF_WIDTH = 1.0D;
    public static final double MAX_SPEED = .65D;
    private static final double PUSH_SPEED = .18D;
    private static final double MAX_PUSHED_FORWARD_SPEED = .28D;
    private static final int MAX_TARGETS = 24;
    private static final UUID NO_LIFT_ID = UUID.fromString("9bfce8e4-73ef-45ca-92c9-0d73f8492f88");
    private static final AttributeModifier NO_LIFT =
        new AttributeModifier(NO_LIFT_ID, "bh3rd.lanceRush.noLift", 1.0D, 0).setSaved(false);

    private LanceRushStrike() {}

    /** One normal attack input. The rush controller is also responsible for its minimum repeat interval. */
    public static boolean strike(EntityPlayerMP player, ItemStack weapon, float yaw) {
        if (player == null || player.worldObj == null || player.worldObj.isRemote || !Float.isFinite(yaw)
            || weapon == null || !(weapon.getItem() instanceof HammerCore) || player.getHeldItem() != weapon
            || !MeleeAttackRules.canAttack(player)) return false;
        ManaMetalModRoot root = MMM.getEntityNBT(player);
        if (root == null || root.carrer == null || MMM.playerCanUseWeapon(player, root) != UseWeaponResult.success) {
            return false;
        }
        HammerCore lance = (HammerCore) weapon.getItem();
        // Same base and damage-source flags as ItemToolHammer.attack, without repeating its splash per target.
        float baseDamage = EventSpell.getattack(lance.getWeaponType(), root.carrer, 0.0F, player);
        if (!Float.isFinite(baseDamage) || baseDamage <= 0) return false;
        AxisAlignedBB search = player.boundingBox.expand(RANGE + HALF_WIDTH, 2.5D, RANGE + HALF_WIDTH);
        List<EntityLivingBase> targets = new ArrayList<>();
        for (Object candidate : player.worldObj.getEntitiesWithinAABB(EntityLivingBase.class, search)) {
            EntityLivingBase target = (EntityLivingBase) candidate;
            if (canHit(player, target, yaw)) targets.add(target);
        }
        targets.sort(Comparator.comparingDouble(player::getDistanceSqToEntity));
        boolean landed = false;
        try {
            for (int index = 0; index < Math.min(MAX_TARGETS, targets.size()); index++) {
                if (player.getHeldItem() != weapon || !player.isEntityAlive()) break;
                EntityLivingBase target = targets.get(index);
                if (!canHit(player, target, yaw)) continue;
                float damage = baseDamage;
                if ((target instanceof EntityMob || target instanceof IMob) && !MMM.isEntityBoss(target)
                    && root.specialization != null
                    && root.specialization.getMainEffect(NbtSpecialization.MainSpecialization.bottomRight)) {
                    damage *= 1.3F;
                }
                EntityDamageSourceElement source = AttackType.getDamage(player, ManaElements.Earthm,
                    lance.getSpellType(), lance.getWeaponType(), true, true).setAttackPercentage(MULTIPLIER);
                float healthBefore = target.getHealth() + Math.max(0, target.getAbsorptionAmount());
                IAttributeInstance resistance = target.getEntityAttribute(SharedMonsterAttributes.knockbackResistance);
                double originalResistance = resistance == null ? 1.0D : resistance.getAttributeValue();
                boolean added = resistance != null && resistance.getModifier(NO_LIFT_ID) == null;
                boolean accepted;
                // The native no-knockback helper has the same modifier technique but no finally guard.
                // Suppress ordinary hurt's upward launch only during this hit, then restore the attribute.
                if (added) resistance.applyModifier(NO_LIFT);
                try {
                    accepted = target.attackEntityFrom(source, damage);
                } finally {
                    if (added) resistance.removeModifier(NO_LIFT);
                }
                float healthAfter = target.getHealth() + Math.max(0, target.getAbsorptionAmount());
                if (accepted && Float.isFinite(healthBefore) && healthAfter < healthBefore) {
                    landed = true;
                    gentlyPush(target, yaw, originalResistance);
                }
            }
        } finally {
            consumeAttackCooldown(player, weapon, root);
        }
        return landed;
    }

    private static boolean canHit(EntityPlayerMP player, EntityLivingBase target, float yaw) {
        if (target == player || target.worldObj != player.worldObj || !target.isEntityAlive()
            || !target.canBeCollidedWith() || player.isOnSameTeam(target) || target.isOnSameTeam(player)) return false;
        if (target instanceof EntityPlayer && !player.canAttackPlayer((EntityPlayer) target)) return false;
        if (target instanceof EntityTameable) {
            EntityLivingBase owner = ((EntityTameable) target).getOwner();
            if (owner == player || (owner != null && player.isOnSameTeam(owner))) return false;
        }
        AxisAlignedBB box = target.boundingBox;
        if (box == null || box.maxY < player.boundingBox.minY - .5D
            || box.minY > player.boundingBox.maxY + 1.0D) return false;
        return intersectsFootprint(yaw, (box.minX + box.maxX) * .5D - player.posX,
            (box.minZ + box.maxZ) * .5D - player.posZ, (box.maxX - box.minX) * .5D,
            (box.maxZ - box.minZ) * .5D) && player.canEntityBeSeen(target);
    }

    private static void gentlyPush(EntityLivingBase target, float yaw, double resistance) {
        // Preserve all existing vertical motion and boss/knockback immunity. Never turn a block into a hit.
        if (!target.isEntityAlive() || !target.canBePushed() || MMM.isEntityBoss(target)
            || !Double.isFinite(resistance) || resistance >= 1
            || target.getRNG().nextDouble() < Math.max(0, resistance)) return;
        double angle = Math.toRadians(yaw);
        double forwardX = -Math.sin(angle);
        double forwardZ = Math.cos(angle);
        double forwardSpeed = target.motionX * forwardX + target.motionZ * forwardZ;
        double impulse = pushImpulse(forwardSpeed);
        if (impulse <= 0) return;
        target.addVelocity(forwardX * impulse, 0, forwardZ * impulse);
        target.velocityChanged = true;
    }

    /** Bound repeated small shoves instead of accumulating an ever faster launch. */
    static double pushImpulse(double currentForwardSpeed) {
        return Double.isFinite(currentForwardSpeed)
            ? Math.max(0, Math.min(PUSH_SPEED, MAX_PUSHED_FORWARD_SPEED - currentForwardSpeed)) : 0;
    }

    /** Server half of prediction. Normal client movement and C03 packets perform the actual displacement. */
    public static boolean move(EntityPlayerMP player, float yaw, double speed) {
        return applyMotion(player, yaw, speed, true);
    }

    /** Call at local ClientTick.START too, using the accepted locked heading, before vanilla movement physics. */
    public static boolean applyMotion(EntityPlayer player, float yaw, double speed, boolean synchronize) {
        double[] motion = horizontalMotion(yaw, speed);
        if (motion == null || !canAdvance(player, motion[0], motion[1])) {
            stop(player, synchronize);
            return false;
        }
        player.motionX = motion[0];
        player.motionZ = motion[1];
        if (synchronize && player instanceof EntityPlayerMP) {
            ((EntityPlayerMP) player).playerNetServerHandler.sendPacket(new S12PacketEntityVelocity(player));
        }
        return true;
    }

    public static void stop(EntityPlayer player, boolean synchronize) {
        if (player == null) return;
        player.motionX = 0;
        player.motionZ = 0;
        if (synchronize && player instanceof EntityPlayerMP) {
            ((EntityPlayerMP) player).playerNetServerHandler.sendPacket(new S12PacketEntityVelocity(player));
        }
    }

    static double[] horizontalMotion(float yaw, double speed) {
        if (!Float.isFinite(yaw) || !Double.isFinite(speed) || speed <= 0 || speed > MAX_SPEED) return null;
        double radians = Math.toRadians(yaw);
        return new double[] { -Math.sin(radians) * speed, Math.cos(radians) * speed };
    }

    /** Check the entire swept body and destination support before authorizing the next horizontal velocity. */
    public static boolean canAdvance(EntityPlayer player, double dx, double dz) {
        if (player == null || player.worldObj == null || !player.isEntityAlive() || !player.onGround
            || player.ridingEntity != null || player.noClip || player.capabilities.isFlying || player.isInWater()
            || player.isOnLadder() || !Double.isFinite(dx) || !Double.isFinite(dz)
            || dx * dx + dz * dz > MAX_SPEED * MAX_SPEED + 1.0E-8D) return false;
        World world = player.worldObj;
        AxisAlignedBB body = player.boundingBox;
        AxisAlignedBB swept = body.addCoord(dx, 0, dz).contract(.001D, .001D, .001D);
        if (!world.checkChunksExist(MathHelper.floor_double(swept.minX), 0, MathHelper.floor_double(swept.minZ),
            MathHelper.floor_double(swept.maxX), 255, MathHelper.floor_double(swept.maxZ))
            || !world.func_147461_a(swept).isEmpty() || world.isAnyLiquid(swept)) return false;
        AxisAlignedBB destination = body.getOffsetBoundingBox(dx, 0, dz);
        AxisAlignedBB feet = AxisAlignedBB.getBoundingBox(destination.minX + .04D, destination.minY - .55D,
            destination.minZ + .04D, destination.maxX - .04D, destination.minY + .005D, destination.maxZ - .04D);
        // A floor within half a block allows slabs, but a wall, water, void or unloaded edge ends the charge.
        return !world.func_147461_a(feet).isEmpty();
    }

    /** Separating-axis test against a forward 3.2-by-2 rectangle, including wide target bodies. */
    static boolean intersectsFootprint(double yaw, double x, double z, double halfX, double halfZ) {
        if (!Double.isFinite(yaw) || !Double.isFinite(x) || !Double.isFinite(z) || !Double.isFinite(halfX)
            || !Double.isFinite(halfZ) || halfX < 0 || halfZ < 0) return false;
        double angle = Math.toRadians(yaw);
        double forwardX = -Math.sin(angle), forwardZ = Math.cos(angle);
        double sideX = forwardZ, sideZ = -forwardX;
        double halfLength = RANGE * .5D;
        double deltaX = x - forwardX * halfLength;
        double deltaZ = z - forwardZ * halfLength;
        double epsilon = 1.0E-7D;
        return Math.abs(deltaX * forwardX + deltaZ * forwardZ)
            <= halfLength + halfX * Math.abs(forwardX) + halfZ * Math.abs(forwardZ) + epsilon
            && Math.abs(deltaX * sideX + deltaZ * sideZ)
                <= HALF_WIDTH + halfX * Math.abs(sideX) + halfZ * Math.abs(sideZ) + epsilon
            && Math.abs(deltaX) <= halfX + halfLength * Math.abs(forwardX) + HALF_WIDTH * Math.abs(sideX) + epsilon
            && Math.abs(deltaZ) <= halfZ + halfLength * Math.abs(forwardZ) + HALF_WIDTH * Math.abs(sideZ) + epsilon;
    }

    private static void consumeAttackCooldown(EntityPlayerMP player, ItemStack weapon, ManaMetalModRoot root) {
        if (ManaMetalAPI.AttackSpeedWhitelist.contains(weapon.getItem())) return;
        root.carrer.setAttackSpeedMax(CareerCore.getPlayerAttackSpeed(player, weapon));
        root.carrer.setAttackSpeed(root.carrer.getAttackSpeedMax());
        root.carrer.setAttackSpeed();
    }
}
