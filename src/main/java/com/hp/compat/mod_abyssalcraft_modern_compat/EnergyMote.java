package com.hp.compat.mod_abyssalcraft_modern_compat;

import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.core.*;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;

final class EnergyMote extends SingleQuadParticle {
    private static final int[] COLORS = {0x413FAA, 0x295930, 0x275087};
    private final int tint;
    private final SpriteSet sprites;
    private final Set<EnergyMote> live;

    static void emit(Level level, BlockPos pos, Direction front, int distance) {
        emit(level, pos, front.getStepX() * distance, front.getStepY() * distance, front.getStepZ() * distance);
    }
    static void emit(Level level, BlockPos pos, int x, int y, int z) {
        int step = 1 + Minecraft.getInstance().options.particles().get().ordinal();
        double count = Math.sqrt(x * x + y * y + z * z) * 15;
        for (int i = 0; i < count; i += step) {
            double offset = i / count;
            level.addParticle(Storage.STREAM.get(),
                    pos.getX() + 0.5 + offset * x, pos.getY() + 0.5 + offset * y,
                    pos.getZ() + 0.5 + offset * z, 0, 0, 0);
        }
    }

    private EnergyMote(ClientLevel world, double x, double y, double z, SpriteSet sprites, Set<EnergyMote> live) {
        super(world, x, y, z, 0, 0, 0, sprites.get(0, 7));
        this.sprites = sprites;
        this.live = live;
        lifetime = 20;
        quadSize *= 0.75F;
        xd *= 0.1;
        yd *= 0.1;
        zd *= 0.1;
        tint = COLORS[random.nextInt(COLORS.length)];
        appearance();
    }

    private void appearance() {
        setSprite(sprites.get(Math.min(7, age * 8 / lifetime), 7));
        float remaining = Math.max(0, (lifetime - age) / (float)lifetime);
        float intensity = (1.5F - remaining) / 255;
        setColor(Math.min(1, (tint >> 16) * intensity), Math.min(1, (tint >> 8 & 255) * intensity),
                Math.min(1, (tint & 255) * intensity));
        setAlpha(remaining);
    }
    @Override public float getQuadSize(float partialTick) {
        return quadSize * Math.min(1, (age + partialTick) * 32 / lifetime);
    }
    @Override protected Layer getLayer() { return Layer.TRANSLUCENT; }
    @Override public void tick() {
        super.tick();
        if (!isAlive()) return;
        xd *= 0.65;
        yd *= 0.65;
        zd *= 0.65;
        if (random.nextInt(4) == 0) age--;
        appearance();
    }
    @Override public void remove() {
        live.remove(this);
        super.remove();
    }

    static final class Provider implements ParticleProvider<SimpleParticleType> {
        private final SpriteSet sprites;
        private final Set<EnergyMote> live = Collections.newSetFromMap(new WeakHashMap<>());
        Provider(SpriteSet sprites) { this.sprites = sprites; }
        @Override public Particle createParticle(SimpleParticleType type, ClientLevel level, double x, double y, double z,
                                                 double dx, double dy, double dz, RandomSource random) {
            if (live.size() >= 10000) return null;
            var mote = new EnergyMote(level, x, y, z, sprites, live);
            live.add(mote);
            return mote;
        }
    }
}
