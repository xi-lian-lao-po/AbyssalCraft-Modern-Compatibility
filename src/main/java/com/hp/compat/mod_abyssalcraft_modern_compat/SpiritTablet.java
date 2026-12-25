package com.hp.compat.mod_abyssalcraft_modern_compat;

import java.util.*;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.core.*;
import net.minecraft.core.particles.*;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.*;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

final class SpiritTablet extends Item {
    SpiritTablet() { super(Materials.itemProps()); }

    @Override public int getMaxStackSize(ItemStack stack) {
        return StackData.has(stack, "Items") ? 1 : super.getMaxStackSize(stack);
    }
    static int mode(ItemStack stack) {
        return Math.floorMod(StackData.getInt(stack, "Mode"), 3);
    }
    private static Component label(ItemStack stack) {
        return Component.translatable("tooltip.staff.mode.1").append(": ")
                .append(Component.translatable("tooltip.configurator.mode." + mode(stack)).withStyle(ChatFormatting.GOLD));
    }
    static void action(ServerPlayer player, InteractionHand hand, ToolAction action) {
        var stack = player.getItemInHand(hand);
        switch (action) {
            case TABLET -> {
                StackData.putInt(stack, "Mode", (mode(stack) + 1) % 3);
                player.sendSystemMessage(label(stack), false);
            }
            case CLEAR -> {
                StackData.remove(stack, "Path");
                player.sendSystemMessage(Component.translatable("message.configurator.5"), false);
            }
            case FILTER -> {
                if (player.containerMenu != player.inventoryMenu) return;
                if (stack.getCount() > 1) {
                    int free = player.getInventory().getFreeSlot();
                    if (free < 0) return;
                    player.getInventory().setItem(free, stack.split(stack.getCount() - 1));
                }
                player.openMenu(new SimpleMenuProvider((id, inv, target) -> new SpiritMenu(id, inv, hand),
                        stack.getHoverName()), buf -> buf.writeEnum(hand));
            }
            default -> {}
        }
    }

    static void particles(Level level, long[] points, int density, Vec3 viewer) {
        for (int i = 1; i < points.length; i++) {
            var from = Vec3.atCenterOf(BlockPos.of(points[i - 1]));
            var to = Vec3.atCenterOf(BlockPos.of(points[i]));
            var unit = to.subtract(from).normalize();
            double length = from.distanceTo(to);
            double projection = viewer.subtract(from).dot(unit);
            int first = Math.max(0, (int)Math.floor((projection - 34) * density));
            double last = Math.min(length, projection + 34) * density;
            for (int step = first; step < last; step++) {
                var p = from.add(unit.scale((double)step / density));
                if (p.distanceToSqr(viewer) > 1156) continue;
                double speed = density == 15 ? .1 : 0;
                level.addParticle(DustParticleOptions.REDSTONE, p.x, p.y, p.z, unit.x * speed, speed * 1.5, unit.z * speed);
            }
        }
    }

    @Override public void inventoryTick(ItemStack stack, ServerLevel level, Entity holder, @Nullable EquipmentSlot slot) {
        if (slot != EquipmentSlot.MAINHAND || !(holder instanceof ServerPlayer player) || mode(stack) != 0) return;
        if (level.getGameTime() % 5 != 0) return;
        var path = StackData.read(stack).getLongArray("Path").orElse(new long[0]);
        if (path.length == 0) return;
        var end = BlockPos.of(path[path.length - 1]);
        level.sendParticles(player, ParticleTypes.HAPPY_VILLAGER, false, false, end.getX() + .5, end.getY() + 1.5, end.getZ() + .5, 1, 0, 0, 0, 0);
        Vec3 viewer = player.position();
        for (int i = 1; i < path.length; i++) {
            var from = Vec3.atCenterOf(BlockPos.of(path[i - 1]));
            var to = Vec3.atCenterOf(BlockPos.of(path[i]));
            var unit = to.subtract(from).normalize();
            double length = from.distanceTo(to);
            double projection = viewer.subtract(from).dot(unit);
            int first = Math.max(0, (int)Math.floor((projection - 34) * 4));
            double last = Math.min(length, projection + 34) * 4;
            for (int step = first; step < last; step++) {
                var p = from.add(unit.scale(step / 4.0));
                if (p.distanceToSqr(viewer) > 1156) continue;
                level.sendParticles(player, DustParticleOptions.REDSTONE, false, false, p.x, p.y, p.z, 1, 0, 0, 0, 0);
            }
        }
    }

    private static InteractionResult reply(ServerPlayer player, String key) {
        player.sendSystemMessage(Component.translatable("message.configurator." + key), false);
        return key.startsWith("error") ? InteractionResult.FAIL : InteractionResult.CONSUME;
    }
    @Override public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        if (level.isClientSide()) return InteractionResult.SUCCESS;
        if (!(context.getPlayer() instanceof ServerPlayer player)) return InteractionResult.PASS;
        var pos = context.getClickedPos();
        var side = context.getClickedFace();
        var stack = context.getItemInHand();
        var tag = StackData.read(stack);
        var tile = level.getBlockEntity(pos);
        int mode = mode(stack);
        if (tile instanceof SpiritAltar.Controller altar) {
            altar.interact(player, mode);
            return InteractionResult.CONSUME;
        }
        long[] path = tag.getLongArray("Path").orElse(new long[0]);
        if (mode == 0) {
            boolean inventory = SpiritRoute.items(tile, Direction.DOWN) != null;
            var next = Arrays.copyOf(path, path.length + 1);
            next[path.length] = (inventory ? pos : pos.above()).asLong();
            StackData.update(stack, data -> {
                if (inventory) data.putInt("EntryFacing", side.get3DDataValue());
                data.putLongArray("Path", next);
            });
            return reply(player, inventory ? "1" : "2");
        }
        if (!player.mayUseItemAt(pos.relative(side), side, stack) || !level.mayInteract(player, pos)) return reply(player, "error.4");
        if (!SpiritRoute.allowed(tile)) return reply(player, "error.3");
        if (mode == 2) {
            SpiritRoute.control(tile, true, false);
            return reply(player, "4");
        }
        if (path.length == 0) return reply(player, "error.1");
        var end = BlockPos.of(path[path.length - 1]);
        if (SpiritRoute.at(level, end, Direction.from3DDataValue(tag.getIntOr("EntryFacing", 0))) == null)
            return reply(player, "error.2");
        SpiritRoute.add(tile, side, tag);
        return reply(player, "3");
    }
    @SuppressWarnings("deprecation")
    @Override public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> lines, TooltipFlag flag) {
        lines.accept(label(stack));
        lines.accept(binding("tooltip.staff.mode.2", "mode"));
        lines.accept(binding("tooltip.configurator.1", "filter"));
        lines.accept(binding("tooltip.configurator.2", "path"));
    }
    private static Component binding(String key, String action) {
        return Component.translatable(key, Component.keybind("key.configurator_" + action + ".desc").withStyle(ChatFormatting.GOLD));
    }
}
