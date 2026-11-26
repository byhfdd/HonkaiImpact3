package indi.byhfdd.bh3rd.network;

import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.world.WorldServer;

public final class ServerPlayers {

    private ServerPlayers() {}

    /** Check the current connection and the world's entity index on the server thread. */
    public static boolean isOnline(EntityPlayerMP player) {
        return player != null && player.isEntityAlive() && player.worldObj instanceof WorldServer
            && player.playerNetServerHandler != null && player.playerNetServerHandler.playerEntity == player
            && player.worldObj.getEntityByID(player.getEntityId()) == player;
    }
}
