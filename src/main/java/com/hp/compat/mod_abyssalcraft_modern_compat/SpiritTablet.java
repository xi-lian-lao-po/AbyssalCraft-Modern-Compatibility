package com.hp.compat.mod_abyssalcraft_modern_compat;

import java.util.*;
import net.minecraft.ChatFormatting;
import net.minecraft.core.*;
import net.minecraft.core.particles.*;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.*;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.*;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkHooks;

final class SpiritTablet extends Item {
    SpiritTablet() { super(new Properties()); }

    @Override public int getMaxStackSize(ItemStack stack) {
        return stack.hasTag() && stack.getTag().contains("Items") ? 1 : super.getMaxStackSize(stack);
    }
    static int mode(ItemStack stack) {
        return stack.hasTag() ? Math.floorMod(stack.getTag().getInt("Mode"), 3) : 0;
    }
    private static Component label(ItemStack stack) {
        return Component.translatable("tooltip.staff.mode.1").append(": ")
                .append(Component.translatable("tooltip.configurator.mode." + mode(stack)).withStyle(ChatFormatting.GOLD));
    }
    static void action(ServerPlayer player, InteractionHand hand, ToolAction action) {
        var stack = player.getItemInHand(hand);
        switch (action) {
            case TABLET -> {
                stack.getOrCreateTag().putInt("Mode", (mode(stack) + 1) % 3);
                player.displayClientMessage(label(stack), false);
            }
            case CLEAR -> {
                stack.removeTagKey("Path");
                player.displayClientMessage(Component.translatable("message.configurator.5"), false);
            }
            case FILTER -> {
                if (player.containerMenu != player.inventoryMenu) return;
                if (stack.getCount() > 1) {
                    int free = player.getInventory().getFreeSlot();
                    if (free < 0) return;
                    player.getInventory().setItem(free, stack.split(stack.getCount() - 1));
                }
                NetworkHooks.openScreen(player, new SimpleMenuProvider((id, inv, target) -> new SpiritMenu(id, inv, hand),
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
    @Override public void inventoryTick(ItemStack stack, Level level, Entity holder, int slot, boolean selected) {
        if (!selected || !level.isClientSide || mode(stack) != 0 || !stack.hasTag()) return;
        var path = stack.getTag().getLongArray("Path");
        if (path.length == 0) return;
        var end = BlockPos.of(path[path.length - 1]);
        level.addParticle(ParticleTypes.HAPPY_VILLAGER, end.getX() + .5, end.getY() + 1.5, end.getZ() + .5, 0, 0, 0);
        particles(level, path, 4, holder.position());
    }

    private static InteractionResult reply(ServerPlayer player, String key) {
        player.displayClientMessage(Component.translatable("message.configurator." + key), false);
        return key.startsWith("error") ? InteractionResult.FAIL : InteractionResult.CONSUME;
    }
    @Override public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        if (level.isClientSide) return InteractionResult.SUCCESS;
        if (!(context.getPlayer() instanceof ServerPlayer player)) return InteractionResult.PASS;
        var pos = context.getClickedPos();
        var side = context.getClickedFace();
        var stack = context.getItemInHand();
        var tag = stack.getOrCreateTag();
        var tile = level.getBlockEntity(pos);
        int mode = mode(stack);
        if (tile instanceof SpiritAltar.Controller altar) {
            altar.interact(player, mode);
            return InteractionResult.CONSUME;
        }
        long[] path = tag.getLongArray("Path");
        if (mode == 0) {
            boolean inventory = SpiritRoute.items(tile, Direction.DOWN) != null;
            if (inventory) tag.putInt("EntryFacing", side.get3DDataValue());
            var next = Arrays.copyOf(path, path.length + 1);
            next[path.length] = (inventory ? pos : pos.above()).asLong();
            tag.putLongArray("Path", next);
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
        if (SpiritRoute.at(level, end, Direction.from3DDataValue(tag.getInt("EntryFacing"))) == null)
            return reply(player, "error.2");
        SpiritRoute.add(tile, side, tag);
        return reply(player, "3");
    }
    @Override public void appendHoverText(ItemStack stack, Level level, List<Component> lines, TooltipFlag flag) {
        lines.add(label(stack));
        lines.add(binding("tooltip.staff.mode.2", "mode"));
        lines.add(binding("tooltip.configurator.1", "filter"));
        lines.add(binding("tooltip.configurator.2", "path"));
    }
    private static Component binding(String key, String action) {
        return Component.translatable(key, Component.keybind("key.configurator_" + action + ".desc").withStyle(ChatFormatting.GOLD));
    }
}
