package indi.byhfdd.bh3rd.network;

import cpw.mods.fml.common.network.NetworkRegistry;
import cpw.mods.fml.common.network.simpleimpl.IMessage;
import cpw.mods.fml.common.network.simpleimpl.IMessageHandler;
import cpw.mods.fml.common.network.simpleimpl.MessageContext;
import cpw.mods.fml.common.network.simpleimpl.SimpleNetworkWrapper;
import cpw.mods.fml.relauncher.Side;
import indi.byhfdd.bh3rd.combat.DaggerDash;
import io.netty.buffer.ByteBuf;
import net.minecraft.entity.player.EntityPlayerMP;

import java.util.Queue;
import java.util.concurrent.ArrayBlockingQueue;

public final class DaggerDashNetwork {

    public static final byte TOGGLE = 0;
    public static final byte DASH = 1;
    private static final ServerCommandQueue<EntityPlayerMP, Request> COMMANDS = new ServerCommandQueue<>(256, 16);
    private static final Queue<ClientPacket<IMessage>> RECEIPTS = new ArrayBlockingQueue<>(256);
    private static SimpleNetworkWrapper channel;

    private DaggerDashNetwork() {}

    public static void init() {
        if (channel != null) return;
        channel = NetworkRegistry.INSTANCE.newSimpleChannel("bh3rd_dagger");
        channel.registerMessage(RequestHandler.class, Request.class, 0, Side.SERVER);
        channel.registerMessage(StateHandler.class, State.class, 1, Side.CLIENT);
        channel.registerMessage(BurstHandler.class, Burst.class, 2, Side.CLIENT);
    }

    public static void request(byte action, int slot) {
        Request request = new Request(action, slot);
        if (channel != null && request.isValid()) channel.sendToServer(request);
    }

    public static ServerCommandQueue.Command<EntityPlayerMP, Request> pollCommand() { return COMMANDS.poll(); }
    public static void discardCommands(EntityPlayerMP player) { COMMANDS.discard(player); }
    public static void clearCommands() { COMMANDS.clear(); }
    public static ClientPacket<IMessage> pollReceipt() { return RECEIPTS.poll(); }
    public static void clearReceipts() { RECEIPTS.clear(); }

    public static void sendState(EntityPlayerMP player, State state) {
        if (channel != null && state.isValid()) channel.sendTo(state, player);
    }

    public static void sendBurst(Burst burst) {
        if (channel == null || !burst.isValid()) return;
        channel.sendToAllAround(burst, new NetworkRegistry.TargetPoint(
            burst.dimension, burst.endX, burst.endY, burst.endZ, 48));
    }

    public static final class Request implements IMessage {
        public byte action;
        public int slot;

        public Request() {}

        private Request(byte action, int slot) {
            this.action = action;
            this.slot = slot;
        }

        boolean isValid() { return (action == TOGGLE || action == DASH) && slot >= 0 && slot < 9; }

        @Override
        public void fromBytes(ByteBuf buffer) {
            action = buffer.readByte();
            slot = buffer.readUnsignedByte();
        }

        @Override
        public void toBytes(ByteBuf buffer) {
            buffer.writeByte(action);
            buffer.writeByte(slot);
        }
    }

    public static final class State implements IMessage {
        public int dimension;
        public int entityId;
        public int slot;
        public int activeTicks;
        public int cooldownTicks;

        public State() {}

        public State(EntityPlayerMP player, int slot, int activeTicks, int cooldownTicks) {
            dimension = player.dimension;
            entityId = player.getEntityId();
            this.slot = slot;
            this.activeTicks = activeTicks;
            this.cooldownTicks = cooldownTicks;
        }

        boolean isValid() {
            return entityId >= 0 && slot >= 0 && slot < 9
                && activeTicks >= 0 && activeTicks <= DaggerDash.ACTIVE_TICKS
                && cooldownTicks >= 0 && cooldownTicks <= DaggerDash.COOLDOWN_TICKS
                && (activeTicks == 0 || cooldownTicks == 0);
        }

        @Override
        public void fromBytes(ByteBuf buffer) {
            dimension = buffer.readInt();
            entityId = buffer.readInt();
            slot = buffer.readUnsignedByte();
            activeTicks = buffer.readUnsignedShort();
            cooldownTicks = buffer.readUnsignedShort();
        }

        @Override
        public void toBytes(ByteBuf buffer) {
            buffer.writeInt(dimension);
            buffer.writeInt(entityId);
            buffer.writeByte(slot);
            buffer.writeShort(activeTicks);
            buffer.writeShort(cooldownTicks);
        }
    }

    public static final class Burst implements IMessage {
        public int dimension;
        public int entityId;
        public double startX, startY, startZ, endX, endY, endZ;
        public float yaw;
        public boolean hit;

        public Burst() {}

        public Burst(EntityPlayerMP player, double startX, double startY, double startZ, float yaw, boolean hit) {
            dimension = player.dimension;
            entityId = player.getEntityId();
            this.startX = startX;
            this.startY = startY;
            this.startZ = startZ;
            endX = player.posX;
            endY = player.boundingBox.minY;
            endZ = player.posZ;
            this.yaw = yaw;
            this.hit = hit;
        }

        boolean isValid() {
            return entityId >= 0 && Float.isFinite(yaw) && Double.isFinite(startX) && Double.isFinite(startY)
                && Double.isFinite(startZ) && Double.isFinite(endX) && Double.isFinite(endY) && Double.isFinite(endZ)
                && Math.hypot(endX - startX, endZ - startZ) <= 3 && Math.abs(endY - startY) <= 1;
        }

        @Override
        public void fromBytes(ByteBuf buffer) {
            dimension = buffer.readInt();
            entityId = buffer.readInt();
            startX = buffer.readDouble();
            startY = buffer.readDouble();
            startZ = buffer.readDouble();
            endX = buffer.readDouble();
            endY = buffer.readDouble();
            endZ = buffer.readDouble();
            yaw = buffer.readFloat();
            hit = buffer.readBoolean();
        }

        @Override
        public void toBytes(ByteBuf buffer) {
            buffer.writeInt(dimension);
            buffer.writeInt(entityId);
            buffer.writeDouble(startX);
            buffer.writeDouble(startY);
            buffer.writeDouble(startZ);
            buffer.writeDouble(endX);
            buffer.writeDouble(endY);
            buffer.writeDouble(endZ);
            buffer.writeFloat(yaw);
            buffer.writeBoolean(hit);
        }
    }

    public static final class RequestHandler implements IMessageHandler<Request, IMessage> {
        @Override
        public IMessage onMessage(Request message, MessageContext context) {
            if (context.side == Side.SERVER && message.isValid()) {
                COMMANDS.offer(context.getServerHandler().playerEntity, message);
            }
            return null;
        }
    }

    public static final class StateHandler implements IMessageHandler<State, IMessage> {
        @Override
        public IMessage onMessage(State message, MessageContext context) {
            if (context.side == Side.CLIENT && message.isValid()) RECEIPTS.offer(new ClientPacket<>(message, context.netHandler));
            return null;
        }
    }

    public static final class BurstHandler implements IMessageHandler<Burst, IMessage> {
        @Override
        public IMessage onMessage(Burst message, MessageContext context) {
            if (context.side == Side.CLIENT && message.isValid()) RECEIPTS.offer(new ClientPacket<>(message, context.netHandler));
            return null;
        }
    }
}
