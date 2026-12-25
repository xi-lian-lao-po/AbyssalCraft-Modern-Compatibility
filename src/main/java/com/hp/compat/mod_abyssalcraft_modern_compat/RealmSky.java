package com.hp.compat.mod_abyssalcraft_modern_compat;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.VertexFormat;
import java.util.OptionalDouble;
import java.util.OptionalInt;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.state.level.LevelRenderState;
import net.minecraft.client.renderer.state.level.SkyRenderState;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.material.FogType;
import net.neoforged.neoforge.client.CustomSkyboxRenderer;
import net.neoforged.neoforge.client.event.RegisterCustomEnvironmentEffectRendererEvent;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.joml.Vector3f;
import org.joml.Vector4f;

final class RealmSky implements CustomSkyboxRenderer {
    private final Identifier sky;
    private final int color;
    private GpuBuffer cubeBuffer;

    static void register(RegisterCustomEnvironmentEffectRendererEvent event) {
        int[] colors = {0, 0x00692d, 0x640e0e, 0x281e28, 0x1e141e};
        for (int i = 1; i < colors.length; i++) {
            event.registerSkyboxRenderer(Identifier.parse(GatewayRoute.WORLDS.get(i)), new RealmSky(i, colors[i]));
        }
    }

    private RealmSky(int index, int tint) {
        color = ARGB.opaque(tint);
        String id = Identifier.parse(GatewayRoute.WORLDS.get(Math.min(3, index))).getPath();
        sky = Identifier.fromNamespaceAndPath(Catalog.NS, "textures/environment/" + id + "_sky.png");
    }

    // 按需在渲染线程创建六面天空盒顶点缓冲，保留旧版六面贴图与维度染色。
    private GpuBuffer buffer() {
        if (cubeBuffer != null && !cubeBuffer.isClosed()) return cubeBuffer;
        try (ByteBufferBuilder builder = ByteBufferBuilder.exactlySized(24 * DefaultVertexFormat.POSITION_TEX_COLOR.getVertexSize())) {
            BufferBuilder bufferBuilder = new BufferBuilder(builder, VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
            for (int face = 0; face < 6; face++) {
                Matrix4f pose = new Matrix4f();
                switch (face) {
                    case 1 -> pose.rotationX((float)(Math.PI / 2));
                    case 2 -> pose.rotationX((float)(-Math.PI / 2));
                    case 3 -> pose.rotationX((float)Math.PI);
                    case 4 -> pose.rotationZ((float)(Math.PI / 2));
                    case 5 -> pose.rotationZ((float)(-Math.PI / 2));
                    default -> {}
                }
                bufferBuilder.addVertex(pose, -100.0F, -100.0F, -100.0F).setUv(0.0F, 0.0F).setColor(color);
                bufferBuilder.addVertex(pose, -100.0F, -100.0F, 100.0F).setUv(0.0F, 16.0F).setColor(color);
                bufferBuilder.addVertex(pose, 100.0F, -100.0F, 100.0F).setUv(16.0F, 16.0F).setColor(color);
                bufferBuilder.addVertex(pose, 100.0F, -100.0F, -100.0F).setUv(16.0F, 0.0F).setColor(color);
            }
            try (MeshData meshData = bufferBuilder.buildOrThrow()) {
                cubeBuffer = RenderSystem.getDevice().createBuffer(
                        () -> "Abyssal realm sky buffer " + sky, GpuBuffer.USAGE_VERTEX, meshData.vertexBuffer());
            }
        }
        return cubeBuffer;
    }

    @Override
    public boolean renderSky(LevelRenderState levelRenderState, SkyRenderState skyRenderState, Matrix4fc modelViewMatrix, Runnable setupFog) {
        setupFog.run();
        var camera = levelRenderState.cameraRenderState;
        if (camera.fogType == FogType.LAVA || camera.fogType == FogType.POWDER_SNOW) return true;
        var minecraft = Minecraft.getInstance();
        if (minecraft.getCameraEntity() instanceof LivingEntity entity
                && (entity.hasEffect(MobEffects.BLINDNESS) || entity.hasEffect(MobEffects.DARKNESS))) return true;
        AbstractTexture texture = minecraft.getTextureManager().getTexture(sky);
        RenderSystem.AutoStorageIndexBuffer autoIndices = RenderSystem.getSequentialBuffer(VertexFormat.Mode.QUADS);
        GpuBuffer indexBuffer = autoIndices.getBuffer(36);
        GpuTextureView colorTexture = minecraft.getMainRenderTarget().getColorTextureView();
        GpuTextureView depthTexture = minecraft.getMainRenderTarget().getDepthTextureView();
        GpuBufferSlice dynamicTransforms = RenderSystem.getDynamicUniforms()
                .writeTransform(new Matrix4f(modelViewMatrix), new Vector4f(1.0F, 1.0F, 1.0F, 1.0F), new Vector3f(), new Matrix4f());
        try (RenderPass renderPass = RenderSystem.getDevice()
                .createCommandEncoder()
                .createRenderPass(() -> "Abyssal realm sky", colorTexture, OptionalInt.empty(), depthTexture, OptionalDouble.empty())) {
            renderPass.setPipeline(RenderPipelines.END_SKY);
            RenderSystem.bindDefaultUniforms(renderPass);
            renderPass.setUniform("DynamicTransforms", dynamicTransforms);
            renderPass.bindTexture("Sampler0", texture.getTextureView(), texture.getSampler());
            renderPass.setVertexBuffer(0, buffer());
            renderPass.setIndexBuffer(indexBuffer, autoIndices.type());
            renderPass.drawIndexed(0, 0, 36, 1);
        }
        return true;
    }
}
