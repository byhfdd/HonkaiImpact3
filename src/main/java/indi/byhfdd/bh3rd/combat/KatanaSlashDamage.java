package indi.byhfdd.bh3rd.combat;

import indi.byhfdd.bh3rd.weapon.KatanaCore;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.passive.EntityTameable;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;
import project.studio.manametalmod.MMM;
import project.studio.manametalmod.battle.AttackType;
import project.studio.manametalmod.battle.EntityDamageSourceElement;
import project.studio.manametalmod.entity.nbt.ManaMetalModRoot;
import project.studio.manametalmod.magic.ManaElements;
import project.studio.manametalmod.spell.EventSpell;

/** A ranged receipt of the katana's ordinary main hit. No normal-attack CD is read or consumed here. */
public final class KatanaSlashDamage {

    public static final float MULTIPLIER = 2.0F;

    private KatanaSlashDamage() {}

    /** Capture the normal single-target base at firing, before the projectile is in flight. */
    public static float baseAttack(EntityPlayerMP player, ItemStack weapon) {
        if (weapon == null || !(weapon.getItem() instanceof KatanaCore) || player.getHeldItem() != weapon
            || !KatanaEnchant.canAct(player)) return 0;
        ManaMetalModRoot root = MMM.getEntityNBT(player);
        if (root == null || root.carrer == null) return 0;
        KatanaCore katana = (KatanaCore) weapon.getItem();
        float damage = EventSpell.getattack(katana.getWeaponType(), root.carrer, 0, player);
        // These are the ordinary katana's air and empty-sword-power main-hit modifiers in ManaMetal 8.0.8.
        if (!player.onGround) damage *= 1.25F;
        if (root.carrer.career_resource != null && root.carrer.career_resource.length > 0
            && root.carrer.career_resource[0] == 0) damage *= 3.0F;
        return Float.isFinite(damage) && damage > 0 ? damage : 0;
    }

    public static boolean canHit(EntityPlayer player, EntityLivingBase target) {
        if (target == player || target.worldObj != player.worldObj || !target.isEntityAlive()
            || !target.canBeCollidedWith() || player.isOnSameTeam(target) || target.isOnSameTeam(player)) return false;
        if (target instanceof EntityPlayer && !player.canAttackPlayer((EntityPlayer) target)) return false;
        if (target instanceof EntityTameable) {
            EntityLivingBase owner = ((EntityTameable) target).getOwner();
            if (owner == player || (owner != null && player.isOnSameTeam(owner))) return false;
        }
        return true;
    }

    public static boolean hit(EntityPlayerMP player, ItemStack weapon, EntityLivingBase target, float baseDamage) {
        if (weapon == null || !(weapon.getItem() instanceof KatanaCore) || player.getHeldItem() != weapon
            || !KatanaEnchant.canAct(player) || !canHit(player, target)
            || !Float.isFinite(baseDamage) || baseDamage <= 0) return false;
        KatanaCore katana = (KatanaCore) weapon.getItem();
        EntityDamageSourceElement damage = AttackType.getDamage(player, ManaElements.Wind,
            katana.getSpellType(), katana.getWeaponType(), true, true).setAttackPercentage(MULTIPLIER);
        // Keep native criticals, armor, damage caps and hurt immunity; do not replay the katana's splash/procs.
        return target.attackEntityFrom(damage, baseDamage);
    }
}
