package com.hp.compat.mod_abyssalcraft_modern_compat;

import java.util.EnumSet;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.Goal;

final class WorshipGoal extends Goal {
    private final Mob mob;
    private BlockPos statue;
    private int ticks;
    WorshipGoal(Mob mob) {
        this.mob = mob;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }
    private boolean trading() { return mob instanceof Remnant merchant && merchant.getTradingPlayer() != null; }
    @Override public boolean canUse() {
        if (mob.getRandom().nextFloat() >= .01F || trading()) return false;
        var at = mob.blockPosition();
        var probe = new BlockPos.MutableBlockPos();
        for (int x = -8; x <= 8; x++) for (int y = -8; y <= 8; y++) for (int z = -8; z <= 8; z++) {
            probe.set(at.getX()+x, at.getY()+y, at.getZ()+z);
            if (mob.level().hasChunkAt(probe) && mob.level().getBlockState(probe).getBlock() instanceof DecorativeStatue) {
                statue = probe.immutable();
                return true;
            }
        }
        return false;
    }
    @Override public void start() {
        var rng = mob.getRandom();
        rng.nextDouble();
        ticks = 20 + rng.nextInt(20);
        mob.getNavigation().moveTo(statue.getX() + (rng.nextBoolean() ? 1 : -1), mob.getY(),
                statue.getZ() + (rng.nextBoolean() ? 1 : -1), .5);
        float pitch = mob instanceof Shoggoth ? (mob.isBaby() ? 1.5F : .8F) : 1 + (rng.nextFloat() - rng.nextFloat()) * .2F;
        mob.playSound(AbyssalMobs.CHANT.get(), 1, pitch);
    }
    @Override public boolean canContinueToUse() { return ticks >= 0 && !trading(); }
    @Override public boolean requiresUpdateEveryTick() { return true; }
    @Override public void tick() {
        ticks--;
        mob.getLookControl().setLookAt(statue.getX(), statue.getY(), statue.getZ(), mob.getHeadRotSpeed(), mob.getMaxHeadXRot());
    }
}
