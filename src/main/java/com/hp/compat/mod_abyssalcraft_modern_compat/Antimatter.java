package com.hp.compat.mod_abyssalcraft_modern_compat;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.*;
import net.minecraft.world.*;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ambient.Bat;
import net.minecraft.world.entity.ai.goal.*;
import net.minecraft.world.entity.animal.*;
import net.minecraft.world.entity.monster.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.event.ForgeEventFactory;

final class Antimatter {
    static boolean collide(Mob source, Entity other, Class<? extends LivingEntity> opposite) {
        if (!(source.level() instanceof ServerLevel world) || !opposite.isInstance(other)
                || !source.isAlive() || !other.isAlive() || Afflictions.listed((LivingEntity)other, "anti_entities")) return false;
        boolean terrain = ForgeEventFactory.getMobGriefingEvent(world, source);
        if (SurfaceOres.NUCLEAR_ANTI.get()) DeathbombQueue.annihilate(world, source, terrain);
        else world.explode(source, source.getX(), source.getY(), source.getZ(), 5,
                terrain ? Level.ExplosionInteraction.MOB : Level.ExplosionInteraction.NONE);
        source.discard();
        return true;
    }

    static void convert(LivingEntity victim) {
        if (!(victim.level() instanceof ServerLevel world)) return;
        String name;
        if (victim instanceof WarpedAnimal animal && animal.demon && animal.species != WarpedAnimal.Species.SHEEP)
            name = animal.species.name().toLowerCase(java.util.Locale.ROOT);
        else if (victim instanceof Bat) name = "bat";
        else if (victim instanceof Chicken) name = "chicken";
        else if (victim instanceof Pig) name = "pig";
        else if (victim instanceof Cow) name = "cow";
        else if (victim instanceof AbyssalZombie) name = "abyssalzombie";
        else if (victim instanceof DepthsGhoul) name = "ghoul";
        else if (victim instanceof Zombie) name = "zombie";
        else if (victim instanceof Creeper) name = "creeper";
        else if (victim instanceof Skeleton) name = "skeleton";
        else if (victim instanceof Spider) name = "spider";
        else if (victim instanceof Player) name = "player";
        else return;
        var type = EntityType.byString(Catalog.PREFIX + "anti" + name).orElse(null);
        if (type == null || !(type.create(world, null, null, victim.blockPosition(), MobSpawnType.CONVERSION, false, false) instanceof Mob mob)) return;
        mob.copyPosition(victim);
        if (victim instanceof Player player) {
            var text = player.getName().getString();
            var inverted = new StringBuilder(text.length());
            for (int i = 0; i < text.length(); i++) {
                char reverse = text.charAt(text.length() - i - 1);
                inverted.append(Character.isUpperCase(text.charAt(i)) ? Character.toUpperCase(reverse) : Character.toLowerCase(reverse));
            }
            mob.setCustomName(Component.literal(inverted.toString()));
            mob.setPersistenceRequired();
        }
        world.addFreshEntityWithPassengers(mob);
    }

    static final class Flying extends Bat {
        Flying(EntityType<? extends Bat> type, Level world) { super(type, world); }
        @Override protected void pushEntities() {
            if (level().isClientSide || !isAlive()) return;
            for (var bat : level().getEntitiesOfClass(Bat.class, getBoundingBox(), e -> e != this && e.isAlive()))
                if (Antimatter.collide(this, bat, Bat.class)) return;
        }
    }

    static final class Hen extends Chicken {
        Hen(EntityType<? extends Chicken> type, Level world) { super(type, world); }
        @Override protected void registerGoals() {
            goalSelector.addGoal(0, new FloatGoal(this));
            goalSelector.addGoal(1, new PanicGoal(this, 1.4));
            goalSelector.addGoal(2, new BreedGoal(this, 1));
            goalSelector.addGoal(3, new TemptGoal(this, 1, Ingredient.of(Items.WHEAT_SEEDS), false));
            goalSelector.addGoal(4, new FollowParentGoal(this, 1.1));
            goalSelector.addGoal(5, new RandomStrollGoal(this, 1));
            goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 6));
            goalSelector.addGoal(7, new RandomLookAroundGoal(this));
        }
        @Override public Hen getBreedOffspring(ServerLevel world, AgeableMob mate) { return AbyssalMobs.ANTI_CHICKEN.get().create(world); }
        @Override protected void doPush(Entity other) { if (!Antimatter.collide(this, other, Chicken.class)) super.doPush(other); }
    }

    static final class Bovine extends Cow {
        Bovine(EntityType<? extends Cow> type, Level world) { super(type, world); }
        @Override protected void registerGoals() {
            goalSelector.addGoal(0, new FloatGoal(this));
            goalSelector.addGoal(1, new PanicGoal(this, 2));
            goalSelector.addGoal(2, new BreedGoal(this, 1));
            goalSelector.addGoal(3, new TemptGoal(this, 1.25, Ingredient.of(Items.WHEAT), false));
            goalSelector.addGoal(4, new FollowParentGoal(this, 1.25));
            goalSelector.addGoal(5, new RandomStrollGoal(this, 1));
            goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 6));
            goalSelector.addGoal(7, new RandomLookAroundGoal(this));
        }
        @Override public InteractionResult mobInteract(Player player, InteractionHand hand) {
            var stack = player.getItemInHand(hand);
            if (!stack.is(Items.BUCKET) || isBaby()) return super.mobInteract(player, hand);
            if (player.getAbilities().instabuild) return InteractionResult.PASS;
            player.playSound(SoundEvents.COW_MILK, 1, 1);
            player.setItemInHand(hand, ItemUtils.createFilledResult(stack, player, new ItemStack(Materials.items.get("antiwater").get())));
            return InteractionResult.sidedSuccess(level().isClientSide);
        }
        @Override public Bovine getBreedOffspring(ServerLevel world, AgeableMob mate) { return AbyssalMobs.ANTI_COW.get().create(world); }
        @Override protected void doPush(Entity other) { if (!Antimatter.collide(this, other, Cow.class)) super.doPush(other); }
    }

    static final class Swine extends Animal {
        Swine(EntityType<? extends Animal> type, Level world) { super(type, world); }
        @Override protected void registerGoals() {
            goalSelector.addGoal(0, new FloatGoal(this));
            goalSelector.addGoal(1, new PanicGoal(this, 1.25));
            goalSelector.addGoal(3, new BreedGoal(this, 1));
            goalSelector.addGoal(4, new TemptGoal(this, 1.2, Ingredient.of(Items.CARROT_ON_A_STICK), false));
            goalSelector.addGoal(4, new TemptGoal(this, 1.2, Ingredient.of(Items.CARROT), false));
            goalSelector.addGoal(5, new FollowParentGoal(this, 1.1));
            goalSelector.addGoal(6, new RandomStrollGoal(this, 1));
            goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 6));
            goalSelector.addGoal(8, new RandomLookAroundGoal(this));
        }
        @Override public boolean isFood(ItemStack stack) { return stack.is(Items.CARROT); }
        @Override protected SoundEvent getAmbientSound() { return SoundEvents.PIG_AMBIENT; }
        @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.PIG_HURT; }
        @Override protected SoundEvent getDeathSound() { return SoundEvents.PIG_DEATH; }
        @Override protected void playStepSound(BlockPos pos, BlockState state) { playSound(SoundEvents.PIG_STEP, .15F, 1); }
        @Override public Swine getBreedOffspring(ServerLevel world, AgeableMob mate) { return AbyssalMobs.ANTI_PIG.get().create(world); }
        @Override protected void doPush(Entity other) { if (!Antimatter.collide(this, other, Pig.class)) super.doPush(other); }
    }
}
