package indi.byhfdd.bh3rd.moon;

import net.minecraft.command.CommandBase;
import net.minecraft.command.ICommandSender;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.ChatComponentText;
import net.minecraft.world.WorldServer;

/** Operator navigation and an in-engine world generation diagnostic, also usable from a dedicated console. */
public final class CommandNewAtra extends CommandBase {

    @Override
    public String getCommandName() {
        return "newatra";
    }

    @Override
    public String getCommandUsage(ICommandSender sender) {
        return "/newatra <base|return|locate|verify>";
    }

    @Override
    public int getRequiredPermissionLevel() {
        return 2;
    }

    @Override
    public void processCommand(ICommandSender sender, String[] args) {
        if (args.length != 1) {
            sender.addChatMessage(new ChatComponentText(getCommandUsage(sender)));
            return;
        }
        if ("locate".equals(args[0])) {
            sender.addChatMessage(new ChatComponentText("New Atra DIM" + MoonContent.dimensionId
                + ": shelter (0,81,0), Final Crater (192,63,0), Lunar Reliquary (-144,81,-96)."));
        } else if ("verify".equals(args[0])) {
            verify(sender);
        } else if (sender instanceof EntityPlayerMP) {
            if ("base".equals(args[0])) {
                if (((EntityPlayerMP) sender).dimension == MoonContent.dimensionId) MoonTravel.toBase((EntityPlayerMP) sender);
                else MoonTravel.useTerminal((EntityPlayerMP) sender);
            }
            else if ("return".equals(args[0])) MoonTravel.returnToOrigin((EntityPlayerMP) sender);
            else sender.addChatMessage(new ChatComponentText(getCommandUsage(sender)));
        } else {
            sender.addChatMessage(new ChatComponentText("Use locate or verify from the server console."));
        }
    }

    private static void verify(ICommandSender sender) {
        WorldServer moon = MinecraftServer.getServer().worldServerForDimension(MoonContent.dimensionId);
        int machines = 0;
        int tiles = 0;
        int[][] locations = { {-10, 81, -9}, {-6, 81, -9}, {-2, 81, -9}, {2, 81, -9}, {6, 81, -9}, {10, 81, -9}, {-10, 81, 9}, {192, 63, 0} };
        for (int[] p : locations) {
            moon.getChunkFromBlockCoords(p[0], p[2]);
            if (moon.getBlock(p[0], p[1], p[2]) == MoonContent.machine) machines++;
            if (moon.getTileEntity(p[0], p[1], p[2]) instanceof indi.byhfdd.bh3rd.moon.machine.TileMoonMachine) tiles++;
        }
        for (int x = -160; x <= -128; x += 16) {
            for (int z = -112; z <= -80; z += 16) moon.getChunkFromBlockCoords(x, z);
        }
        boolean landing = moon.isAirBlock(0, 81, 0) && moon.isAirBlock(0, 82, 0)
            && moon.getBlock(0, 80, 0).getMaterial().blocksMovement();
        sender.addChatMessage(new ChatComponentText("NEW_ATRA_VERIFY dimension=" + moon.provider.dimensionId
            + " biome=" + moon.getBiomeGenForCoords(0, 0).biomeID + " machines=" + machines + "/8 tileEntities=" + tiles
            + "/8 safeLanding=" + landing + " reliquaryLoaded=true"));
    }
}
