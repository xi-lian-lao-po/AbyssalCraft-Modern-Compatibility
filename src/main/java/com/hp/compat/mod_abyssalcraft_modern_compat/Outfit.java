package com.hp.compat.mod_abyssalcraft_modern_compat;

import java.util.*;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.*;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.Level;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import static net.minecraft.world.effect.MobEffects.*;
import static net.minecraft.world.item.ArmorItem.Type.*;

enum Outfit implements ArmorMaterial {
    ABYSSALNITE(35, 13, 1.0F, "abyingot", ChatFormatting.DARK_AQUA, 3, 6, 8, 3),
    DREAD(36, 15, 1.0F, "dreadshard", ChatFormatting.DARK_RED, 3, 6, 8, 3),
    CORALIUM(37, 14, 1.0F, "cingot", ChatFormatting.AQUA, 3, 6, 8, 3),
    CORALIUMP(55, 14, 3.0F, "platec", ChatFormatting.GREEN, 4, 7, 9, 4),
    DEPTHS(33, 25, 1.5F, "ccluster9", ChatFormatting.DARK_RED, 3, 6, 8, 3),
    DREADIUM(40, 15, 1.0F, "dreadiumingot", ChatFormatting.DARK_RED, 3, 6, 8, 3),
    DREADIUMS(45, 20, 1.5F, "dreadplate", ChatFormatting.DARK_RED, 3, 6, 8, 3),
    ETHAXIUM(50, 25, 2.0F, "ethaxiumingot", ChatFormatting.AQUA, 3, 6, 8, 3);

    private final int durability, enchantment;
    private final int[] defense;
    private final float toughness;
    private final String repair, texture;
    private final ChatFormatting color;
    private static final ThreadLocal<Boolean> REFLECTING = new ThreadLocal<>();

    Outfit(int durability, int enchantment, float toughness, String repair, ChatFormatting color, int... defense) {
        this.durability = durability;
        this.enchantment = enchantment;
        this.toughness = toughness;
        this.repair = repair;
        this.color = color;
        this.defense = defense;
        this.texture = name().toLowerCase(Locale.ROOT);
    }

    @Override public int getDurabilityForType(ArmorItem.Type slot) {
        return durability * switch (slot) {
            case HELMET -> 11;
            case CHESTPLATE -> 16;
            case LEGGINGS -> 15;
            case BOOTS -> 13;
        };
    }
    @Override public int getDefenseForType(ArmorItem.Type slot) { return defense[slot.getSlot().getIndex()]; }
    @Override public int getEnchantmentValue() { return enchantment; }
    @Override public SoundEvent getEquipSound() { return SoundEvents.ARMOR_EQUIP_IRON; }
    @Override public Ingredient getRepairIngredient() { return Ingredient.of(Materials.items.get(repair).get()); }
    @Override public String getName() { return Catalog.PREFIX + texture; }
    @Override public float getToughness() { return toughness; }
    @Override public float getKnockbackResistance() { return 0; }

    Item create(ArmorItem.Type piece) {
        return new ArmorItem(this, piece, new Item.Properties()) {
            @Override public void initializeClient(java.util.function.Consumer<net.minecraftforge.client.extensions.common.IClientItemExtensions> consumer) {
                if (Outfit.this == DREADIUMS) consumer.accept(SamuraiArmor.INSTANCE);
            }

            @Override public Component getName(ItemStack stack) {
                return super.getName(stack).copy().withStyle(color);
            }
            @Override public String getArmorTexture(ItemStack stack, Entity entity, EquipmentSlot slot, String layer) {
                return Catalog.PREFIX + "textures/armor/" + texture + (slot == EquipmentSlot.LEGS ? "_2.png" : "_1.png");
            }
            @Override public void inventoryTick(ItemStack stack, Level level, Entity owner, int slot, boolean selected) {
                super.inventoryTick(stack, level, owner, slot, selected);
                if (!level.isClientSide && owner instanceof Player player && player.getItemBySlot(piece.getSlot()) == stack
                        && ModuleOption.enabled("armorPotionEffects")) tick(player, piece);
            }
        };
    }

    private static void buff(Player player, MobEffect effect, int amplifier) {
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
                    p.removeEffect(Afflictions.CORAL.get());
                }
                if (this == DEPTHS) {
                    switch (slot) {
                        case HELMET -> buff(p, WATER_BREATHING, 0);
                        case CHESTPLATE -> buff(p, DAMAGE_RESISTANCE, 0);
                        case LEGGINGS -> buff(p, JUMP, 1);
                        case BOOTS -> buff(p, MOVEMENT_SPEED, 1);
                    }
                } else if (slot == BOOTS) swim(p);
            }
            case DREAD, DREADIUMS -> {
                if (slot == HELMET) {
                    if (surface) buff(p, NIGHT_VISION, 0);
                    p.removeEffect(Afflictions.DREAD.get());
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
                        p.removeEffect(Afflictions.ANTI.get());
                        if (p.getRandom().nextInt(200) == 0) p.addEffect(new MobEffectInstance(DAMAGE_BOOST, 60, 0, false, false));
                    }
                    case LEGGINGS -> {
                        if (p.getRandom().nextInt(200) == 0) p.addEffect(new MobEffectInstance(REGENERATION, 60, 0, false, false));
                    }
                    case BOOTS -> swim(p);
                }
            }
        }
    }

    static Outfit wearing(LivingEntity entity, EquipmentSlot slot) {
        var item = entity.getItemBySlot(slot).getItem();
        return item instanceof ArmorItem armor && armor.getEquipmentSlot() == slot && armor.getMaterial() instanceof Outfit set ? set : null;
    }

    private boolean full(LivingEntity entity) {
        return wearing(entity, EquipmentSlot.HEAD) == this && wearing(entity, EquipmentSlot.LEGS) == this
                && wearing(entity, EquipmentSlot.FEET) == this;
    }

    static void onHurt(LivingHurtEvent event) {
        LivingEntity wearer = event.getEntity();
        if (wearer.level().isClientSide) return;
        Outfit chest = wearing(wearer, EquipmentSlot.CHEST);
        if (chest == null) return;
        if (chest == DREADIUMS && event.getSource().is(Afflictions.DREAD_DAMAGE) && chest.full(wearer))
            event.setAmount(event.getAmount() * 0.5F);
        if (chest == ETHAXIUM && event.getSource().is(Afflictions.ACID) && chest.full(wearer)) event.setAmount(0);
        Entity attacker = event.getSource().getEntity();
        if (attacker == null || attacker == wearer) return;
        if (chest == DREAD && wearer.getRandom().nextBoolean()) attacker.setSecondsOnFire(5);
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
