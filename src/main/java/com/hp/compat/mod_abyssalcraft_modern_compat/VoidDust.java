package com.hp.compat.mod_abyssalcraft_modern_compat;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.SimpleParticleType;

final class VoidDust extends TextureSheetParticle {
    private VoidDust(ClientLevel world, double x, double y, double z, SpriteSet sprites) {
        super(world, x, y, z);
        pickSprite(sprites);
        float brightness = random.nextFloat() * .1F + .2F;
        setColor(brightness, brightness, brightness);
        quadSize *= random.nextFloat() * .6F + .2F;
        hasPhysics = false;
        lifetime = (int)(20 / (random.nextDouble() * .8 + .2));
    }
    @Override public ParticleRenderType getRenderType() { return ParticleRenderType.PARTICLE_SHEET_OPAQUE; }

    static void scatter(ClientLevel world, BlockPos origin) {
        int realm = GatewayRoute.WORLDS.indexOf(world.dimension().location().toString());
        if (realm < 1) return;
        var random = world.random;
        var pos = new BlockPos.MutableBlockPos();
        for (int count = 0; count < 100; count++) {
            int dx = random.nextInt(16) - random.nextInt(16);
            int dy = random.nextInt(16) - random.nextInt(16);
            int dz = random.nextInt(16) - random.nextInt(16);
            if (realm == 4 && (Math.abs(dx) > 14 || Math.abs(dy) > 14 || Math.abs(dz) > 14)) return;
            pos.set(origin.getX() + dx, origin.getY() + dy, origin.getZ() + dz);
            if (realm < 3 && pos.getY() > 5 || !world.isEmptyBlock(pos) || world.getMaxLocalRawBrightness(pos) != 0) continue;
            boolean visible = switch (realm) {
                case 4 -> world.canSeeSkyFromBelowWater(pos);
                case 3 -> !world.isEmptyBlock(pos.below()) || !world.isEmptyBlock(pos.below(2)) || !world.isEmptyBlock(pos.below(3));
                default -> !world.isEmptyBlock(pos.above()) || !world.isEmptyBlock(pos.above(2));
            };
            if (visible) world.addParticle(Storage.VOID_DUST.get(), pos.getX() + random.nextFloat(),
                    pos.getY() + random.nextFloat(), pos.getZ() + random.nextFloat(), 0, 0, 0);
        }
    }

    record Provider(SpriteSet sprites) implements ParticleProvider<SimpleParticleType> {
        @Override public Particle createParticle(SimpleParticleType type, ClientLevel world, double x, double y, double z,
                                                  double dx, double dy, double dz) { return new VoidDust(world, x, y, z, sprites); }
    }
}
