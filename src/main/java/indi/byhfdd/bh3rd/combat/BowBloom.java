package indi.byhfdd.bh3rd.combat;

import cpw.mods.fml.common.eventhandler.EventPriority;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import indi.byhfdd.bh3rd.network.RangedSkillNetwork;
import indi.byhfdd.bh3rd.network.ServerPlayers;
import indi.byhfdd.bh3rd.weapon.BowCore;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.IEntityOwnable;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.DamageSource;
import net.minecraft.util.MathHelper;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.Vec3;
import net.minecraft.world.World;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.entity.EntityJoinWorldEvent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import project.studio.manametalmod.MMM;
import project.studio.manametalmod.api.IFriendly;
import project.studio.manametalmod.battle.AttackType;
import project.studio.manametalmod.battle.EntityDamageSourceElement;
import project.studio.manametalmod.battle.WeaponType;
import project.studio.manametalmod.card.UseWeaponResult;
import project.studio.manametalmod.entity.nbt.ManaMetalModRoot;
import project.studio.manametalmod.magic.ManaElements;
import project.studio.manametalmod.manor.ManorPermission;
import project.studio.manametalmod.manor.ManorPermissionType;
import project.studio.manametalmod.mob.EntityArrowBase;
import project.studio.manametalmod.potion.PotionEffectM3;
import project.studio.manametalmod.potion.PotionM3;
import project.studio.manametalmod.spell.ISummoner;
import project.studio.manametalmod.spell.SpellType;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Enhances fully drawn bow releases during the skill window and resolves their bursts on the server. */
public final class BowBloom {

    public static final int DRAW_TICKS = 20;
    public static final int ACTIVE_TICKS = 120;
    public static final int COOLDOWN_TICKS = 280;
    private static final int BURST_DELAY = 6;
    private static final int MAX_TARGETS = 4;
    private static final double BURST_RADIUS = 3;
    private static final float IMPACT_MULTIPLIER = 3;
    private static final Map<UUID, Session> ARMED = new HashMap<>();
    private static final Map<UUID, Long> READY_AT = new HashMap<>();
    private static final List<Burst> BURSTS = new ArrayList<>();
    private static final ThreadLocal<Release> RELEASE = new ThreadLocal<>();
    private static final ThreadLocal<BloomArrow> UPDATING_ARROW = new ThreadLocal<>();
    private static long clock;

    public static void activate(EntityPlayerMP player) {
        UUID id = player.getUniqueID();
        if (remaining(id) == 0 && !ARMED.containsKey(id) && canArm(player)) {
            ARMED.put(id, new Session(player));
        }
        sync(player);
    }

    public static void tick(long now) {
        clock = now;
        for (Iterator<Session> users = ARMED.values().iterator(); users.hasNext();) {
            Session session = users.next();
            if (session.isCurrent() && now < session.expires) continue;
            users.remove();
            startCooldown(session);
            if (ServerPlayers.isOnline(session.player)) sync(session.player);
        }
        READY_AT.values().removeIf(ready -> ready <= now);
        for (Iterator<Burst> bursts = BURSTS.iterator(); bursts.hasNext();) {
            Burst burst = bursts.next();
            if (now < burst.due) continue;
            bursts.remove();
            burst.fire();
        }
    }

    public static void sync(EntityPlayerMP player) {
        UUID id = player.getUniqueID();
        Session session = ARMED.get(id);
        int active = session != null && session.player == player && session.isCurrent()
            ? (int) Math.max(0, session.expires - clock) : 0;
        RangedSkillNetwork.state(player, RangedSkillNetwork.BOW, active, remaining(id));
    }

    public static void interrupt(EntityPlayerMP player) {
        Session session = ARMED.remove(player.getUniqueID());
        if (session != null) startCooldown(session);
        BURSTS.removeIf(burst -> burst.owner == player);
    }

    public static void reset() {
        clock = 0;
        ARMED.clear();
        READY_AT.clear();
        BURSTS.clear();
        RELEASE.remove();
        UPDATING_ARROW.remove();
    }

    private static int remaining(UUID player) {
        return (int) Math.max(0, READY_AT.getOrDefault(player, 0L) - clock);
    }

    private static void startCooldown(Session session) {
        READY_AT.put(session.player.getUniqueID(), Math.min(clock, session.expires) + COOLDOWN_TICKS);
    }

    private static boolean canArm(EntityPlayerMP player) {
        if (!canDamage(player) || GreatswordSlam.isBusy(player) || player.openContainer != player.inventoryContainer
            || player.inventory.getItemStack() != null) return false;
        ItemStack held = player.getHeldItem();
        if (held == null || !(held.getItem() instanceof BowCore)) return false;
        ManaMetalModRoot data = MMM.getEntityNBT(player);
        return data != null && data.carrer != null && MMM.playerCanUseWeapon(player, data) == UseWeaponResult.success;
    }

    private static boolean canDamage(EntityPlayerMP player) {
        return !(player instanceof FakePlayer) && ServerPlayers.isOnline(player) && MMM.canUpdate(player)
            && !PotionEffectM3.isPotion(player, PotionM3.potionPlayerDef)
            && ManorPermission.playerHasManorPermission(player, ManorPermissionType.DAMAGE_ENTITY);
    }

    public static Release beginRelease(ItemStack bow, World world, EntityPlayer actor, int drawTicks) {
        if (world.isRemote || !(actor instanceof EntityPlayerMP) || drawTicks < DRAW_TICKS) return null;
        EntityPlayerMP player = (EntityPlayerMP) actor;
        Session session = ARMED.get(player.getUniqueID());
        if (session == null || session.player != player || session.bow != bow || clock >= session.expires
            || !session.isCurrent() || !canArm(player)) return null;
        Release release = new Release(session, RELEASE.get());
        RELEASE.set(release);
        return release;
    }

    public static void endRelease(Release release) {
        if (release == null) return;
        if (release.previous == null) RELEASE.remove();
        else RELEASE.set(release.previous);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onArrowJoin(EntityJoinWorldEvent event) {
        Release release = RELEASE.get();
        if (release == null || release.replaced || event.world.isRemote
            || event.entity.getClass() != EntityArrowBase.class) return;
        EntityArrowBase arrow = (EntityArrowBase) event.entity;
        EntityPlayerMP owner = release.session.player;
        if (arrow.getShootingEntity() != owner || arrow.worldObj != owner.worldObj || !release.isCenterArrow(arrow)
            || !Double.isFinite(arrow.getDamage()) || arrow.getDamage() < 1) return;
        BloomArrow special = new BloomArrow(arrow, owner, release.session.bow);
        if (!event.world.spawnEntityInWorld(special)) return;
        event.setCanceled(true);
        release.replaced = true;
        special.launchEffect();
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void onArrowDamage(LivingAttackEvent event) {
        BloomArrow arrow = UPDATING_ARROW.get();
        if (arrow == null || arrow.directAttackChecked || !(event.source instanceof EntityDamageSourceElement)
            || event.source.getEntity() != arrow.owner) return;
        EntityDamageSourceElement damage = (EntityDamageSourceElement) event.source;
        if (damage.Element != arrow.elements || damage.spell != arrow.spelltype || damage.weapon != arrow.weapon) return;
        arrow.directAttackChecked = true;
        if (!canHit(arrow.owner, event.entityLiving)) event.setCanceled(true);
        else damage.setAttackPercentage(damage.attack_percentage * IMPACT_MULTIPLIER);
    }

    private static boolean canHit(EntityPlayerMP owner, EntityLivingBase target) {
        if (!KatanaSlashDamage.canHit(owner, target) || target instanceof IFriendly) return false;
        if (target instanceof IEntityOwnable
            && owner.getUniqueID().toString().equals(((IEntityOwnable) target).func_152113_b())) return false;
        if (target instanceof ISummoner) {
            EntityLivingBase caster = ((ISummoner) target).getOwnerPlayer();
            return caster == null || (caster != owner && !owner.isOnSameTeam(caster) && !caster.isOnSameTeam(owner)
                && (!(caster instanceof EntityPlayer) || owner.canAttackPlayer((EntityPlayer) caster)));
        }
        return true;
    }

    private static final class Session {
        final EntityPlayerMP player;
        final ItemStack bow;
        final World world;
        final int slot;
        final long expires = clock + ACTIVE_TICKS;

        Session(EntityPlayerMP player) {
            this.player = player;
            bow = player.getHeldItem();
            world = player.worldObj;
            slot = player.inventory.currentItem;
        }

        boolean isCurrent() {
            return ServerPlayers.isOnline(player) && player.worldObj == world && player.inventory.currentItem == slot
                && player.getHeldItem() == bow;
        }
    }

    public static final class Release {
        final Session session;
        final Release previous;
        private final double centerX;
        private final double centerZ;
        boolean replaced;

        Release(Session session, Release previous) {
            this.session = session;
            this.previous = previous;
            EntityPlayerMP player = session.player;
            float yaw = player.rotationYaw / 180F * (float) Math.PI;
            centerX = player.posX - MathHelper.cos(yaw) * .16F;
            centerZ = player.posZ - MathHelper.sin(yaw) * .16F;
        }

        boolean isCenterArrow(EntityArrowBase arrow) {
            // ManaMetal 8.0.8 offsets the two split-arrow spawn points by +/-10 degrees before adding spread.
            return Math.abs(arrow.posX - centerX) < .001 && Math.abs(arrow.posZ - centerZ) < .001;
        }
    }

    private static final class Burst {
        final EntityPlayerMP owner;
        final World world;
        final UUID primary;
        final Vec3 center;
        final Vec3 incoming;
        final float baseDamage;
        final ManaElements element;
        final SpellType spell;
        final WeaponType weapon;
        final long due = clock + BURST_DELAY;

        Burst(BloomArrow arrow, EntityLivingBase primary, Vec3 center, Vec3 incoming) {
            owner = arrow.owner;
            world = arrow.worldObj;
            this.primary = primary.getUniqueID();
            this.center = center;
            this.incoming = incoming;
            // The direct ManaMetal arrow rounds this same base down before its native damage multipliers.
            baseDamage = (int) arrow.getDamage();
            element = arrow.elements;
            spell = arrow.spelltype;
            weapon = arrow.weapon;
        }

        void fire() {
            if (owner.worldObj != world || !canDamage(owner)) return;
            AxisAlignedBB area = AxisAlignedBB.getBoundingBox(center.xCoord, center.yCoord, center.zCoord,
                center.xCoord, center.yCoord, center.zCoord).expand(BURST_RADIUS, BURST_RADIUS, BURST_RADIUS);
            List<EntityLivingBase> targets = new ArrayList<>();
            for (Object entity : world.getEntitiesWithinAABB(EntityLivingBase.class, area)) {
                EntityLivingBase target = (EntityLivingBase) entity;
                if (!primary.equals(target.getUniqueID()) && canHit(owner, target)
                    && distanceSquared(target) <= BURST_RADIUS * BURST_RADIUS) targets.add(target);
            }
            targets.sort(Comparator.comparingDouble(this::distanceSquared));
            int strikes = 0;
            for (EntityLivingBase target : targets) {
                Vec3 destination = Vec3.createVectorHelper(target.posX, middleY(target), target.posZ);
                Vec3 origin = Vec3.createVectorHelper(center.xCoord, center.yCoord, center.zCoord);
                if (!target.isEntityAlive() || world.rayTraceBlocks(origin, destination) != null) continue;
                target.attackEntityFrom(AttackType.getDamage(owner, element, spell, weapon, false, true), baseDamage);
                if (++strikes == MAX_TARGETS) break;
            }
            world.playSoundEffect(center.xCoord, center.yCoord, center.zCoord, "dig.glass", .65F, 1.55F);
            world.playSoundEffect(center.xCoord, center.yCoord, center.zCoord, "note.harp", .70F, 1.3F);
            impactEffect(owner, RangedSkillNetwork.BOW_BURST, center, incoming);
        }

        private double distanceSquared(EntityLivingBase target) {
            return center.squareDistanceTo(target.posX, middleY(target), target.posZ);
        }
    }

    private static double middleY(EntityLivingBase entity) {
        return (entity.boundingBox.minY + entity.boundingBox.maxY) * .5;
    }

    private static void impactEffect(EntityPlayerMP owner, int kind, Vec3 center, Vec3 incoming) {
        RangedSkillNetwork.effect(owner, kind, center.xCoord - incoming.xCoord, center.yCoord - incoming.yCoord,
            center.zCoord - incoming.zCoord, center.xCoord, center.yCoord, center.zCoord, -1);
    }

    /** This native arrow variant changes the direct hit multiplier and reports the exact native hit callbacks. */
    public static final class BloomArrow extends EntityArrowBase {
        private EntityPlayerMP owner;
        private boolean directAttackChecked;
        private boolean impacted;

        public BloomArrow(World world) {
            super(world);
        }

        private BloomArrow(EntityArrowBase original, EntityPlayerMP owner, ItemStack bow) {
            super(original.worldObj);
            this.owner = owner;
            shootingEntity = owner;
            setLocationAndAngles(original.posX, original.posY, original.posZ, original.rotationYaw, original.rotationPitch);
            prevRotationYaw = original.prevRotationYaw;
            prevRotationPitch = original.prevRotationPitch;
            motionX = original.motionX;
            motionY = original.motionY;
            motionZ = original.motionZ;
            arrows = original.arrows;
            canBePickedUp = original.canBePickedUp;
            setDamage(original.getDamage());
            setIsCritical(original.getIsCritical());
            setKnockbackStrength(EnchantmentHelper.getEnchantmentLevel(Enchantment.punch.effectId, bow));
            int flame = EnchantmentHelper.getEnchantmentLevel(Enchantment.flame.effectId, bow);
            if (flame > 0) setFire(flame * 100);
            poison = original.poison;
            setMaxbuff(original.getMaxbuff());
            potionFX = original.potionFX;
            time_star = original.time_star;
            setCoror = original.setCoror;
            CororR = original.CororR;
            CororG = original.CororG;
            CororB = original.CororB;
            NoKB = original.NoKB;
            needtrack = original.needtrack;
            canHitPlayer = original.canHitPlayer;
            hasBloodFx = original.hasBloodFx;
            spelltype = original.spelltype;
            weapon = original.weapon;
            elements = original.elements;
            arrow_hit_type = original.arrow_hit_type;
            data1 = original.data1;
            data2 = original.data2;
            data3 = original.data3;
            particle = original.particle;
            weaknessSniping = original.weaknessSniping;
            maxPenetrateCount = 1;
            initArrowTarget(owner);
        }

        @Override
        public void onUpdate() {
            if (worldObj.isRemote) {
                super.onUpdate();
                return;
            }
            if (owner == null || owner.worldObj != worldObj || !canDamage(owner) || ticksExisted >= 100) {
                setDead();
                return;
            }
            directAttackChecked = false;
            BloomArrow previous = UPDATING_ARROW.get();
            UPDATING_ARROW.set(this);
            try {
                super.onUpdate();
            } finally {
                if (previous == null) UPDATING_ARROW.remove();
                else UPDATING_ARROW.set(previous);
            }
        }

        @Override
        public void event_hit(EntityLivingBase target, DamageSource damage, MovingObjectPosition hit, int amount) {
            if (!worldObj.isRemote && !impacted && owner != null) {
                impacted = true;
                Vec3 from = Vec3.createVectorHelper(posX, posY, posZ);
                Vec3 to = from.addVector(motionX, motionY, motionZ);
                MovingObjectPosition contact = target.boundingBox.expand(.3, .3, .3).calculateIntercept(from, to);
                Vec3 center = contact == null ? Vec3.createVectorHelper(target.posX, middleY(target), target.posZ) : contact.hitVec;
                Vec3 incoming = incomingDirection();
                BURSTS.add(new Burst(this, target, center, incoming));
                impactEffect(owner, RangedSkillNetwork.BOW_BLOOM, center, incoming);
            }
            super.event_hit(target, damage, hit, amount);
        }

        @Override
        public void event_hit_block(MovingObjectPosition hit) {
            super.event_hit_block(hit);
            if (worldObj.isRemote || impacted || owner == null) return;
            impacted = true;
            Vec3 center = hit.hitVec;
            worldObj.playSoundEffect(center.xCoord, center.yCoord, center.zCoord, "dig.glass", .50F, 1.7F);
            impactEffect(owner, RangedSkillNetwork.BOW_SHATTER, center, incomingDirection());
            setDead();
        }

        @Override
        public boolean writeToNBTOptional(NBTTagCompound tag) { return false; }

        private void launchEffect() {
            Vec3 heading = incomingDirection();
            worldObj.playSoundEffect(posX, posY, posZ, "note.harp", .55F, 1.85F);
            RangedSkillNetwork.effect(owner, RangedSkillNetwork.BOW_LAUNCH, posX, posY, posZ,
                posX + heading.xCoord, posY + heading.yCoord, posZ + heading.zCoord, getEntityId());
        }

        private Vec3 incomingDirection() {
            return Vec3.createVectorHelper(motionX, motionY, motionZ).normalize();
        }
    }
}
