package indi.byhfdd.bh3rd.client.animation;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import indi.byhfdd.bh3rd.weapon.DaggerCore;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;

import java.util.Map;
import java.util.WeakHashMap;

/** A brief forward stab and recoil using the existing held model pass. */
@SideOnly(Side.CLIENT)
public final class DaggerDashAnimation {

    private static final Map<EntityLivingBase, Swing> SWINGS = new WeakHashMap<>();
    private static final MeleePose LUNGE = new MeleePose(-.24F, .17F, -.58F, -87, -14, 19);
    private static final MeleePose RECOIL = new MeleePose(-.18F, .07F, -.16F, -48, -8, 12);

    private DaggerDashAnimation() {}

    public static void start(EntityPlayer player) {
        ItemStack held = player.getHeldItem();
        if (held != null && held.getItem() instanceof DaggerCore) SWINGS.put(player, new Swing(player, held.getItem()));
    }

    static MeleePose sample(EntityLivingBase entity, float partialTicks) {
        Swing swing = SWINGS.get(entity);
        if (swing == null) return null;
        double age = entity.ticksExisted - swing.started + partialTicks;
        ItemStack held = entity.getHeldItem();
        if (age < 0 || age >= 7 || held == null || held.getItem() != swing.item
            || ((EntityPlayer) entity).inventory.currentItem != swing.slot) {
            SWINGS.remove(entity);
            return null;
        }
        if (age < 1) return MeleeAnimation.interpolate(MeleePose.ZERO, LUNGE, (float) age);
        if (age < 2) return LUNGE;
        if (age < 4) return MeleeAnimation.interpolate(LUNGE, RECOIL, (float) (age - 2) / 2);
        return MeleeAnimation.interpolate(RECOIL, MeleePose.ZERO, (float) (age - 4) / 3);
    }

    private static final class Swing {
        private final Item item;
        private final int slot;
        private final int started;

        private Swing(EntityPlayer player, Item item) {
            this.item = item;
            slot = player.inventory.currentItem;
            started = player.ticksExisted;
        }
    }
}
