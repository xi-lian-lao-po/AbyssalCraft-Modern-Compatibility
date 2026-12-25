package com.hp.compat.mod_abyssalcraft_modern_compat;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.*;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackCompatibility;
import net.minecraft.server.packs.repository.PackSource;
import net.minecraft.server.packs.resources.IoSupplier;
import net.minecraft.world.flag.FeatureFlagSet;
import net.neoforged.neoforge.event.AddPackFindersEvent;

final class LocalPack extends AbstractPackResources {
    private final PackType type;
    private final Map<String, Map<String, byte[]>> files;

    private LocalPack(PackLocationInfo info, PackType type, Map<String, Map<String, byte[]>> files) {
        super(info);
        this.type = type;
        this.files = files;
    }

    static void install(AddPackFindersEvent event, Map<String, Map<String, byte[]>> files) {
        PackType type = event.getPackType();
        var title = Component.literal("AbyssalCraft Modern Compatibility (Unofficial) (local resources)");
        var info = new PackLocationInfo(Compat.MOD_ID + "_local_" + type.getDirectory(),
                title, PackSource.BUILT_IN, Optional.empty());
        var supplier = new Pack.ResourcesSupplier() {
            @Override public PackResources openPrimary(PackLocationInfo location) {
                return new LocalPack(location, type, files);
            }
            @Override public PackResources openFull(PackLocationInfo location, Pack.Metadata metadata) {
                return openPrimary(location);
            }
        };
        var metadata = new Pack.Metadata(title, PackCompatibility.COMPATIBLE, FeatureFlagSet.of(), List.of());
        event.addRepositorySource(out -> out.accept(new Pack(info, supplier, metadata,
                new PackSelectionConfig(true, Pack.Position.BOTTOM, true))));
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
