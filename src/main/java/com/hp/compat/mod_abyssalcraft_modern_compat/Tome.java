package com.hp.compat.mod_abyssalcraft_modern_compat;

import java.util.*;
import java.util.function.Consumer;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.*;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;

final class Tome extends Item implements PotentialItem.Transporter {
    static final List<String> BOOKS = List.of("necronomicon", "necronomicon_cor", "necronomicon_dre", "necronomicon_omt", "abyssalnomicon");
    private static final int[] CAPACITY = {5000, 10000, 20000, 40000, 100000};
    final int tier;

    Tome(int tier) {
        super(Materials.itemProps().stacksTo(1));
        this.tier = tier;
    }
    @Override public int capacity(ItemStack stack) { return CAPACITY[tier]; }
    ItemStack full() {
        var stack = new ItemStack(this);
        store(stack, capacity(stack));
        return stack;
    }
    @SuppressWarnings("deprecation")
    @Override public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> lines, TooltipFlag flag) {
        lines.accept(Component.literal((int)energy(stack) + " / " + capacity(stack) + " PE"));
    }
    @Override public InteractionResult useOn(net.minecraft.world.item.context.UseOnContext context) {
        Player user = context.getPlayer();
        if (user == null || !user.isShiftKeyDown()) return InteractionResult.PASS;
        Level level = context.getLevel();
        var pos = context.getClickedPos();
        if (level.getBlockEntity(pos) instanceof RitualNode node && node.center) {
            if (user instanceof ServerPlayer server && context.getHand() == InteractionHand.MAIN_HAND)
                node.begin(server, tier);
            return InteractionResult.SUCCESS;
        }
        if (!RitualBlock.form(level, pos, tier, user) && !PowerSite.form(level, pos)) return InteractionResult.PASS;
        if (!level.isClientSide()) level.playSound(null, pos, AbyssalMobs.SCREAM.get(), user.getSoundSource(), 3, 1);
        return InteractionResult.SUCCESS;
    }
    @Override public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack book = player.getItemInHand(hand);
        if (player.isShiftKeyDown()) return InteractionResult.PASS;
        if (player instanceof ServerPlayer server) {
            if (SurfaceOres.SYNC_BOOK.get()) Knowledge.sync(server);
            // 页码权限始终由服务端按当前研究计算。
            BitSet visible = new BitSet(), unlocked = new BitSet();
            for (int i = 0; i < Pages.ALL.size(); i++) {
                Page page = Pages.ALL.get(i);
                if (!page.module.equals("-") && !ModuleOption.enabled(page.module)) continue;
                visible.set(i);
                if (tier >= page.tier && Knowledge.known(server, page.condition)) unlocked.set(i);
            }
            server.openMenu(new SimpleMenuProvider((id, inv, target) ->
                    new Reader(id, inv, hand, tier, visible, unlocked), book.getHoverName()), buf -> {
                buf.writeEnum(hand);
                buf.writeVarInt(tier);
                buf.writeBitSet(visible);
                buf.writeBitSet(unlocked);
            });
        }
        return InteractionResult.SUCCESS;
    }

    record Page(String group, String chapter, String text, int tier, String display, String condition, String module) {
        static Page parse(String row) {
            String[] v = row.split(" ");
            if (v.length != 7) throw new IllegalArgumentException(row);
            return new Page(v[0], v[1], v[2], Integer.parseInt(v[3]), v[4], v[5], v[6]);
        }
    }

    static final class Pages {
        static final List<Page> ALL = collect();

        private static List<Page> collect() {
            var pages = new ArrayList<>(Catalog.lines("pages").stream().map(Page::parse).toList());
            var machines = List.of("transmutator", "crystallizer", "materializer");
            for (int i = 0; i < machines.size(); i++) {
                String name = machines.get(i);
                pages.add(new Page("necronomicon.information.machines", "container.abyssalcraft." + name,
                        "container.abyssalcraft." + name, i + 1, "machine:" + name, "-", "-"));
            }
            String[] chapters = {"necronomicon.normal", "necronomicon.information.abyssal", "necronomicon.information.dreadlands",
                    "necronomicon.information.omothol", "item.abyssalcraft.abyssalnomicon"};
            for (int tier = 0; tier < chapters.length; tier++) for (var rite : Rite.ALL) {
                if (rite.tier() != tier || rite.kind().equals("House")) continue;
                String module = rite.kind().equals("Enchantment") ? "plagueEnchantments" : "-";
                String display = "rite:" + rite.id();
                for (String suffix : List.of("", ".desc"))
                    pages.add(new Page("necronomicon.rituals", chapters[tier], "ac.ritual." + rite.id() + suffix,
                            tier, display, "-", module));
            }
            for (var site : PowerSite.Shape.values()) for (int side = 0; side < 2; side++)
                pages.add(new Page("necronomicon.potentialenergy", "necronomicon.information.structures",
                        "ac.structure." + site.key() + ".description", 0, "site:" + site.key(), "-", "-"));
            pages.add(new Page("necronomicon.spells", "necronomicon.inscribe", "necronomicon.inscribe", 0, "-", "-", "-"));
            for (var spell : Scroll.Spell.ALL) for (int side = 0; side < 2; side++)
                pages.add(new Page("necronomicon.spells", "necronomicon.spellindex", spell.key(), spell.tier(),
                        "spell:" + spell.id(), "-", spell.option()));
            return List.copyOf(pages);
        }
    }

    static final class Reader extends AbstractContainerMenu {
        final int tier;
        final BitSet visible, unlocked;
        private final ItemStack original;
        private final InteractionHand hand;

        Reader(int id, Inventory inv, RegistryFriendlyByteBuf buf) {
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
            return player.isAlive() && (player.level().isClientSide() || player.getItemInHand(hand) == original);
        }
        @Override public ItemStack quickMoveStack(Player player, int slot) { return ItemStack.EMPTY; }
        @Override public boolean clickMenuButton(Player player, int id) {
            if (id != 0 || !stillValid(player) || !(player instanceof ServerPlayer server) || !(original.getItem() instanceof Tome)) return false;
            server.openMenu(new SimpleMenuProvider((next, inv, user) -> new SpellMenu(next, inv, hand),
                    Component.translatable("necronomicon.inscribe")), data -> data.writeEnum(hand));
            return true;
        }
        @Override public void clicked(int slot, int button, ContainerInput type, Player player) {}
    }
}
