package com.hp.compat.mod_abyssalcraft_modern_compat;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Optional;
import net.minecraft.core.*;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.crafting.*;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.transfer.access.ItemAccess;
import net.neoforged.neoforge.transfer.fluid.FluidUtil;
import net.neoforged.neoforge.transfer.item.VanillaContainerWrapper;
import net.neoforged.neoforge.transfer.transaction.Transaction;

final class FluidCrafting extends ShapedRecipe {
    private final ItemStackTemplate template;

    FluidCrafting(Recipe.CommonInfo commonInfo, CraftingRecipe.CraftingBookInfo bookInfo,
                  ShapedRecipePattern pattern, ItemStackTemplate result) {
        super(commonInfo, bookInfo, pattern, result);
        this.template = result;
    }

    @Override public RecipeSerializer<ShapedRecipe> getSerializer() {
        return castSerializer();
    }

    @SuppressWarnings("unchecked")
    private static RecipeSerializer<ShapedRecipe> castSerializer() {
        return (RecipeSerializer<ShapedRecipe>)(RecipeSerializer<?>)Storage.FLUID_CRAFTING.get();
    }

    @SuppressWarnings("deprecation")
    private static boolean match(Optional<Ingredient> opt, ItemStack input) {
        if (opt.isEmpty()) return input.isEmpty();
        var ingredient = opt.get();
        if (ingredient.test(input)) return true;
        if (input.isEmpty()) return false;
        var fluid = FluidUtil.getFirstStackContained(input);
        if (fluid.isEmpty()) return false;
        return ingredient.items().anyMatch(sample -> {
            var required = FluidUtil.getFirstStackContained(sample.value().getDefaultInstance());
            return !required.isEmpty() && fluid.getFluid() == required.getFluid() && fluid.getAmount() == required.getAmount();
        });
    }

    @Override public boolean matches(CraftingInput inv, Level level) {
        for (int x = 0; x <= inv.width() - getWidth(); x++)
            for (int y = 0; y <= inv.height() - getHeight(); y++)
                if (matchAt(inv, x, y, true) || matchAt(inv, x, y, false)) return true;
        return false;
    }

    private boolean matchAt(CraftingInput inv, int startX, int startY, boolean mirror) {
        var ingredients = getIngredients();
        for (int slot = 0; slot < inv.size(); slot++) {
            int x = slot % inv.width() - startX;
            int y = slot / inv.width() - startY;
            if (x < 0 || x >= getWidth() || y < 0 || y >= getHeight()) {
                if (!inv.getItem(slot).isEmpty()) return false;
            } else if (!match(ingredients.get(y * getWidth() + (mirror ? getWidth() - 1 - x : x)), inv.getItem(slot)))
                return false;
        }
        return true;
    }

    @Override public NonNullList<ItemStack> getRemainingItems(CraftingInput inv) {
        var leftovers = super.getRemainingItems(inv);
        for (int slot = 0; slot < inv.size(); slot++) {
            var stack = inv.getItem(slot);
            if (stack.isEmpty() || !leftovers.get(slot).isEmpty()) continue;
            var container = new SimpleContainer(stack.copyWithCount(1));
            var handler = ItemAccess.forHandlerIndexStrict(VanillaContainerWrapper.ofUncached(container), 0)
                    .getCapability(Capabilities.Fluid.ITEM);
            if (handler == null) continue;
            try (var tx = Transaction.openRoot()) {
                int drained = 0;
                for (int i = 0; i < handler.size() && drained < 1000; i++) {
                    var res = handler.getResource(i);
                    if (!res.isEmpty()) drained += handler.extract(i, res, 1000 - drained, tx);
                }
                if (drained == 1000) {
                    tx.commit();
                    leftovers.set(slot, container.getItem(0));
                }
            }
        }
        return leftovers;
    }

    static RecipeSerializer<FluidCrafting> serializer() {
        MapCodec<FluidCrafting> codec = RecordCodecBuilder.mapCodec(i -> i.group(
                Recipe.CommonInfo.MAP_CODEC.forGetter(o -> o.commonInfo),
                CraftingRecipe.CraftingBookInfo.MAP_CODEC.forGetter(o -> o.bookInfo),
                ShapedRecipePattern.MAP_CODEC.forGetter(o -> o.pattern),
                ItemStackTemplate.CODEC.fieldOf("result").forGetter(o -> o.template)
        ).apply(i, FluidCrafting::new));
        StreamCodec<RegistryFriendlyByteBuf, FluidCrafting> stream = StreamCodec.composite(
                Recipe.CommonInfo.STREAM_CODEC, o -> o.commonInfo,
                CraftingRecipe.CraftingBookInfo.STREAM_CODEC, o -> o.bookInfo,
                ShapedRecipePattern.STREAM_CODEC, o -> o.pattern,
                ItemStackTemplate.STREAM_CODEC, o -> o.template,
                FluidCrafting::new);
        return new RecipeSerializer<>(codec, stream);
    }
}
