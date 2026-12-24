package com.hp.compat.mod_abyssalcraft_modern_compat.loader;

import com.mojang.logging.LogUtils;
import cpw.mods.modlauncher.api.NamedPath;
import java.io.IOException;
import java.net.URI;
import java.net.URISyntaxException;
import java.nio.file.FileSystems;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import net.minecraftforge.fml.loading.FMLPaths;
import net.minecraftforge.fml.loading.ModDirTransformerDiscoverer;
import net.minecraftforge.fml.loading.moddiscovery.AbstractJarFileModLocator;

public final class ArchiveLocator extends AbstractJarFileModLocator {
    private Path moduleRoot;

    @Override
    public String name() {
        return "abyssalcraft_modern_compat verified archive locator";
    }

    @Override
    public void initArguments(Map<String, ?> arguments) {
        if (moduleRoot != null) return;
        Path mods = FMLPaths.MODSDIR.get();
        try {
            OriginalArchive.verify(mods);
            Path root = openGameModule();
            excludeVerifiedFile(mods.resolve(OriginalArchive.NAME));
            moduleRoot = root;
            LogUtils.getLogger().info("abyssalcraft_modern_compat_LOCATOR verified and excluded {} from Forge mod discovery", OriginalArchive.NAME);
        } catch (ReflectiveOperationException | IOException | URISyntaxException | RuntimeException failure) {
            throw new IllegalStateException("abyssalcraft_modern_compat compatibility startup failed. Check mods/" + OriginalArchive.NAME
                    + " (CurseForge 7253998) and the Forge loader version. 请核对原包和加载器版本。", failure);
        }
    }

    // 使用 Forge 自带的嵌套文件系统。生命周期与游戏模块及其资源相同。
    private static Path openGameModule() throws IOException, URISyntaxException {
        var url = ArchiveLocator.class.getResource("/META-INF/abyssalcraft_modern_compat/game.jar");
        if (url == null) throw new IOException("Missing embedded abyssalcraft_modern_compat compatibility module");
        var file = Path.of(url.toURI());
        URI id = new URI("jij:" + file.toAbsolutePath().toUri().getRawSchemeSpecificPart()).normalize();
        return FileSystems.newFileSystem(id, Map.of("packagePath", file)).getPath("/");
    }

    // Forge 47 没有公开排除单个候选文件的接口。仅追加已校验原包，不替换列表或删除其他服务。
    @SuppressWarnings("unchecked")
    private static void excludeVerifiedFile(Path file) throws ReflectiveOperationException {
        if (ModDirTransformerDiscoverer.allExcluded().contains(file)) return;
        var field = ModDirTransformerDiscoverer.class.getDeclaredField("found");
        if (!field.trySetAccessible()) throw new IllegalStateException("Forge discovery list is inaccessible");
        var paths = (List<NamedPath>) field.get(null);
        paths.add(new NamedPath("abyssalcraft_modern_compat.resources", file));
        if (!ModDirTransformerDiscoverer.allExcluded().contains(file)) {
            throw new IllegalStateException("Forge did not accept the abyssalcraft_modern_compat archive exclusion");
        }
    }

    @Override
    public Stream<Path> scanCandidates() {
        if (moduleRoot == null) throw new IllegalStateException("abyssalcraft_modern_compat locator not initialized");
        return Stream.of(moduleRoot);
    }
}
