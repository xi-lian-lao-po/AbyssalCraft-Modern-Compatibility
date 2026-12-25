package com.hp.compat.mod_abyssalcraft_modern_compat.loader;

import com.mojang.logging.LogUtils;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import net.neoforged.fml.ModLoadingIssue;
import net.neoforged.fml.jarcontents.JarContents;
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
            var game = pipeline.readModFile(JarContents.ofPath(openGameModule()), ModFileDiscoveryAttributes.DEFAULT);
            if (game == null || game.getModInfos().stream().noneMatch(info -> OWNER.equals(info.getModId()))) {
                throw new IOException("Missing embedded " + OWNER + " compatibility module");
            }
            if (!pipeline.addModFile(game)) {
                throw new IOException("Rejected embedded " + OWNER + " compatibility module");
            }
            LogUtils.getLogger().info("abyssalcraft_modern_compat_LOCATOR verified and excluded {} from NeoForge mod discovery", OriginalArchive.NAME);
        } catch (IOException | RuntimeException failure) {
            String message = "abyssalcraft_modern_compat compatibility startup failed. Check mods/" + OriginalArchive.NAME
                    + " (CurseForge 7253998) and the NeoForge loader version. 请核对原包和加载器版本: " + failure.getMessage();
            LogUtils.getLogger().error(message, failure);
            pipeline.addIssue(ModLoadingIssue.error("{0}", message));
        }
    }

    // 仅将本附属自有内层游戏模块按哈希缓存到 .cache 目录，供 FML 12 的 JarContents.ofPath 标准加载，绝不解压原包。
    private static Path openGameModule() throws IOException {
        byte[] bytes;
        try (var in = ArchiveLocator.class.getResourceAsStream("/META-INF/abyssalcraft_modern_compat/game.jar")) {
            if (in == null) throw new IOException("Missing embedded abyssalcraft_modern_compat compatibility module");
            bytes = in.readAllBytes();
        }
        String hash;
        try {
            hash = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes)).substring(0, 16);
        } catch (NoSuchAlgorithmException e) {
            throw new AssertionError(e);
        }
        Path cacheDir = FMLPaths.GAMEDIR.get().resolve(".cache").resolve(OWNER);
        Files.createDirectories(cacheDir);
        Path target = cacheDir.resolve("game-" + hash + ".jar");
        if (!Files.isRegularFile(target) || Files.size(target) != bytes.length) {
            Path tmp = Files.createTempFile(cacheDir, "game-" + hash + "-", ".tmp");
            try {
                Files.write(tmp, bytes);
                try {
                    Files.move(tmp, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
                } catch (IOException ignored) {
                    Files.move(tmp, target, StandardCopyOption.REPLACE_EXISTING);
                }
            } finally {
                Files.deleteIfExists(tmp);
            }
        }
        return target;
    }
}
