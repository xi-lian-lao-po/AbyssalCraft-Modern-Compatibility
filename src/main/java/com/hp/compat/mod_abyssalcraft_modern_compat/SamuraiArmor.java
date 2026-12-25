package com.hp.compat.mod_abyssalcraft_modern_compat;

import java.util.Map;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.client.resources.model.EquipmentClientInfo;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;

final class SamuraiArmor implements IClientItemExtensions {
    static final SamuraiArmor INSTANCE = new SamuraiArmor();
    private static final Identifier OUTER = Identifier.fromNamespaceAndPath(Catalog.NS, "textures/entity/equipment/humanoid/dreadiums.png");
    private static final Identifier INNER = Identifier.fromNamespaceAndPath(Catalog.NS, "textures/entity/equipment/humanoid_leggings/dreadiums.png");
    private static final Map<String, String> ANCHORS = Map.of(
            "field_78116_c", "head", "field_78115_e", "body", "field_178724_i", "left_arm",
            "field_178723_h", "right_arm", "field_178722_k", "left_leg", "field_178721_j", "right_leg");
    private HumanoidModel<HumanoidRenderState> inner, outer;

    private static HumanoidModel<HumanoidRenderState> build(float size) {
        var mesh = HumanoidModel.createMesh(new CubeDeformation(size), 0);
        var data = MobShape.get("ModelDreadiumSamuraiArmor");
        ANCHORS.forEach((key, part) -> RemnantRenderer.add(data, mesh.getRoot().getChild(part), key, CubeDeformation.NONE));
        return new HumanoidModel<>(LayerDefinition.create(mesh, data.width(), data.height()).bakeRoot());
    }

    @Override public Model getHumanoidArmorModel(ItemStack stack, EquipmentClientInfo.LayerType type, Model original) {
        if (type == EquipmentClientInfo.LayerType.HUMANOID_LEGGINGS) {
            if (inner == null) inner = build(.5F);
            return inner;
        }
        if (outer == null) outer = build(1);
        return outer;
    }

    @Override public Identifier getArmorTexture(ItemStack stack, EquipmentClientInfo.LayerType type,
            EquipmentClientInfo.Layer layer, Identifier original) {
        return type == EquipmentClientInfo.LayerType.HUMANOID_LEGGINGS ? INNER : OUTER;
    }
}
