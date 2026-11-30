package com.poseidon.tacz_betterexplosion.client.particle;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.util.Mth;

/**
 * Animated volumetric fireball, blast smoke, rocket exhaust, and ground dust puffs ({@code t = age / lifetime}).
 *
 * <p>Sprite atlases:
 * <ul>
 *   <li>{@link Variant#FIRE}: 4-frame dissipation flipbook ({@code fire_puff_0..3}), additive, full-bright.</li>
 *   <li>{@link Variant#SMOKE}: 24-texture atlas containing two 8-frame neutral grayscale smoke dissipation
 *       flipbooks ({@code smoke_a_0..7} at 0..7, {@code smoke_b_0..7} at 8..15) and an 8-frame turbulent
 *       dust dissipation flipbook ({@code dust_0..7} at 16..23).</li>
 * </ul>
 *
 * <p>Default {@code SMOKE} renders as clean warm-grey exhaust (used by rocket trails). Calling
 * {@link #setBlastSmoke(float)} switches to dark volcanic blast soot with optional dynamic internal firelight
 * glow ({@code getLightColor} cools from full-bright down to spawn light over the first 30% of life).
 * Calling {@link #setCapCurl} adds toroidal mushroom-cap rolling motion along the surface tangent and back
 * along the surface normal.
 */
public final class PuffParticle extends FxParticle {

    /** Which puff this is. */
    public enum Variant {
        FIRE,
        SMOKE
    }

    private static final int FIRE_FRAMES = 4;
    private static final int FIRE_MAX_INDEX = FIRE_FRAMES - 1;
    private static final int SMOKE_FRAMES = 8;
    private static final int SMOKE_ATLAS_MAX = 23;
    private static final int SMOKE_B_OFFSET = 8;
    private static final int DUST_OFFSET = 16;

    private static final int FIRE_MIN_LIFETIME = 10;
    private static final int FIRE_LIFETIME_SPREAD = 16;
    private static final int SMOKE_MIN_LIFETIME = 28;
    private static final int SMOKE_LIFETIME_SPREAD = 22;

    private static final float FIRE_ORANGE_AT = 0.34F;
    private static final float FIRE_ALPHA_HOLD = 0.42F;
    private static final float FIRE_DAMPING = 0.88F;
    private static final float FIRE_BUOYANCY = 0.0045F;

    private static final float FIRE_GLOW_END = 0.30F;
    private static final float SMOKE_SOOT_AT = 0.26F;
    private static final float SMOKE_DARK_AT = 0.65F;
    private static final float SMOKE_FADE_IN_END = 0.06F;
    private static final float SMOKE_FADE_OUT_START = 0.48F;
    private static final float SMOKE_MAX_ALPHA = 0.92F;

    private static final float GROUND_DUST_FADE_IN_END = 0.04F;
    private static final float GROUND_DUST_FADE_OUT_START = 0.74F;
    private static final float GROUND_DUST_MAX_ALPHA = 0.92F;
    private static final float GROUND_DUST_DAMPING = 0.945F;
    private static final float GROUND_DUST_RISE = 0.0022F;

    private static final float SMOKE_BRIGHTNESS_MIN = 0.84F;
    private static final float SMOKE_BRIGHTNESS_SPREAD = 0.30F;
    private static final float SWIRL_AMP = 0.0020F;
    private static final float SMOKE_MAX_SPIN = 0.022F;
    private static final float SMOKE_SPIN_DAMPING = 0.965F;

    /** Share of the {@link #setTint tint} in the final colour of a tinted non-dust puff. */
    private static final float TINT_BLEND = 0.65F;

    private final Variant variant;
    private final SpriteSet sprites;
    private final int light;
    private final float brightness;
    private final float swirlPhase;
    private float spin;
    private int spriteBase;
    private int lastFrame = -1;

    private boolean blastSmoke;
    private float fireGlow;
    private boolean tinted;
    private float tintR;
    private float tintG;
    private float tintB;
    private boolean groundDust;
    private boolean freeDrift;
    private float buoyancyScale = 1.0F;

    // Toroidal mushroom-cap curl parameters (tangent + axis)
    private boolean hasCurl;
    private float curlTx;
    private float curlTy;
    private float curlTz;
    private float curlAx;
    private float curlAy;
    private float curlAz;
    private float curlStrength;

    PuffParticle(
            ClientLevel level,
            double x,
            double y,
            double z,
            double xd,
            double yd,
            double zd,
            Variant variant,
            SpriteSet sprites) {
        super(level, x, y, z, xd, yd, zd, sprites);
        this.variant = variant;
        this.sprites = sprites;
        this.swirlPhase = this.random.nextFloat() * Mth.TWO_PI;
        this.roll = this.random.nextFloat() * Mth.TWO_PI;
        this.oRoll = this.roll;
        float sign = this.random.nextBoolean() ? 1.0F : -1.0F;
        if (variant == Variant.FIRE) {
            this.lifetime = FIRE_MIN_LIFETIME + this.random.nextInt(FIRE_LIFETIME_SPREAD);
            this.light = FULL_BRIGHT;
            this.brightness = 1.0F;
            this.spin = sign * (0.015F + 0.025F * this.random.nextFloat());
            this.spriteBase = 0;
            updateSprite(0.0F);
        } else {
            this.lifetime = SMOKE_MIN_LIFETIME + this.random.nextInt(SMOKE_LIFETIME_SPREAD);
            this.light = lightAt(level, x, y, z);
            this.brightness = SMOKE_BRIGHTNESS_MIN + this.random.nextFloat() * SMOKE_BRIGHTNESS_SPREAD;
            this.spin = sign * (0.35F + 0.65F * this.random.nextFloat()) * SMOKE_MAX_SPIN;
            this.spriteBase = this.random.nextBoolean() ? 0 : SMOKE_B_OFFSET;
            updateSprite(0.0F);
        }
    }

    /** Marks this smoke puff as dark volcanic blast soot with optional internal firelight glow in [0, 1]. */
    public void setBlastSmoke(float fireGlowIntensity) {
        this.blastSmoke = true;
        this.fireGlow = Mth.clamp(fireGlowIntensity, 0.0F, 1.0F);
    }

    /**
     * Adds toroidal vortex curl for mushroom-cap smoke: pushes outward along tangent {@code (tx, ty, tz)}
     * and rolls back/down along {@code -(ax, ay, az)} during mid-life.
     */
    public void setCapCurl(
            double tx, double ty, double tz, double ax, double ay, double az, float strength) {
        this.hasCurl = true;
        this.curlTx = (float) tx;
        this.curlTy = (float) ty;
        this.curlTz = (float) tz;
        this.curlAx = (float) ax;
        this.curlAy = (float) ay;
        this.curlAz = (float) az;
        this.curlStrength = strength;
    }

    /** Blends the puff colour toward {@code (r, g, b)}. */
    public void setTint(float r, float g, float b) {
        this.tinted = true;
        this.tintR = r;
        this.tintG = g;
        this.tintB = b;
    }

    /** Ground-dust mode for flat floor dust & shock-ring puffs; switches to the dusty flipbook sequence. */
    public void setGroundDust() {
        this.groundDust = true;
        this.spriteBase = DUST_OFFSET;
        this.lastFrame = -1;
        updateSprite(0.0F);
    }

    /** Free-drifting 3D dust (wall/ceiling splashes and debris trails): dusty flipbook without floor pinning. */
    public void setFreeDustDrift() {
        setGroundDust();
        this.freeDrift = true;
    }

    /** Scales the upward push of blast smoke (1 default, 0 for smoke pinned under a ceiling). */
    public void setBuoyancyScale(float scale) {
        this.buoyancyScale = scale;
    }

    private void updateSprite(float life) {
        if (this.variant == Variant.FIRE) {
            int frame = Math.min(FIRE_MAX_INDEX, (int) (life * FIRE_FRAMES));
            if (frame != this.lastFrame) {
                this.lastFrame = frame;
                setSprite(this.sprites.get(frame, FIRE_MAX_INDEX));
            }
            return;
        }
        int frame = Math.min(SMOKE_FRAMES - 1, (int) (life * SMOKE_FRAMES));
        if (frame != this.lastFrame) {
            this.lastFrame = frame;
            setSprite(this.sprites.get(this.spriteBase + frame, SMOKE_ATLAS_MAX));
        }
    }

    @Override
    public ParticleRenderType getRenderType() {
        return this.variant == Variant.FIRE ? FxRenderTypes.ADDITIVE : ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
    }

    @Override
    protected int getLightColor(float partialTick) {
        if (this.variant == Variant.SMOKE && this.fireGlow > 0.0F) {
            float t = lifeFraction(partialTick);
            if (t < FIRE_GLOW_END) {
                float glow = this.fireGlow * (1.0F - t / FIRE_GLOW_END);
                int baseBlock = (this.light >> 4) & 0xF;
                int block = Math.min(15, Math.round(Mth.lerp(glow, baseBlock, 15.0F)));
                return (this.light & ~0xFF) | (block << 4);
            }
        }
        return this.light;
    }

    @Override
    protected float sizeAt(float t) {
        if (this.variant == Variant.FIRE) {
            return this.quadSize * (0.50F + 0.55F * easeOutCubic(t));
        }
        if (this.groundDust) {
            return this.quadSize * (0.78F + 0.52F * easeOutQuad(t));
        }
        return this.quadSize * (0.52F + 1.05F * easeOutCubic(t));
    }

    @Override
    protected void applyLook(float t) {
        if (this.variant == Variant.FIRE) {
            if (t < FIRE_ORANGE_AT) {
                blendColor(t / FIRE_ORANGE_AT, 1.0F, 0.96F, 0.82F, 1.0F, 0.52F, 0.10F);
            } else {
                blendColor((t - FIRE_ORANGE_AT) / (1.0F - FIRE_ORANGE_AT), 1.0F, 0.52F, 0.10F, 0.35F, 0.05F, 0.02F);
            }
            this.alpha = t <= FIRE_ALPHA_HOLD ? 1.0F : 1.0F - (t - FIRE_ALPHA_HOLD) / (1.0F - FIRE_ALPHA_HOLD);
            return;
        }

        if (this.blastSmoke) {
            if (t < SMOKE_SOOT_AT) {
                float startR = Mth.lerp(this.fireGlow, 0.52F, 1.00F);
                float startG = Mth.lerp(this.fireGlow, 0.50F, 0.56F);
                float startB = Mth.lerp(this.fireGlow, 0.48F, 0.18F);
                blendColor(t / SMOKE_SOOT_AT, startR, startG, startB, 0.40F, 0.38F, 0.36F);
            } else if (t < SMOKE_DARK_AT) {
                blendColor(
                        (t - SMOKE_SOOT_AT) / (SMOKE_DARK_AT - SMOKE_SOOT_AT),
                        0.40F, 0.38F, 0.36F, 0.23F, 0.22F, 0.22F);
            } else {
                blendColor((t - SMOKE_DARK_AT) / (1.0F - SMOKE_DARK_AT), 0.23F, 0.22F, 0.22F, 0.16F, 0.16F, 0.17F);
            }
        } else {
            // Default clean warm-grey exhaust (rocket flight trail / neutral smoke)
            if (t < 0.35F) {
                blendColor(t / 0.35F, 0.90F, 0.89F, 0.86F, 0.64F, 0.63F, 0.62F);
            } else {
                blendColor((t - 0.35F) / 0.65F, 0.64F, 0.63F, 0.62F, 0.46F, 0.46F, 0.46F);
            }
        }

        this.rCol = Math.min(1.0F, this.rCol * this.brightness);
        this.gCol = Math.min(1.0F, this.gCol * this.brightness);
        this.bCol = Math.min(1.0F, this.bCol * this.brightness);

        if (this.groundDust) {
            if (t < GROUND_DUST_FADE_IN_END) {
                this.alpha = GROUND_DUST_MAX_ALPHA * t / GROUND_DUST_FADE_IN_END;
            } else if (t < GROUND_DUST_FADE_OUT_START) {
                this.alpha = GROUND_DUST_MAX_ALPHA;
            } else {
                this.alpha = GROUND_DUST_MAX_ALPHA
                        * (1.0F - (t - GROUND_DUST_FADE_OUT_START) / (1.0F - GROUND_DUST_FADE_OUT_START));
            }
        } else if (t < SMOKE_FADE_IN_END) {
            this.alpha = SMOKE_MAX_ALPHA * t / SMOKE_FADE_IN_END;
        } else if (t < SMOKE_FADE_OUT_START) {
            this.alpha = SMOKE_MAX_ALPHA;
        } else {
            this.alpha = SMOKE_MAX_ALPHA * (1.0F - (t - SMOKE_FADE_OUT_START) / (1.0F - SMOKE_FADE_OUT_START));
        }

        if (this.tinted) {
            if (this.groundDust) {
                this.rCol = Mth.clamp(this.tintR * this.brightness, 0.0F, 1.0F);
                this.gCol = Mth.clamp(this.tintG * this.brightness, 0.0F, 1.0F);
                this.bCol = Mth.clamp(this.tintB * this.brightness, 0.0F, 1.0F);
            } else {
                this.rCol = Mth.lerp(TINT_BLEND, this.rCol, this.tintR);
                this.gCol = Mth.lerp(TINT_BLEND, this.gCol, this.tintG);
                this.bCol = Mth.lerp(TINT_BLEND, this.bCol, this.tintB);
            }
        }
    }

    @Override
    protected float fadeSize() {
        return this.groundDust ? Math.min(0.6F, this.renderSize * 0.2F) : super.fadeSize();
    }

    @Override
    protected void stepVelocity() {
        float life = this.lifetime <= 0 ? 1.0F : Mth.clamp((float) this.age / (float) this.lifetime, 0.0F, 1.0F);
        updateSprite(life);

        if (this.variant == Variant.FIRE) {
            this.xd *= FIRE_DAMPING;
            this.yd = this.yd * FIRE_DAMPING + FIRE_BUOYANCY;
            this.zd *= FIRE_DAMPING;
            this.oRoll = this.roll;
            this.roll += this.spin;
            this.spin *= 0.94F;
            return;
        }

        if (this.groundDust) {
            this.xd *= GROUND_DUST_DAMPING;
            if (this.freeDrift) {
                this.yd *= GROUND_DUST_DAMPING;
            } else {
                this.yd = GROUND_DUST_RISE;
            }
            this.zd *= GROUND_DUST_DAMPING;
            this.oRoll = this.roll;
            this.roll += this.spin * 0.45F;
            this.spin *= SMOKE_SPIN_DAMPING;
            return;
        }

        // Blast / exhaust smoke: fast early braking, buoyant billowing rise, toroidal cap roll & swirl
        float damp = life < 0.28F ? 0.905F : 0.974F;
        this.xd *= damp;
        this.yd *= damp;
        this.zd *= damp;
        this.yd += 0.0046F * (1.0F - life) * this.buoyancyScale;

        if (this.hasCurl && life > 0.14F && life < 0.78F) {
            float u = (life - 0.14F) / 0.64F;
            float outPush = Mth.sin(u * Mth.PI) * this.curlStrength;
            // Roll outward first, then curl gently back/down at the rim of the mushroom cap
            float downCurl = Math.max(0.0F, u - 0.30F) * 0.85F * this.curlStrength;
            this.xd += this.curlTx * outPush - this.curlAx * downCurl;
            this.yd += this.curlTy * outPush - this.curlAy * downCurl;
            this.zd += this.curlTz * outPush - this.curlAz * downCurl;
        }

        this.xd += SWIRL_AMP * Mth.sin(this.age * 0.17F + this.swirlPhase);
        this.zd += SWIRL_AMP * Mth.cos(this.age * 0.14F + this.swirlPhase * 1.7F);
        this.oRoll = this.roll;
        this.roll += this.spin;
        this.spin *= SMOKE_SPIN_DAMPING;
    }

    /** Provider for both variants. */
    public static final class Provider implements ParticleProvider<SimpleParticleType> {
        private final Variant variant;
        private final SpriteSet sprites;

        public Provider(Variant variant, SpriteSet sprites) {
            this.variant = variant;
            this.sprites = sprites;
        }

        @Override
        public Particle createParticle(
                SimpleParticleType type,
                ClientLevel level,
                double x,
                double y,
                double z,
                double xSpeed,
                double ySpeed,
                double zSpeed) {
            return new PuffParticle(level, x, y, z, xSpeed, ySpeed, zSpeed, this.variant, this.sprites);
        }
    }
}
