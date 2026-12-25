package com.hp.compat.mod_abyssalcraft_modern_compat;

import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.*;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;

final class EnchantmentsAC {
    static final TagKey<EntityType<?>> SHADOW_TAG = TagKey.create(Registries.ENTITY_TYPE,
            Identifier.fromNamespaceAndPath(Catalog.NS, "shadow_entities"));
    static final ResourceKey<Enchantment> CORAL = key("coralium");
    static final ResourceKey<Enchantment> DREAD = key("dread");
    static final ResourceKey<Enchantment> SAPPING = key("sapping");
    static final ResourceKey<Enchantment> MULTI = key("multi_rend");
    static final ResourceKey<Enchantment> LIGHT = key("light_pierce");
    static final ResourceKey<Enchantment> IRON_WALL = key("iron_wall");

    private static ResourceKey<Enchantment> key(String name) {
        return ResourceKey.create(Registries.ENCHANTMENT, Identifier.fromNamespaceAndPath(Catalog.NS, name));
    }

    static boolean infusion(Holder<Enchantment> enchantment) {
        return enchantment.is(CORAL) || enchantment.is(DREAD);
    }

    static int level(ItemStack stack, ResourceKey<Enchantment> enchantment) {
        if (stack.isEmpty()) return 0;
        for (var entry : EnchantmentHelper.getEnchantmentsForCrafting(stack).entrySet()) {
            if (entry.getKey().is(enchantment)) return entry.getIntValue();
        }
        return 0;
    }

    static Holder<Enchantment> holder(HolderLookup.Provider registries, ResourceKey<Enchantment> enchantment) {
        return registries.lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(enchantment);
    }

    static boolean isShadow(Entity entity) {
        return entity.getType().builtInRegistryHolder().is(SHADOW_TAG);
    }

    static boolean isUndead(Entity entity) {
        return entity.getType().builtInRegistryHolder().is(EntityTypeTags.UNDEAD);
    }

    static boolean isArthropod(Entity entity) {
        return entity.getType().builtInRegistryHolder().is(EntityTypeTags.ARTHROPOD);
    }

    static void register() {
        NeoForge.EVENT_BUS.addListener(EnchantmentsAC::onPostDamage);
    }

    private static void onPostDamage(LivingDamageEvent.Post event) {
        LivingEntity victim = event.getEntity();
        if (victim.level().isClientSide()) return;
        // 铁壁附魔：受击后清零击退速度。
        if (level(victim.getItemBySlot(EquipmentSlot.CHEST), IRON_WALL) > 0) {
            victim.setDeltaMovement(0, 0, 0);
            victim.hurtMarked = true;
        }
        // 珊瑚/恐惧注入附魔：近战攻击后施加对应瘟疫。
        if (!ModuleOption.enabled("plagueEnchantments")) return;
        if (!(event.getSource().getDirectEntity() instanceof LivingEntity attacker)) return;
        if (attacker instanceof Player p && victim instanceof Player target && !p.canHarmPlayer(target)) return;
        ItemStack weapon = attacker.getMainHandItem();
        if (level(weapon, CORAL) > 0 && !Afflictions.CORAL.get().immune(victim)) {
            victim.addEffect(new MobEffectInstance(Afflictions.CORAL, 100));
        }
        if (level(weapon, DREAD) > 0 && !Afflictions.DREAD.get().immune(victim)) {
            victim.addEffect(new MobEffectInstance(Afflictions.DREAD, 100));
        }
    }
}
