package com.hp.compat.mod_abyssalcraft_modern_compat;

import com.google.gson.*;
import java.util.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.*;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.functions.*;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.*;

final class VariantLoot extends LootItemConditionalFunction {
    private static final DeferredRegister<LootItemFunctionType> FUNCTIONS =
            DeferredRegister.create(Registries.LOOT_FUNCTION_TYPE, Catalog.NS);
    private static final RegistryObject<LootItemFunctionType> TYPE = FUNCTIONS.register("select_variant",
            () -> new LootItemFunctionType(new Codec()));
    private final List<Item> variants;

    static void register(IEventBus bus) {
        FUNCTIONS.register(bus);
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener(ChestAdditions::load);
    }

    private VariantLoot(LootItemCondition[] conditions, List<Item> variants) {
        super(conditions);
        this.variants = List.copyOf(variants);
    }

    @Override public LootItemFunctionType getType() { return TYPE.get(); }

    @Override public ItemStack run(ItemStack stack, LootContext context) {
        // 在旧版数据值函数原来的位置抽取，不能提前到数量抽取或主池权重计算之前。
        if (stack.isEmpty()) return stack;
        Item item = variants.get(context.getRandom().nextInt(variants.size()));
        var selected = new ItemStack(item, stack.getCount());
        if (stack.hasTag()) selected.setTag(stack.getTag().copy());
        return selected;
    }

    private static final class Codec extends LootItemConditionalFunction.Serializer<VariantLoot> {
        @Override public VariantLoot deserialize(JsonObject data, JsonDeserializationContext context, LootItemCondition[] conditions) {
            var entries = new ArrayList<Item>();
            for (var value : data.getAsJsonArray("variants")) {
                var item = ForgeRegistries.ITEMS.getValue(ResourceLocation.parse(value.getAsString()));
                if (item == null || item == Items.AIR) throw new JsonParseException("Unknown loot variant " + value);
                entries.add(item);
            }
            if (entries.isEmpty()) throw new JsonParseException("Empty loot variants");
            return new VariantLoot(conditions, entries);
        }

        @Override public void serialize(JsonObject data, VariantLoot function, JsonSerializationContext context) {
            super.serialize(data, function, context);
            var entries = new JsonArray();
            for (var item : function.variants) entries.add(ForgeRegistries.ITEMS.getKey(item).toString());
            data.add("variants", entries);
        }
    }
}
