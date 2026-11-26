package indi.byhfdd.bh3rd.network;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class ServerCommandQueueTest {

    @Test
    public void onePlayerCannotFillTheQueueAndAcceptedCommandsStayInOrder() {
        ServerCommandQueue<Object, String> queue = new ServerCommandQueue<>(3, 2);
        Object first = new Object();
        Object second = new Object();
        assertTrue(queue.offer(first, "start"));
        assertTrue(queue.offer(second, "shoot"));
        assertTrue(queue.offer(first, "release"));
        assertFalse(queue.offer(second, "over capacity"));

        assertEquals("start", queue.poll().message);
        assertTrue(queue.offer(first, "finish"));
        assertEquals("shoot", queue.poll().message);
        assertFalse(queue.offer(first, "over player limit"));
        assertEquals("release", queue.poll().message);
        assertEquals("finish", queue.poll().message);
        assertNull(queue.poll());
    }

    @Test
    public void discardingOnePlayerInstanceKeepsAReplacementConnection() {
        ServerCommandQueue<String, Integer> queue = new ServerCommandQueue<>(3, 1);
        String original = new String("player");
        String replacement = new String("player");
        assertTrue(queue.offer(original, 1));
        assertFalse(queue.offer(original, 2));
        assertTrue(queue.offer(replacement, 3));
        queue.discard(original);
        assertSame(replacement, queue.poll().player);
        assertNull(queue.poll());
        assertTrue(queue.offer(original, 4));
        queue.clear();
        assertNull(queue.poll());
        assertTrue(queue.offer(original, 5));
    }
}
