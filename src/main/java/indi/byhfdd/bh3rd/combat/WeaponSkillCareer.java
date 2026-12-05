package indi.byhfdd.bh3rd.combat;

import indi.byhfdd.bh3rd.weapon.BowCore;
import indi.byhfdd.bh3rd.weapon.DaggerCore;
import indi.byhfdd.bh3rd.weapon.HammerCore;
import indi.byhfdd.bh3rd.weapon.KatanaCore;
import indi.byhfdd.bh3rd.weapon.SickleCore;
import indi.byhfdd.bh3rd.weapon.SwordCore;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import project.studio.manametalmod.MMM;
import project.studio.manametalmod.card.UseWeaponResult;
import project.studio.manametalmod.core.CareerCore;
import project.studio.manametalmod.entity.nbt.ManaMetalModRoot;

/** Shared profession rules for this mod's weapon skills. */
public final class WeaponSkillCareer {

    private WeaponSkillCareer() {}

    public static CareerCore required(ItemStack weapon) {
        if (weapon == null) return null;
        Item item = weapon.getItem();
        if (item instanceof SwordCore) return CareerCore.Swordsman;
        if (item instanceof HammerCore) return CareerCore.Knight;
        if (item instanceof BowCore) return CareerCore.Ranger;
        if (item instanceof KatanaCore) return CareerCore.Samurai;
        if (item instanceof DaggerCore) return CareerCore.Assassin;
        if (item instanceof SickleCore) return CareerCore.Summoner;
        return null;
    }

    public static boolean matches(EntityPlayer player) {
        return matches(required(player.getHeldItem()), MMM.getEntityNBT(player));
    }

    static boolean canUse(EntityPlayer player) {
        return canUse(player, MMM.getEntityNBT(player));
    }

    static boolean canUse(EntityPlayer player, ManaMetalModRoot data) {
        return matches(required(player.getHeldItem()), data)
            && MMM.playerCanUseWeapon(player, data) == UseWeaponResult.success;
    }

    private static boolean matches(CareerCore career, ManaMetalModRoot data) {
        return career != null && data != null && data.carrer != null && CareerCore.getPlayerCarrer(data) == career;
    }
}
