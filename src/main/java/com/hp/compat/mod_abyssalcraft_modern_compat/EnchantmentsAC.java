package com.hp.compat.mod_abyssalcraft_modern_compat;

import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.*;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.*;

final class EnchantmentsAC {
    static final MobType SHADOW = new MobType();
    private static final DeferredRegister<Enchantment> ALL = DeferredRegister.create(ForgeRegistries.ENCHANTMENTS, Catalog.NS);
    private static final EnchantmentCategory STAFF = EnchantmentCategory.create("ABYSSALCRAFT_STAFF_OF_RENDING",
            item -> item instanceof RendingStaff);
    static final RegistryObject<Enchantment> CORAL = ALL.register("coralium", () -> new Infusion(false));
    static final RegistryObject<Enchantment> DREAD = ALL.register("dread", () -> new Infusion(true));
    static final RegistryObject<Enchantment> SAPPING = ALL.register("sapping", () -> new StaffMagic(false));
    static final RegistryObject<Enchantment> MULTI = ALL.register("multi_rend", () -> new StaffMagic(true));
    static final RegistryObject<Enchantment> LIGHT = ALL.register("light_pierce", LightPierce::new);

    static boolean infusion(Enchantment enchantment) { return enchantment instanceof Infusion; }

    static void register(IEventBus bus) {

        ALL.register("iron_wall", IronWall::new);
        ALL.register(bus);
    }

    private static final class StaffMagic extends Enchantment {
        private final boolean multi;
        StaffMagic(boolean multi) {
            super(multi ? Rarity.RARE : Rarity.UNCOMMON, STAFF, new EquipmentSlot[]{EquipmentSlot.MAINHAND});
            this.multi = multi;
        }
        @Override public int getMaxLevel() { return multi ? 1 : 3; }
        @Override public int getMinCost(int level) { return multi ? 20 : 12 + 8 * (level - 1); }
        @Override public int getMaxCost(int level) { return getMinCost(level) + 20; }
    }

    private static final class Infusion extends Enchantment {
        private final boolean dread;
        Infusion(boolean dread) {
            super(Rarity.RARE, EnchantmentCategory.WEAPON, new EquipmentSlot[]{EquipmentSlot.MAINHAND});
            this.dread = dread;
        }
        @Override public boolean canApplyAtEnchantingTable(ItemStack stack) { return false; }
        @Override public boolean isAllowedOnBooks() { return false; }
        @Override public boolean canEnchant(ItemStack stack) { return super.canApplyAtEnchantingTable(stack); }
        @Override public boolean checkCompatibility(Enchantment other) { return !(other instanceof Infusion); }
        @Override public int getMinCost(int level) { return Short.MAX_VALUE; }
        @Override public int getMaxCost(int level) { return getMinCost(level) + 30; }
        @Override public void doPostAttack(LivingEntity user, Entity target, int level) {
            if (user.level().isClientSide || !ModuleOption.enabled("plagueEnchantments") || !(target instanceof LivingEntity victim)) return;
            if (user instanceof Player attacker && target instanceof Player player && !attacker.canHarmPlayer(player)) return;
            Afflictions effect = dread ? Afflictions.DREAD.get() : Afflictions.CORAL.get();
            if (!effect.immune(victim)) victim.addEffect(new MobEffectInstance(effect, 100));
        }
    }

    private static final class IronWall extends Enchantment {
        IronWall() { super(Rarity.UNCOMMON, EnchantmentCategory.ARMOR_CHEST, new EquipmentSlot[]{EquipmentSlot.CHEST}); }
        @Override public int getMinCost(int level) { return 14; }
        @Override public int getMaxCost(int level) { return super.getMinCost(level) + 30; }
        @Override public void doPostHurt(LivingEntity user, Entity attacker, int level) {
            user.setDeltaMovement(0, 0, 0);
        }
    }

    private static final class LightPierce extends DamageEnchantment {
        LightPierce() { super(Rarity.COMMON, 0, EquipmentSlot.MAINHAND); }
        @Override public int getMinCost(int level) { return 5 + 8 * (level - 1); }
        @Override public int getMaxCost(int level) { return getMinCost(level) + 20; }
        @Override public int getMaxLevel() { return 5; }
        @Override public float getDamageBonus(int level, MobType type) { return type == SHADOW ? level * 2.5F : 0; }
    }
}
