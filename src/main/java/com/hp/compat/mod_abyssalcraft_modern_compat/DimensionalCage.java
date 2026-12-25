package com.hp.compat.mod_abyssalcraft_modern_compat;

import java.util.List;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.phys.HitResult;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.common.Tags;

final class DimensionalCage extends Item implements PotentialItem {
    static ModConfigSpec.ConfigValue<List<? extends String>> blacklist;
    DimensionalCage() { super(Materials.itemProps().stacksTo(1)); }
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
                || !mob.isAlive() || mob.isPassenger() || mob.isVehicle() || mob.getType().builtInRegistryHolder().is(Tags.EntityTypes.BOSSES)
                || blacklist.get().contains(BuiltInRegistries.ENTITY_TYPE.getKey(mob.getType()).toString())) return false;
        float cost = mob.getBbHeight() * mob.getBbWidth() * mob.getBbWidth() * 100;
        float stored = energy(stack);
        if (!Float.isFinite(cost) || cost < 0 || stored < cost) return false;
        var out = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, mob.registryAccess());
        if (!mob.save(out)) return false;
        var data = out.buildResult();
        StackData.update(stack, tag -> {
            tag.put("Entity", data);
            tag.putString("EntityName", mob.getName().getString());
        });
        store(stack, stored - cost);
        mob.discard();
        return true;
    }

    boolean tryCapture(Player player, ItemStack stack, LivingEntity expected) {
        if (player.level().isClientSide() || occupied(stack)) return false;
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

    @Override public InteractionResult use(Level world, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!(world instanceof ServerLevel level)) return InteractionResult.PASS;
        if (!occupied(stack)) return tryCapture(player, stack, null) ? InteractionResult.CONSUME : InteractionResult.PASS;
        var hit = getPlayerPOVHitResult(world, player, ClipContext.Fluid.SOURCE_ONLY);
        var pos = hit.getBlockPos();
        if (hit.getType() != HitResult.Type.BLOCK || !world.mayInteract(player, pos)
                || !player.mayUseItemAt(pos, hit.getDirection(), stack)) return InteractionResult.PASS;
        var input = TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), StackData.getCompound(stack, "Entity").copy());
        var entity = EntityType.create(input, level, EntitySpawnReason.SPAWN_ITEM_USE).orElse(null);
        if (!(entity instanceof Mob mob)) return InteractionResult.FAIL;
        float yaw = Mth.wrapDegrees(world.getRandom().nextFloat() * 360);
        mob.snapTo(pos.getX() + 0.5, pos.getY() + 1.5, pos.getZ() + 0.5, yaw, 0);
        mob.setYHeadRot(yaw);
        mob.setYBodyRot(yaw);
        if (!level.addFreshEntity(mob)) return InteractionResult.FAIL;
        StackData.update(stack, tag -> {
            tag.remove("Entity");
            tag.remove("EntityName");
        });
        mob.playAmbientSound();
        return InteractionResult.CONSUME;
    }

    @SuppressWarnings("deprecation")
    @Override public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> lines, TooltipFlag flag) {
        lines.accept(Component.literal((int) energy(stack) + " / " + capacity(stack) + " PE"));
        if (occupied(stack)) lines.accept(Component.translatable("tooltip.abyssalcraft.caged", StackData.getString(stack, "EntityName")));
        lines.accept(Component.translatable("tooltip.abyssalcraft.capture", Component.keybind("key.use_cage.desc").withStyle(ChatFormatting.GOLD)));
    }
}
