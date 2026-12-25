package com.hp.compat.mod_abyssalcraft_modern_compat;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.*;
import net.minecraft.tags.TagKey;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.animal.*;
import net.minecraft.world.entity.animal.chicken.Chicken;
import net.minecraft.world.entity.animal.cow.Cow;
import net.minecraft.world.entity.animal.equine.Horse;
import net.minecraft.world.entity.animal.feline.Ocelot;
import net.minecraft.world.entity.animal.pig.Pig;
import net.minecraft.world.entity.animal.rabbit.Rabbit;
import net.minecraft.world.entity.animal.sheep.Sheep;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.item.*;
import net.minecraft.world.item.enchantment.*;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.phys.AABB;

record Rite(String id, String kind, int tier, String dimension, int cost, boolean living, boolean sensitive,
            String particle, String center, String result, List<String> keys, List<String> layout) {
    static final List<Rite> ALL = Catalog.lines("rituals").stream().map(Rite::parse).toList();

    private static Rite parse(String row) {
        String[] v = row.split(" ");
        if (v.length != 12) throw new IllegalArgumentException(row);
        return new Rite(v[0], v[1], Integer.parseInt(v[2]), v[3], Integer.parseInt(v[4]), v[5].equals("1"), v[6].equals("1"),
                v[7], v[8], v[9], v[10].equals("-") ? List.of() : List.of(v[10].split(",")), List.of(v[11].split(",")));
    }
    static Rite named(String id) { return ALL.stream().filter(r -> r.id.equals(id)).findFirst().orElse(null); }
    boolean enabled() { return !kind.equals("Enchantment") || ModuleOption.enabled("plagueEnchantments"); }
    static boolean accepts(String token, ItemStack stack) {
        if (token.equals("-")) return stack.isEmpty();
        if (stack.isEmpty()) return false;
        if (token.equals("?")) return true;
        for (String key : token.split("\\|")) {
            if (key.startsWith("#")) {
                if (stack.is(TagKey.create(Registries.ITEM, Identifier.parse(key.substring(1))))) return true;
                continue;
            }
            boolean any = key.startsWith("*");
            if (any) key = key.substring(1);
            if (stack.is(BuiltInRegistries.ITEM.getValue(Identifier.parse(key))) && (any || stack.getDamageValue() == 0)) return true;
        }
        return false;
    }
    static Rite select(ServerLevel world, int tier, List<ItemStack> stacks, ItemStack core) {
        String dim = world.dimension().identifier().toString();
        for (var rite : ALL) {
            if (tier < rite.tier || !rite.enabled() || !(rite.dimension.equals("*") || rite.dimension.equals(dim))
                    || !accepts(rite.center, core)) continue;
            var remaining = new ArrayList<>(rite.layout);
            remaining.removeIf("-"::equals);
            boolean match = !remaining.isEmpty();
            for (var stack : stacks) if (!stack.isEmpty()) {
                int index = 0;
                while (index < remaining.size() && !accepts(remaining.get(index), stack)) index++;
                if (index == remaining.size()) { match = false; break; }
                remaining.remove(index);
            }
            if (match && remaining.isEmpty()) return rite;
        }
        return null;
    }
    private Holder<Enchantment> infusion(ServerLevel world) {
        return EnchantmentsAC.holder(world.registryAccess(), id.equals("corEnchantment") ? EnchantmentsAC.CORAL : EnchantmentsAC.DREAD);
    }
    boolean allowed(ServerLevel world, RitualNode node, ServerPlayer player, List<ItemStack> stacks) {
        BlockPos pos = node.getBlockPos();
        var area = new AABB(pos).inflate(16, 3, 16);
        return switch (kind) {
            case "House" -> Afflictions.coralPlayer(player);
            case "Enchantment" -> {
                var ench = infusion(world);
                yield ench.value().canEnchant(node.item)
                        && EnchantmentHelper.getEnchantmentsForCrafting(node.item).keySet().stream()
                        .allMatch(e -> Enchantment.areCompatible(e, ench));
            }
            case "MassEnchant" -> {
                if (!node.item.isEnchantable() || node.item.is(Items.BOOK) && !SurfaceOres.ENCHANT_BOOKS.get()) yield false;
                if (!SurfaceOres.MERGED_BOOKS.get() && stacks.stream().anyMatch(
                        s -> s.getOrDefault(DataComponents.REPAIR_COST, 0) > 0 || StackData.has(s, "RepairCost"))) {
                    player.sendOverlayMessage(Component.translatable("message.ritual.massenchanttamper"));
                    yield false;
                }
                yield stacks.stream().allMatch(s -> s.getRarity() == Rarity.UNCOMMON);
            }
            case "RespawnJzahar" -> pos.equals(new BlockPos(4, 54, 85));
            case "Resurrection" -> Reanimation.get(world).prepare(node, stacks, layout);
            case "Weather" -> world.getBiome(pos).value().getPrecipitationAt(pos, world.getSeaLevel()) == Biome.Precipitation.RAIN;
            case "DreadSpawn" -> !world.getEntitiesOfClass(DreadSpawn.class, area).isEmpty();
            case "Breeding" -> !world.getEntitiesOfClass(Animal.class, area).isEmpty();
            case "Corruption", "Cleansing", "Purging", "Curing" -> RitualTerrain.prepare(world, node, id);
            default -> true;
        };
    }
    static void lightning(ServerLevel world, BlockPos pos, boolean visual) {
        var bolt = EntityType.LIGHTNING_BOLT.create(world, EntitySpawnReason.EVENT);
        if (bolt == null) return;
        bolt.snapTo(pos.getX(), pos.getY(), pos.getZ());
        bolt.setVisualOnly(visual);
        world.addFreshEntity(bolt);
    }
    private ItemStack output(ItemStack original) {
        var item = new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.parse(result)));
        for (String key : keys) {
            if (key.equals("ench") || key.equals("Enchantments")) {
                var ench = original.get(DataComponents.ENCHANTMENTS);
                if (ench != null && !ench.isEmpty()) item.set(DataComponents.ENCHANTMENTS, ench);
                var stored = original.get(DataComponents.STORED_ENCHANTMENTS);
                if (stored != null && !stored.isEmpty()) item.set(DataComponents.STORED_ENCHANTMENTS, stored);
            } else {
                var data = StackData.read(original);
                if (data.contains(key)) StackData.putTag(item, key, data.get(key).copy());
            }
        }
        return item;
    }
    void finish(ServerLevel world, RitualNode node, ServerPlayer player, List<ItemStack> stacks, List<RitualNode> ring) {
        var pos = node.getBlockPos();
        var area = new AABB(pos).inflate(16, 3, 16);
        switch (kind) {
            case "Infusion", "House", "Creation" -> {
                if (accepts(center, node.item)) {
                    lightning(world, pos.above(), false);
                    node.item = output(node.item);
                }
            }
            case "Transformation" -> {
                lightning(world, pos.above(), false);
                for (var pedestal : ring) {
                    if (!pedestal.item.isEmpty()) net.minecraft.world.level.block.Block.popResource(world, pedestal.getBlockPos(), pedestal.item);
                    pedestal.item = output(ItemStack.EMPTY);
                    pedestal.sync();
                }
            }
            case "Summon" -> {
                Mob mob = id.equals("summonAsorah") ? AbyssalMobs.ASORAH.get().create(world, EntitySpawnReason.MOB_SUMMONED)
                        : AbyssalMobs.SACTHOTH.get().create(world, EntitySpawnReason.MOB_SUMMONED);
                if (mob == null) return;
                mob.snapTo(pos.getX(), pos.getY() + 1, pos.getZ());
                mob.finalizeSpawn(world, world.getCurrentDifficultyAt(pos.above()), EntitySpawnReason.MOB_SUMMONED, null);
                if (world.addFreshEntity(mob)) {
                    mob.setPortalCooldown();
                    for (var nearby : world.getEntitiesOfClass(ServerPlayer.class, mob.getBoundingBox().inflate(5)))
                        net.minecraft.advancements.CriteriaTriggers.SUMMONED_ENTITY.trigger(nearby, mob);
                    if (id.equals("summonSacthoth")) Sacthoth.announce(world);
                    else if (Sacthoth.dialogs.get()) for (var listener : world.players())
                        listener.sendSystemMessage(Component.literal("Asorah: ").append(Component.translatable("message.asorah.spawn")), false);
                }
            }
            case "PotionAoE" -> {
                var effect = switch (id) {
                    case "corPotionAoE" -> Afflictions.CORAL;
                    case "drePotionAoE" -> Afflictions.DREAD;
                    default -> Afflictions.ANTI;
                };
                for (var entity : world.getEntitiesOfClass(LivingEntity.class, area))
                    if (entity != player && entity.isAlive() && !effect.get().immune(entity)) entity.addEffect(new MobEffectInstance(effect, 400));
            }
            case "Enchantment" -> node.item.enchant(infusion(world), 1);
            case "MassEnchant" -> {
                int max = SurfaceOres.MAX_RITUAL_ENCHANT.get();
                var combined = new ItemEnchantments.Mutable(ItemEnchantments.EMPTY);
                for (var stack : stacks) {
                    for (var entry : EnchantmentHelper.getEnchantmentsForCrafting(stack).entrySet()) {
                        var enchantment = entry.getKey();
                        int value = Math.min(entry.getIntValue(), max);
                        int current = combined.getLevel(enchantment);
                        combined.set(enchantment, current == 0 ? value : Math.min(max, current + value));
                    }
                }
                var built = combined.toImmutable();
                if (!built.isEmpty()) {
                    if (node.item.is(Items.BOOK)) node.item = new ItemStack(Items.ENCHANTED_BOOK);
                    EnchantmentHelper.setEnchantments(node.item, built);
                }
            }
            case "Breeding" -> breed(world, area);
            case "DreadSpawn" -> {
                for (var spawn : world.getEntitiesOfClass(DreadSpawn.class, area)) {
                    var copy = spawn.getType().create(world, EntitySpawnReason.EVENT);
                    if (copy == null) continue;
                    copy.copyPosition(spawn);
                    world.addFreshEntity(copy);
                }
            }
            case "RespawnJzahar" -> OmotholTemple.restore(world, player);
            case "Resurrection" -> Reanimation.get(world).revive(world, node);
            case "Weather" -> {
                var data = world.getWeatherData();
                if (!world.isRaining()) data.setRaining(true);
                else if (!world.isThundering()) data.setThundering(true);
                else { data.setRaining(false); data.setThundering(false); }
            }
            case "Corruption", "Cleansing", "Purging", "Curing" -> RitualTerrain.schedule(world, node, id);
            default -> throw new IllegalStateException("Unmapped ritual " + id);
        }
    }

    private static void breed(ServerLevel world, AABB area) {
        var animals = world.getEntitiesOfClass(Animal.class, area);
        var groups = new ArrayList<List<Animal>>();
        for (Class<?> type : List.of(Cow.class, Chicken.class, Pig.class, Sheep.class, Horse.class, Ocelot.class, Wolf.class, Rabbit.class)) {
            List<Animal> group = new ArrayList<>(animals.stream().filter(type::isInstance).toList());
            groups.add(group);
            if (group.size() < 2) continue;
            if ((group.size() & 1) != 0) group.remove(group.size() - 1);
            for (int i = 0; i < group.size() / 2; i++) {
                Animal parent = group.get(i);
                var child = parent.getBreedOffspring(world, parent);
                if (child == null) continue;
                child.setAge(-24000);
                child.copyPosition(parent);
                world.addFreshEntity(child);
            }
        }
        for (int i = 0; i < groups.size(); i++) {
            List<Animal> group = groups.get(i);
            int count = group.size();
            if (count <= 2 || count < 45 && count % 5 != 0 && world.getRandom().nextInt(10 - count / 5) != 0) continue;
            Animal target = group.get(world.getRandom().nextInt(count));
            if (i >= 4) target.hurtServer(world, world.damageSources().magic(), 200000);
            else {
                var evil = AbyssalMobs.ANIMALS.get(List.of("evilcow","evilchicken","evilpig","evilsheep").get(i)).get().create(world, EntitySpawnReason.EVENT);
                if (evil == null) continue;
                evil.copyPosition(target);
                if (world.addFreshEntity(evil)) target.discard();
            }
        }
    }
}
