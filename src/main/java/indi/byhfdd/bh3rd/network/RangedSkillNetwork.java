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

public final class RangedSkillNetwork {

    public static final int BOW = 0;
    public static final int SCYTHE = 1;
    public static final int BOW_LAUNCH = 0;
    public static final int BOW_BLOOM = 1;
    public static final int BOW_SHATTER = 2;
    public static final int SCYTHE_SIGIL = 3;
    public static final int SCYTHE_POUNCE = 4;
    public static final int SCYTHE_FINISH = 5;
    public static final int BOW_BURST = 6;
    public static final int SCYTHE_CUT = 7;
    public static final int BOW_RICOCHET = 8;

    private static final double EFFECT_RANGE = 56;
    private static final ServerCommandQueue<EntityPlayerMP, Cast> COMMANDS = new ServerCommandQueue<>(128, 4);
    private static final Queue<ClientPacket<IMessage>> RECEIPTS = new ArrayBlockingQueue<>(256);
    private static SimpleNetworkWrapper channel;

    private RangedSkillNetwork() {}

    public static void init() {
        if (channel != null) return;
        channel = NetworkRegistry.INSTANCE.newSimpleChannel("bh3rd_ranged_sa");
        channel.registerMessage(CastHandler.class, Cast.class, 0, Side.SERVER);
        channel.registerMessage(StateHandler.class, State.class, 1, Side.CLIENT);
        channel.registerMessage(EffectHandler.class, Effect.class, 2, Side.CLIENT);
    }

    public static void cast(int skill, int slot) {
        Cast request = new Cast();
        request.skill = skill;
        request.slot = slot;
        if (channel != null && request.valid()) channel.sendToServer(request);
    }

    public static void state(EntityPlayerMP player, int skill, int activeTicks, int cooldownTicks) {
        State state = new State();
        state.entityId = player.getEntityId();
        state.dimension = player.dimension;
        state.slot = player.inventory.currentItem;
        state.skill = skill;
        state.activeTicks = activeTicks;
        state.cooldownTicks = cooldownTicks;
        if (channel != null && state.valid()) channel.sendTo(state, player);
    }

    public static void effect(EntityPlayerMP caster, int kind, double sx, double sy, double sz,
        double ex, double ey, double ez, int entityId) {
        if (channel == null) return;
        Effect fx = new Effect();
        fx.dimension = caster.dimension;
        fx.kind = kind;
        fx.entityId = entityId;
        fx.sx = sx;
        fx.sy = sy;
        fx.sz = sz;
        fx.ex = ex;
        fx.ey = ey;
        fx.ez = ez;
        if (!fx.valid()) return;
        channel.sendToAllAround(fx, new NetworkRegistry.TargetPoint(caster.dimension,
            (sx + ex) * .5, (sy + ey) * .5, (sz + ez) * .5, EFFECT_RANGE));
    }

    public static ServerCommandQueue.Command<EntityPlayerMP, Cast> pollCommand() { return COMMANDS.poll(); }
    public static void discardCommands(EntityPlayerMP player) { COMMANDS.discard(player); }
    public static void clearCommands() { COMMANDS.clear(); }
    public static ClientPacket<IMessage> pollReceipt() { return RECEIPTS.poll(); }
    public static void clearReceipts() { RECEIPTS.clear(); }

    private static boolean validSkill(int skill) { return skill == BOW || skill == SCYTHE; }
    private static boolean validSlot(int slot) { return slot >= 0 && slot < 9; }

    public static final class Cast implements IMessage {

        public int skill;
        public int slot;

        private boolean valid() { return validSkill(skill) && validSlot(slot); }

        @Override
        public void fromBytes(ByteBuf buffer) {
            skill = buffer.readUnsignedByte();
            slot = buffer.readUnsignedByte();
        }

        @Override
        public void toBytes(ByteBuf buffer) {
            buffer.writeByte(skill);
            buffer.writeByte(slot);
        }
    }

    public static final class State implements IMessage {

        public int entityId;
        public int dimension;
        public int skill;
        public int slot;
        public int activeTicks;
        public int cooldownTicks;

        private boolean valid() {
            return entityId >= 0 && validSkill(skill) && validSlot(slot)
                && activeTicks >= 0 && activeTicks <= 1200 && cooldownTicks >= 0 && cooldownTicks <= 1200;
        }

        @Override
        public void fromBytes(ByteBuf buffer) {
            entityId = buffer.readInt();
            dimension = buffer.readInt();
            skill = buffer.readUnsignedByte();
            slot = buffer.readUnsignedByte();
            activeTicks = buffer.readUnsignedShort();
            cooldownTicks = buffer.readUnsignedShort();
        }

        @Override
        public void toBytes(ByteBuf buffer) {
            buffer.writeInt(entityId);
            buffer.writeInt(dimension);
            buffer.writeByte(skill);
            buffer.writeByte(slot);
            buffer.writeShort(activeTicks);
            buffer.writeShort(cooldownTicks);
        }
    }

    public static final class Effect implements IMessage {

        public int dimension;
        public int kind;
        public int entityId;
        public double sx, sy, sz, ex, ey, ez;

        private boolean valid() {
            double dx = ex - sx, dy = ey - sy, dz = ez - sz;
            return kind >= BOW_LAUNCH && kind <= BOW_RICOCHET && entityId >= -1
                && Double.isFinite(sx) && Double.isFinite(sy) && Double.isFinite(sz)
                && dx * dx + dy * dy + dz * dz <= 64 * 64;
        }

        @Override
        public void fromBytes(ByteBuf buffer) {
            dimension = buffer.readInt();
            kind = buffer.readUnsignedByte();
            entityId = buffer.readInt();
            sx = buffer.readDouble();
            sy = buffer.readDouble();
            sz = buffer.readDouble();
            ex = buffer.readDouble();
            ey = buffer.readDouble();
            ez = buffer.readDouble();
        }

        @Override
        public void toBytes(ByteBuf buffer) {
            buffer.writeInt(dimension);
            buffer.writeByte(kind);
            buffer.writeInt(entityId);
            buffer.writeDouble(sx);
            buffer.writeDouble(sy);
            buffer.writeDouble(sz);
            buffer.writeDouble(ex);
            buffer.writeDouble(ey);
            buffer.writeDouble(ez);
        }
    }

    public static final class CastHandler implements IMessageHandler<Cast, IMessage> {
        @Override
        public IMessage onMessage(Cast message, MessageContext context) {
            if (context.side == Side.SERVER && message.valid()) COMMANDS.offer(context.getServerHandler().playerEntity, message);
            return null;
        }
    }

    public static final class StateHandler implements IMessageHandler<State, IMessage> {
        @Override
        public IMessage onMessage(State message, MessageContext context) {
            if (context.side == Side.CLIENT && message.valid()) RECEIPTS.offer(new ClientPacket<>(message, context.netHandler));
            return null;
        }
    }

    public static final class EffectHandler implements IMessageHandler<Effect, IMessage> {
        @Override
        public IMessage onMessage(Effect message, MessageContext context) {
            if (context.side == Side.CLIENT && message.valid()) RECEIPTS.offer(new ClientPacket<>(message, context.netHandler));
            return null;
        }
    }
}
