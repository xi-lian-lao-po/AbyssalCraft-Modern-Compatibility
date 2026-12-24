package com.hp.compat.mod_abyssalcraft_modern_compat.loader;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

public final class OriginalArchive {
    public static final String NAME = "AbyssalCraft-1.12.2-1.11.3.jar";
    private static final int SIZE = 14474947;
    private static final String SHA256 = "7fed24190f775a725ada14b2f9ade44e54f238fc03a957297173c53f5af2c9fd";

    // 校验和读取使用同一份快照，不在游戏运行期间持有原包文件句柄。
    static byte[] verify(Path mods) throws IOException {
        Path source = mods.resolve(NAME);
        if (!Files.isRegularFile(source, LinkOption.NOFOLLOW_LINKS) || Files.size(source) != SIZE) {
            throw new IOException("Missing or incorrect original file in mods/" + NAME);
        }
        byte[] snapshot;
        try (var stream = Files.newInputStream(source, LinkOption.NOFOLLOW_LINKS)) {
            snapshot = stream.readNBytes(SIZE + 1);
        }
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(snapshot);
            if (!SHA256.equals(HexFormat.of().formatHex(digest))) {
                throw new IOException("Original file checksum mismatch: " + NAME);
            }
        } catch (NoSuchAlgorithmException impossible) {
            throw new AssertionError(impossible);
        }

        // 检查改名后重复安装的同一原包，其他候选包保持原样。
        try (var files = Files.newDirectoryStream(mods)) {
            for (Path file : files) {
                if (file.equals(source) || !file.getFileName().toString().toLowerCase(java.util.Locale.ROOT).endsWith(".jar")
                        || !Files.isRegularFile(file, LinkOption.NOFOLLOW_LINKS) || Files.size(file) != SIZE) continue;
                if (Files.mismatch(source, file) == -1L) throw new IOException("Duplicate original archive: " + file);
            }
        }
        return snapshot;
    }

    public record HouseData(byte[] building, byte[] trigger) {}

    // 结构数据使用校验后的快照。结构类的字节只交给静态数据解析器，不进入资源包和游戏类路径。
    private static HouseData readHouse(byte[] snapshot) throws IOException {
        byte[] building = null, trigger = null;
        try (var zip = new ZipInputStream(new ByteArrayInputStream(snapshot))) {
            for (ZipEntry entry; (entry = zip.getNextEntry()) != null;) {
                switch (entry.getName()) {
                    case "com/shinoow/abyssalcraft/common/structures/StructureHouse.class" -> building = zip.readNBytes(262145);
                    case "com/shinoow/abyssalcraft/common/blocks/BlockHouse.class" -> trigger = zip.readNBytes(32769);
                }
                if (building != null && trigger != null) break;
            }
        }
        if (building == null || trigger == null || building.length > 262144 || trigger.length > 32768)
            throw new IOException("Invalid original house structure data");
        return new HouseData(building, trigger);
    }

    // 1.12.2 的配方也存放在 assets，下游仅接收本期明确列出的路径。
    public static Map<String, byte[]> open(Path mods, java.util.Set<String> allowed) throws IOException {
        return open(mods, allowed, null);
    }

    public static Map<String, byte[]> open(Path mods, java.util.Set<String> allowed,
            java.util.function.Consumer<HouseData> houses) throws IOException {
        return open(mods, allowed, houses, null, null, null);
    }

    public static Map<String, byte[]> open(Path mods, java.util.Set<String> allowed,
            java.util.function.Consumer<HouseData> houses, java.util.function.Consumer<byte[]> remnant,
            java.util.function.Consumer<byte[]> dialogue, java.util.function.Consumer<byte[]> guard) throws IOException {
        byte[] snapshot = verify(mods);
        boolean modelRead = false, dialogueRead = false, guardRead = false;
        if (houses != null) houses.accept(readHouse(snapshot));
        String root = "assets/abyssalcraft/";
        var entries = new HashMap<String, byte[]>();
        long total = 0;
        try (var zip = new ZipInputStream(new ByteArrayInputStream(snapshot))) {
            for (ZipEntry entry; (entry = zip.getNextEntry()) != null;) {
                if (dialogue != null && entry.getName().equals("com/shinoow/abyssalcraft/common/entity/EntityRemnant.class")) {
                    byte[] raw = zip.readNBytes(65537);
                    if (dialogueRead || raw.length > 65536) throw new IOException("Invalid original dialogue");
                    dialogue.accept(raw);
                    dialogueRead = true;
                    continue;
                }
                if (guard != null && entry.getName().equals("com/shinoow/abyssalcraft/client/model/entity/ModelGatekeeperMinion.class")) {
                    byte[] raw = zip.readNBytes(65537);
                    if (guardRead || raw.length > 65536) throw new IOException("Invalid original minion geometry");
                    guard.accept(raw);
                    guardRead = true;
                    continue;
                }
                if (remnant != null && entry.getName().equals("com/shinoow/abyssalcraft/client/model/entity/ModelRemnant.class")) {
                    byte[] shape = zip.readNBytes(65537);
                    if (modelRead || shape.length > 65536) throw new IOException("Invalid original Remnant geometry");
                    remnant.accept(shape);
                    modelRead = true;
                    continue;
                }
                if (entry.isDirectory() || !entry.getName().startsWith(root)) continue;
                String path = entry.getName().substring(root.length());
                if (!allowed.contains(path)) continue;
                if (path.contains("..") || path.startsWith("/") || (!path.matches("[a-z0-9_./-]+[.](png|mcmeta|json|lang)")
                        && !path.matches("structures/(chagarothlair|omothol|shoggothlair|temple)/[a-z0-9_]+[.]nbt")
                        && !path.matches("sounds/(remnant/(scream|yes|no)|shadow/death|chants/(cthulhu_1|yog_sothoth_(1|2_1)|hastur_(1|2_1)|sleeping_1|cthugha_1))[.]ogg")
                        && !path.matches("sounds/abyzombie/(idle[1-5]|hurt[1-5]|death)[.]ogg")
                        && !path.matches("models/block/(engraver|cthulhustatue|hasturstatue|jzaharstatue|azathothstatue|nyarlathotepstatue|yogsothothstatue|shubniggurathstatue)[.](obj|mtl)")
                        && !path.equals("models/item/dreadkatana.obj") && !path.equals("models/item/dreadkatana.mtl")))
                    throw new IOException("Invalid resource path: " + path);
                byte[] bytes = zip.readNBytes(16 * 1024 * 1024 + 1);
                total += bytes.length;
                if (bytes.length > 16 * 1024 * 1024 || total > 128 * 1024 * 1024 || entries.put(path, bytes) != null)
                    throw new IOException("Oversized or duplicate resource: " + path);
            }
        }
        if (dialogue != null && !dialogueRead) throw new IOException("Missing original dialogue");
        if (guard != null && !guardRead) throw new IOException("Missing original minion geometry");
        if (remnant != null && !modelRead) throw new IOException("Missing original Remnant geometry");
        if (!entries.keySet().equals(allowed)) throw new IOException("Incomplete original resources in " + root);
        return Map.copyOf(entries);
    }
}
