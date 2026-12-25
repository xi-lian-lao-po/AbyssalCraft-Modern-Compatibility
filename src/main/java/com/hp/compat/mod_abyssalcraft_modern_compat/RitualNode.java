package com.hp.compat.mod_abyssalcraft_modern_compat;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.particles.*;
import net.minecraft.nbt.*;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.*;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;

final class RitualNode extends BlockEntity {
    final boolean center;
    ItemStack item = ItemStack.EMPTY;
    private ItemStack offering = ItemStack.EMPTY;
    private BlockPos altar;
    private int timer;
    private UUID caster, victim;
    private boolean sacrificed;
    private float paid;
    private Rite rite;
    private List<ItemStack> inputs = List.of();
    CompoundTag context = new CompoundTag();

    RitualNode(BlockPos pos, BlockState state) {
        super(Storage.RITUAL.get(), pos, state);
        center = ((RitualBlock)state.getBlock()).center;
    }

    private void visible(ValueOutput out) {
        if (!item.isEmpty()) out.store("Item", ItemStack.OPTIONAL_CODEC, item);
        if (!offering.isEmpty()) out.store("Offering", ItemStack.OPTIONAL_CODEC, offering);
        if (altar != null) out.putLong("AltarPos", altar.asLong());
        if (rite != null) {
            out.putString("Rite", rite.id());
            out.putInt("Cooldown", timer);
        }
    }
    @Override protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        visible(output);
        if (!running()) return;
        if (caster != null) output.store("Caster", UUIDUtil.CODEC, caster);
        if (victim != null) output.store("Victim", UUIDUtil.CODEC, victim);
        output.putBoolean("Sacrificed", sacrificed);
        output.putFloat("Paid", paid);
        output.store("Context", CompoundTag.CODEC, context.copy());
        var stacks = output.list("Inputs", ItemStack.OPTIONAL_CODEC);
        for (var stack : inputs) stacks.add(stack);
    }
    @Override protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        item = input.read("Item", ItemStack.OPTIONAL_CODEC).orElse(ItemStack.EMPTY);
        offering = input.read("Offering", ItemStack.OPTIONAL_CODEC).orElse(ItemStack.EMPTY);
        altar = input.getLong("AltarPos").map(BlockPos::of).orElse(null);
        rite = input.getString("Rite").map(Rite::named).orElse(null);
        timer = input.getIntOr("Cooldown", 0);
        caster = input.read("Caster", UUIDUtil.CODEC).orElse(null);
        victim = input.read("Victim", UUIDUtil.CODEC).orElse(null);
        sacrificed = input.getBooleanOr("Sacrificed", false);
        paid = input.getFloatOr("Paid", 0F);
        context = input.read("Context", CompoundTag.CODEC).orElseGet(CompoundTag::new);
        var loaded = new ArrayList<ItemStack>();
        for (var stack : input.listOrEmpty("Inputs", ItemStack.OPTIONAL_CODEC)) loaded.add(stack);
        inputs = loaded;
    }
    @Override public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        var out = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, registries);
        visible(out);
        return out.buildResult();
    }
    @Override public ClientboundBlockEntityDataPacket getUpdatePacket() { return ClientboundBlockEntityDataPacket.create(this); }
    @Override public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        if (level != null && !level.isClientSide() && !item.isEmpty()) Block.popResource(level, pos, item);
        super.preRemoveSideEffects(pos, state);
    }
    void sync() {
        setChanged();
        if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 2);
    }
    void link(BlockPos pos) {
        if (!pos.equals(altar)) {
            altar = pos.immutable();
            sync();
        }
    }
    boolean running() { return rite != null && timer > 0 && timer < 200; }
    private List<RitualNode> ring() {
        var result = new ArrayList<RitualNode>();
        for (int[] offset : RitualBlock.RING) {
            var pos = worldPosition.offset(offset[0], 0, offset[1]);
            if (!level.hasChunkAt(pos) || !(level.getBlockEntity(pos) instanceof RitualNode node) || node.center) return List.of();
            result.add(node);
        }
        return result;
    }
    void begin(ServerPlayer player, int book) {
        if (!center || running() || !(level instanceof ServerLevel world)) return;
        int tier = RitualBlock.tier(world);
        if (tier < 0 || book < tier) return;
        List<RitualNode> nodes = ring();
        if (nodes.size() != 8) return;
        var stacks = nodes.stream().map(n -> n.item.copy()).toList();
        Rite recipe = Rite.select(world, book, stacks, item);
        if (recipe == null) return;
        Mob sacrifice = null;
        if (recipe.living()) {
            for (Mob mob : world.getEntitiesOfClass(Mob.class, new AABB(worldPosition).inflate(4))) {
                if ((Shoggoth.edible(mob) || mob instanceof Villager) && !EnchantmentsAC.isUndead(mob)
                        && mob.isAlive() && !mob.isBaby()) {
                    sacrifice = mob;
                    break;
                }
            }
            if (sacrifice == null) return;
        }
        context = new CompoundTag();
        if (!recipe.allowed(world, this, player, stacks)) return;
        for (RitualNode node : nodes) {
            node.altar = worldPosition;
            node.offering = node.item;
            if (node.item.isEmpty()) node.item = ItemStack.EMPTY;
            else {
                var remainder = node.item.getCraftingRemainder();
                node.item = remainder == null ? ItemStack.EMPTY : remainder.create();
            }
            node.sync();
        }
        caster = player.getUUID();
        victim = sacrifice == null ? null : sacrifice.getUUID();
        sacrificed = false;
        inputs = stacks;
        rite = recipe;
        timer = 1;
        paid = 0;
        sync();
    }

    private boolean draw(ItemStack stack) {
        if (!(stack.getItem() instanceof PotentialItem.Transporter source) || !source.canDischarge(stack)) return false;
        float stored = source.energy(stack);
        if (stored <= 0) return false;
        float amount = Math.min(stored, rite.cost() / 10F);
        source.store(stack, stored - amount);
        paid += amount;
        return true;
    }
    private void advance(ServerLevel world) {
        if (timer == 1) {
            var chants = AbyssalMobs.RITUAL_CHANTS;
            var chant = chants.get(world.getRandom().nextInt(chants.size())).get();
            for (int i = 0; i < 3; i++) world.playSound(null, worldPosition, chant, SoundSource.PLAYERS, 1, 1);
        }
        if (victim != null && !sacrificed && world.getEntity(victim) instanceof Mob mob) {
            if (mob.isDeadOrDying()) sacrificed = true;
            else if (timer == 1) mob.addEffect(new MobEffectInstance(MobEffects.GLOWING, 200, 0, false, false));
        }
        setChanged();
        if (++timer % 20 != 0) return;
        ServerPlayer player = caster == null ? null : world.getServer().getPlayerList().getPlayer(caster);
        if (player != null && player.level() == world && player.isAlive() && rite.cost() > 0
                && !draw(player.getOffhandItem())) {
            for (var stack : player.getInventory().getNonEquipmentItems()) if (draw(stack)) break;
        }
        if (timer < 200) return;
        if (player != null && player.level() == world && player.isAlive() && Math.round(paid * 10) == rite.cost() * 10
                && (!rite.living() || sacrificed) && inputs.size() == 8) {
            rite.finish(world, this, player, inputs, ring());
        } else Disruptions.trigger(world, worldPosition, world.getRandom().nextInt(7) == 5);
        rite = null;
        timer = 0;
        caster = victim = null;
        paid = 0;
        sacrificed = false;
        inputs = List.of();
        context = new CompoundTag();
        if (!isRemoved()) sync();
    }

    static void tick(Level level, BlockPos pos, BlockState state, RitualNode node) {
        if (node.center) {
            if (!node.running()) return;
            if (level instanceof ServerLevel world) node.advance(world);
            else {
                level.addParticle(ParticleTypes.LAVA, pos.getX() + .5, pos.getY() + 1, pos.getZ() + .5, 0, 0, 0);
                node.timer++;
            }
        } else if (level.isClientSide() && !node.offering.isEmpty() && node.altar != null && level.hasChunkAt(node.altar)
                && level.getBlockEntity(node.altar) instanceof RitualNode target && target.running()) node.particles(target);
    }

    private void particles(RitualNode target) {
        double x = worldPosition.getX() + .5, y = worldPosition.getY() + 1.05, z = worldPosition.getZ() + .5;
        double dx = altar.getX() - worldPosition.getX(), dz = altar.getZ() - worldPosition.getZ();
        double vx = Math.signum(dx) * .5, vz = Math.signum(dz) * .5;
        var particle = new ItemParticleOption(ParticleTypes.ITEM,
                new ItemStackTemplate(offering.typeHolder(), offering.getCount(), offering.getComponentsPatch()));
        switch (target.rite.particle()) {
            case "GLYPHS" -> {
                level.addParticle(ParticleTypes.ENCHANT, x + dx, y + 1, z + dz, dx, .15, dz);
                level.addParticle(ParticleTypes.ENCHANT, x, y + 1, z, 0, .15, 0);
            }
            case "ITEM", "ITEM_SMOKE_COMBO", "SMOKE" -> {
                String type = target.rite.particle();
                if (type.equals("ITEM") || !type.equals("SMOKE") && level.getRandom().nextBoolean())
                    OfferingParticle.emit(offering, x, y - .1, z, vx * .2, vz * .2);
                else level.addParticle(ParticleTypes.LARGE_SMOKE, x, y, z, vx * .5, 0, vz * .5);
            }
            case "SMOKE_PILLARS" -> level.addParticle(ParticleTypes.LARGE_SMOKE, x, y - .05, z, 0, .15, 0);
            case "SPRINKLER" -> {
                int t = (target.timer - 1) % 17 + 1;
                int sx = switch (t) { case 4,6,8 -> 1; case 12,14,16 -> -1; default -> 0; };
                int sz = switch (t) { case 2,4,16 -> 1; case 8,10,12 -> -1; default -> 0; };
                for (int i = 5; i >= 3; i--) level.addParticle(particle, x, y, z, sx * i * .1, .15, sz * i * .1);
            }
            case "PE_STREAM" -> {
                if (target.timer % 20 == 0) for (int i = 0; i < 15; i++)
                    level.addParticle(Storage.STREAM.get(), x + dx * i / 15, y, z + dz * i / 15, dx * .1, .15, dz * .1);
            }
        }
        level.addParticle(Storage.BLUE_FLAME.get(), x, y, z, 0, 0, 0);
        level.addParticle(ParticleTypes.SMOKE, x, y, z, 0, 0, 0);
    }
}
