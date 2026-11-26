package indi.byhfdd.bh3rd.loader;

import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import indi.byhfdd.bh3rd.client.effect.MeleeHitEffects;
import indi.byhfdd.bh3rd.combat.MeleeAttackRules;
import indi.byhfdd.bh3rd.network.ClientPacket;
import indi.byhfdd.bh3rd.network.CombatEffectsNetwork;
import indi.byhfdd.bh3rd.network.HitEffectMessage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.network.NetHandlerPlayClient;
import net.minecraft.world.World;

/** Client main-thread delivery for visual-only network messages. */
@SideOnly(Side.CLIENT)
public final class ClientEffectLoader {

    private static boolean initialized;

    private ClientEffectLoader() {}

    public static void init() {
        if (initialized) return;
        initialized = true;
        FMLCommonHandler.instance().bus().register(new ClientEffectLoader());
    }

    @SubscribeEvent
    public void onClientTick(TickEvent.ClientTickEvent event) {
        Minecraft mc = Minecraft.getMinecraft();
        MeleeAttackRules.setLocalPlayer(mc.thePlayer);
        if (event.phase != TickEvent.Phase.END) return;
        NetHandlerPlayClient connection = mc.getNetHandler();
        World world = mc.theWorld;
        if (connection == null) {
            CombatEffectsNetwork.clearClientHits();
            return;
        }
        if (world == null) return;
        for (int i = 0; i < 64; i++) {
            ClientPacket<HitEffectMessage> packet = CombatEffectsNetwork.pollClientHit();
            if (packet == null) break;
            HitEffectMessage hit = packet.message;
            if (packet.connection == connection && hit.dimensionId == world.provider.dimensionId) {
                MeleeHitEffects.spawn(world, hit.targetEntityId, hit.hitX, hit.hitY, hit.hitZ, hit.attackerYaw, hit.seed);
            }
        }
    }
}
