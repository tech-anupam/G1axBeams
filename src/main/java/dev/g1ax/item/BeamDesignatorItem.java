package dev.g1ax.item;

import dev.g1ax.StrikeType;
import net.minecraft.component.type.TooltipDisplayComponent;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemUsage;
import net.minecraft.item.consume.UseAction;
import net.minecraft.item.tooltip.TooltipType;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Formatting;
import net.minecraft.util.Hand;
import net.minecraft.world.World;

import java.util.function.Consumer;

public class BeamDesignatorItem extends Item {
	private final StrikeType strikeType;

	public BeamDesignatorItem(StrikeType strikeType, Settings settings) {
		super(settings);
		this.strikeType = strikeType;
	}

	public StrikeType getStrikeType() {
		return strikeType;
	}

	@Override
	public int getMaxUseTime(ItemStack stack, LivingEntity user) {
		return 24000;
	}

	@Override
	public UseAction getUseAction(ItemStack stack) {
		return UseAction.BOW;
	}

	@Override
	public ActionResult use(World world, PlayerEntity user, Hand hand) {
		ItemStack stack = user.getStackInHand(hand);
		if (!user.getItemCooldownManager().isCoolingDown(stack)) {
			return ItemUsage.consumeHeldItem(world, user, hand);
		}
		return ActionResult.FAIL;
	}

	public void applyCooldown(PlayerEntity user, ItemStack stack) {
		if (!user.getAbilities().creativeMode) {
			user.getItemCooldownManager().set(stack, strikeType.cooldownTicks);
		}
	}

	@Override
	public void appendTooltip(ItemStack stack, TooltipContext context, TooltipDisplayComponent displayComponent, Consumer<Text> textConsumer, TooltipType type) {
		int left = Math.max(0, stack.getMaxDamage() - stack.getDamage());
		textConsumer.accept(Text.translatable("tooltip.g1axbeams." + strikeType.itemName).styled(style -> style.withColor(strikeType.accentRgb)));
		textConsumer.accept(Text.literal("Uses: " + left + "/" + stack.getMaxDamage()).formatted(Formatting.GRAY));
		textConsumer.accept(Text.translatable("tooltip.g1axbeams.controls").formatted(Formatting.DARK_GRAY));
	}
}
