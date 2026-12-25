package com.hp.compat.mod_abyssalcraft_modern_compat;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.*;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.common.Tags;

final class DimensionalCage extends Item implements PotentialItem {
    static ModConfigSpec.ConfigValue<List<? extends String>> blacklist;
    DimensionalCage() { super(new Properties().stacksTo(1)); }
    @Override public int capacity(ItemStack stack) { return 1000; }
    @Override public boolean canDischarge(ItemStack stack) { return false; }

    ItemStack full() {
        ItemStack stack = new ItemStack(this);
        store(stack, capacity(stack));
        return stack;
    }

    static boolean occupied(ItemStack stack) {
        return StackData.has(stack, "Entity");
    }

    private boolean capture(Player player, ItemStack stack, LivingEntity target) {
        if (occupied(stack) || !player.isAlive() || player.isSpectator() || !(target instanceof Mob mob)
                || !mob.isAlive() || mob.isPassenger() || mob.isVehicle() || mob.getType().is(Tags.EntityTypes.BOSSES)
                || blacklist.get().contains(BuiltInRegistries.ENTITY_TYPE.getKey(mob.getType()).toString())) return false;
        float cost = mob.getBbHeight() * mob.getBbWidth() * mob.getBbWidth() * 100;
        float stored = energy(stack);
        if (!Float.isFinite(cost) || cost < 0 || stored < cost) return false;
        var data = new CompoundTag();
        if (!mob.save(data)) return false;
        StackData.update(stack, tag -> {
            tag.put("Entity", data);
            tag.putString("EntityName", mob.getName().getString());
        });
        store(stack, stored - cost);
        mob.discard();
        return true;
    }

    boolean tryCapture(Player player, ItemStack stack, LivingEntity expected) {
        if (player.level().isClientSide || occupied(stack)) return false;
        var eye = player.getEyePosition();
        var end = player.pick(3, 1, false).getLocation();
        var bounds = player.getBoundingBox().expandTowards(end.subtract(eye)).inflate(1);
        var trace = ProjectileUtil.getEntityHitResult(player, eye, end, bounds,
                e -> !e.isSpectator() && e.isPickable(), eye.distanceToSqr(end));
        return trace != null && trace.getEntity() instanceof LivingEntity mob
                && (expected == null || expected == mob) && capture(player, stack, mob);
    }

    @Override public InteractionResult interactLivingEntity(ItemStack stack, Player player, LivingEntity entity, InteractionHand hand) {
        return tryCapture(player, stack, entity) ? InteractionResult.CONSUME : InteractionResult.PASS;
    }

    @Override public InteractionResultHolder<ItemStack> use(Level world, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!(world instanceof ServerLevel level)) return InteractionResultHolder.pass(stack);
        if (!occupied(stack)) return tryCapture(player, stack, null) ? InteractionResultHolder.consume(stack) : InteractionResultHolder.pass(stack);
        var hit = getPlayerPOVHitResult(world, player, ClipContext.Fluid.SOURCE_ONLY);
        var pos = hit.getBlockPos();
        if (hit.getType() != HitResult.Type.BLOCK || !world.mayInteract(player, pos)
                || !player.mayUseItemAt(pos, hit.getDirection(), stack)) return InteractionResultHolder.pass(stack);
        var entity = EntityType.create(StackData.getCompound(stack, "Entity").copy(), level).orElse(null);
        if (!(entity instanceof Mob mob)) return InteractionResultHolder.fail(stack);
        float yaw = Mth.wrapDegrees(world.random.nextFloat() * 360);
        mob.moveTo(pos.getX() + 0.5, pos.getY() + 1.5, pos.getZ() + 0.5, yaw, 0);
        mob.setYHeadRot(yaw);
        mob.setYBodyRot(yaw);
        if (!level.addFreshEntity(mob)) return InteractionResultHolder.fail(stack);
        StackData.update(stack, tag -> {
            tag.remove("Entity");
            tag.remove("EntityName");
        });
        mob.playAmbientSound();
        return InteractionResultHolder.consume(stack);
    }

    @Override public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.literal((int) energy(stack) + " / " + capacity(stack) + " PE"));
        if (occupied(stack)) lines.add(Component.translatable("tooltip.abyssalcraft.caged", StackData.getString(stack, "EntityName")));
        lines.add(Component.translatable("tooltip.abyssalcraft.capture", Component.keybind("key.use_cage.desc").withStyle(ChatFormatting.GOLD)));
    }
}
