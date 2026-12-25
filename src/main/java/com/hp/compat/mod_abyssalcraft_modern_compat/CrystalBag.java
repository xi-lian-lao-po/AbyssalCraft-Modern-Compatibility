package com.hp.compat.mod_abyssalcraft_modern_compat;

import java.util.function.Consumer;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.*;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.*;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;

final class CrystalBag extends Item {
    static final TagKey<Item> ACCEPTED = TagKey.create(Registries.ITEM,
            Identifier.fromNamespaceAndPath(Catalog.NS, "bag_crystals"));
    final int capacity;

    CrystalBag(String name) {
        super(Materials.itemProps().stacksTo(1));
        capacity = switch (name) {
            case "crystalbag_small" -> 18;
            case "crystalbag_medium" -> 36;
            case "crystalbag_large" -> 54;
            case "crystalbag_huge" -> 72;
            default -> throw new IllegalArgumentException(name);
        };
    }

    @Override public int getUseDuration(ItemStack stack, LivingEntity entity) { return 1; }

    @SuppressWarnings("deprecation")
    @Override public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> lines, TooltipFlag flag) {
        lines.accept(Component.translatable("tooltip.crystalbag"));
    }

    @Override public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack bag = player.getItemInHand(hand);
        if (player.isShiftKeyDown()) return InteractionResult.PASS;
        if (player instanceof ServerPlayer server) {
            StackData.putInt(bag, "InvSize", capacity);
            server.openMenu(new SimpleMenuProvider((id, inv, target) -> new Menu(id, inv, hand, capacity),
                    bag.getHoverName()), buf -> {
                buf.writeEnum(hand);
                buf.writeVarInt(capacity);
            });
        }
        return InteractionResult.SUCCESS;
    }

    static final class Menu extends AbstractContainerMenu {
        final int capacity;
        private final ItemStack original;
        private final InteractionHand hand;
        private final SimpleContainer contents;
        private final Player owner;
        private final int locked;

        Menu(int window, Inventory inv, RegistryFriendlyByteBuf buf) {
            this(window, inv, buf.readEnum(InteractionHand.class), buf.readVarInt());
        }

        private Menu(int window, Inventory inventory, InteractionHand hand, int capacity) {
            super(Storage.BAG.get(), window);
            if (capacity < 18 || capacity > 72 || capacity % 18 != 0) throw new IllegalArgumentException("Invalid bag capacity");
            this.capacity = capacity;
            this.hand = hand;
            this.owner = inventory.player;
            locked = hand == InteractionHand.MAIN_HAND ? inventory.getSelectedSlot() : 40;
            original = inventory.player.getItemInHand(hand);
            contents = new SimpleContainer(capacity) {
                @Override public void setChanged() {
                    super.setChanged();
                    if (!owner.level().isClientSide()) save();
                }
            };
            if (!inventory.player.level().isClientSide()) {
                var entries = StackData.getList(original, "ItemInventory", 10);
                for (int i = 0; i < entries.size(); i++) {
                    var entry = entries.getCompoundOrEmpty(i);
                    int slot = entry.getIntOr("Slot", -1);
                    if (slot >= 0 && slot < capacity) contents.setItem(slot, StackData.load(owner.level(), entry));
                }
            }
            for (int i = 0; i < capacity; i++) {
                addSlot(new Slot(contents, i, 8 + 18 * (i % 9), 17 + 18 * (i / 9)) {
                    @Override public boolean mayPlace(ItemStack stack) {
                        return !(stack.getItem() instanceof CrystalBag) && (stack.is(ACCEPTED) || CompatMessages.crystals.contains(stack.getItem()));
                    }
                });
            }
            int y = 31 + 18 * (capacity / 9);
            for (int i = 0; i < 27; i++) addSlot(new Slot(inventory, i + 9, 8 + (i % 9) * 18, y + (i / 9) * 18));
            for (int i = 0; i < 9; i++) {
                if (i == locked) addSlot(new Slot(inventory, i, 8 + i * 18, y + 58) {
                    @Override public boolean mayPlace(ItemStack stack) { return false; }
                    @Override public boolean mayPickup(Player player) { return false; }
                });
                else addSlot(new Slot(inventory, i, 8 + i * 18, y + 58));
            }
        }

        // 只在服务端槽位变化时写入手上的原物品。每个菜单独立持有容量，换手后不能写进另一个袋子。
        private void save() {
            ListTag entries = new ListTag();
            for (int i = 0; i < capacity; i++) {
                var item = contents.getItem(i);
                if (item.isEmpty()) continue;
                var entry = StackData.save(owner.level(), item);
                entry.putInt("Slot", i);
                entries.add(entry);
            }
            StackData.putTag(original, "ItemInventory", entries);
        }

        @Override public boolean stillValid(Player player) {
            return player.isAlive() && (player.level().isClientSide() || player.getItemInHand(hand) == original
                    && original.getItem() instanceof CrystalBag bag && bag.capacity == capacity);
        }

        @Override public void clicked(int index, int button, ContainerInput mode, Player player) {
            if (!stillValid(player) || mode == ContainerInput.SWAP && button == locked) return;
            if (index >= 0 && index < slots.size() && getSlot(index).getItem().getItem() instanceof CrystalBag) return;
            super.clicked(index, button, mode, player);
        }

        @Override public ItemStack quickMoveStack(Player player, int index) {
            if (!stillValid(player) || index < 0 || index >= slots.size()) return ItemStack.EMPTY;
            Slot source = getSlot(index);
            if (!source.hasItem() || !source.mayPickup(player)) return ItemStack.EMPTY;
            var input = source.getItem();
            var before = input.copy();
            if (index < capacity) {
                if (!moveItemStackTo(input, capacity, slots.size(), true)) return ItemStack.EMPTY;
            } else if (!getSlot(0).mayPlace(input) || !moveItemStackTo(input, 0, capacity, false)) return ItemStack.EMPTY;
            if (input.isEmpty()) source.setByPlayer(ItemStack.EMPTY);
            else source.setChanged();
            source.onTake(player, input);
            return before;
        }
    }
}
