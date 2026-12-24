package com.hp.compat.mod_abyssalcraft_modern_compat;

import java.util.*;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.*;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import net.minecraftforge.network.NetworkHooks;

final class Tome extends Item implements PotentialItem.Transporter {
    static final List<String> BOOKS = List.of("necronomicon", "necronomicon_cor", "necronomicon_dre", "necronomicon_omt", "abyssalnomicon");
    private static final int[] CAPACITY = {5000, 10000, 20000, 40000, 100000};
    final int tier;

    Tome(int tier) {
        super(new Properties().stacksTo(1));
        this.tier = tier;
    }
    @Override public int capacity(ItemStack stack) { return CAPACITY[tier]; }
    ItemStack full() {
        var stack = new ItemStack(this);
        store(stack, capacity(stack));
        return stack;
    }
    @Override public void appendHoverText(ItemStack stack, Level level, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.literal((int)energy(stack) + " / " + capacity(stack) + " PE"));
    }
    @Override public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack book = player.getItemInHand(hand);
        if (player.isShiftKeyDown()) return InteractionResultHolder.pass(book);
        if (player instanceof ServerPlayer server) {
            // 只同步本次阅读的页码权限，不发送完整玩家研究记录。
            BitSet visible = new BitSet(), unlocked = new BitSet();
            for (int i = 0; i < Pages.ALL.size(); i++) {
                Page page = Pages.ALL.get(i);
                if (!page.module.equals("-") && !ModuleOption.enabled(page.module)) continue;
                visible.set(i);
                if (tier >= page.tier && Knowledge.known(server, page.condition)) unlocked.set(i);
            }
            NetworkHooks.openScreen(server, new SimpleMenuProvider((id, inv, target) ->
                    new Reader(id, inv, hand, tier, visible, unlocked), book.getHoverName()), buf -> {
                buf.writeEnum(hand);
                buf.writeVarInt(tier);
                buf.writeBitSet(visible);
                buf.writeBitSet(unlocked);
            });
        }
        return InteractionResultHolder.sidedSuccess(book, level.isClientSide);
    }

    record Page(String group, String chapter, String text, int tier, String display, String condition, String module) {
        static Page parse(String row) {
            String[] v = row.split(" ");
            if (v.length != 7) throw new IllegalArgumentException(row);
            return new Page(v[0], v[1], v[2], Integer.parseInt(v[3]), v[4], v[5], v[6]);
        }
    }

    static final class Pages {
        static final List<Page> ALL = Catalog.lines("pages").stream().map(Page::parse).toList();
    }

    static final class Reader extends AbstractContainerMenu {
        final int tier;
        final BitSet visible, unlocked;
        private final ItemStack original;
        private final InteractionHand hand;

        Reader(int id, Inventory inv, FriendlyByteBuf buf) {
            this(id, inv, buf.readEnum(InteractionHand.class), buf.readVarInt(), buf.readBitSet(), buf.readBitSet());
        }
        private Reader(int id, Inventory inv, InteractionHand hand, int tier, BitSet visible, BitSet unlocked) {
            super(Storage.TOME.get(), id);
            this.hand = hand;
            this.tier = tier;
            this.visible = visible;
            this.unlocked = unlocked;
            original = inv.player.getItemInHand(hand);
        }
        @Override public boolean stillValid(Player player) {
            return player.isAlive() && (player.level().isClientSide || player.getItemInHand(hand) == original);
        }
        @Override public ItemStack quickMoveStack(Player player, int slot) { return ItemStack.EMPTY; }
        @Override public void clicked(int slot, int button, ClickType type, Player player) {}
    }
}
