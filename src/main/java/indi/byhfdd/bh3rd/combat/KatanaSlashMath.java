package indi.byhfdd.bh3rd.combat;

/** Swept-segment/box collision independent of render frames and projectile tick size. */
final class KatanaSlashMath {

    private KatanaSlashMath() {}

    /** Preserve the shooter's actual look direction; cut style affects rendering only. */
    static double[] forwardVelocity(double lookX, double lookY, double lookZ, double speed) {
        if (!Double.isFinite(lookX) || !Double.isFinite(lookY) || !Double.isFinite(lookZ)
            || !Double.isFinite(speed) || speed <= 0) return null;
        double length = Math.hypot(Math.hypot(lookX, lookY), lookZ);
        if (!Double.isFinite(length) || length <= 1.0E-8D) return null;
        return new double[] { lookX / length * speed, lookY / length * speed, lookZ / length * speed };
    }

    static double hitFraction(double sx, double sy, double sz, double ex, double ey, double ez,
        double minX, double minY, double minZ, double maxX, double maxY, double maxZ) {
        double[] start = { sx, sy, sz }, end = { ex, ey, ez };
        double[] min = { minX, minY, minZ }, max = { maxX, maxY, maxZ };
        double enter = 0, leave = 1;
        for (int axis = 0; axis < 3; axis++) {
            if (!Double.isFinite(start[axis]) || !Double.isFinite(end[axis])
                || !Double.isFinite(min[axis]) || !Double.isFinite(max[axis]) || min[axis] > max[axis]) return -1;
            double direction = end[axis] - start[axis];
            if (Math.abs(direction) < 1.0E-10) {
                if (start[axis] < min[axis] || start[axis] > max[axis]) return -1;
            } else {
                double near = (min[axis] - start[axis]) / direction;
                double far = (max[axis] - start[axis]) / direction;
                if (near > far) { double swap = near; near = far; far = swap; }
                enter = Math.max(enter, near);
                leave = Math.min(leave, far);
                if (enter > leave) return -1;
            }
        }
        return enter;
    }

    static double step(double traveled, double speed, double range) {
        return Double.isFinite(traveled) && Double.isFinite(speed) && Double.isFinite(range)
            && traveled >= 0 && speed > 0 && range > traveled ? Math.min(speed, range - traveled) : 0;
    }
}
