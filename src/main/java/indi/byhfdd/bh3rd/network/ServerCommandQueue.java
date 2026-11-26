package indi.byhfdd.bh3rd.network;

import java.util.ArrayDeque;
import java.util.IdentityHashMap;
import java.util.Map;

/** Bounded Netty-to-server queue with a separate pending limit for each player instance. */
public final class ServerCommandQueue<P, M> {

    private final ArrayDeque<Command<P, M>> pending = new ArrayDeque<>();
    private final Map<P, Integer> counts = new IdentityHashMap<>();
    private final int capacity;
    private final int perPlayerLimit;

    ServerCommandQueue(int capacity, int perPlayerLimit) {
        this.capacity = capacity;
        this.perPlayerLimit = perPlayerLimit;
    }

    synchronized boolean offer(P player, M message) {
        if (player == null || pending.size() >= capacity) return false;
        int count = counts.getOrDefault(player, 0);
        if (count >= perPlayerLimit) return false;
        pending.addLast(new Command<>(player, message));
        counts.put(player, count + 1);
        return true;
    }

    synchronized Command<P, M> poll() {
        Command<P, M> command = pending.pollFirst();
        if (command == null) return null;
        int count = counts.get(command.player);
        if (count == 1) counts.remove(command.player);
        else counts.put(command.player, count - 1);
        return command;
    }

    synchronized void discard(P player) {
        if (counts.remove(player) != null) pending.removeIf(command -> command.player == player);
    }

    synchronized void clear() {
        pending.clear();
        counts.clear();
    }

    public static final class Command<P, M> {
        public final P player;
        public final M message;

        private Command(P player, M message) {
            this.player = player;
            this.message = message;
        }
    }
}
