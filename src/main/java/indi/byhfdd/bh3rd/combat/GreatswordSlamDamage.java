package indi.byhfdd.bh3rd.combat;

import indi.byhfdd.bh3rd.weapon.SwordCore;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.passive.EntityTameable;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;
import net.minecraft.util.AxisAlignedBB;
import project.studio.manametalmod.MMM;
import project.studio.manametalmod.ManaMetalAPI;
import project.studio.manametalmod.battle.AttackType;
import project.studio.manametalmod.battle.EntityDamageSourceElement;
import project.studio.manametalmod.card.UseWeaponResult;
import project.studio.manametalmod.core.CareerCore;
import project.studio.manametalmod.entity.nbt.ManaMetalModRoot;
import project.studio.manametalmod.magic.ManaElements;
import project.studio.manametalmod.spell.EventSpell;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** One native physical-melee skill hit per target, with a single attack-cooldown consumption per slam. */
public final class GreatswordSlamDamage {

    public static final float MULTIPLIER = 10.0F;
    public static final double RANGE = 6.0D;
    public static final double HALF_WIDTH = 2.5D;
    private static final int MAX_TARGETS = 48;

    private GreatswordSlamDamage() {}

    public static boolean strike(EntityPlayerMP player, ItemStack weapon, float yaw) {
        if (player == null || player.worldObj == null || player.worldObj.isRemote || weapon == null
            || !(weapon.getItem() instanceof SwordCore) || player.getHeldItem() != weapon
            || !Float.isFinite(yaw) || !MeleeAttackRules.canAttack(player)) return false;
        ManaMetalModRoot root = MMM.getEntityNBT(player);
        if (root == null || root.carrer == null || MMM.playerCanUseWeapon(player, root) != UseWeaponResult.success) {
            return false;
        }

        SwordCore sword = (SwordCore) weapon.getItem();
        // This is the exact base-attack calculation used by ItemToolSwordBase.attack in ManaMetal 8.0.8.
        float baseDamage = EventSpell.getattack(sword.getWeaponType(), root.carrer, 0.0F, player);
        if (!Float.isFinite(baseDamage) || baseDamage <= 0.0F) return false;
        AxisAlignedBB search = player.boundingBox.expand(RANGE + HALF_WIDTH, 3.5D, RANGE + HALF_WIDTH);
        List<EntityLivingBase> targets = new ArrayList<>();
        for (Object candidate : player.worldObj.getEntitiesWithinAABB(EntityLivingBase.class, search)) {
            EntityLivingBase target = (EntityLivingBase) candidate;
            if (canHit(player, target, yaw)) targets.add(target);
        }
        targets.sort(Comparator.comparingDouble(player::getDistanceSqToEntity));

        boolean hit = false;
        try {
            for (int index = 0; index < Math.min(MAX_TARGETS, targets.size()); index++) {
                if (player.getHeldItem() != weapon || !player.isEntityAlive()) break;
                EntityLivingBase target = targets.get(index);
                if (!target.isEntityAlive()) continue;
                // Keep the normal sword's element, attack type, procs, critical chance and native defenses.
                // Native combatAttack reads attack_percentage before its final modifiers and defense handling.
                EntityDamageSourceElement source = AttackType.getDamage(player, ManaElements.Earthm,
                    sword.getSpellType(), sword.getWeaponType(), true, true).setAttackPercentage(MULTIPLIER);
                hit |= target.attackEntityFrom(source, baseDamage);
            }
        } finally {
            consumeAttackCooldown(player, weapon, root);
        }
        return hit;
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
        if (box == null || box.maxY < player.posY - 1.0D || box.minY > player.posY + 3.5D) return false;
        if (!intersectsFootprint(yaw, (box.minX + box.maxX) * 0.5D - player.posX,
            (box.minZ + box.maxZ) * 0.5D - player.posZ, (box.maxX - box.minX) * 0.5D,
            (box.maxZ - box.minZ) * 0.5D)) return false;
        // Use normal block ray tracing: the slam must not reach creatures through a wall.
        return player.canEntityBeSeen(target);
    }

    /** Separating-axis test for the forward 6-by-5 strike rectangle and an entity's horizontal AABB. */
    static boolean intersectsFootprint(double yaw, double x, double z, double halfX, double halfZ) {
        if (!Double.isFinite(yaw) || !Double.isFinite(x) || !Double.isFinite(z) || !Double.isFinite(halfX)
            || !Double.isFinite(halfZ) || halfX < 0.0D || halfZ < 0.0D) return false;
        double angle = Math.toRadians(yaw);
        double forwardX = -Math.sin(angle);
        double forwardZ = Math.cos(angle);
        double sideX = forwardZ;
        double sideZ = -forwardX;
        double halfLength = RANGE * 0.5D;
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
        // EventFx.onPlayerAttackEvent consumes this once for a normal input; an area skill has one input too.
        if (ManaMetalAPI.AttackSpeedWhitelist.contains(weapon.getItem())) return;
        root.carrer.setAttackSpeedMax(CareerCore.getPlayerAttackSpeed(player, weapon));
        root.carrer.setAttackSpeed(root.carrer.getAttackSpeedMax());
        root.carrer.setAttackSpeed();
    }
}
