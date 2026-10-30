package indi.byhfdd.bh3rd.moon.machine;

import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.eventhandler.EventPriority;
import net.minecraft.entity.Entity;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingEvent.LivingUpdateEvent;

/** Trial progress is driven by real death events, never by unloaded entities disappearing from a query. */
public class MoonMachineEvents {

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onDeath(LivingDeathEvent event) {
        Entity mob = event.entityLiving;
        if (mob.worldObj.isRemote) return;
        NBTTagCompound tag = mob.getEntityData();
        String trial = tag.getString("bh3rdMoonTrial");
        if (trial.isEmpty()) return;
        TileEntity tile = mob.worldObj.getTileEntity(tag.getInteger("trialX"), tag.getInteger("trialY"),
            tag.getInteger("trialZ"));
        if (tile instanceof TileMoonMachine) ((TileMoonMachine) tile).recordTrialDeath(mob, trial);
    }

    @SubscribeEvent
    public void onEntityTick(LivingUpdateEvent event) {
        Entity mob = event.entityLiving;
        if (mob.worldObj.isRemote || mob.ticksExisted % 20 != 0) return;
        NBTTagCompound tag = mob.getEntityData();
        String trial = tag.getString("bh3rdMoonTrial");
        if (trial.isEmpty()) return;
        int x = tag.getInteger("trialX");
        int y = tag.getInteger("trialY");
        int z = tag.getInteger("trialZ");
        if (!mob.worldObj.blockExists(x, y, z)) return;
        TileEntity tile = mob.worldObj.getTileEntity(x, y, z);
        if (!(tile instanceof TileMoonMachine) || !((TileMoonMachine) tile).ownsTrial(trial)) {
            mob.setDead();
        }
    }
}
