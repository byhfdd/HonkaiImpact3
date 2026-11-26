package indi.byhfdd.bh3rd.client.effect;

/** A stable, rolled coordinate frame: all four cuts share the same forward flight direction. */
public final class KatanaSlashGeometry {

    private static final double[] ROLLS = { 0, 90, 45, -45 };

    private KatanaSlashGeometry() {}

    public static Frame frame(double dx, double dy, double dz, float yaw, float pitch, int style) {
        if (!Double.isFinite(dx) || !Double.isFinite(dy) || !Double.isFinite(dz)) return null;
        double length = Math.hypot(Math.hypot(dx, dz), dy);
        if (!Double.isFinite(length)) return null;
        if (length < 1.0E-7) {
            if (!Float.isFinite(yaw) || !Float.isFinite(pitch)) return null;
            double horizontal = Math.cos(Math.toRadians(pitch));
            dx = -Math.sin(Math.toRadians(yaw)) * horizontal;
            dy = -Math.sin(Math.toRadians(pitch));
            dz = Math.cos(Math.toRadians(yaw)) * horizontal;
            length = 1;
        }
        dx /= length; dy /= length; dz /= length;
        double horizontal = Math.hypot(dx, dz);
        double rx = horizontal < 1.0E-7 ? 1 : dz / horizontal;
        double ry = 0;
        double rz = horizontal < 1.0E-7 ? 0 : -dx / horizontal;
        if (horizontal < 1.0E-7) {
            // Project a stable right axis onto the plane normal to near-vertical flight.
            rx -= dx * dx;
            ry = -dx * dy;
            rz = -dx * dz;
            double rightLength = Math.hypot(Math.hypot(rx, rz), ry);
            rx /= rightLength; ry /= rightLength; rz /= rightLength;
        }
        double ux = dy * rz - dz * ry;
        double uy = dz * rx - dx * rz;
        double uz = dx * ry - dy * rx;
        double angle = Math.toRadians(ROLLS[Math.floorMod(style, ROLLS.length)]);
        double c = Math.cos(angle), s = Math.sin(angle);
        return new Frame(rx * c + ux * s, ry * c + uy * s, rz * c + uz * s,
            -rx * s + ux * c, -ry * s + uy * c, -rz * s + uz * c, dx, dy, dz);
    }

    /**
     * The arc is in the span/flight plane, never the span/up plane. Its center is the leading edge at
     * the projectile position, and its two wings sweep backwards. Additional wake slices move only aft.
     */
    public static EdgePoint edge(double sample, double scale, double behind) {
        if (!Double.isFinite(sample) || !Double.isFinite(scale) || !Double.isFinite(behind)
            || scale <= 0) return null;
        double t = Math.max(0, Math.min(1, sample));
        double theta = (t - .5) * 2.65;
        double across = Math.sin(theta) * 1.33 * scale;
        double forward = (Math.cos(theta) - 1) * .95 * scale + Math.min(0, behind);
        if (!Double.isFinite(across) || !Double.isFinite(forward)) return null;
        return new EdgePoint(across, forward, Math.pow(Math.sin(Math.PI * t), .65));
    }

    public static float opacity(double age, double distanceSquared) {
        if (!Double.isFinite(age) || age < 0 || !Double.isFinite(distanceSquared) || distanceSquared < 0) return 0;
        double growth = Math.max(.2, Math.min(1, age / 2.0));
        double near = Math.max(.22, Math.min(1, (Math.sqrt(distanceSquared) - .10) / .70));
        return (float) (.82 * growth * near);
    }

    public static final class Frame {
        private final double rx, ry, rz, ux, uy, uz, fx, fy, fz;

        private Frame(double rx, double ry, double rz, double ux, double uy, double uz,
            double fx, double fy, double fz) {
            this.rx = rx; this.ry = ry; this.rz = rz;
            this.ux = ux; this.uy = uy; this.uz = uz;
            this.fx = fx; this.fy = fy; this.fz = fz;
        }

        public double x(double x, double y, double z) { return rx * x + ux * y + fx * z; }
        public double y(double x, double y, double z) { return ry * x + uy * y + fy * z; }
        public double z(double x, double y, double z) { return rz * x + uz * y + fz * z; }
    }

    public static final class EdgePoint {
        public final double across;
        public final double forward;
        public final double taper;

        private EdgePoint(double across, double forward, double taper) {
            this.across = across; this.forward = forward; this.taper = taper;
        }
    }
}
