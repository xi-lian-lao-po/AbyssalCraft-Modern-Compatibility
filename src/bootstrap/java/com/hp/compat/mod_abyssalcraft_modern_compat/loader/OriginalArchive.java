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

    public record HouseData(byte[] building, byte[] trigger, byte[] monolith, Map<String, byte[]> mines, Map<String, byte[]> strongholds, Map<String, byte[]> ruins, Map<String, byte[]> sites) {}

    // 结构数据使用校验后的快照。结构类的字节只交给静态数据解析器，不进入资源包和游戏类路径。
    private static HouseData readHouse(byte[] snapshot) throws IOException {
        byte[] building = null, trigger = null, monolith = null;
        Map<String, byte[]> mines = new HashMap<>();
        Map<String, byte[]> strongholds = new HashMap<>();
        Map<String, byte[]> ruins = new HashMap<>();
        var siteNames = java.util.Set.of("BasicStructure", "TotemPoleStructure", "ArchwayStructure");
        String siteRoot = "com/shinoow/abyssalcraft/common/structures/pe/";
        Map<String, byte[]> sites = new HashMap<>();
        String wasteRoot = "com/shinoow/abyssalcraft/common/structures/abyss/";
        String ruinRoot = "com/shinoow/abyssalcraft/common/structures/overworld/";
        var names = java.util.Set.of("AChouse1", "AChouse2", "ACscion1", "ACscion2", "StructureRitualGrounds",
                "StructureCircularShrine", "StructureCircularShrineColumns", "StructureRitualGroundsColumns",
                "StructureElevatedShrine", "StructureElevatedShrineLarge");
        String vaultRoot = "com/shinoow/abyssalcraft/common/structures/abyss/stronghold/StructureAbyStrongholdPieces$";
        var components = java.util.Set.of("Stronghold", "Stairs", "Straight", "PortalRoom", "ChestCorridor", "RoomCrossing",
                "StairsStraight", "Prison", "LeftTurn", "RightTurn", "Crossing", "Corridor");
        String mineRoot = "com/shinoow/abyssalcraft/common/structures/dreadlands/mineshaft/StructureDreadlandsMinePieces$";
        try (var zip = new ZipInputStream(new ByteArrayInputStream(snapshot))) {
            for (ZipEntry entry; (entry = zip.getNextEntry()) != null;) {
                switch (entry.getName()) {
                    case "com/shinoow/abyssalcraft/common/structures/StructureHouse.class" -> building = zip.readNBytes(262145);
                    case "com/shinoow/abyssalcraft/common/world/gen/WorldGenShoggothMonolith.class" -> monolith = zip.readNBytes(16385);
                    case "com/shinoow/abyssalcraft/common/blocks/BlockHouse.class" -> trigger = zip.readNBytes(32769);
                }
                if (entry.getName().startsWith(siteRoot) && entry.getName().endsWith(".class")) {
                    String name = entry.getName().substring(siteRoot.length(), entry.getName().length() - 6);
                    if (siteNames.contains(name)) {
                        byte[] bytes = zip.readNBytes(32769);
                        if (bytes.length > 32768 || sites.put(name, bytes) != null) throw new IOException("Invalid shrine " + name);
                    }
                }
                if (entry.getName().equals(wasteRoot + "Abyruin.class") || entry.getName().equals(wasteRoot + "Chains.class")) {
                    String name = entry.getName().substring(wasteRoot.length(), entry.getName().length() - 6);
                    byte[] bytes = zip.readNBytes(32769);
                    if (bytes.length > 32768 || ruins.put(name,bytes) != null) throw new IOException("Invalid wasteland ruin " + name);
                }
                if (entry.getName().startsWith(ruinRoot) && entry.getName().endsWith(".class")) {
                    String name = entry.getName().substring(ruinRoot.length(), entry.getName().length() - 6);
                    if (names.contains(name)) {
                        byte[] bytes = zip.readNBytes(32769);
                        if (bytes.length > 32768 || ruins.put(name,bytes) != null) throw new IOException("Invalid ruin " + name);
                    }
                }
                if (entry.getName().startsWith(vaultRoot) && entry.getName().endsWith(".class")) {
                    String name = entry.getName().substring(vaultRoot.length(), entry.getName().length() - 6);
                    if (components.contains(name)) {
                        byte[] bytes = zip.readNBytes(32769);
                        if (bytes.length > 32768 || strongholds.put(name, bytes) != null)
                            throw new IOException("Invalid stronghold piece " + name);
                    }
                }
                if (entry.getName().startsWith(mineRoot)) {
                    String suffix = entry.getName().substring(mineRoot.length());
                    if (java.util.Set.of("Cross.class", "Room.class", "Stairs.class", "Corridor.class").contains(suffix)) {
                        byte[] bytes = zip.readNBytes(32769);
                        if (bytes.length > 32768 || mines.put(suffix.substring(0, suffix.length() - 6), bytes) != null)
                            throw new IOException("Invalid mine piece " + suffix);
                    }
                }
                if (building != null && trigger != null && monolith != null && mines.size() == 4 && strongholds.size() == components.size() && ruins.size() == names.size() + 2 && sites.size() == siteNames.size()) break;
            }
        }
        if (building == null || trigger == null || building.length > 262144 || trigger.length > 32768 || monolith == null || monolith.length > 16384)
            throw new IOException("Invalid original house structure data");
        if (mines.size() != 4) throw new IOException("Missing mineshaft layout");
        if (strongholds.size() != components.size()) throw new IOException("Missing stronghold layout");
        if (sites.size() != siteNames.size()) throw new IOException("Missing shrines");
        if (ruins.size() != names.size() + 2) throw new IOException("Missing ruins");
        return new HouseData(building, trigger, monolith, Map.copyOf(mines), Map.copyOf(strongholds), Map.copyOf(ruins), Map.copyOf(sites));
    }

    // 1.12.2 的配方也存放在 assets，下游仅接收本期明确列出的路径。
    public static Map<String, byte[]> open(Path mods, java.util.Set<String> allowed) throws IOException {
        return open(mods, allowed, null);
    }

    public static Map<String, byte[]> open(Path mods, java.util.Set<String> allowed,
            java.util.function.Consumer<HouseData> houses) throws IOException {
        return open(mods, allowed, houses, null, null);
    }

    public static Map<String, byte[]> open(Path mods, java.util.Set<String> allowed,
            java.util.function.Consumer<HouseData> houses, java.util.function.Consumer<byte[]> dialogue,
            java.util.function.BiConsumer<String, byte[]> models) throws IOException {
        byte[] snapshot = verify(mods);
        boolean dialogueRead = false;
        // 仅客户端按精确名单提取几何参数和界面文本。类文件始终与资源包条目分开。
        var pending = new HashMap<String, String>();
        if (models != null) {
            pending.put("com/shinoow/abyssalcraft/common/blocks/tile/TileEntityMaterializer.class", "TileEntityMaterializer");
            pending.put("com/shinoow/abyssalcraft/client/model/block/ModelDGhead.class", "ModelDGhead");
            for (String name : java.util.List.of("ModelShubOffspring", "ModelLesserShoggoth", "ModelJzahar", "ModelRemnant", "ModelGatekeeperMinion", "ModelShadowCreature",
                    "ModelShadowMonster", "ModelShadowBeast", "ModelDG", "ModelDGArmor", "ModelSkeletonGoliath", "ModelSacthoth", "ModelChagarothFist", "ModelChagarothSpawn", "ModelDreadSpawn", "ModelChagaroth", "ModelDreadling"))
                pending.put("com/shinoow/abyssalcraft/client/model/entity/" + name + ".class", name);
        }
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
                String model = pending.remove(entry.getName());
                if (model != null) {
                    byte[] raw = zip.readNBytes(65537);
                    if (raw.length > 65536) throw new IOException("Oversized geometry " + model);
                    models.accept(model, raw);
                    continue;
                }
                if (entry.isDirectory() || !entry.getName().startsWith(root)) continue;
                String path = entry.getName().substring(root.length());
                if (!allowed.contains(path)) continue;
                if (path.contains("..") || path.startsWith("/") || (!path.matches("[a-z0-9_./-]+[.](png|mcmeta|json|lang)")
                        && !path.equals("textures/model/boss/j'zahar.png")
                        && !path.matches("structures/(chagarothlair|omothol|shoggothlair|temple)/[a-z0-9_]+[.]nbt")
                        && !path.matches("sounds/(jzahar/(charge|blast|shout|earthquake|implosion|black_hole)|shoggoth/(idle[1-5]|hurt[1-5]|death)|antiplayer/hurt|golem/(idle1|hit[12]|death)|dreadspawn/(idle[1-5]|hurt[1-5]|death)|dreadguard/(idle[1-3]|hit[1-4]|death|barf)|remnant/(scream|yes|no)|ghoul/((pete|wilson|orange)/idle[1-3]|normal/idle[1-5]|hurt[1-5]|death)|shadow/(death|hurt[1-3]|sacthoth/death)|chants/(cthulhu_1|yog_sothoth_(1|2_1)|hastur_(1|2_1)|sleeping_1|cthugha_1))[.]ogg")
                        && !path.matches("sounds/abyzombie/(idle[1-5]|hurt[1-5]|death)[.]ogg")
                        && !path.matches("models/block/(dreadaltarbottom|dreadaltartop|odb|engraver|cthulhustatue|hasturstatue|jzaharstatue|azathothstatue|nyarlathotepstatue|yogsothothstatue|shubniggurathstatue)[.](obj|mtl)")
                        && !path.equals("models/item/staff.obj") && !path.equals("models/item/staff.mtl")
                        && !path.equals("models/item/staff2.obj") && !path.equals("models/item/staff2.mtl")
                        && !path.equals("models/item/cudgel.obj") && !path.equals("models/item/cudgel.mtl")
                        && !path.equals("models/item/dreadkatana.obj") && !path.equals("models/item/dreadkatana.mtl")))
                    throw new IOException("Invalid resource path: " + path);
                byte[] bytes = zip.readNBytes(16 * 1024 * 1024 + 1);
                total += bytes.length;
                if (bytes.length > 16 * 1024 * 1024 || total > 128 * 1024 * 1024 || entries.put(path, bytes) != null)
                    throw new IOException("Oversized or duplicate resource: " + path);
            }
        }
        if (dialogue != null && !dialogueRead) throw new IOException("Missing original dialogue");
        if (!pending.isEmpty()) throw new IOException("Missing models " + pending.values());
        if (!entries.keySet().equals(allowed)) throw new IOException("Incomplete original resources in " + root);
        return Map.copyOf(entries);
    }
}
