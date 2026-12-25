package com.hp.compat.mod_abyssalcraft_modern_compat;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.BreakingItemParticle;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.data.AtlasIds;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

final class OfferingParticle extends BreakingItemParticle {
    private OfferingParticle(ClientLevel level, TextureAtlasSprite sprite, double x, double y, double z, double vx, double vz) {
        super(level, x, y, z, sprite);
        gravity = 0;
        lifetime = 20;
        xd = xd * .1 + vx;
        yd *= .1;
        zd = zd * .1 + vz;
    }

    static void emit(ItemStack stack, double x, double y, double z, double vx, double vz) {
        var client = Minecraft.getInstance();
        if (client.level == null) return;
        var state = new ItemStackRenderState();
        client.getItemModelResolver().updateForTopItem(state, stack, ItemDisplayContext.GROUND, client.level, null, 0);
        Material.Baked material = state.pickParticleMaterial(client.level.getRandom());
        var sprite = material != null ? material.sprite() : client.getAtlasManager().getAtlasOrThrow(AtlasIds.ITEMS).missingSprite();
        client.particleEngine.add(new OfferingParticle(client.level, sprite, x, y, z, vx, vz));
    }

    @Override public void tick() {
        super.tick();
        if (random.nextInt(4) == 0) age--;
        alpha = Math.max(0, 1 - (float)age / lifetime);
    }
}
