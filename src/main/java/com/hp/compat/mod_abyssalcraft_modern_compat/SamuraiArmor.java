package com.hp.compat.mod_abyssalcraft_modern_compat;

import java.util.Map;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.builders.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;

final class SamuraiArmor implements IClientItemExtensions {
    static final SamuraiArmor INSTANCE = new SamuraiArmor();
    private static final Map<String,String> ANCHORS = Map.of(
            "field_78116_c","head", "field_78115_e","body", "field_178724_i","left_arm",
            "field_178723_h","right_arm", "field_178722_k","left_leg", "field_178721_j","right_leg");
    private HumanoidModel<LivingEntity> inner, outer;

    private static HumanoidModel<LivingEntity> build(float size) {
        var mesh = HumanoidModel.createMesh(new CubeDeformation(size),0);
        var data = MobShape.get("ModelDreadiumSamuraiArmor");
        ANCHORS.forEach((key,part) -> RemnantRenderer.add(data,mesh.getRoot().getChild(part),key,CubeDeformation.NONE));
        return new HumanoidModel<>(LayerDefinition.create(mesh,data.width(),data.height()).bakeRoot());
    }

    @Override public HumanoidModel<?> getHumanoidArmorModel(LivingEntity entity, ItemStack stack, EquipmentSlot slot, HumanoidModel<?> original) {
        if (slot == EquipmentSlot.LEGS || slot == EquipmentSlot.HEAD) {
            if (inner == null) inner = build(.5F);
            return inner;
        }
        if (outer == null) outer = build(1);
        return outer;
    }
}
