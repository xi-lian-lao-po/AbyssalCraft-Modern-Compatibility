package com.hp.compat.mod_abyssalcraft_modern_compat;

import com.hp.compat.mod_abyssalcraft_modern_compat.loader.OriginalArchive;
import java.io.IOException;
import net.minecraft.server.packs.PackType;
import net.minecraftforge.event.AddPackFindersEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.fml.loading.FMLEnvironment;
import net.minecraftforge.fml.loading.FMLPaths;

@Mod(Compat.MOD_ID)
public final class Compat {
    public static final String MOD_ID = "abyssalcraft_modern_compat";

    public Compat(FMLJavaModLoadingContext context) {
        if (ModList.get().isLoaded("abyssalcraft")) {
            throw new IllegalStateException("Original mod already active: abyssalcraft");
        }
        var mods = FMLPaths.MODSDIR.get();
        try {
            var bus = context.getModEventBus();
            boolean client = FMLEnvironment.dist.isClient();
            var input = OriginalArchive.open(mods, LegacyParts.paths(client), HouseTrigger::initialize,
                    RemnantData::initialize, client ? MobShape::initialize : null);
            var data = LegacyParts.server(input);
            var assets = client ? LegacyPack.client(input) : null;
            CompatMessages.register(bus);
            ToolAction.register();
            ModuleOption.register(bus);
            Materials.register(bus);
            Equipment.register();
            Afflictions.register(bus);
            EnchantmentsAC.register(bus);
            CoralArrow.register(bus);
            OblivionCore.register(bus);
            PowerstoneTracker.register(bus);
            Gateway.register(bus);
            AbyssalFluids.register(bus);
            RealmGenerator.register(bus);
            OmotholTemple.register(bus);
            VariantLoot.register(bus);
            AbyssalMobs.register(bus);
            Knowledge.register();
            Storage.register(bus);
            SurfaceOres.register(bus, context);
            if (client) ClientPalette.register(bus, LegacyPack.colors(input));
            com.mojang.logging.LogUtils.getLogger().info("AbyssalCraft 1.11.3 verified. Items: {}, blocks: {}, crafting: {}, local assets: {}",
                    Catalog.ITEMS.size(), Catalog.BLOCKS.size(), Catalog.RECIPES.size(), client ? assets.get(Catalog.NS).size() : 0);
            bus.addListener((AddPackFindersEvent event) -> {
                if (event.getPackType() == PackType.SERVER_DATA) LocalPack.install(event, data);
                if (event.getPackType() == PackType.CLIENT_RESOURCES && assets != null) LocalPack.install(event, assets);
            });
        } catch (IOException failure) {
            throw new IllegalStateException("Cannot read mods/AbyssalCraft-1.12.2-1.11.3.jar. 请检查原包。", failure);
        }
    }
}
