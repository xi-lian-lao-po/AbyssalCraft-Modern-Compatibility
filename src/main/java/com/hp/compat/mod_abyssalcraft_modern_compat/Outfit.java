package com.hp.compat.mod_abyssalcraft_modern_compat;

import java.util.*;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.TagKey;
import net.minecraft.world.attribute.EnvironmentAttributes;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.equipment.ArmorMaterial;
import net.minecraft.world.item.equipment.ArmorType;
import net.minecraft.world.item.equipment.EquipmentAssets;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import org.jspecify.annotations.Nullable;
import static net.minecraft.world.effect.MobEffects.*;
import static net.minecraft.world.item.equipment.ArmorType.*;

enum Outfit {
    ABYSSALNITE(35, 13, 1.0F, "abyingot", ChatFormatting.DARK_AQUA, 3, 6, 8, 3),
    DREAD(36, 15, 1.0F, "dreadshard", ChatFormatting.DARK_RED, 3, 6, 8, 3),
    CORALIUM(37, 14, 1.0F, "cingot", ChatFormatting.AQUA, 3, 6, 8, 3),
    CORALIUMP(55, 14, 3.0F, "platec", ChatFormatting.GREEN, 4, 7, 9, 4),
    DEPTHS(33, 25, 1.5F, "ccluster9", ChatFormatting.DARK_RED, 3, 6, 8, 3),
    DREADIUM(40, 15, 1.0F, "dreadiumingot", ChatFormatting.DARK_RED, 3, 6, 8, 3),
    DREADIUMS(45, 20, 1.5F, "dreadplate", ChatFormatting.DARK_RED, 3, 6, 8, 3),
    ETHAXIUM(50, 25, 2.0F, "ethaxiumingot", ChatFormatting.AQUA, 3, 6, 8, 3);

    private static final Map<Item, Outfit> PIECES = new IdentityHashMap<>();
    private static final Map<Item, ArmorType> SLOTS = new IdentityHashMap<>();
    private static final ThreadLocal<Boolean> REFLECTING = new ThreadLocal<>();

    final String texture;
    private final ChatFormatting color;
    private final ArmorMaterial material;

    Outfit(int durability, int enchantment, float toughness, String repair, ChatFormatting color, int... defense) {
        this.color = color;
        this.texture = name().toLowerCase(Locale.ROOT);
        EnumMap<ArmorType, Integer> map = new EnumMap<>(ArmorType.class);
        map.put(BOOTS, defense[0]);
        map.put(LEGGINGS, defense[1]);
        map.put(CHESTPLATE, defense[2]);
        map.put(HELMET, defense[3]);
        this.material = new ArmorMaterial(durability, map, enchantment, SoundEvents.ARMOR_EQUIP_IRON, toughness, 0.0F,
                TagKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath(Catalog.NS, "repair/" + repair)),
                ResourceKey.create(EquipmentAssets.ROOT_ID, Identifier.fromNamespaceAndPath(Catalog.NS, texture)));
    }

    Item create(ArmorType piece) {
        Item item = new Item(Materials.itemProps().humanoidArmor(material, piece)) {
            @Override public Component getName(ItemStack stack) {
                return super.getName(stack).copy().withStyle(color);
            }
            @Override public void inventoryTick(ItemStack stack, ServerLevel level, Entity owner, @Nullable EquipmentSlot slot) {
                super.inventoryTick(stack, level, owner, slot);
                if (owner instanceof Player player && slot == piece.getSlot()
                        && ModuleOption.enabled("armorPotionEffects")) tick(player, piece);
            }
        };
        PIECES.put(item, this);
        SLOTS.put(item, piece);
        return item;
    }

    private static void buff(Player player, Holder<MobEffect> effect, int amplifier) {
        player.addEffect(new MobEffectInstance(effect, effect == NIGHT_VISION ? 260 : 20, amplifier, false, false));
    }

    private static void swim(Player p) {
        buff(p, SPEED, p.isInWater() ? 2 : 1);
        if (p.isInWater()) buff(p, WATER_BREATHING, 1);
    }

    private void tick(Player p, ArmorType slot) {
        boolean surface = !p.level().dimensionType().hasFixedTime();
        switch (this) {
            case ABYSSALNITE, CORALIUM -> {
                if (slot == HELMET) buff(p, WATER_BREATHING, 0);
                if (slot == BOOTS) buff(p, SPEED, 0);
                if (this == CORALIUM && slot == CHESTPLATE) buff(p, RESISTANCE, 0);
            }
            case CORALIUMP, DEPTHS -> {
                if (slot == HELMET) {
                    if (surface || this == CORALIUMP && ModuleOption.enabled("nightVisionEverywhere"))
                        buff(p, NIGHT_VISION, 0);
                    p.removeEffect(Afflictions.CORAL);
                }
                if (this == DEPTHS) {
                    switch (slot) {
                        case HELMET -> buff(p, WATER_BREATHING, 0);
                        case CHESTPLATE -> buff(p, RESISTANCE, 0);
                        case LEGGINGS -> buff(p, JUMP_BOOST, 1);
                        case BOOTS -> buff(p, SPEED, 1);
                        default -> {}
                    }
                } else if (slot == BOOTS) swim(p);
            }
            case DREAD, DREADIUMS -> {
                if (slot == HELMET) {
                    if (surface) buff(p, NIGHT_VISION, 0);
                    p.removeEffect(Afflictions.DREAD);
                } else if (this == DREAD) buff(p, FIRE_RESISTANCE, 3);
                else if (slot == CHESTPLATE) {
                    buff(p, RESISTANCE, 0);
                    buff(p, STRENGTH, 0);
                } else if (slot == LEGGINGS) buff(p, FIRE_RESISTANCE, 1);
                else buff(p, SPEED, 1);
            }
            case DREADIUM -> {
                if (slot == CHESTPLATE) buff(p, RESISTANCE, 0);
                if (slot == BOOTS) buff(p, SPEED, 0);
            }
            case ETHAXIUM -> {
                switch (slot) {
                    case HELMET -> {
                        if (surface && p.level().isDarkOutside()) buff(p, NIGHT_VISION, 0);
                        p.removeEffect(HUNGER);
                        p.removeEffect(POISON);
                    }
                    case CHESTPLATE -> {
                        if (p.isOnFire() || p.level().environmentAttributes().getValue(EnvironmentAttributes.WATER_EVAPORATES, p.blockPosition()))
                            buff(p, FIRE_RESISTANCE, 2);
                        p.removeEffect(Afflictions.ANTI);
                        if (p.getRandom().nextInt(200) == 0) p.addEffect(new MobEffectInstance(STRENGTH, 60, 0, false, false));
                    }
                    case LEGGINGS -> {
                        if (p.getRandom().nextInt(200) == 0) p.addEffect(new MobEffectInstance(REGENERATION, 60, 0, false, false));
                    }
                    case BOOTS -> swim(p);
                    default -> {}
                }
            }
        }
    }

    static Outfit wearing(LivingEntity entity, EquipmentSlot slot) {
        Item item = entity.getItemBySlot(slot).getItem();
        ArmorType piece = SLOTS.get(item);
        return piece != null && piece.getSlot() == slot ? PIECES.get(item) : null;
    }

    private boolean full(LivingEntity entity) {
        return wearing(entity, EquipmentSlot.HEAD) == this && wearing(entity, EquipmentSlot.LEGS) == this
                && wearing(entity, EquipmentSlot.FEET) == this;
    }

    static void onHurt(LivingDamageEvent.Pre event) {
        LivingEntity wearer = event.getEntity();
        if (!(wearer.level() instanceof ServerLevel server)) return;
        Outfit chest = wearing(wearer, EquipmentSlot.CHEST);
        if (chest == null) return;
        if (chest == DREADIUMS && event.getSource().is(Afflictions.DREAD_DAMAGE) && chest.full(wearer))
            event.setNewDamage(event.getNewDamage() * 0.5F);
        if (chest == ETHAXIUM && event.getSource().is(Afflictions.ACID) && chest.full(wearer))
            event.setNewDamage(0);
        Entity attacker = event.getSource().getEntity();
        if (attacker == null || attacker == wearer) return;
        if (chest == DREAD && wearer.getRandom().nextBoolean()) attacker.igniteForSeconds(5);
        if (chest == CORALIUMP && REFLECTING.get() == null && wearer.getRandom().nextBoolean()) {
            // 只隔离同步反伤调用链，避免双方同时穿着镀层胸甲时反复触发。
            REFLECTING.set(true);
            try {
                attacker.hurtServer(server, wearer instanceof Player p ? wearer.damageSources().playerAttack(p)
                        : wearer.damageSources().mobAttack(wearer), 1);
            } finally {
                REFLECTING.remove();
            }
        }
    }
}
