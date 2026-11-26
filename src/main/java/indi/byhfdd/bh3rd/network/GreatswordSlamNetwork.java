package indi.byhfdd.bh3rd.network;

import cpw.mods.fml.common.network.NetworkRegistry;
import cpw.mods.fml.common.network.simpleimpl.IMessage;
import cpw.mods.fml.common.network.simpleimpl.IMessageHandler;
import cpw.mods.fml.common.network.simpleimpl.MessageContext;
import cpw.mods.fml.common.network.simpleimpl.SimpleNetworkWrapper;
import cpw.mods.fml.relauncher.Side;
import io.netty.buffer.ByteBuf;
import net.minecraft.entity.player.EntityPlayerMP;

import java.util.Queue;
import java.util.concurrent.ArrayBlockingQueue;

/** No client classes: both handlers hand work to the appropriate main-thread loader. */
public final class GreatswordSlamNetwork {

    public static final byte START = 0;
    public static final byte RELEASE = 1;
    public static final byte CANCEL = 2;
    public static final byte IMPACT = 3;
    public static final byte FINISH = 4;
    public static final byte SWORD = 0;
    public static final byte LANCE = 1;
    private static final Queue<Command> COMMANDS = new ArrayBlockingQueue<>(256);
    private static final Queue<PendingState> STATES = new ArrayBlockingQueue<>(256);
    private static SimpleNetworkWrapper channel;

    private GreatswordSlamNetwork() {}

    public static void init() {
        if (channel != null) return;
        channel = NetworkRegistry.INSTANCE.newSimpleChannel("bh3rd_slam");
        channel.registerMessage(ControlHandler.class, ControlMessage.class, 0, Side.SERVER);
        channel.registerMessage(StateHandler.class, StateMessage.class, 1, Side.CLIENT);
    }

    public static void control(byte action, int slot, int sequence) {
        if (channel != null) channel.sendToServer(new ControlMessage(action, slot, sequence));
    }

    public static Command pollCommand() { return COMMANDS.poll(); }
    public static PendingState pollState() { return STATES.poll(); }
    public static void clearStates() { STATES.clear(); }

    public static void broadcast(StateMessage message) {
        if (channel == null || !message.isValid()) return;
        channel.sendToAllAround(message,
            new NetworkRegistry.TargetPoint(message.dimension, message.x, message.y, message.z, 48));
    }

    public static void reply(EntityPlayerMP player, StateMessage message) {
        if (channel != null && message.isValid()) channel.sendTo(message, player);
    }

    public static final class ControlMessage implements IMessage {
        public byte action;
        public int slot;
        public int sequence;

        public ControlMessage() {}
        public ControlMessage(byte action, int slot, int sequence) {
            this.action = action;
            this.slot = slot;
            this.sequence = sequence;
        }
        public boolean isValid() { return action >= START && action <= CANCEL && slot >= 0 && slot < 9; }
        @Override
        public void fromBytes(ByteBuf buffer) {
            action = buffer.readByte();
            slot = buffer.readUnsignedByte();
            sequence = buffer.readInt();
        }
        @Override
        public void toBytes(ByteBuf buffer) {
            buffer.writeByte(action);
            buffer.writeByte(slot);
            buffer.writeInt(sequence);
        }
    }

    public static final class Command {
        public final EntityPlayerMP player;
        public final ControlMessage message;
        private Command(EntityPlayerMP player, ControlMessage message) { this.player = player; this.message = message; }
    }

    public static final class ControlHandler implements IMessageHandler<ControlMessage, IMessage> {
        @Override
        public IMessage onMessage(ControlMessage message, MessageContext context) {
            if (context.side == Side.SERVER && message.isValid()) {
                COMMANDS.offer(new Command(context.getServerHandler().playerEntity, message));
            }
            return null;
        }
    }

    public static final class StateMessage implements IMessage {
        public int dimension;
        public int entityId;
        public int sequence;
        public byte phase;
        public byte skill;
        public boolean hit = true;
        public double x;
        public double y;
        public double z;
        public float yaw;
        public int cooldown;

        public StateMessage() {}
        public StateMessage(EntityPlayerMP player, byte phase, int sequence, float yaw, int cooldown) {
            this(player, phase, sequence, yaw, cooldown, SWORD);
        }
        public StateMessage(EntityPlayerMP player, byte phase, int sequence, float yaw, int cooldown, byte skill) {
            dimension = player.dimension;
            entityId = player.getEntityId();
            this.phase = phase;
            this.sequence = sequence;
            x = player.posX;
            y = player.boundingBox.minY;
            z = player.posZ;
            this.yaw = yaw;
            this.cooldown = cooldown;
            this.skill = skill;
        }
        public boolean isValid() {
            return entityId >= 0 && phase >= START && phase <= FINISH && skill >= SWORD && skill <= LANCE && Double.isFinite(x)
                && Double.isFinite(y) && Double.isFinite(z) && Float.isFinite(yaw)
                && Math.abs(x) <= 3.0E7 && Math.abs(z) <= 3.0E7 && Math.abs(y) <= 1.0E6
                && cooldown >= 0 && cooldown <= 1200;
        }
        @Override
        public void fromBytes(ByteBuf buffer) {
            dimension = buffer.readInt(); entityId = buffer.readInt(); sequence = buffer.readInt();
            phase = buffer.readByte(); skill = buffer.readByte(); hit = buffer.readBoolean();
            x = buffer.readDouble(); y = buffer.readDouble(); z = buffer.readDouble();
            yaw = buffer.readFloat(); cooldown = buffer.readInt();
        }
        @Override
        public void toBytes(ByteBuf buffer) {
            buffer.writeInt(dimension); buffer.writeInt(entityId); buffer.writeInt(sequence);
            buffer.writeByte(phase); buffer.writeByte(skill); buffer.writeBoolean(hit);
            buffer.writeDouble(x); buffer.writeDouble(y); buffer.writeDouble(z);
            buffer.writeFloat(yaw); buffer.writeInt(cooldown);
        }
    }

    public static final class PendingState {
        public final StateMessage message;
        public final Object connection;
        private PendingState(StateMessage message, Object connection) { this.message = message; this.connection = connection; }
    }

    public static final class StateHandler implements IMessageHandler<StateMessage, IMessage> {
        @Override
        public IMessage onMessage(StateMessage message, MessageContext context) {
            if (context.side == Side.CLIENT && message.isValid()) STATES.offer(new PendingState(message, context.netHandler));
            return null;
        }
    }
}
