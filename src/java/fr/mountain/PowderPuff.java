package fr.mountain;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.util.RandomSource;
import net.minecraft.core.particles.SimpleParticleType;

/** One billow of the cloud an avalanche pushes before it: it swells, slows down and thins out. */
final class PowderPuff extends SingleQuadParticle {
    private final float full, dense;

    private PowderPuff(ClientLevel l, double x, double y, double z, double vx, double vy, double vz, TextureAtlasSprite look) {
        super(l, x, y, z, look);
        xd = vx * (.8 + random.nextDouble() * .4) + (random.nextDouble() - .5) * .08;
        yd = vy * (.5 + random.nextDouble());
        zd = vz * (.8 + random.nextDouble() * .4) + (random.nextDouble() - .5) * .08;
        friction = .95f;
        hasPhysics = false;
        lifetime = 45 + random.nextInt(35);
        full = 2.4f + random.nextFloat() * 2.2f;
        dense = .75f + random.nextFloat() * .2f;
        quadSize = full * .35f;
        roll = oRoll = (random.nextInt(8) - 4) * (float) Math.PI / 16;
        // The heart of the cloud is in its own shade: without it, white snow on white snow shows nothing.
        float shade = .8f + random.nextFloat() * .2f;
        setColor(shade * .97f, shade * .985f, shade);
        setAlpha(dense);
    }

    public void tick() {
        super.tick();
        float old = (float) age / lifetime;
        quadSize = full * (.35f + .65f * (float) Math.sqrt(old));
        setAlpha(dense * Math.min(1, 2.2f * (1 - old)));
        yd -= .0015;
    }

    protected Layer getLayer() {
        return Layer.TRANSLUCENT;
    }

    /** The lighter settings keep part of the billows only. */
    record Maker(SpriteSet sprites) implements ParticleProvider<SimpleParticleType> {
        public Particle createParticle(SimpleParticleType kind, ClientLevel l, double x, double y, double z, double vx, double vy, double vz, RandomSource any) {
            if (l.getRandom().nextDouble() > Math.max(.4, Settings.client.spray())) {
                return null;
            }
            return new PowderPuff(l, x, y, z, vx, vy, vz, sprites.get(any));
        }
    }
}
