package indi.byhfdd.bh3rd.combat;

import indi.byhfdd.bh3rd.weapon.DaggerCore;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.IEntityOwnable;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;
import net.minecraftforge.common.util.FakePlayer;
import project.studio.manametalmod.MMM;
import project.studio.manametalmod.battle.AttackType;
import project.studio.manametalmod.battle.EntityDamageSourceElement;
import project.studio.manametalmod.card.UseWeaponResult;
import project.studio.manametalmod.core.CareerCore;
import project.studio.manametalmod.entity.nbt.ManaMetalModRoot;
import project.studio.manametalmod.magic.ManaElements;
import project.studio.manametalmod.manor.ManorPermission;
import project.studio.manametalmod.manor.ManorPermissionType;
import project.studio.manametalmod.potion.PotionEffectM3;
import project.studio.manametalmod.potion.PotionM3;
import project.studio.manametalmod.spell.EventSpell;

/** The ordinary dagger damage source with the dash's damage multiplier. */
public final class DaggerDashDamage {

    private static final float MULTIPLIER = 2.0F;

    private DaggerDashDamage() {}

    public static boolean canUse(EntityPlayer player) {
        return validWeaponState(player) != null;
    }

    private static ManaMetalModRoot validWeaponState(EntityPlayer player) {
        if (player == null || player.worldObj == null || player.worldObj.isRemote || player instanceof FakePlayer
            || !player.isEntityAlive() || player.isUsingItem() || !MMM.canUpdate(player)
            || PotionEffectM3.isPotion(player, PotionM3.potionPlayerDef)
            || !ManorPermission.playerHasManorPermission(player, ManorPermissionType.DAMAGE_ENTITY)) return null;
        ItemStack held = player.getHeldItem();
        if (held == null || !(held.getItem() instanceof DaggerCore)) return null;
        ManaMetalModRoot root = MMM.getEntityNBT(player);
        if (root == null || root.carrer == null || CareerCore.getPlayerCarrer(root) != CareerCore.Assassin
            || MMM.playerCanUseWeapon(player, root) != UseWeaponResult.success) return null;
        return root;
    }

    public static boolean canHit(EntityPlayer player, EntityLivingBase target) {
        if (player == null || target == null || target == player || target.worldObj != player.worldObj
            || !target.isEntityAlive() || !target.canBeCollidedWith() || areTeammates(player, target)) return false;
        if (target instanceof EntityPlayer && !player.canAttackPlayer((EntityPlayer) target)) return false;
        if (target instanceof IEntityOwnable) {
            IEntityOwnable ownable = (IEntityOwnable) target;
            if (player.getUniqueID().toString().equals(ownable.func_152113_b())) return false;
            Entity owner = ownable.getOwner();
            if (owner == player || owner instanceof EntityLivingBase && areTeammates(player, (EntityLivingBase) owner)
                || owner instanceof EntityPlayer && !player.canAttackPlayer((EntityPlayer) owner)) return false;
        }
        return player.canEntityBeSeen(target);
    }

    private static boolean areTeammates(EntityLivingBase first, EntityLivingBase second) {
        return first.isOnSameTeam(second) || second.isOnSameTeam(first);
    }

    public static boolean hit(EntityPlayerMP player, ItemStack weapon, EntityLivingBase target) {
        if (player == null || weapon == null || player.getHeldItem() != weapon || !canHit(player, target)) return false;
        ManaMetalModRoot root = validWeaponState(player);
        if (root == null) return false;
        DaggerCore dagger = (DaggerCore) weapon.getItem();
        float baseDamage = EventSpell.getattack(dagger.getWeaponType(), root.carrer, 0.0F, player);
        if (!Float.isFinite(baseDamage) || baseDamage <= 0) return false;
        EntityDamageSourceElement source = AttackType.getDamage(player, ManaElements.Earthm,
            dagger.getSpellType(), dagger.getWeaponType(), true, true).setAttackPercentage(MULTIPLIER);
        float before = target.getHealth() + Math.max(0, target.getAbsorptionAmount());
        if (!target.attackEntityFrom(source, baseDamage)) return false;
        float after = target.getHealth() + Math.max(0, target.getAbsorptionAmount());
        return Float.isFinite(before) && after < before;
    }
}
