package com.hp.compat.mod_abyssalcraft_modern_compat;

import java.util.*;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import static net.minecraft.world.effect.MobEffects.*;
import static net.minecraft.world.item.ArmorItem.Type.*;

enum Outfit {
    ABYSSALNITE(35, 13, 1.0F, "abyingot", ChatFormatting.DARK_AQUA, 3, 6, 8, 3),
    DREAD(36, 15, 1.0F, "dreadshard", ChatFormatting.DARK_RED, 3, 6, 8, 3),
    CORALIUM(37, 14, 1.0F, "cingot", ChatFormatting.AQUA, 3, 6, 8, 3),
    CORALIUMP(55, 14, 3.0F, "platec", ChatFormatting.GREEN, 4, 7, 9, 4),
    DEPTHS(33, 25, 1.5F, "ccluster9", ChatFormatting.DARK_RED, 3, 6, 8, 3),
    DREADIUM(40, 15, 1.0F, "dreadiumingot", ChatFormatting.DARK_RED, 3, 6, 8, 3),
    DREADIUMS(45, 20, 1.5F, "dreadplate", ChatFormatting.DARK_RED, 3, 6, 8, 3),
    ETHAXIUM(50, 25, 2.0F, "ethaxiumingot", ChatFormatting.AQUA, 3, 6, 8, 3);

    private static final DeferredRegister<ArmorMaterial> MATERIALS = DeferredRegister.create(Registries.ARMOR_MATERIAL, Catalog.NS);
    private static final EnumMap<Outfit, DeferredHolder<ArmorMaterial, ArmorMaterial>> HOLDERS = new EnumMap<>(Outfit.class);
    private static final ThreadLocal<Boolean> REFLECTING = new ThreadLocal<>();

    private final int durability, enchantment;
    private final int[] defense;
    private final float toughness;
    private final String repair, texture;
    private final ChatFormatting color;

    Outfit(int durability, int enchantment, float toughness, String repair, ChatFormatting color, int... defense) {
        this.durability = durability;
        this.enchantment = enchantment;
        this.toughness = toughness;
        this.repair = repair;
        this.color = color;
        this.defense = defense;
        this.texture = name().toLowerCase(Locale.ROOT);
    }

    static void register(IEventBus bus) {
        for (Outfit outfit : values()) {
            HOLDERS.put(outfit, MATERIALS.register(outfit.texture, outfit::buildMaterial));
        }
        MATERIALS.register(bus);
    }

    private ArmorMaterial buildMaterial() {
        EnumMap<ArmorItem.Type, Integer> map = new EnumMap<>(ArmorItem.Type.class);
        map.put(BOOTS, defense[0]);
        map.put(LEGGINGS, defense[1]);
        map.put(CHESTPLATE, defense[2]);
        map.put(HELMET, defense[3]);
        return new ArmorMaterial(map, enchantment, SoundEvents.ARMOR_EQUIP_IRON,
                () -> Ingredient.of(Materials.items.get(repair).get()),
                List.of(new ArmorMaterial.Layer(ResourceLocation.fromNamespaceAndPath(Catalog.NS, texture))),
                toughness, 0.0F);
    }

    private int durabilityFor(ArmorItem.Type slot) {
        return durability * switch (slot) {
            case HELMET -> 11;
            case CHESTPLATE -> 16;
            case LEGGINGS -> 15;
            case BOOTS -> 13;
            default -> 11;
        };
    }

    Item create(ArmorItem.Type piece) {
        return new ArmorItem(HOLDERS.get(this), piece, new Item.Properties().durability(durabilityFor(piece))) {
            @Override public Component getName(ItemStack stack) {
                return super.getName(stack).copy().withStyle(color);
            }
            @Override public ResourceLocation getArmorTexture(ItemStack stack, Entity entity, EquipmentSlot slot, ArmorMaterial.Layer layer, boolean innerModel) {
                return ResourceLocation.fromNamespaceAndPath(Catalog.NS,
                        "textures/armor/" + texture + (slot == EquipmentSlot.LEGS ? "_2.png" : "_1.png"));
            }
            @Override public void inventoryTick(ItemStack stack, Level level, Entity owner, int slot, boolean selected) {
                super.inventoryTick(stack, level, owner, slot, selected);
                if (!level.isClientSide && owner instanceof Player player && player.getItemBySlot(piece.getSlot()) == stack
                        && ModuleOption.enabled("armorPotionEffects")) tick(player, piece);
            }
        };
    }

    private static void buff(Player player, Holder<MobEffect> effect, int amplifier) {
        player.addEffect(new MobEffectInstance(effect, effect == NIGHT_VISION ? 260 : 20, amplifier, false, false));
    }

    private static void swim(Player p) {
        buff(p, MOVEMENT_SPEED, p.isInWater() ? 2 : 1);
        if (p.isInWater()) buff(p, WATER_BREATHING, 1);
    }

    private void tick(Player p, ArmorItem.Type slot) {
        boolean surface = p.level().dimensionType().natural();
        switch (this) {
            case ABYSSALNITE, CORALIUM -> {
                if (slot == HELMET) buff(p, WATER_BREATHING, 0);
                if (slot == BOOTS) buff(p, MOVEMENT_SPEED, 0);
                if (this == CORALIUM && slot == CHESTPLATE) buff(p, DAMAGE_RESISTANCE, 0);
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
                        case CHESTPLATE -> buff(p, DAMAGE_RESISTANCE, 0);
                        case LEGGINGS -> buff(p, JUMP, 1);
                        case BOOTS -> buff(p, MOVEMENT_SPEED, 1);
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
                    buff(p, DAMAGE_RESISTANCE, 0);
                    buff(p, DAMAGE_BOOST, 0);
                } else if (slot == LEGGINGS) buff(p, FIRE_RESISTANCE, 1);
                else buff(p, MOVEMENT_SPEED, 1);
            }
            case DREADIUM -> {
                if (slot == CHESTPLATE) buff(p, DAMAGE_RESISTANCE, 0);
                if (slot == BOOTS) buff(p, MOVEMENT_SPEED, 0);
            }
            case ETHAXIUM -> {
                switch (slot) {
                    case HELMET -> {
                        if (surface && !p.level().isDay()) buff(p, NIGHT_VISION, 0);
                        p.removeEffect(HUNGER);
                        p.removeEffect(POISON);
                    }
                    case CHESTPLATE -> {
                        if (p.isOnFire() || p.level().dimensionType().ultraWarm()) buff(p, FIRE_RESISTANCE, 2);
                        p.removeEffect(Afflictions.ANTI);
                        if (p.getRandom().nextInt(200) == 0) p.addEffect(new MobEffectInstance(DAMAGE_BOOST, 60, 0, false, false));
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
        var item = entity.getItemBySlot(slot).getItem();
        if (!(item instanceof ArmorItem armor) || armor.getEquipmentSlot() != slot) return null;
        var mat = armor.getMaterial();
        for (var entry : HOLDERS.entrySet()) {
            if (mat.is(entry.getValue().getKey())) return entry.getKey();
        }
        return null;
    }

    private boolean full(LivingEntity entity) {
        return wearing(entity, EquipmentSlot.HEAD) == this && wearing(entity, EquipmentSlot.LEGS) == this
                && wearing(entity, EquipmentSlot.FEET) == this;
    }

    static void onHurt(LivingDamageEvent.Pre event) {
        LivingEntity wearer = event.getEntity();
        if (wearer.level().isClientSide) return;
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
                attacker.hurt(wearer instanceof Player p ? wearer.damageSources().playerAttack(p)
                        : wearer.damageSources().mobAttack(wearer), 1);
            } finally {
                REFLECTING.remove();
            }
        }
    }
}
