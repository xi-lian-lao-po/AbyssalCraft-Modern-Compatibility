package com.hp.compat.mod_abyssalcraft_modern_compat;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.*;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import static com.hp.compat.mod_abyssalcraft_modern_compat.StructureData.State;

final class DarklandsPattern {
    private static final State AIR = new State("minecraft:air"), GRASS = new State("minecraft:grass_block");
    private static final State STONE = ac("darkstone_brick"), RANDOM = ac("darkstone_brick"), GLOW = ac("dsglow"),
            CHISELED = ac("chiseled_darkstone_brick"), COBBLE = ac("darkstone_cobble"), MONO = ac("monolithstone"),
            OOZE = new State(Catalog.PREFIX+"shoggothblock", Map.of("layers","8"));
    private static final Map<Variant,Pattern> CACHE = new ConcurrentHashMap<>();
    private static State ac(String name) { return new State(Catalog.PREFIX+name); }
    private record Variant(int id, boolean grass, boolean slabs, boolean cobbleSlabs, boolean stairs, boolean walls,
                           boolean cobbleStairs, boolean dreadStairs) {}
    private record Step(BlockPos point, State state, int choice) {}
    private record Pattern(CompoundTag data, BlockPos min) {}
    private final List<Step> steps = new ArrayList<>();
    private final List<DarklandsLayouts.Offset> offsets;
    private final Variant v;
    private final State slab, cobbleSlab, wall;
    private int i,j,k;

    private DarklandsPattern(Variant variant) {
        v = variant;
        slab = v.slabs ? ac("darkbrickslab1") : AIR;
        cobbleSlab = v.cobbleSlabs ? ac("darkcobbleslab1") : AIR;
        wall = v.walls ? ac("dscwall") : AIR;
        var layout = DarklandsLayouts.get(v.id);
        offsets = layout.offsets();
        switch (v.id) {
            case 0,1,3 -> {
                for (var fixed : layout.fixed()) {
                    boolean enabled = switch (fixed.option()) {
                        case "" -> true;
                        case "darkstone_brick_slab" -> v.slabs;
                        case "darkstone_brick_stairs" -> v.stairs;
                        case "dreadstone_brick_stairs" -> v.dreadStairs;
                        default -> throw new IllegalArgumentException(fixed.option());
                    };
                    if (enabled) steps.add(new Step(fixed.point(),fixed.state(),fixed.choice()));
                }
            }
            case 2 -> arch();
            case 4 -> circleGrounds();
            case 5 -> shrine();
            case 6 -> pillars();
            case 7 -> pillarGrounds();
            case 8 -> elevated();
            case 9 -> large();
            default -> throw new IllegalArgumentException("Unknown darklands structure");
        }
    }
    private void block(int index, State state) {
        steps.add(new Step(offsets.get(index).at(i,j,k),state,state == RANDOM ? 1 : 0));
    }
    private void pair(int index, State state) {
        block(index,state);
        block(index+1,state);
    }
    private void stairs(int index, String type, boolean inverted) {
        int facing = (j>0 ? 1 : 0) + (inverted ? 4 : 0);
        block(index, State.stairs(Catalog.PREFIX+type, facing));
        block(index+1, State.stairs(Catalog.PREFIX+type, facing+2));
    }
    // 保留原始写入顺序，包括镜像循环重复写的格子，否则后续随机裂砖和雕像会发生偏移。
    private Pattern bake() {
        var ordered = new LinkedHashMap<State,Integer>();
        ListTag blocks = new ListTag(), palette = new ListTag();
        int x = Integer.MAX_VALUE,y = x,z = x,mx = Integer.MIN_VALUE,my = mx,mz = mx;
        for (var step : steps) {
            var p = step.point;
            x = Math.min(x,p.getX()); y = Math.min(y,p.getY()); z = Math.min(z,p.getZ());
            mx = Math.max(mx,p.getX()); my = Math.max(my,p.getY()); mz = Math.max(mz,p.getZ());
        }
        for (var step : steps) {
            var entry = new CompoundTag();
            var point = step.point;
            entry.put("pos", StructureData.xyz(point.getX()-x,point.getY()-y,point.getZ()-z));
            entry.putInt("state",ordered.computeIfAbsent(step.state, key -> ordered.size()));
            if (step.choice != 0) entry.putInt("choice",step.choice);
            blocks.add(entry);
        }
        for (State state : ordered.keySet()) palette.add(state.nbt());
        var data = new CompoundTag();
        data.putInt("DataVersion",3465);
        data.put("size",StructureData.xyz(mx-x+1,my-y+1,mz-z+1));
        data.put("palette",palette);
        data.put("blocks",blocks);
        data.put("entities",new ListTag());
        return new Pattern(data,new BlockPos(x,y,z));
    }
    static void generate(int id, WorldGenLevel world, RandomSource rng, BlockPos base) {
        var variant = new Variant(id,id==2 && world.getBlockState(base).is(Blocks.GRASS_BLOCK),
                ModuleOption.enabled("darkstone_brick_slab"),ModuleOption.enabled("darkstone_cobblestone_slab"),
                ModuleOption.enabled("darkstone_brick_stairs"),ModuleOption.enabled("darkstone_cobblestone_wall"),
                ModuleOption.enabled("darkstone_cobblestone_stairs"),ModuleOption.enabled("dreadstone_brick_stairs"));
        var pattern = CACHE.computeIfAbsent(variant, key -> new DarklandsPattern(key).bake());
        var palette = new ArrayList<BlockState>();
        var lookup = world.registryAccess().lookupOrThrow(Registries.BLOCK);
        for (var raw : pattern.data.getListOrEmpty("palette")) {
            if (raw instanceof CompoundTag compound) palette.add(NbtUtils.readBlockState(lookup, compound));
        }
        var start = base.offset(pattern.min);
        for (var raw : pattern.data.getListOrEmpty("blocks")) {
            if (!(raw instanceof CompoundTag entry)) continue;
            ListTag pos = entry.getListOrEmpty("pos");
            var at = start.offset(pos.getIntOr(0, 0), pos.getIntOr(1, 0), pos.getIntOr(2, 0));
            var state = palette.get(entry.getIntOr("state", 0));
            state = switch (entry.getIntOr("choice", 0)) {
                case 1 -> rng.nextFloat() < .2 ? Vegetation.block("cracked_darkstone_brick").defaultBlockState() : state;
                case 2 -> rng.nextBoolean() ? state : Blocks.BOOKSHELF.defaultBlockState();
                case 3 -> rng.nextBoolean() ? state : Blocks.ENCHANTING_TABLE.defaultBlockState();
                default -> state;
            };
            world.setBlock(at,state,2);
            if (state.getBlock() instanceof StairBlock || state.getBlock() instanceof WallBlock)
                world.getChunk(at).markPosForPostprocessing(at);
        }
        int height = switch (id) { case 5 -> 0; case 6 -> 2; case 8,9 -> 3; default -> -1; };
        if (height >= 0 && rng.nextFloat() < .3F) {
            var pos = base.above(height);
            world.setBlock(pos,Vegetation.block("monolithpillar").defaultBlockState(),2);
            String statue = Catalog.LEGACY.get("statue/"+rng.nextInt(7));
            world.setBlock(pos.above(),Vegetation.block(statue).defaultBlockState()
                    .setValue(HorizontalDirectionalBlock.FACING, Direction.from2DDataValue(rng.nextInt(3))),2);
        }
    }
    private void arch() {
        for (i=-3;i<=3;i++) for (j=-4;j<=4;j++) {
            int a = Math.abs(i), b = Math.abs(j);
            if (j == -3 || j == 3 && a < 3) for (k=0;k<4;k++) pair(0,AIR);
            if (j == -2 || j == 2 && a >= 2) for (k=0;k<4;k++) pair(2,AIR);
            if (b==4 && a<3 && v.grass) pair(4,GRASS);
            if (b==3) {
                if (v.grass) pair(6,a==3?GRASS:RANDOM);
                else if (a!=3) pair(8,RANDOM);
            }
            if (b<3) block(10,RANDOM);
            if (b==2 && a<2) {
                k=0;
                if (i==0 && v.stairs) stairs(11,"dbstairs",false);
                else pair(11,GLOW);
                k=1;
                pair(13,i==0?AIR:slab);
                k=2;
                if (v.stairs) {
                    if (i==0) pair(15,v.slabs ? new State(Catalog.PREFIX+"darkbrickslab1",Map.of("type","top")) : AIR);
                    else stairs(15,"dbstairs",true);
                }
                k=3;
                pair(17,slab);
            }
            if (a<2 && b<2) for (k=0;k<4;k++) block(19,k==1 && (i==0 ^ j==0) ? CHISELED : k==3 ? slab : RANDOM);
        }
    }
    private void altars(int index, int height) {
        steps.add(new Step(new BlockPos(0,height,0),COBBLE,0));
        for (int n=index;n<index+8;n++) block(n,COBBLE);
        for (i=0;i<4-height;i++) for (int n=index+8;n<index+16;n++)
            block(n,i==1 ? height==2 ? GLOW : CHISELED : RANDOM);
    }
    private void circleGrounds() {
        for (i=-4;i<=4;i++) for (j=-6;j<=6;j++) {
            int a = Math.abs(i), b = Math.abs(j);
            for (k=0;k<2;k++) {
                if (b==6 && a<2) pair(0,AIR);
                if (b==5 && a<4) pair(2,AIR);
                if (b<5) pair(4,AIR);
            }
            if (b==6 && a<2) pair(6,slab);
            if (b==5 && a<4) pair(8,a<2?RANDOM:slab);
            if (b==4) pair(10,a==4?slab:a<2?COBBLE:RANDOM);
            if (b<4 && a<4) pair(12,COBBLE);
        }
        altars(14,2);
    }
    private void shrine() {
        for (i=-4;i<=4;i++) for (j=-6;j<=6;j++) {
            int a = Math.abs(i), b = Math.abs(j);
            if (b==6 && a<2) pair(0,AIR);
            if (b==5 && a<4) pair(2,AIR);
            if (b==3 || b==4) pair(4,AIR);
            if (b==6 && a<2) pair(6,STONE);
            if (b==5 && a<4) pair(8,a<2?cobbleSlab:STONE);
            if (b==4) {
                if (a<2) pair(10,COBBLE);
                pair(12,a==4?STONE:a<2?AIR:cobbleSlab);
            }
            if (b==3 && a<4) {
                pair(14,a<2?STONE:COBBLE);
                pair(16,a<2?slab:AIR);
                if (i==0) for (k=0;k<2;k++) pair(18,k==1?CHISELED:STONE);
            }
            if (b==2 && a<3) {
                pair(20,a<2?OOZE:STONE);
                pair(22,a<2?AIR:STONE);
                for (k=0;k<2;k++) pair(24,a<2?AIR:k==1?CHISELED:STONE);
            }
            if (b<2 && a<2) for (k=-1;k<2;k++) block(26,k==-1?OOZE:AIR);
        }
    }
    private void pillars() {
        for (i=-3;i<=3;i++) for (j=-5;j<=5;j++) {
            int a = Math.abs(i), b = Math.abs(j);
            for (k=0;k<4;k++) {
                if (b==5 && a<3) pair(0,AIR);
                if (b==4) pair(2,AIR);
                if (b<3 && a<3) pair(4,AIR);
            }
            if (b==5 && a<3) pair(6,slab);
            if (b==4) {
                pair(8,a<3?RANDOM:slab);
                if (a<3) pair(10,slab);
                if (i==0) for (k=0;k<3;k++) pair(12,k==1?CHISELED:RANDOM);
            }
            if (b==3) {
                for (k=1;k<6;k++) pair(14,k==1?RANDOM:a>1 && k==5?slab:AIR);
                if (a==3) for (k=0;k<3;k++) pair(16,k==1?CHISELED:RANDOM);
            }
            if (b==2) pair(18,a<2?MONO:RANDOM);
            if (a<2 && b<2) block(20,OOZE);
        }
    }
    private void pillarGrounds() {
        for (i=-3;i<=3;i++) for (j=-5;j<=5;j++) {
            int a = Math.abs(i), b = Math.abs(j);
            for (k=0;k<4;k++) {
                if (b==5 && a<2) pair(0,AIR);
                if (b<5) pair(2,AIR);
            }
            if (b==5 && a<2) { pair(4,RANDOM); pair(6,slab); }
            if (b==4) {
                pair(8,RANDOM);
                if (i!=0) pair(10,slab);
            }
            if (b<4) {
                pair(12,RANDOM);
                if (b==3 && a==3) pair(14,slab);
            }
        }
        altars(16,1);
    }
    private void elevated() {
        for (i=-2;i<=2;i++) for (j=-4;j<=4;j++) {
            int a = Math.abs(i), b = Math.abs(j);
            if (b<3 && a<2) for (k=1;k<7;k++) if (k!=2) pair(0,AIR);
            if (b==4 && a<2 && v.cobbleStairs) stairs(2,"dcstairs",false);
            if (b==3 && a<2) {
                pair(4,COBBLE);
                if (v.cobbleStairs) stairs(6,"dcstairs",false);
            }
            if (b==2) for (k=1;k<7;k++) {
                if (a==2) pair(8,wall);
                if (k==2 && a<2) pair(10,MONO);
                if (k==6) pair(12,slab);
            }
            if (b<2 && a<2) block(14,OOZE);
        }
    }
    private void large() {
        for (i=-3;i<=3;i++) for (j=-5;j<=5;j++) {
            int a = Math.abs(i), b = Math.abs(j);
            if (j==-4 || j==4 && a<2) for (k=1;k<4;k++) pair(0,AIR);
            if (b<4 && a<3) for (k=1;k<10;k++) {
                if (k>6) { if (a<2) pair(2,AIR); }
                else if (k!=2) pair(4,AIR);
            }
            if (b==5 && a<2 && v.cobbleStairs) stairs(6,"dcstairs",false);
            if (b==4 && a<2) {
                pair(8,COBBLE);
                if (v.cobbleStairs) stairs(10,"dcstairs",false);
                pair(12,slab);
            }
            if (b==3) {
                if (a<3) {
                    pair(14,COBBLE);
                    if (a<2) pair(16,slab);
                    if (i==0) for (k=1;k<3;k++) pair(18,wall);
                } else for (k=1;k<6;k++) pair(20,wall);
                pair(22,i==0?COBBLE:slab);
            }
            if (b==2 && a<3) {
                pair(24,a<2?MONO:COBBLE);
                for (k=0;k<4;k++) {
                    if (k<3) { if (a>=2) pair(26,k==0?COBBLE:wall); }
                    else if (i!=0) pair(28,slab);
                }
            }
            if (b<2 && a<2) block(30,OOZE);
        }
    }
}
