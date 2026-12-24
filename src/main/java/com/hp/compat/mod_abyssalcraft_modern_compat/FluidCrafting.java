package com.hp.compat.mod_abyssalcraft_modern_compat;

import com.google.gson.JsonObject;
import net.minecraft.core.*;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.*;
import net.minecraft.world.level.Level;
import net.minecraftforge.fluids.FluidUtil;
import net.minecraftforge.fluids.capability.IFluidHandler.FluidAction;

final class FluidCrafting extends ShapedRecipe {
    FluidCrafting(ShapedRecipe base) {
        super(base.getId(), base.getGroup(), base.category(), base.getWidth(), base.getHeight(), base.getIngredients(),
                base.getResultItem(RegistryAccess.EMPTY), base.showNotification());
    }
    @Override public RecipeSerializer<?> getSerializer() { return Storage.FLUID_CRAFTING.get(); }
    private static boolean match(Ingredient ingredient, ItemStack input) {
        if (ingredient.test(input)) return true;
        if (input.isEmpty()) return false;
        for (var sample : ingredient.getItems()) {
            var required = FluidUtil.getFluidContained(sample).orElse(null);
            if (required == null) continue;
            var fluid = FluidUtil.getFluidContained(input).orElse(null);
            if (fluid != null && fluid.getFluid() == required.getFluid() && fluid.getAmount() == required.getAmount()) return true;
        }
        return false;
    }
    @Override public boolean matches(CraftingContainer inv, Level level) {
        for (int x = 0; x <= inv.getWidth() - getWidth(); x++)
            for (int y = 0; y <= inv.getHeight() - getHeight(); y++)
                if (matchAt(inv, x, y, true) || matchAt(inv, x, y, false)) return true;
        return false;
    }
    private boolean matchAt(CraftingContainer inv, int startX, int startY, boolean mirror) {
        for (int slot = 0; slot < inv.getContainerSize(); slot++) {
            int x = slot % inv.getWidth() - startX;
            int y = slot / inv.getWidth() - startY;
            if (x < 0 || x >= getWidth() || y < 0 || y >= getHeight()) {
                if (!inv.getItem(slot).isEmpty()) return false;
            } else if (!match(getIngredients().get(y * getWidth() + (mirror ? getWidth() - 1 - x : x)), inv.getItem(slot)))
                return false;
        }
        return true;
    }
    @Override public NonNullList<ItemStack> getRemainingItems(CraftingContainer inv) {
        var leftovers = super.getRemainingItems(inv);
        for (int slot = 0; slot < inv.getContainerSize(); slot++) {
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
        private final ShapedRecipe.Serializer vanilla = new ShapedRecipe.Serializer();
        @Override public FluidCrafting fromJson(ResourceLocation id, JsonObject json) { return new FluidCrafting(vanilla.fromJson(id, json)); }
        @Override public FluidCrafting fromNetwork(ResourceLocation id, FriendlyByteBuf buf) { return new FluidCrafting(vanilla.fromNetwork(id, buf)); }
        @Override public void toNetwork(FriendlyByteBuf buf, FluidCrafting recipe) { vanilla.toNetwork(buf, recipe); }
    }
}
