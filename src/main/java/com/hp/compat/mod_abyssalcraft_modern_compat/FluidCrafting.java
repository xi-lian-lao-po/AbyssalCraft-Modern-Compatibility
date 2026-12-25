package com.hp.compat.mod_abyssalcraft_modern_compat;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.*;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.*;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.fluids.FluidUtil;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;

final class FluidCrafting extends ShapedRecipe {
    FluidCrafting(ShapedRecipe base) {
        super(base.getGroup(), base.category(), base.pattern, base.getResultItem(RegistryAccess.EMPTY), base.showNotification());
    }
    @Override public RecipeSerializer<?> getSerializer() { return Storage.FLUID_CRAFTING.get(); }
    private static boolean match(Ingredient ingredient, ItemStack input) {
        if (ingredient.test(input)) return true;
        if (input.isEmpty()) return false;
        for (var sample : ingredient.getItems()) {
            var required = FluidUtil.getFluidContained(sample).orElse(null);
            if (required == null || required.isEmpty()) continue;
            var fluid = FluidUtil.getFluidContained(input).orElse(null);
            if (fluid != null && !fluid.isEmpty() && fluid.getFluid() == required.getFluid() && fluid.getAmount() == required.getAmount()) return true;
        }
        return false;
    }
    @Override public boolean matches(CraftingInput inv, Level level) {
        for (int x = 0; x <= inv.width() - getWidth(); x++)
            for (int y = 0; y <= inv.height() - getHeight(); y++)
                if (matchAt(inv, x, y, true) || matchAt(inv, x, y, false)) return true;
        return false;
    }
    private boolean matchAt(CraftingInput inv, int startX, int startY, boolean mirror) {
        for (int slot = 0; slot < inv.size(); slot++) {
            int x = slot % inv.width() - startX;
            int y = slot / inv.width() - startY;
            if (x < 0 || x >= getWidth() || y < 0 || y >= getHeight()) {
                if (!inv.getItem(slot).isEmpty()) return false;
            } else if (!match(getIngredients().get(y * getWidth() + (mirror ? getWidth() - 1 - x : x)), inv.getItem(slot)))
                return false;
        }
        return true;
    }
    @Override public NonNullList<ItemStack> getRemainingItems(CraftingInput inv) {
        var leftovers = super.getRemainingItems(inv);
        for (int slot = 0; slot < inv.size(); slot++) {
            var stack = inv.getItem(slot);
            if (stack.isEmpty() || !leftovers.get(slot).isEmpty()) continue;
            var handler = FluidUtil.getFluidHandler(stack.copyWithCount(1)).orElse(null);
            if (handler == null) continue;
            var fluid = handler.drain(1000, FluidAction.EXECUTE);
            if (fluid.getAmount() == 1000) leftovers.set(slot, handler.getContainer());
        }
        return leftovers;
    }
    static final class Codec implements RecipeSerializer<FluidCrafting> {
        private static final MapCodec<FluidCrafting> CODEC = RecipeSerializer.SHAPED_RECIPE.codec()
                .xmap(FluidCrafting::new, recipe -> recipe);
        private static final StreamCodec<RegistryFriendlyByteBuf, FluidCrafting> STREAM = RecipeSerializer.SHAPED_RECIPE.streamCodec()
                .map(FluidCrafting::new, recipe -> recipe);
        @Override public MapCodec<FluidCrafting> codec() { return CODEC; }
        @Override public StreamCodec<RegistryFriendlyByteBuf, FluidCrafting> streamCodec() { return STREAM; }
    }
}
