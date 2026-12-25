package com.hp.compat.mod_abyssalcraft_modern_compat;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.util.RandomSource;

final class CoralDust extends SingleQuadParticle {
    private final SpriteSet sprites;

    private CoralDust(ClientLevel level, double x, double y, double z, SpriteSet sprites) {
        super(level, x, y, z, 0, 0, 0, sprites.get(0, 7));
        this.sprites = sprites;
        xd *= 0.1;
        yd *= 0.1;
        zd *= 0.1;
        quadSize *= 0.75F;
        lifetime = (int)(8 / (random.nextDouble() * 0.8 + 0.2));
        setColor(0, 1, 1);
    }

    @Override public void tick() {
        xo = x;
        yo = y;
        zo = z;
        if (age++ >= lifetime) {
            remove();
            return;
        }
        setSprite(sprites.get(Math.min(7, age * 8 / lifetime), 7));
        move(xd, yd, zd);
        double side = 0.96F * (y == yo ? 1.1 : 1) * (hasPhysics ? 0.7F : 1);
        xd *= side;
        yd *= 0.96F;
        zd *= side;
    }

    @Override public float getQuadSize(float partial) { return quadSize * Math.min(1, (age + partial) * 32 / lifetime); }
    @Override protected Layer getLayer() { return Layer.OPAQUE; }

    record Provider(SpriteSet sprites) implements ParticleProvider<SimpleParticleType> {
        @Override public Particle createParticle(SimpleParticleType type, ClientLevel level, double x, double y, double z,
                double dx, double dy, double dz, RandomSource random) { return new CoralDust(level, x, y, z, sprites); }
    }
}
