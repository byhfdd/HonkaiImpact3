package indi.byhfdd.bh3rd.moon;

import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraftforge.event.entity.living.LivingFallEvent;

public final class MoonEvents {

    @SubscribeEvent
    public void playerTick(TickEvent.PlayerTickEvent event) {
        EntityPlayer player = event.player;
        if (event.phase != TickEvent.Phase.END || player.dimension != MoonContent.dimensionId) return;
        if (!player.worldObj.isRemote && player.posY < 5.0D && player instanceof EntityPlayerMP) {
            MoonTravel.toBase((EntityPlayerMP) player);
            return;
        }
        if (MoonContent.lowGravity && player.isEntityAlive() && !player.onGround && !player.capabilities.isFlying
            && player.ridingEntity == null && !player.isInWater() && !player.handleLavaMovement() && !player.isOnLadder()) {
            player.motionY += 0.052D;
        }
    }

    @SubscribeEvent
    public void onFall(LivingFallEvent event) {
        if (MoonContent.lowGravity && event.entityLiving.dimension == MoonContent.dimensionId) {
            event.distance *= 0.36F;
        }
    }
}
