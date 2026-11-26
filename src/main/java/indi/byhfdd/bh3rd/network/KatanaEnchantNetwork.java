package indi.byhfdd.bh3rd.network;

import cpw.mods.fml.common.network.NetworkRegistry;
import cpw.mods.fml.common.network.simpleimpl.IMessage;
import cpw.mods.fml.common.network.simpleimpl.IMessageHandler;
import cpw.mods.fml.common.network.simpleimpl.MessageContext;
import cpw.mods.fml.common.network.simpleimpl.SimpleNetworkWrapper;
import cpw.mods.fml.relauncher.Side;
import io.netty.buffer.ByteBuf;
import indi.byhfdd.bh3rd.combat.KatanaEnchantSequence;
import net.minecraft.entity.player.EntityPlayerMP;

import java.util.Queue;
import java.util.concurrent.ArrayBlockingQueue;

/** No client classes: handlers only queue requests and authoritative mode receipts. */
public final class KatanaEnchantNetwork {

    public static final byte TOGGLE = 0;
    public static final byte SHOOT = 1;
    private static final Queue<Command> COMMANDS = new ArrayBlockingQueue<>(512);
    private static final Queue<PendingState> STATES = new ArrayBlockingQueue<>(512);
    private static SimpleNetworkWrapper channel;

    private KatanaEnchantNetwork() {}

    public static void init() {
        if (channel != null) return;
        channel = NetworkRegistry.INSTANCE.newSimpleChannel("bh3rd_katana");
        channel.registerMessage(ControlHandler.class, ControlMessage.class, 0, Side.SERVER);
        channel.registerMessage(StateHandler.class, StateMessage.class, 1, Side.CLIENT);
    }

    public static void toggle(int slot) { request(TOGGLE, slot); }
    public static void shoot(int slot) { request(SHOOT, slot); }

    private static void request(byte action, int slot) {
        ControlMessage message = new ControlMessage(action, slot);
        if (channel != null && message.isValid()) channel.sendToServer(message);
    }

    public static Command pollCommand() { return COMMANDS.poll(); }
    public static PendingState pollState() { return STATES.poll(); }
    public static void clearStates() { STATES.clear(); }

    public static void broadcast(EntityPlayerMP player, StateMessage message) {
        if (channel == null || !message.isValid()) return;
        // The sender is at the center and receives this same authoritative receipt.
        channel.sendToAllAround(message,
            new NetworkRegistry.TargetPoint(player.dimension, player.posX, player.posY, player.posZ, 64));
    }

    public static void reply(EntityPlayerMP player, StateMessage message) {
        if (channel != null && message.isValid()) channel.sendTo(message, player);
    }

    public static final class ControlMessage implements IMessage {
        public byte action;
        public int slot;

        public ControlMessage() {}
        public ControlMessage(byte action, int slot) { this.action = action; this.slot = slot; }
        public boolean isValid() { return (action == TOGGLE || action == SHOOT) && slot >= 0 && slot < 9; }

        @Override
        public void fromBytes(ByteBuf buffer) { action = buffer.readByte(); slot = buffer.readUnsignedByte(); }
        @Override
        public void toBytes(ByteBuf buffer) { buffer.writeByte(action); buffer.writeByte(slot); }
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
        public int slot;
        public boolean enabled;
        public boolean pulse;
        public int style;
        public int activeTicks;
        public int cooldownTicks;

        public StateMessage() {}
        public StateMessage(EntityPlayerMP player, int slot, boolean enabled) {
            this(player, slot, enabled, enabled ? KatanaEnchantSequence.ACTIVE_TICKS : 0, 0);
        }

        public StateMessage(EntityPlayerMP player, int slot, boolean enabled, int activeTicks, int cooldownTicks) {
            dimension = player.dimension;
            entityId = player.getEntityId();
            this.slot = slot;
            this.enabled = enabled;
            this.activeTicks = activeTicks;
            this.cooldownTicks = cooldownTicks;
        }

        public boolean isValid() {
            return entityId >= 0 && slot >= 0 && slot < 9 && style >= 0 && style < 4
                && activeTicks >= 0 && activeTicks <= KatanaEnchantSequence.ACTIVE_TICKS
                && cooldownTicks >= 0 && cooldownTicks <= KatanaEnchantSequence.COOLDOWN_TICKS
                && (enabled ? activeTicks > 0 && cooldownTicks == 0 : activeTicks == 0);
        }

        @Override
        public void fromBytes(ByteBuf buffer) {
            dimension = buffer.readInt(); entityId = buffer.readInt(); slot = buffer.readUnsignedByte();
            enabled = buffer.readBoolean(); pulse = buffer.readBoolean(); style = buffer.readUnsignedByte();
            activeTicks = buffer.readUnsignedShort(); cooldownTicks = buffer.readUnsignedShort();
        }

        @Override
        public void toBytes(ByteBuf buffer) {
            buffer.writeInt(dimension); buffer.writeInt(entityId); buffer.writeByte(slot);
            buffer.writeBoolean(enabled); buffer.writeBoolean(pulse); buffer.writeByte(style);
            buffer.writeShort(activeTicks); buffer.writeShort(cooldownTicks);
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
