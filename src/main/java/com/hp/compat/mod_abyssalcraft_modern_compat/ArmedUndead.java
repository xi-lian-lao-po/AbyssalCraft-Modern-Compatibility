package com.hp.compat.mod_abyssalcraft_modern_compat;

import java.time.LocalDate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.EnchantmentTags;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.attribute.EnvironmentAttributes;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.item.*;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.Blocks;

abstract class ArmedUndead extends Monster {
    protected ArmedUndead(EntityType<? extends Monster> type, Level level) { super(type, level); }

    @Override public boolean wantsToPickUp(ServerLevel level, ItemStack stack) {
        return super.wantsToPickUp(level, stack) && !AbyssalMobs.blacklist.get().contains(BuiltInRegistries.ITEM.getKey(stack.getItem()).toString());
    }

    protected boolean wasteland() { return level().dimension().identifier().toString().equals(GatewayRoute.WORLDS.get(1)); }

    private boolean burningInSun() {
        if (!level().isClientSide() && level().environmentAttributes().getValue(EnvironmentAttributes.MONSTERS_BURN, position())) {
            float brightness = getLightLevelDependentMagicValue();
            var pos = BlockPos.containing(getX(), getEyeY(), getZ());
            boolean wet = isInWaterOrRain() || isInPowderSnow || wasInPowderSnow;
            return brightness > 0.5F && random.nextFloat() * 30.0F < (brightness - 0.4F) * 2.0F && !wet && level().canSeeSky(pos);
        }
        return false;
    }

    protected void sunlight(int seconds) {
        if (!level().isClientSide() && !isBaby() && !wasteland() && burningInSun()) {
            ItemStack head = getItemBySlot(EquipmentSlot.HEAD);
            if (head.isEmpty()) igniteForSeconds(seconds);
            else if (head.isDamageableItem() && random.nextBoolean()) {
                head.setDamageValue(head.getDamageValue() + 1);
                if (head.getDamageValue() >= head.getMaxDamage()) {
                    onEquippedItemBroken(head.getItem(), EquipmentSlot.HEAD);
                    setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
                }
            }
        }
    }

    private void equip(EquipmentSlot slot, Item item) {
        if (item != null && (slot == EquipmentSlot.MAINHAND || getItemBySlot(slot).isEmpty())) {
            var registries = level().registryAccess();
            var pool = registries.lookupOrThrow(Registries.ENCHANTMENT).get(EnchantmentTags.IN_ENCHANTING_TABLE);
            setItemSlot(slot, EnchantmentHelper.enchantItem(random, new ItemStack(item), 5 + random.nextInt(18) / 10, registries, pool));
        }
    }

    protected void outfit(ServerLevelAccessor world, DifficultyInstance difficulty, AttributeModifier holiday) {
        boolean hardcore = AbyssalMobs.hardcore.get();
        setCanPickUpLoot(hardcore || random.nextFloat() < 0.55F * difficulty.getSpecialMultiplier());
        if (hardcore) {
            suitUp(false);
        } else {
            populateDefaultEquipmentSlots(random, difficulty);
            populateDefaultEquipmentEnchantments(world, random, difficulty);
        }
        applyHoliday(holiday);
    }

    protected void suitUp(boolean bow) {
        int tier = random.nextInt(4);
        for (int i = 0; i < 3; i++) if (random.nextFloat() < 0.095F) tier++;
        tier = Math.max(2, Math.min(4, tier));
        for (var slot : EquipmentSlot.values()) if (slot.getType() == EquipmentSlot.Type.HUMANOID_ARMOR)
            equip(slot, Mob.getEquipmentForSlot(slot, tier));
        equip(EquipmentSlot.MAINHAND, bow ? Items.BOW : tier == 2 ? Items.STONE_SWORD : tier == 3 ? Items.IRON_SWORD : Items.DIAMOND_SWORD);
    }

    protected void applyHoliday(AttributeModifier holiday) {
        var today = LocalDate.now();
        if (today.getMonthValue() == 10 && today.getDayOfMonth() == 31) {
            if (getItemBySlot(EquipmentSlot.HEAD).isEmpty() && random.nextFloat() < 0.25F) {
                setItemSlot(EquipmentSlot.HEAD, new ItemStack(random.nextFloat() < 0.1F ? Blocks.JACK_O_LANTERN : Blocks.CARVED_PUMPKIN));
                setDropChance(EquipmentSlot.HEAD, 0);
            }
            var attack = getAttribute(Attributes.ATTACK_DAMAGE);
            if (holiday != null && !attack.hasModifier(holiday.id())) attack.addPermanentModifier(holiday);
        }
    }
}
