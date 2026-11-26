package indi.byhfdd.bh3rd.network;

import net.minecraft.network.INetHandler;

/** Keeps the receiving connection with work deferred to the client tick. */
public final class ClientPacket<M> {

    public final M message;
    public final INetHandler connection;

    ClientPacket(M message, INetHandler connection) {
        this.message = message;
        this.connection = connection;
    }
}
