package indi.byhfdd.bh3rd.loader;

import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.PlayerEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import cpw.mods.fml.common.registry.EntityRegistry;
import indi.byhfdd.bh3rd.Main;
import indi.byhfdd.bh3rd.combat.BowBloom;
import indi.byhfdd.bh3rd.combat.EntityBowRicochet;
import indi.byhfdd.bh3rd.combat.GreatswordSlam;
import indi.byhfdd.bh3rd.combat.SummonHunt;
import indi.byhfdd.bh3rd.network.RangedSkillNetwork;
import indi.byhfdd.bh3rd.network.RangedSkillNetwork.Cast;
import indi.byhfdd.bh3rd.network.ServerCommandQueue.Command;
import indi.byhfdd.bh3rd.network.ServerPlayers;
import indi.byhfdd.bh3rd.weapon.BowCore;
import indi.byhfdd.bh3rd.weapon.SickleCore;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;
import net.minecraftforge.common.MinecraftForge;

public final class RangedSkillLoader {

    private static final RangedSkillLoader INSTANCE = new RangedSkillLoader();
    private static boolean initialized;
    private long tick;

    private RangedSkillLoader() {}

    public static void init() {
        if (initialized) return;
        initialized = true;
        RangedSkillNetwork.init();
        EntityRegistry.registerModEntity(BowBloom.BloomArrow.class, "BowBloomArrow", 73, Main.instance, 64, 1, true);
        EntityRegistry.registerModEntity(EntityBowRicochet.class, "BowRicochet", 74, Main.instance, 64, 1, false);
        FMLCommonHandler.instance().bus().register(INSTANCE);
        MinecraftForge.EVENT_BUS.register(new BowBloom());
    }

    public static void resetServer() {
        INSTANCE.tick = 0;
        RangedSkillNetwork.clearCommands();
        BowBloom.reset();
        SummonHunt.reset();
    }

    @SubscribeEvent
    public void onTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        tick++;
        BowBloom.tick(tick);
        SummonHunt.tick(tick);
        for (int index = 0; index < 128; index++) {
            Command<EntityPlayerMP, Cast> command = RangedSkillNetwork.pollCommand();
            if (command == null) break;
            EntityPlayerMP player = command.player;
            if (!ServerPlayers.isOnline(player) || command.message.slot != player.inventory.currentItem
                || player.openContainer != player.inventoryContainer || player.inventory.getItemStack() != null
                || GreatswordSlam.isBusy(player)) continue;
            ItemStack held = player.getHeldItem();
            if (held == null) continue;
            if (command.message.skill == RangedSkillNetwork.BOW && held.getItem() instanceof BowCore) BowBloom.activate(player);
            if (command.message.skill == RangedSkillNetwork.SCYTHE && held.getItem() instanceof SickleCore) SummonHunt.activate(player);
        }
    }

    @SubscribeEvent
    public void onLogin(PlayerEvent.PlayerLoggedInEvent event) { changePlayer(event.player, true); }

    @SubscribeEvent
    public void onLogout(PlayerEvent.PlayerLoggedOutEvent event) { changePlayer(event.player, false); }

    @SubscribeEvent
    public void onRespawn(PlayerEvent.PlayerRespawnEvent event) { changePlayer(event.player, true); }

    @SubscribeEvent
    public void onDimension(PlayerEvent.PlayerChangedDimensionEvent event) { changePlayer(event.player, true); }

    private static void changePlayer(EntityPlayer actor, boolean sync) {
        if (!(actor instanceof EntityPlayerMP)) return;
        EntityPlayerMP player = (EntityPlayerMP) actor;
        RangedSkillNetwork.discardCommands(player);
        BowBloom.interrupt(player);
        SummonHunt.interrupt(player);
        if (!sync) return;
        BowBloom.sync(player);
        SummonHunt.sync(player);
    }
}
