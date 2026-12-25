package com.hp.compat.mod_abyssalcraft_modern_compat;

import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.*;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.functions.*;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

final class VariantLoot extends LootItemConditionalFunction {
    private static final MapCodec<VariantLoot> CODEC = RecordCodecBuilder.mapCodec(instance ->
            commonFields(instance).and(
                    BuiltInRegistries.ITEM.byNameCodec().listOf().fieldOf("variants")
                            .validate(list -> list.isEmpty() ? DataResult.error(() -> "Empty loot variants") : DataResult.success(list))
                            .validate(list -> list.contains(Items.AIR) ? DataResult.error(() -> "Unknown loot variant minecraft:air") : DataResult.success(list))
                            .forGetter(function -> function.variants)
            ).apply(instance, VariantLoot::new));
    private static final DeferredRegister<LootItemFunctionType<?>> FUNCTIONS =
            DeferredRegister.create(Registries.LOOT_FUNCTION_TYPE, Catalog.NS);
    private static final DeferredHolder<LootItemFunctionType<?>, LootItemFunctionType<VariantLoot>> TYPE =
            FUNCTIONS.register("select_variant", () -> new LootItemFunctionType<>(CODEC));
    private final List<Item> variants;

    static void register(IEventBus bus) {
        FUNCTIONS.register(bus);
        NeoForge.EVENT_BUS.addListener(ChestAdditions::load);
    }

    private VariantLoot(List<LootItemCondition> conditions, List<Item> variants) {
        super(conditions);
        this.variants = List.copyOf(variants);
    }

    @Override public LootItemFunctionType<VariantLoot> getType() { return TYPE.get(); }

    @Override public ItemStack run(ItemStack stack, LootContext context) {
        // 在旧版数据值函数原来的位置抽取，不能提前到数量抽取或主池权重计算之前。
        if (stack.isEmpty()) return stack;
        Item item = variants.get(context.getRandom().nextInt(variants.size()));
        return stack.transmuteCopy(item, stack.getCount());
    }
}
