package com.hp.compat.mod_abyssalcraft_modern_compat;

import java.util.*;
import java.util.function.Consumer;
import net.minecraft.core.*;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.*;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;

final class Scroll extends Item {
    static final List<String> TYPES = List.of("scroll_basic", "scroll_lesser", "scroll_moderate", "scroll_greater",
            "scroll_unique_anti", "scroll_unique_oblivion");
    final int quality;
    Scroll(String id) {
        super(Materials.itemProps());
        quality = Math.min(4, TYPES.indexOf(id));
    }
    record Spell(String id, String option, int tier, int cost, int quality, boolean charged, int color, List<String> reagents) {
        static final List<Spell> ALL = Catalog.lines("spells").stream().map(Spell::parse).toList();
        private static Spell parse(String row) {
            String[] v = row.split(" ");
            return new Spell(v[0], v[1], Integer.parseInt(v[2]), Integer.parseInt(v[3]), Integer.parseInt(v[4]),
                    v[5].equals("1"), Integer.parseInt(v[6]), List.of(v[7].split(",")));
        }
        String key() { return "ac.spell." + id; }
        boolean enabled() { return ModuleOption.enabled(option); }
        Component type() { return Component.translatable(charged ? "necronomicon.charged" : "necronomicon.instant"); }
        Component expense() { return Component.translatable("necronomicon.spellcost", cost); }
        List<String> materials() {
            return id.equals("oozeremoval") && !ModuleOption.enabled("foodstuff") ? List.of("minecraft:sponge") : reagents;
        }
        ItemStack write(ItemStack source) {
            var copy = source.copyWithCount(1);
            StackData.putString(copy, "Spell", key());
            return copy;
        }
        static Spell match(int tier, SimpleContainer grid) {
            var paper = grid.getItem(0);
            if (!(paper.getItem() instanceof Scroll scroll) || StackData.has(paper, "Spell")) return null;
            outer: for (var spell : ALL) {
                if (!spell.enabled() || spell.tier > tier || scroll.quality < spell.quality) continue;
                var needed = new ArrayList<>(spell.materials());
                for (int i = 1; i <= 5; i++) {
                    var stack = grid.getItem(i);
                    if (stack.isEmpty()) continue;
                    int index = 0;
                    while (index < needed.size() && !Rite.accepts(needed.get(index), stack)) index++;
                    if (index == needed.size()) continue outer;
                    needed.remove(index);
                }
                if (needed.isEmpty()) return spell;
            }
            return null;
        }
    }
    static Spell read(ItemStack scroll) {
        String key = StackData.getString(scroll, "Spell");
        if (key.isEmpty()) return null;
        for (var spell : Spell.ALL) if (spell.key().equals(key) && spell.enabled()) return spell;
        return null;
    }
    static int color(ItemStack stack) {
        var spell = read(stack);
        return spell == null ? 0xffffff : spell.color();
    }
    @SuppressWarnings("deprecation")
    @Override public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> lines, TooltipFlag flag) {
        var spell = read(stack);
        if (spell == null) return;
        lines.accept(Component.translatable(spell.key()).withStyle(net.minecraft.ChatFormatting.AQUA));
        lines.accept(spell.expense());
        lines.accept(spell.type().copy().withStyle(net.minecraft.ChatFormatting.GOLD));
    }
    @Override public int getUseDuration(ItemStack stack, LivingEntity entity) {
        var spell = read(stack);
        return spell != null && spell.charged() ? 50 : 0;
    }
    @Override public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity user) {
        var spell = read(stack);
        if (spell != null && spell.charged && user instanceof ServerPlayer player) cast(player, spell);
        return stack;
    }
    @Override public InteractionResult use(Level level, Player user, InteractionHand hand) {
        var stack = user.getItemInHand(hand);
        var spell = read(stack);
        if (spell == null) return InteractionResult.PASS;
        if (spell.charged) {
            user.startUsingItem(hand);
            if (level.isClientSide()) for (int i = 0; i < 3; i++)
                level.addParticle(ParticleTypes.FLAME, user.getRandomX(1), user.getY() + 1, user.getRandomZ(1), 0, 0, 0);
        } else if (user instanceof ServerPlayer player) cast(player, spell);
        return InteractionResult.CONSUME;
    }
    private static void cast(ServerPlayer player, Spell spell) {
        for (int i = -1; i < 9; i++) {
            var stack = i < 0 ? player.getOffhandItem() : player.getInventory().getItem(i);
            if (!(stack.getItem() instanceof PotentialItem source) || source.energy(stack) < spell.cost) continue;
            if (SpellEffects.apply(player, spell.id) && spell.cost > 0)
                source.store(stack, source.energy(stack) - spell.cost);
            return;
        }
    }
}
