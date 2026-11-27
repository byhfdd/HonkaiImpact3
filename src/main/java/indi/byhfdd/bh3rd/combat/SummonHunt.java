package indi.byhfdd.bh3rd.combat;

import cpw.mods.fml.relauncher.ReflectionHelper;
import indi.byhfdd.bh3rd.network.RangedSkillNetwork;
import indi.byhfdd.bh3rd.network.ServerPlayers;
import indi.byhfdd.bh3rd.weapon.SickleCore;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.Vec3;
import net.minecraft.world.World;
import net.minecraftforge.common.util.FakePlayer;
import project.studio.manametalmod.MMM;
import project.studio.manametalmod.api.IFriendly;
import project.studio.manametalmod.battle.AttackType;
import project.studio.manametalmod.battle.EntityDamageSourceElement;
import project.studio.manametalmod.card.UseWeaponResult;
import project.studio.manametalmod.core.CareerCore;
import project.studio.manametalmod.entity.nbt.ManaMetalModRoot;
import project.studio.manametalmod.magic.ManaElements;
import project.studio.manametalmod.manor.ManorPermission;
import project.studio.manametalmod.manor.ManorPermissionType;
import project.studio.manametalmod.pet.EntitySummoner;
import project.studio.manametalmod.potion.PotionEffectM3;
import project.studio.manametalmod.potion.PotionM3;
import project.studio.manametalmod.spell.EventSpell;
import project.studio.manametalmod.spell.SpellType;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Schedules timed strikes through ManaMetal's spirit damage path on the server tick. */
public final class SummonHunt {

    public static final int ACTIVE_TICKS = 120;
    public static final int COOLDOWN_TICKS = 360;
    private static final int MAX_SPIRITS = 3;
    private static final int STRIKE_INTERVAL = 16;
    private static final int POUNCE_TICKS = 3;
    private static final double TARGET_RANGE = 20.0D;
    private static final double SPIRIT_RANGE = 16.0D;
    private static final float MULTIPLIER = 1.5F;
    private static final Map<UUID, Hunt> HUNTS = new ConcurrentHashMap<>();
    private static final Map<UUID, Long> COOLDOWNS = new ConcurrentHashMap<>();
    private static final Field LAST_DAMAGE = ReflectionHelper.findField(EntityLivingBase.class, "lastDamage",
        "field_110153_bc");
    private static volatile long clock;

    private SummonHunt() {}

    public static void activate(EntityPlayerMP caster) {
        if (!canAct(caster) || caster.openContainer != caster.inventoryContainer
            || caster.inventory.getItemStack() != null || caster.isUsingItem()) return;
        UUID id = caster.getUniqueID();
        if (HUNTS.containsKey(id) || remainingCooldown(caster) > 0) {
            sync(caster);
            return;
        }

        ItemStack stack = caster.getHeldItem();
        ManaMetalModRoot root = MMM.getEntityNBT(caster);
        if (stack == null || !(stack.getItem() instanceof SickleCore) || root == null || root.carrer == null
            || root.mana == null || CareerCore.getPlayerCarrer(root) != CareerCore.Summoner
            || MMM.playerCanUseWeapon(caster, root) != UseWeaponResult.success) return;
        SickleCore sickle = (SickleCore) stack.getItem();
        EntityLivingBase target = selectTarget(caster);
        if (target == null) {
            caster.addChatMessage(new ChatComponentTranslation("skill.bh3rd.scythe.no_target"));
            return;
        }
        List<EntitySummoner> spirits = findSpirits(caster, target);
        if (spirits.isEmpty()) {
            caster.addChatMessage(new ChatComponentTranslation("skill.bh3rd.scythe.no_summon"));
            return;
        }
        int mana = Math.max(0, sickle.getUseMana());
        if (root.mana.getMana() < mana) {
            caster.addChatMessage(new ChatComponentTranslation("skill.bh3rd.scythe.no_mana"));
            return;
        }
        float damage = EventSpell.getattack(sickle.getWeaponType(), root.carrer, 0.0F, caster);
        if (!Float.isFinite(damage) || damage <= 0.0F) return;

        root.mana.addPower(-mana);
        HUNTS.put(id, new Hunt(caster, stack, target, spirits, damage, clock));
        sync(caster);
        caster.worldObj.playSoundAtEntity(caster, "random.orb", .48F, .66F);
        for (EntitySummoner spirit : spirits) {
            double feet = spirit.boundingBox.minY;
            RangedSkillNetwork.effect(caster, RangedSkillNetwork.SCYTHE_SIGIL, spirit.posX, feet, spirit.posZ,
                spirit.posX, feet, spirit.posZ, spirit.getEntityId());
        }
    }

    public static void tick(long now) {
        clock = now;
        COOLDOWNS.values().removeIf(readyAt -> readyAt <= clock);
        for (Map.Entry<UUID, Hunt> entry : HUNTS.entrySet()) {
            Hunt hunt = entry.getValue();
            if (now >= hunt.expiresAt || !hunt.valid()) {
                endHunt(entry.getKey(), hunt, true);
                continue;
            }
            if (!hunt.launched && now >= hunt.launchAt && now + POUNCE_TICKS < hunt.expiresAt) {
                if (!hunt.launch(now)) endHunt(entry.getKey(), hunt, true);
            } else if (hunt.launched && now >= hunt.launchAt + POUNCE_TICKS) {
                hunt.strike();
                if (!hunt.target.isEntityAlive()) endHunt(entry.getKey(), hunt, true);
            }
        }
    }

    public static void sync(EntityPlayerMP caster) {
        Hunt hunt = HUNTS.get(caster.getUniqueID());
        int active = hunt != null && hunt.caster == caster ? (int) Math.max(0, hunt.expiresAt - clock) : 0;
        RangedSkillNetwork.state(caster, RangedSkillNetwork.SCYTHE, active, remainingCooldown(caster));
    }

    public static void interrupt(EntityPlayerMP caster) {
        UUID id = caster.getUniqueID();
        Hunt hunt = HUNTS.get(id);
        if (hunt != null) endHunt(id, hunt, false);
    }

    private static void endHunt(UUID id, Hunt hunt, boolean sync) {
        if (!HUNTS.remove(id, hunt)) return;
        COOLDOWNS.put(id, Math.min(clock, hunt.expiresAt) + COOLDOWN_TICKS);
        if (sync && ServerPlayers.isOnline(hunt.caster)) sync(hunt.caster);
    }

    public static void reset() {
        HUNTS.clear();
        COOLDOWNS.clear();
        clock = 0;
    }

    private static int remainingCooldown(EntityPlayerMP caster) {
        return (int) Math.max(0L, COOLDOWNS.getOrDefault(caster.getUniqueID(), 0L) - clock);
    }

    private static boolean canAct(EntityPlayerMP caster) {
        return ServerPlayers.isOnline(caster) && !(caster instanceof FakePlayer)
            && !caster.isPlayerSleeping() && MMM.canUpdate(caster)
            && !PotionEffectM3.isPotion(caster, PotionM3.potionPlayerDef)
            && ManorPermission.playerHasManorPermission(caster, ManorPermissionType.DAMAGE_ENTITY);
    }

    private static boolean canTarget(EntityPlayerMP caster, EntityLivingBase target) {
        return !(target instanceof IFriendly) && DaggerDashDamage.canHit(caster, target)
            && caster.worldObj.getEntityByID(target.getEntityId()) == target;
    }

    private static EntityLivingBase selectTarget(EntityPlayerMP caster) {
        Vec3 look = caster.getLookVec();
        if (look == null || !Double.isFinite(look.xCoord) || !Double.isFinite(look.yCoord)
            || !Double.isFinite(look.zCoord)) return null;
        Vec3 start = Vec3.createVectorHelper(caster.posX, caster.posY + caster.getEyeHeight(), caster.posZ);
        double dx = look.xCoord * TARGET_RANGE;
        double dy = look.yCoord * TARGET_RANGE;
        double dz = look.zCoord * TARGET_RANGE;
        Vec3 end = start.addVector(dx, dy, dz);
        // World ray traversal mutates its start vector. Keep the original for the entity intercepts.
        MovingObjectPosition wall = caster.worldObj.rayTraceBlocks(
            Vec3.createVectorHelper(start.xCoord, start.yCoord, start.zCoord), end);
        double limit = wall == null ? TARGET_RANGE * TARGET_RANGE : start.squareDistanceTo(wall.hitVec);
        EntityLivingBase nearest = null;
        AxisAlignedBB search = caster.boundingBox.addCoord(dx, dy, dz).expand(.3D, .3D, .3D);
        for (Object candidate : caster.worldObj.getEntitiesWithinAABB(EntityLivingBase.class, search)) {
            EntityLivingBase mob = (EntityLivingBase) candidate;
            if (mob == caster || mob.boundingBox == null) continue;
            AxisAlignedBB box = mob.boundingBox.expand(.08D, .08D, .08D);
            MovingObjectPosition hit = box.calculateIntercept(start, end);
            double distance = box.isVecInside(start) ? 0.0D
                : hit == null ? Double.POSITIVE_INFINITY : start.squareDistanceTo(hit.hitVec);
            if (distance <= limit && canTarget(caster, mob)) {
                limit = distance;
                nearest = mob;
            }
        }
        return nearest;
    }

    private static List<EntitySummoner> findSpirits(EntityPlayerMP caster, EntityLivingBase target) {
        List<EntitySummoner> spirits = new ArrayList<>();
        AxisAlignedBB search = caster.boundingBox.expand(SPIRIT_RANGE, SPIRIT_RANGE, SPIRIT_RANGE);
        for (Object candidate : caster.worldObj.getEntitiesWithinAABB(EntitySummoner.class, search)) {
            EntitySummoner spirit = (EntitySummoner) candidate;
            if (isOwnedNearby(caster, spirit)) spirits.add(spirit);
        }
        spirits.sort(Comparator.comparingDouble(target::getDistanceSqToEntity));
        if (spirits.size() > MAX_SPIRITS) return new ArrayList<>(spirits.subList(0, MAX_SPIRITS));
        return spirits;
    }

    private static boolean isOwnedNearby(EntityPlayerMP caster, EntitySummoner spirit) {
        return spirit.worldObj == caster.worldObj && spirit.isEntityAlive() && spirit.getOwnerPlayer() == caster
            && caster.getDistanceSqToEntity(spirit) <= SPIRIT_RANGE * SPIRIT_RANGE;
    }

    private static boolean dealDamage(EntityLivingBase target, EntityDamageSourceElement source, float damage) {
        float previousHealth = target.getHealth() + target.getAbsorptionAmount();
        int previousCooldown = target.hurtResistantTime;
        boolean temporarilyOpen = previousCooldown > target.maxHurtResistantTime / 2.0F;
        try {
            float previousDamage = temporarilyOpen ? LAST_DAMAGE.getFloat(target) : 0.0F;
            if (temporarilyOpen) target.hurtResistantTime = 0;
            try {
                // Allow this multi-hit skill through overlapping hurt timers while preserving other attacks' window.
                return target.attackEntityFrom(source, damage)
                    && target.getHealth() + target.getAbsorptionAmount() < previousHealth;
            } finally {
                if (temporarilyOpen) {
                    target.hurtResistantTime = previousCooldown;
                    LAST_DAMAGE.setFloat(target, previousDamage);
                }
            }
        } catch (IllegalAccessException e) {
            throw new IllegalStateException("Could not preserve the target's damage cooldown", e);
        }
    }

    private static final class Hunt {

        final EntityPlayerMP caster;
        final ItemStack stack;
        final World world;
        final int slot;
        final EntityLivingBase target;
        final List<EntitySummoner> spirits;
        final float damage;
        final long expiresAt;
        int nextStrike;
        long launchAt;
        boolean launched;

        Hunt(EntityPlayerMP caster, ItemStack stack, EntityLivingBase target, List<EntitySummoner> spirits,
            float damage, long now) {
            this.caster = caster;
            this.stack = stack;
            this.world = caster.worldObj;
            this.slot = caster.inventory.currentItem;
            this.target = target;
            this.spirits = spirits;
            this.damage = damage;
            this.expiresAt = now + ACTIVE_TICKS;
            this.launchAt = now + POUNCE_TICKS;
        }

        boolean valid() {
            return caster.worldObj == world && caster.inventory.currentItem == slot && caster.getHeldItem() == stack
                && canAct(caster) && caster.getDistanceSqToEntity(target) <= TARGET_RANGE * TARGET_RANGE
                && canTarget(caster, target);
        }

        boolean launch(long now) {
            EntitySummoner spirit = null;
            for (int offset = 0; offset < spirits.size(); offset++) {
                EntitySummoner candidate = spirits.get((nextStrike + offset) % spirits.size());
                if (isOwnedNearby(caster, candidate)) {
                    spirit = candidate;
                    break;
                }
            }
            if (spirit == null) return false;

            double horizontalX = target.posX - spirit.posX;
            double horizontalZ = target.posZ - spirit.posZ;
            double length = Math.hypot(horizontalX, horizontalZ);
            int pounceVariant = nextStrike % 3;
            double spread = length < .001D ? 0.0D : (pounceVariant - 1) * .68D / length;
            double x = spirit.posX - horizontalZ * spread;
            double y = spirit.boundingBox.minY + spirit.height * .3D;
            double z = spirit.posZ + horizontalX * spread;
            RangedSkillNetwork.effect(caster, RangedSkillNetwork.SCYTHE_POUNCE, x, y, z, target.posX,
                target.boundingBox.minY + target.height * .45D, target.posZ, target.getEntityId());
            world.playSoundEffect(x, y, z, "mob.enderdragon.wings", .45F, 1.28F + .12F * pounceVariant);
            launchAt = now;
            launched = true;
            return true;
        }

        void strike() {
            double x = target.posX, feet = target.boundingBox.minY, z = target.posZ;
            double chest = feet + target.height * .45D;
            SickleCore sickle = (SickleCore) stack.getItem();
            EntityDamageSourceElement source = AttackType.getDamage(caster, ManaElements.Magic, SpellType.Animal,
                sickle.getWeaponType(), true, true).setAttackPercentage(MULTIPLIER);
            if (dealDamage(target, source, damage)) {
                boolean finalStrike = launchAt + STRIKE_INTERVAL + POUNCE_TICKS >= expiresAt
                    || !target.isEntityAlive();
                int effect = finalStrike ? RangedSkillNetwork.SCYTHE_FINISH : RangedSkillNetwork.SCYTHE_CUT;
                RangedSkillNetwork.effect(caster, effect, x, chest, z, x, feet, z, target.getEntityId());
                world.playSoundEffect(x, chest, z, finalStrike ? "random.anvil_land" : "dig.glass",
                    finalStrike ? .38F : .42F, finalStrike ? .86F : 1.42F + .1F * (nextStrike % 3));
            }
            nextStrike++;
            launchAt += STRIKE_INTERVAL;
            launched = false;
        }
    }
}
