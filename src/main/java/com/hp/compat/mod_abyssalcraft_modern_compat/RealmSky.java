package com.hp.compat.mod_abyssalcraft_modern_compat;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.*;
import com.mojang.math.Axis;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.DimensionSpecialEffects;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.material.FogType;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.event.RegisterDimensionSpecialEffectsEvent;
import org.joml.Matrix4f;

final class RealmSky extends DimensionSpecialEffects {
    private final ResourceLocation sky;
    private final int realm, color;

    static void register(RegisterDimensionSpecialEffectsEvent event) {
        int[] colors = {0, 0x00692d, 0x640e0e, 0x281e28, 0x1e141e};
        for (int i = 1; i < colors.length; i++) {
            event.register(ResourceLocation.parse(GatewayRoute.WORLDS.get(i)), new RealmSky(i, colors[i]));
        }
    }

    private RealmSky(int index, int tint) {
        super(index == 2 ? Float.NaN : 8F, false, SkyType.NONE, false, false);
        realm = index;
        color = tint;
        String id = ResourceLocation.parse(GatewayRoute.WORLDS.get(Math.min(3, index))).getPath();
        sky = ResourceLocation.fromNamespaceAndPath(Catalog.NS, "textures/environment/" + id + "_sky.png");
    }

    @Override public Vec3 getBrightnessDependentFogColor(Vec3 color, float brightness) {
        if (realm == 2) return new Vec3(0.2, 0.03, 0.03);
        if (realm >= 3) return Vec3.fromRGB24(10518688).scale(0.15);
        return color.multiply(brightness * 0.94 + 0.06, brightness * 0.94 + 0.06, brightness * 0.91 + 0.09);
    }

    @Override public boolean isFoggyAt(int x, int z) { return realm == 2 || realm == 3; }

    @Override public boolean renderSky(ClientLevel level, int ticks, float partialTick, PoseStack stack, Camera camera,
            Matrix4f projection, boolean foggy, Runnable setupFog) {
        setupFog.run();
        if (foggy || camera.getFluidInCamera() == FogType.LAVA || camera.getFluidInCamera() == FogType.POWDER_SNOW) return true;
        if (camera.getEntity() instanceof LivingEntity entity &&
                (entity.hasEffect(MobEffects.BLINDNESS) || entity.hasEffect(MobEffects.DARKNESS))) return true;
        RenderSystem.enableBlend();
        RenderSystem.depthMask(false);
        try {
            RenderSystem.setShader(GameRenderer::getPositionTexColorShader);
            RenderSystem.setShaderTexture(0, sky);
            var tessellator = Tesselator.getInstance();
            var buffer = tessellator.getBuilder();
            buffer.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
            for (int face = 0; face < 6; face++) {
                var pose = new Matrix4f(stack.last().pose());
                if (face > 0) {
                    int turn = face == 3 ? 180 : (face == 1 || face == 4 ? 90 : -90);
                    pose.rotate((face < 4 ? Axis.XP : Axis.ZP).rotationDegrees(turn));
                }
                for (int corner = 0; corner < 4; corner++) {
                    int u = corner >= 2 ? 1 : 0, v = corner == 1 || corner == 2 ? 1 : 0;
                    buffer.vertex(pose, 200*u-100, -100, 200*v-100).uv(u*16, v*16)
                            .color(color >> 16, color >> 8 & 255, color & 255, 255).endVertex();
                }
            }
            tessellator.end();
        } finally {
            RenderSystem.depthMask(true);
            RenderSystem.disableBlend();
        }
        return true;
    }
}
