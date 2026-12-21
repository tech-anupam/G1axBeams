package dev.g1ax.entity;

import dev.g1ax.strike.StrikeLoot;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.ai.goal.ActiveTargetGoal;
import net.minecraft.entity.ai.goal.LookAroundGoal;
import net.minecraft.entity.ai.goal.LookAtEntityGoal;
import net.minecraft.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.entity.ai.goal.WanderAroundFarGoal;
import net.minecraft.entity.attribute.DefaultAttributeContainer;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.boss.BossBar;
import net.minecraft.entity.boss.ServerBossBar;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.mob.HostileEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

public class SukunaBossEntity extends HostileEntity {
	private final ServerBossBar bossBar = new ServerBossBar(
		Text.literal("Ryomen Sukuna").formatted(Formatting.DARK_RED, Formatting.BOLD),
		BossBar.Color.RED,
		BossBar.Style.NOTCHED_10
	);
	private int slashCooldown = 40;

	public SukunaBossEntity(EntityType<? extends HostileEntity> entityType, World world) {
		super(entityType, world);
		this.experiencePoints = 250;
		this.setCustomName(Text.literal("Ryomen Sukuna").formatted(Formatting.DARK_RED, Formatting.BOLD));
		this.setCustomNameVisible(true);
		this.setPersistent();
	}

	public static DefaultAttributeContainer.Builder createBossAttributes() {
		return HostileEntity.createHostileAttributes()
			.add(EntityAttributes.MAX_HEALTH, 220.0)
			.add(EntityAttributes.ATTACK_DAMAGE, 10.0)
			.add(EntityAttributes.MOVEMENT_SPEED, 0.32)
			.add(EntityAttributes.FOLLOW_RANGE, 56.0)
			.add(EntityAttributes.ARMOR, 8.0)
			.add(EntityAttributes.KNOCKBACK_RESISTANCE, 0.65);
	}

	@Override
	protected void initGoals() {
		this.goalSelector.add(2, new MeleeAttackGoal(this, 1.25, true));
		this.goalSelector.add(6, new WanderAroundFarGoal(this, 0.8));
		this.goalSelector.add(7, new LookAtEntityGoal(this, PlayerEntity.class, 24.0f));
		this.goalSelector.add(8, new LookAroundGoal(this));
		this.targetSelector.add(1, new ActiveTargetGoal<>(this, PlayerEntity.class, true));
	}

	@Override
	protected void mobTick(ServerWorld world) {
		super.mobTick(world);
		this.bossBar.setPercent(Math.max(0.0f, this.getHealth() / this.getMaxHealth()));
		if (slashCooldown > 0) {
			slashCooldown--;
		}
		LivingEntity target = this.getTarget();
		if (target != null && target.isAlive() && slashCooldown <= 0 && this.squaredDistanceTo(target) <= 34.0 * 34.0) {
			boolean enraged = this.getHealth() < this.getMaxHealth() * 0.5f;
			slashCooldown = enraged ? 32 : 54;
			Vec3d from = this.getEntityPos().add(0.0, 2.5, 0.0);
			Vec3d to = target.getEntityPos().add(0.0, 1.1, 0.0);
			Vec3d delta = to.subtract(from);
			int steps = 20;
			for (int i = 1; i <= steps; i++) {
				Vec3d p = from.add(delta.multiply(i / (double) steps));
				world.spawnParticles(ParticleTypes.SWEEP_ATTACK, p.x, p.y, p.z, enraged ? 2 : 1, 0.25, 0.25, 0.25, 0.0);
				world.spawnParticles(ParticleTypes.FLAME, p.x, p.y, p.z, enraged ? 3 : 2, 0.3, 0.3, 0.3, 0.05);
				if (enraged && i % 2 == 0) {
					world.spawnParticles(ParticleTypes.SOUL, p.x, p.y, p.z, 1, 0.3, 0.3, 0.3, 0.06);
				}
			}
			world.playSound(null, target.getX(), target.getY(), target.getZ(), SoundEvents.ENTITY_WARDEN_SONIC_BOOM, SoundCategory.HOSTILE, 3.5f, enraged ? 1.85f : 1.55f);
			if (enraged) {
				world.playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.ENTITY_GHAST_SCREAM, SoundCategory.HOSTILE, 2.8f, 0.45f);
				world.spawnParticles(ParticleTypes.CRIMSON_SPORE, this.getX(), this.getY() + 2.0, this.getZ(), 24, 3.0, 2.5, 3.0, 0.2);
			}
			if (!(target instanceof PlayerEntity p && (p.isCreative() || p.isSpectator()))) {
				target.damage(world, world.getDamageSources().mobAttack(this), enraged ? 13.0f : 9.0f);
			}
		}
	}

	@Override
	public void onStartedTrackingBy(ServerPlayerEntity player) {
		super.onStartedTrackingBy(player);
		this.bossBar.addPlayer(player);
	}

	@Override
	public void onStoppedTrackingBy(ServerPlayerEntity player) {
		super.onStoppedTrackingBy(player);
		this.bossBar.removePlayer(player);
	}

	@Override
	public void onDeath(DamageSource damageSource) {
		super.onDeath(damageSource);
		if (this.getEntityWorld() instanceof ServerWorld sw) {
			this.bossBar.clearPlayers();
			if (sw.random.nextFloat() < 0.25f) {
				dropStack(sw, StrikeLoot.createSukunaDrop(sw));
			}
			dropStack(sw, StrikeLoot.createSukunaFinger(1 + sw.random.nextInt(2)));
			if (sw.random.nextFloat() < 0.45f) {
				dropStack(sw, new ItemStack(Items.NETHER_STAR, 1));
			}
			if (sw.random.nextFloat() < 0.35f) {
				dropStack(sw, new ItemStack(Items.GOLDEN_APPLE, 1 + sw.random.nextInt(2)));
			}
		}
	}

	@Override
	public boolean isFireImmune() {
		return true;
	}
}
