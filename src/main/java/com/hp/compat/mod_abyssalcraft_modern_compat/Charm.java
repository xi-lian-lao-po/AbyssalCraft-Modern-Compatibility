package com.hp.compat.mod_abyssalcraft_modern_compat;

import java.util.*;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.*;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.*;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

final class Charm extends Item {
    enum Boost { EMPTY, RANGE, DURATION, POWER }
    interface Target {
        Boost boost();
        int rangeBonus();
        void changeBoost(Boost boost, String deity);
    }

    private final Boost boost;
    private final String deity;
    Charm(String name) {
        super(new Properties());
        String[] parts = name.split("charm_");
        boost = Boost.valueOf(parts[1].toUpperCase(Locale.ROOT));
        deity = nameOf(parts[0]);
    }
    static String nameOf(String id) {
        return switch (id) {
            case "ritual" -> "";
            case "jzahar" -> "J'zahar";
            case "yogsothoth" -> "Yog-Sothoth";
            case "shubniggurath" -> "Shub-Niggurath";
            default -> Character.toUpperCase(id.charAt(0)) + id.substring(1);
        };
    }
    @Override public void appendHoverText(ItemStack stack, Level level, List<Component> lines, TooltipFlag flag) {
        var effect = boost == Boost.EMPTY ? "ac.text.none" : "ac.amplifier." + boost.name().toLowerCase(Locale.ROOT);
        lines.add(Component.translatable("ac.text.amplifier").append(": ").append(Component.translatable(effect)));
        lines.add(Component.translatable("ac.text.deity").append(": ").append(
                deity.isEmpty() ? Component.translatable("ac.text.none") : Component.literal(deity)));
    }
    @Override public InteractionResult useOn(UseOnContext context) {
        var level = context.getLevel();
        var pos = context.getClickedPos();
        if (!(level.getBlockEntity(pos) instanceof Target target)) return InteractionResult.PASS;
        if (!level.isClientSide && (target.boost() == Boost.EMPTY) != (boost == Boost.EMPTY)) {
            target.changeBoost(boost, deity);
            if (boost != Boost.EMPTY) context.getItemInHand().shrink(1);
            level.playSound(null, pos, SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, 0.5F,
                    1 + level.random.nextFloat() - level.random.nextFloat() * 0.2F);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
