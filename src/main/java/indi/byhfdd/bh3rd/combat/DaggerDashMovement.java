package indi.byhfdd.bh3rd.combat;

import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.MathHelper;
import net.minecraft.world.World;

/** Plans a grounded rush using the server's world and the player's current collision box. */
final class DaggerDashMovement {

    private static final double RANGE = 2.8D;
    private static final int STEPS = 14;
    private static final int EDGE_REFINEMENTS = 4;
    private static final double EPSILON = .001D;
    private static final double CONTACT_GAP = .02D;
    private static final double FLOOR_TOLERANCE = .0625D;
    private static final int WORLD_LIMIT = 30000000;

    private DaggerDashMovement() {}

    static Result plan(EntityPlayerMP player, float yaw) {
        if (player == null || player.worldObj == null || player.worldObj.isRemote || !player.isEntityAlive()
            || !player.onGround || player.ridingEntity != null || player.noClip || player.capabilities.isFlying
            || player.isInWater() || player.isOnLadder() || !Float.isFinite(yaw) || !Double.isFinite(player.posX)
            || !Double.isFinite(player.posY) || !Double.isFinite(player.posZ)) return null;

        double angle = Math.toRadians(yaw);
        double forwardX = -Math.sin(angle);
        double forwardZ = Math.cos(angle);
        World world = player.worldObj;
        AxisAlignedBB body = player.boundingBox;
        if (!canAdvance(world, body, 0, 0)) return null;

        double distance = clearDistance(world, body, forwardX, forwardZ);
        AxisAlignedBB search = body.addCoord(forwardX * distance, 0, forwardZ * distance).expand(EPSILON, 0, EPSILON);
        EntityLivingBase firstTarget = null;
        double firstContact = Double.POSITIVE_INFINITY;
        for (Object candidate : world.getEntitiesWithinAABB(EntityLivingBase.class, search)) {
            EntityLivingBase target = (EntityLivingBase) candidate;
            AxisAlignedBB targetBox = target.boundingBox;
            if (target == player || targetBox == null) continue;
            double relativeX = (targetBox.minX + targetBox.maxX - body.minX - body.maxX) * .5D;
            double relativeZ = (targetBox.minZ + targetBox.maxZ - body.minZ - body.maxZ) * .5D;
            if (relativeX * forwardX + relativeZ * forwardZ <= 0) continue;
            double contact = hitFraction(body, forwardX * distance, forwardZ * distance, targetBox);
            if (contact < 0 || contact >= firstContact || !DaggerDashDamage.canHit(player, target)) continue;
            firstTarget = target;
            firstContact = contact;
        }
        if (firstTarget != null) distance = Math.max(0, distance * firstContact - CONTACT_GAP);
        return firstTarget == null && distance <= EPSILON ? null
            : new Result(forwardX * distance, forwardZ * distance, firstTarget);
    }

    private static double clearDistance(World world, AxisAlignedBB body, double forwardX, double forwardZ) {
        double safe = 0;
        for (int step = 1; step <= STEPS; step++) {
            double next = RANGE * step / STEPS;
            AxisAlignedBB start = body.getOffsetBoundingBox(forwardX * safe, 0, forwardZ * safe);
            if (canAdvance(world, start, forwardX * (next - safe), forwardZ * (next - safe))) {
                safe = next;
                continue;
            }
            double reachable = safe;
            double blocked = next;
            for (int refinement = 0; refinement < EDGE_REFINEMENTS; refinement++) {
                double probe = (reachable + blocked) * .5D;
                if (canAdvance(world, start, forwardX * (probe - safe), forwardZ * (probe - safe))) reachable = probe;
                else blocked = probe;
            }
            return reachable;
        }
        return safe;
    }

    private static boolean canAdvance(World world, AxisAlignedBB start, double dx, double dz) {
        AxisAlignedBB swept = start.addCoord(dx, 0, dz).contract(EPSILON, EPSILON, EPSILON);
        int minX = MathHelper.floor_double(swept.minX);
        int maxX = MathHelper.floor_double(swept.maxX);
        int minZ = MathHelper.floor_double(swept.minZ);
        int maxZ = MathHelper.floor_double(swept.maxZ);
        if (minX < -WORLD_LIMIT || minZ < -WORLD_LIMIT || maxX >= WORLD_LIMIT || maxZ >= WORLD_LIMIT
            || !world.checkChunksExist(minX, 0, minZ, maxX, 255, maxZ)) return false;
        for (Object collision : world.func_147461_a(swept)) {
            if (hitFraction(start, dx, dz, (AxisAlignedBB) collision) >= 0) return false;
        }
        int minY = Math.max(0, MathHelper.floor_double(swept.minY));
        int maxY = Math.min(world.getHeight() - 1, MathHelper.floor_double(swept.maxY));
        for (int x = minX; x <= maxX; x++) {
            for (int z = minZ; z <= maxZ; z++) {
                for (int y = minY; y <= maxY; y++) {
                    if (world.getBlock(x, y, z).getMaterial().isLiquid()
                        && hitFraction(start, dx, dz, AxisAlignedBB.getBoundingBox(x, y, z, x + 1, y + 1, z + 1)) >= 0) {
                        return false;
                    }
                }
            }
        }

        double footX = (start.minX + start.maxX) * .5D + dx;
        double footZ = (start.minZ + start.maxZ) * .5D + dz;
        AxisAlignedBB feet = AxisAlignedBB.getBoundingBox(footX - .1D, start.minY - FLOOR_TOLERANCE, footZ - .1D,
            footX + .1D, start.minY + .005D, footZ + .1D);
        return !world.func_147461_a(feet).isEmpty();
    }

    static double hitFraction(AxisAlignedBB body, double dx, double dz, AxisAlignedBB obstacle) {
        if (obstacle.maxY <= body.minY + EPSILON || obstacle.minY >= body.maxY - EPSILON) return -1;
        double centerX = (body.minX + body.maxX) * .5D;
        double centerZ = (body.minZ + body.maxZ) * .5D;
        double halfWidth = (body.maxX - body.minX) * .5D - EPSILON;
        double halfDepth = (body.maxZ - body.minZ) * .5D - EPSILON;
        return KatanaSlashMath.hitFraction(centerX, 0, centerZ, centerX + dx, 0, centerZ + dz,
            obstacle.minX - halfWidth, 0, obstacle.minZ - halfDepth,
            obstacle.maxX + halfWidth, 0, obstacle.maxZ + halfDepth);
    }

    static final class Result {

        final double dx;
        final double dz;
        final EntityLivingBase target;

        private Result(double dx, double dz, EntityLivingBase target) {
            this.dx = dx;
            this.dz = dz;
            this.target = target;
        }
    }
}
