package com.hp.compat.mod_abyssalcraft_modern_compat;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.util.Map;
import java.util.Set;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.*;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackSource;
import net.minecraft.server.packs.resources.IoSupplier;
import net.minecraft.world.flag.FeatureFlagSet;
import net.minecraftforge.event.AddPackFindersEvent;

final class LocalPack extends AbstractPackResources {
    private final PackType type;
    private final Map<String, Map<String, byte[]>> files;

    private LocalPack(String info, PackType type, Map<String, Map<String, byte[]>> files) {
        super(info, true);
        this.type = type;
        this.files = files;
    }

    static void install(AddPackFindersEvent event, Map<String, Map<String, byte[]>> files) {
        PackType type = event.getPackType();
        var title = Component.literal("AbyssalCraft Modern Compatibility (Unofficial) (local resources)");
        var id = Compat.MOD_ID + "_local_" + type.getDirectory();
        var metadata = new Pack.Info(title, 15, 15, FeatureFlagSet.of(), true);
        event.addRepositorySource(out -> out.accept(Pack.create(id, title, true,
                name -> new LocalPack(name, type, files), metadata, type, Pack.Position.BOTTOM, true, PackSource.BUILT_IN)));
    }

    @Override
    public IoSupplier<InputStream> getRootResource(String... path) {
        return null;
    }

    @Override
    public IoSupplier<InputStream> getResource(PackType requested, ResourceLocation id) {
        if (type != requested) return null;
        byte[] bytes = files.getOrDefault(id.getNamespace(), Map.of()).get(id.getPath());
        return bytes == null ? null : () -> new ByteArrayInputStream(bytes);
    }

    @Override
    public void listResources(PackType requested, String namespace, String directory, ResourceOutput output) {
        if (type != requested || !files.containsKey(namespace)) return;
        String prefix = directory.isEmpty() ? "" : directory + "/";
        files.get(namespace).forEach((path, bytes) -> {
            if (path.startsWith(prefix)) {
                output.accept(ResourceLocation.fromNamespaceAndPath(namespace, path), () -> new ByteArrayInputStream(bytes));
            }
        });
    }

    @Override
    public Set<String> getNamespaces(PackType requested) {
        return type == requested ? files.keySet() : Set.of();
    }

    @Override
    public void close() {}
}
