package com.hp.compat.mod_abyssalcraft_modern_compat;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.BreakingItemParticle;
import net.minecraft.world.item.ItemStack;

final class OfferingParticle extends BreakingItemParticle {
    private OfferingParticle(ClientLevel level, ItemStack stack, double x, double y, double z, double vx, double vz) {
        super(level, x, y, z, stack);
        gravity = 0;
        lifetime = 20;
        xd = xd * .1 + vx;
        yd *= .1;
        zd = zd * .1 + vz;
    }

    static void emit(ItemStack stack, double x, double y, double z, double vx, double vz) {
        var client = Minecraft.getInstance();
        if (client.level != null) client.particleEngine.add(new OfferingParticle(client.level, stack, x, y, z, vx, vz));
    }

    @Override public void tick() {
        super.tick();
        if (random.nextInt(4) == 0) age--;
        alpha = Math.max(0, 1 - (float)age / lifetime);
    }
}
