package com.snowmanmod;

import static net.minecraft.commands.Commands.literal;

import com.mojang.serialization.Codec;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.world.Difficulty;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;

public class SnowmanMod implements ModInitializer {
	public static final String MOD_ID = "snowmanmod";
	public static final int MAX_COLD = 1000;
	private static final int SNOWBALL_COLD = 300;

	public static final AttachmentType<Boolean> SNOWMAN = AttachmentRegistry.create(id("snowman"), builder -> builder
			.persistent(Codec.BOOL)
			.copyOnDeath()
			.syncWith(ByteBufCodecs.BOOL, AttachmentSyncPredicate.targetOnly()));

	// Not copied on death, so the bar is full again after respawn.
	public static final AttachmentType<Integer> COLD = AttachmentRegistry.create(id("cold"), builder -> builder
			.persistent(ExtraCodecs.NON_NEGATIVE_INT)
			.syncWith(ByteBufCodecs.INT, AttachmentSyncPredicate.targetOnly()));

	public static Identifier id(String path) {
		return Identifier.fromNamespaceAndPath(MOD_ID, path);
	}

	public static boolean isSnowman(ServerPlayer player) {
		return player.getAttachedOrElse(SNOWMAN, false);
	}

	public static void addCold(ServerPlayer player, int amount) {
		int old = player.getAttachedOrElse(COLD, MAX_COLD);
		int value = Math.max(0, Math.min(MAX_COLD, old + amount));
		if (value != old) {
			player.setAttached(COLD, value);
		}
	}

	@Override
	public void onInitialize() {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, id("edible_snowball"));
		FoodProperties food = new FoodProperties.Builder().nutrition(1).saturationModifier(0.1F).alwaysEdible().build();
		Item snowball = Registry.register(BuiltInRegistries.ITEM, key,
				new EdibleSnowballItem(new Item.Properties().setId(key).food(food), SNOWBALL_COLD));
		CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.FOOD_AND_DRINKS)
				.register(entries -> entries.accept(snowball));

		CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) ->
				dispatcher.register(literal("snowman")
						.executes(context -> {
							openChoice(context.getSource().getServer(), context.getSource().getPlayerOrException());
							return 1;
						})
						.then(literal("choose")
								.then(literal("snowman").executes(context ->
										choose(context.getSource().getPlayerOrException(), true)))
								.then(literal("player").executes(context ->
										choose(context.getSource().getPlayerOrException(), false))))));

		ServerTickEvents.END_SERVER_TICK.register(SnowmanMod::tick);
	}

	private static int choose(ServerPlayer player, boolean snowman) {
		player.setAttached(SNOWMAN, snowman);
		player.setAttached(COLD, MAX_COLD);
		player.sendSystemMessage(Component.translatable(snowman ? "snowmanmod.chosen.snowman" : "snowmanmod.chosen.player"));
		return 1;
	}

	private static void openChoice(MinecraftServer server, ServerPlayer player) {
		server.getCommands().performPrefixedCommand(
				server.createCommandSourceStack().withSuppressedOutput(),
				"dialog show " + player.getScoreboardName() + " snowmanmod:choose");
	}

	private static void tick(MinecraftServer server) {
		int time = server.getTickCount();

		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			// Ask once, a few seconds after joining, when the world has loaded on the client.
			if (!player.hasAttached(SNOWMAN) && player.tickCount == 60) {
				player.sendSystemMessage(Component.translatable("snowmanmod.hint"));
				openChoice(server, player);
			}

			if (!isSnowman(player) || !player.isAlive()) {
				continue;
			}

			player.setTicksFrozen(0); // powder snow never hurts a snowman

			if (player.isCreative() || player.isSpectator()) {
				continue;
			}

			ServerLevel level = (ServerLevel) player.level();

			if (time % 20 == 0) {
				addCold(player, coldChangePerSecond(level, player.blockPosition()));
			}

			if (time % 80 == 0 && player.getAttachedOrElse(COLD, MAX_COLD) == 0) {
				melt(level, player);
			}
		}
	}

	private static int coldChangePerSecond(ServerLevel level, BlockPos pos) {
		if (level.getBlockState(pos).is(Blocks.POWDER_SNOW) || level.getBlockState(pos.above()).is(Blocks.POWDER_SNOW)) {
			return 100;
		}

		if (level.dimension() == Level.NETHER) {
			return -25; // empty in 40 seconds
		}

		if (level.dimension() == Level.END) {
			return 0;
		}

		float temperature = level.getBiome(pos).value().getBaseTemperature();

		if (temperature < 0.3F) {
			return 25; // snowy and cold biomes
		}

		if (temperature >= 0.9F) {
			return -4; // hot biomes: empty in about 4 minutes
		}

		return -2; // temperate biomes: empty in about 8 minutes
	}

	// Same difficulty rules as vanilla starvation.
	private static void melt(ServerLevel level, ServerPlayer player) {
		Difficulty difficulty = level.getDifficulty();

		if (difficulty == Difficulty.PEACEFUL) {
			return;
		}

		float health = player.getHealth();

		if (health > 10.0F || difficulty == Difficulty.HARD || (health > 1.0F && difficulty == Difficulty.NORMAL)) {
			player.hurtServer(level, level.damageSources().generic(), 1.0F);
		}
	}
}
