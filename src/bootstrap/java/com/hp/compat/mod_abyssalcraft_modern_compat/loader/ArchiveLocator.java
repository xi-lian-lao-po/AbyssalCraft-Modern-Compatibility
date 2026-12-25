package com.hp.compat.mod_abyssalcraft_modern_compat.loader;

import com.mojang.logging.LogUtils;
import cpw.mods.jarhandling.JarContents;
import java.io.IOException;
import java.net.URI;
import java.net.URISyntaxException;
import java.nio.file.FileSystems;
import java.nio.file.Path;
import java.util.Map;
import net.neoforged.fml.ModLoadingIssue;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforgespi.ILaunchContext;
import net.neoforged.neoforgespi.locating.IDiscoveryPipeline;
import net.neoforged.neoforgespi.locating.IModFileCandidateLocator;
import net.neoforged.neoforgespi.locating.ModFileDiscoveryAttributes;

public final class ArchiveLocator implements IModFileCandidateLocator {
    private static final String OWNER = "abyssalcraft_modern_compat";

    @Override
    public int getPriority() {
        return HIGHEST_SYSTEM_PRIORITY + 1;
    }

    @Override
    public void findCandidates(ILaunchContext context, IDiscoveryPipeline pipeline) {
        Path mods = FMLPaths.MODSDIR.get();
        try {
            OriginalArchive.verify(mods);
            Path legacy = mods.resolve(OriginalArchive.NAME);
            // 通过 NeoForge 公开 SPI 标记已校验的 1.12.2 原包，避免后续 ModsFolderLocator 重复扫描。
            if (!context.addLocated(legacy)) {
                throw new IOException("Original archive already claimed by another locator: " + legacy);
            }
            var game = pipeline.readModFile(JarContents.of(openGameModule()), ModFileDiscoveryAttributes.DEFAULT);
            if (game == null || game.getModInfos().stream().noneMatch(info -> OWNER.equals(info.getModId()))) {
                throw new IOException("Missing embedded " + OWNER + " compatibility module");
            }
            if (!pipeline.addModFile(game)) {
                throw new IOException("Rejected embedded " + OWNER + " compatibility module");
            }
            LogUtils.getLogger().info("abyssalcraft_modern_compat_LOCATOR verified and excluded {} from NeoForge mod discovery", OriginalArchive.NAME);
        } catch (IOException | URISyntaxException | RuntimeException failure) {
            String message = "abyssalcraft_modern_compat compatibility startup failed. Check mods/" + OriginalArchive.NAME
                    + " (CurseForge 7253998) and the NeoForge loader version. 请核对原包和加载器版本: " + failure.getMessage();
            LogUtils.getLogger().error(message, failure);
            pipeline.addIssue(ModLoadingIssue.error("{0}", message));
        }
    }

    // 使用 NeoForge 自带的嵌套文件系统打开内层游戏模块，生命周期与游戏运行一致。
    private static Path openGameModule() throws IOException, URISyntaxException {
        var url = ArchiveLocator.class.getResource("/META-INF/abyssalcraft_modern_compat/game.jar");
        if (url == null) throw new IOException("Missing embedded abyssalcraft_modern_compat compatibility module");
        var file = Path.of(url.toURI());
        URI id = new URI("jij:" + file.toAbsolutePath().toUri().getRawSchemeSpecificPart()).normalize();
        return FileSystems.newFileSystem(id, Map.of("packagePath", file)).getPath("/");
    }
}
