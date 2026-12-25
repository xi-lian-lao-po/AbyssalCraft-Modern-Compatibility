package com.hp.compat.mod_abyssalcraft_modern_compat;

import com.mojang.logging.LogUtils;
import java.util.*;
import java.util.function.BiConsumer;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.*;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.InterModComms;
import net.neoforged.fml.event.lifecycle.*;
import org.slf4j.Logger;

final class CompatMessages {
    private static final Logger LOG = LogUtils.getLogger();
    static final Set<Item> crystals = Collections.newSetFromMap(new IdentityHashMap<>());
    static final Map<Item,ResourceLocation> armor = new IdentityHashMap<>();
    static final List<MatterRecipes.Recipe> materials = new ArrayList<>();
    private static final Map<String, Set<EntityType<?>>> entities = new HashMap<>();
    private static final List<Rule> rules = new ArrayList<>();

    static void register(IEventBus bus) {
        List<CompatPlugin> plugins = new ArrayList<>();
        bus.addListener((InterModProcessEvent event) -> {
            var messages = InterModComms.getMessages(Compat.MOD_ID).toList();
            event.enqueueWork(() -> {
                for (var message : messages) {
                    String key = message.method();
                    try {
                        Object value = message.messageSupplier().get();
                        if (key.equals("registerPlugin")) {
                            var plugin = (CompatPlugin)value;
                            if (plugin.canLoad()) {
                                plugin.preInit(CompatMessages::accept);
                                plugins.add(plugin);
                            }
                        } else accept(key, value);
                    } catch (RuntimeException e) {
                        LOG.warn("Invalid AbyssalCraft IMC message {} from {}", key, message.senderModId(), e);
                    }
                }
                for (var plugin : plugins) plugin.init(CompatMessages::accept);
            });
        });
        bus.addListener((FMLLoadCompleteEvent event) -> event.enqueueWork(() -> {
            for (var plugin : plugins) plugin.postInit(CompatMessages::accept);
        }));
    }

    static boolean listed(String group, EntityType<?> type) {
        return entities.getOrDefault(group, Set.of()).contains(type);
    }

    private static final RegistryAccess BUILTIN_ACCESS = RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY);

    private static ItemStack stack(CompoundTag tag, String key) {
        var stack = StackData.load(BUILTIN_ACCESS, tag.getCompound(key));
        if (stack.isEmpty() || stack.getCount() > stack.getMaxStackSize()) throw new IllegalArgumentException(key);
        return stack;
    }
    private static void accept(String key, Object value) {
        String group = switch (key) {
            case "shoggothFood" -> "food";
            case "addDreadPlagueImmunity" -> "dread_immunity";
            case "addCoraliumPlagueImmunity" -> "coralium_immunity";
            case "addDreadPlagueCarrier" -> "dread_carriers";
            case "addCoraliumPlagueCarrier" -> "coralium_carriers";
            default -> null;
        };
        if (group != null) {
            var type = value instanceof EntityType<?> entity ? entity :
                    BuiltInRegistries.ENTITY_TYPE.getOptional(ResourceLocation.parse(value.toString())).orElseThrow();
            entities.computeIfAbsent(group, n -> new HashSet<>()).add(type);
            return;
        }
        if (key.equals("addCrystal")) {
            if (!(value instanceof ItemStack crystal) || crystal.isEmpty() || crystal.getItem() instanceof CrystalBag)
                throw new IllegalArgumentException(key);
            crystals.add(crystal.getItem());
            return;
        }
        CompoundTag tag = (CompoundTag)value;
        switch (key) {
            case "addMaterialization" -> {
                var costs = new LinkedHashMap<Item,Integer>();
                for (int i=1; i<=5; i++) {
                    if (i > 1 && !tag.contains("input" + i)) continue;
                    var part = stack(tag,"input" + i);
                    costs.merge(part.getItem(),part.getCount(),Integer::sum);
                }
                materials.add(new MatterRecipes.Recipe(stack(tag,"output"), Collections.unmodifiableMap(costs)));
            }
            case "addGhoulArmor" -> {
                var outer = ResourceLocation.parse(tag.getString("res1"));
                var inner = ResourceLocation.parse(tag.getString("res2"));
                var pieces = new IdentityHashMap<Item,ResourceLocation>();
                for (String part : List.of("helmet","chestplate","leggings","boots"))
                    pieces.put(stack(tag,part).getItem(),part.equals("leggings") ? inner : outer);
                armor.putAll(pieces);
            }
            case "addGhoulHelmet", "addGhoulChestplate", "addGhoulLeggings", "addGhoulBoots" ->
                    armor.put(stack(tag,key.substring(8).toLowerCase(Locale.ROOT)).getItem(),ResourceLocation.parse(tag.getString("res")));
            case "addCrystallization", "addSingleCrystallization", "addOredictCrystallization",
                 "addSingleOredictCrystallization", "addTransmutation", "addOredictTransmutation" -> {
                boolean transmute = key.endsWith("Transmutation"), tags = key.contains("Oredict");
                boolean single = transmute || key.contains("Single");
                float xp = tag.getFloat("xp");
                if (!tag.contains("xp",99) || !Float.isFinite(xp) || xp < 0) throw new IllegalArgumentException("xp");
                String input = tags ? "#" + tagId(tag.getString("input")) :
                        BuiltInRegistries.ITEM.getKey(stack(tag,"input").getItem()).toString();
                rules.add(new Rule(transmute, input, product(tag, single ? "" : "1", tags),
                        single ? null : product(tag,"2",tags), xp));
            }
            default -> throw new IllegalArgumentException(key);
        }
    }

    private static ResourceLocation tagId(String name) {
        if (name.startsWith("#")) name = name.substring(1);
        if (!name.contains(":")) {
            for (String prefix : List.of("ingot","nugget","dust","gem","ore","block","crystal","plate","rod")) {
                if (name.startsWith(prefix) && name.length() > prefix.length()) {
                    String material = name.substring(prefix.length()).replaceAll("([a-z])([A-Z])","$1_$2").toLowerCase(Locale.ROOT);
                    return ResourceLocation.fromNamespaceAndPath("c", prefix + "s/" + material);
                }
            }
        }
        return ResourceLocation.parse(name);
    }

    private record Output(ItemStack fixed, ResourceLocation tag, int count) {
        ItemStack resolve() {
            if (fixed != null) return fixed;
            for (var holder : BuiltInRegistries.ITEM.getTagOrEmpty(TagKey.create(Registries.ITEM, tag))) {
                var result = new ItemStack(holder.value(),count);
                if (!result.isEmpty() && count <= result.getMaxStackSize()) return result;
            }
            return ItemStack.EMPTY;
        }
    }
    private static Output product(CompoundTag tag, String suffix, boolean tags) {
        String field = "output" + suffix;
        if (!tags) return new Output(stack(tag, field), null, 0);
        String quantity = "quantity" + suffix;
        int count = tag.contains(quantity) ? tag.getInt(quantity) : 1;
        if (count < 1 || count > 64) throw new IllegalArgumentException(quantity);
        return new Output(null,tagId(tag.getString(field)),count);
    }

    private record Rule(boolean transmute, String input, Output first, Output second, float xp) {}

    // 标签重载后重新解析结果。缺失任一产物时整条配方都不可用。
    static void resolve(boolean transmute, BiConsumer<String,CrystalRecipes.Products> sink) {
        for (var rule : rules) {
            if (rule.transmute != transmute) continue;
            var first = rule.first.resolve();
            var second = rule.second == null ? ItemStack.EMPTY : rule.second.resolve();
            if (first.isEmpty() || rule.second != null && second.isEmpty()) continue;
            sink.accept(rule.input, new CrystalRecipes.Products(first,second,rule.xp));
        }
    }
}
