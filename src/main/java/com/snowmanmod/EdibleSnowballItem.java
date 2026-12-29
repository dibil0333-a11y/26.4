package com.snowmanmod;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

public class EdibleSnowballItem extends Item {
	private final int cold;

	public EdibleSnowballItem(Properties properties, int cold) {
		super(properties);
		this.cold = cold;
	}

	@Override
	public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
		if (entity instanceof ServerPlayer player && SnowmanMod.isSnowman(player)) {
			SnowmanMod.addCold(player, cold);
		}

		return super.finishUsingItem(stack, level, entity);
	}
}
