package com.poseidon.tacz_betterexplosion.compat;

import com.poseidon.tacz_betterexplosion.TaczBetterExplosion;
import com.poseidon.tacz_betterexplosion.config.ServerConfig;
import com.poseidon.tacz_betterexplosion.explosion.BetterExplosions;
import com.poseidon.tacz_betterexplosion.explosion.ExplosionContext;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.level.ExplosionEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import org.jetbrains.annotations.Nullable;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

/**
 * Soft compatibility with LR Tactical ({@code lrtactical}): intercepts {@code CustomExplosion} fired by
 * {@code GrenadeEntity} / {@code StickyGrenadeEntity} via {@link ExplosionEvent.Start} and routes it through
 * {@link BetterExplosions#detonate} instead of LR Tactical's vanilla particle explosion. Reached by reflection
 * only so LR Tactical is not a compile-time or runtime requirement.
 */
public final class LrTacticalCompat {

    static final String CUSTOM_EXPLOSION_CLASS = "me.xjqsh.lrtactical.util.CustomExplosion";
    private static final String THROWABLE_ENTITY_CLASS = "me.xjqsh.lrtactical.entity.ThrowableItemEntity";
    private static final String THROWABLE_ID_TAG = "ThrowableId";

    private static volatile Handles handles;
    private static volatile boolean disabled;

    private LrTacticalCompat() {
    }

    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onExplosionStart(ExplosionEvent.Start event) {
        if (disabled || !ServerConfig.enabled()) {
            return;
        }
        Explosion explosion = event.getExplosion();
        if (!CUSTOM_EXPLOSION_CLASS.equals(explosion.getClass().getName())) {
            return;
        }
        if (!(event.getLevel() instanceof ServerLevel level)) {
            return;
        }

        Handles h;
        try {
            h = resolveHandles(explosion.getClass());
        } catch (Throwable e) {
            disable(e);
            return;
        }

        try {
            double damage = h.damage().getDouble(explosion);
            float radius = h.radius().getFloat(explosion);
            Entity exploder = (Entity) h.source().get(explosion);
            if (exploder == null) {
                exploder = explosion.getDirectSourceEntity();
            }
            if (exploder == null) {
                return;
            }
            Entity owner = exploder instanceof Projectile proj
                    ? proj.getOwner()
                    : explosion.getIndirectSourceEntity();
            Vec3 pos = explosion.getPosition();
            boolean destroyBlocks = explosion.interactsWithBlocks();

            // Cancelling ExplosionEvent.Start causes GrenadeEntity.onDeath to return before super.onDeath()
            // (which discards the entity), so discard it explicitly to prevent re-triggering on the next tick.
            event.setCanceled(true);
            exploder.discard();

            BetterExplosions.detonate(
                    new ExplosionContext(level, owner, exploder, (float) damage, radius, true, destroyBlocks, pos));
        } catch (Throwable e) {
            TaczBetterExplosion.LOGGER.error("LR Tactical explosion compat failed at {}", explosion.getPosition(), e);
        }
    }

    /**
     * Reads the throwable pack id (e.g. {@code lrtactical:m67}) from an LR Tactical {@code ThrowableItemEntity},
     * or {@code null} when the entity is not a throwable or reflection fails.
     */
    @Nullable
    public static String throwableId(Entity entity) {
        if (disabled || entity == null) {
            return null;
        }
        try {
            Handles h = handles;
            if (h == null || h.getItem() == null) {
                if (!isThrowableEntity(entity.getClass())) {
                    return null;
                }
                h = resolveHandles(Class.forName(CUSTOM_EXPLOSION_CLASS, false, LrTacticalCompat.class.getClassLoader()));
            }
            if (h.throwableClass() == null || !h.throwableClass().isInstance(entity) || h.getItem() == null) {
                return null;
            }
            if (h.getItem().invoke(entity) instanceof ItemStack stack && !stack.isEmpty()) {
                CompoundTag tag = stack.getTag();
                if (tag != null && tag.contains(THROWABLE_ID_TAG, 8)) {
                    String id = tag.getString(THROWABLE_ID_TAG);
                    return id.isEmpty() ? null : id;
                }
            }
        } catch (Throwable ignored) {
            // Fall back to default grenade classification in BetterExplosions.
        }
        return null;
    }

    /** Whether {@code entity} is an instance of LR Tactical's {@code ThrowableItemEntity} (or subclass). */
    public static boolean isThrowable(Entity entity) {
        return entity != null && isThrowableEntity(entity.getClass());
    }

    private static boolean isThrowableEntity(Class<?> cls) {
        for (Class<?> c = cls; c != null; c = c.getSuperclass()) {
            if (THROWABLE_ENTITY_CLASS.equals(c.getName())) {
                return true;
            }
        }
        return false;
    }

    private static Handles resolveHandles(Class<?> explosionClass) throws ReflectiveOperationException {
        Handles existing = handles;
        if (existing != null) {
            return existing;
        }
        Field damage = explosionClass.getDeclaredField("damage");
        damage.setAccessible(true);
        Field radius = explosionClass.getDeclaredField("radius");
        radius.setAccessible(true);
        Field source = explosionClass.getDeclaredField("source");
        source.setAccessible(true);

        Class<?> throwableClass = null;
        Method getItem = null;
        try {
            throwableClass = Class.forName(THROWABLE_ENTITY_CLASS, false, explosionClass.getClassLoader());
            getItem = throwableClass.getMethod("getItem");
        } catch (ReflectiveOperationException ignored) {
            // Optional: classification falls back to default GRENADE/HEAVY by radius.
        }

        Handles resolved = new Handles(damage, radius, source, throwableClass, getItem);
        handles = resolved;
        return resolved;
    }

    private static synchronized void disable(Throwable cause) {
        if (disabled) {
            return;
        }
        disabled = true;
        TaczBetterExplosion.LOGGER.warn("LR Tactical explosion compat disabled: {}", cause.toString(), cause);
    }

    private record Handles(
            Field damage,
            Field radius,
            Field source,
            @Nullable Class<?> throwableClass,
            @Nullable Method getItem) {}
}
