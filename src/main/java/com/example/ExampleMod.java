package com.example;

import com.mojang.serialization.Codec;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.minecraft.component.ComponentType;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.projectile.FishingBobberEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public class ExampleMod implements ModInitializer {
	public static final String MOD_ID = "modid";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	// Each fishing rod item stores its own ID here
	public static final ComponentType<String> ROD_ID = Registry.register(
		Registries.DATA_COMPONENT_TYPE,
		Identifier.of(MOD_ID, "rod_id"),
		ComponentType.<String>builder().codec(Codec.STRING).build()
	);

	// Rod ID -> the bobber that rod cast
	private static final Map<String, UUID> BOBBERS = new HashMap<>();

	@Override
	public void onInitialize() {
		UseItemCallback.EVENT.register((player, world, hand) -> {
			ItemStack stack = player.getStackInHand(hand);
			if (!stack.isOf(Items.FISHING_ROD)) {
				return ActionResult.PASS;
			}
			if (!(world instanceof ServerWorld serverWorld)) {
				return ActionResult.SUCCESS;
			}

			String id = stack.get(ROD_ID);
			if (id == null) {
				id = UUID.randomUUID().toString();
				stack.set(ROD_ID, id);
			}

			UUID bobberId = BOBBERS.get(id);
			Entity existing = bobberId == null ? null : serverWorld.getEntity(bobberId);

			if (existing instanceof FishingBobberEntity bobber && !bobber.isRemoved()) {
				// Reel in only this rod's bobber
				int damage = bobber.use(stack);
				stack.damage(damage, player, LivingEntity.getSlotForHand(hand));
				BOBBERS.remove(id);
				serverWorld.playSound(null, player.getX(), player.getY(), player.getZ(),
					SoundEvents.ENTITY_FISHING_BOBBER_RETRIEVE, SoundCategory.NEUTRAL,
					1.0F, 0.4F / (serverWorld.getRandom().nextFloat() * 0.4F + 0.8F));
			} else {
				// Cast a new bobber for this rod
				serverWorld.playSound(null, player.getX(), player.getY(), player.getZ(),
					SoundEvents.ENTITY_FISHING_BOBBER_THROW, SoundCategory.NEUTRAL,
					0.5F, 0.4F / (serverWorld.getRandom().nextFloat() * 0.4F + 0.8F));
				int lure = (int) (EnchantmentHelper.getFishingTimeReduction(serverWorld, stack, player) * 20.0F);
				int luck = EnchantmentHelper.getFishingLuckBonus(serverWorld, stack, player);
				FishingBobberEntity newBobber = new FishingBobberEntity(player, serverWorld, luck, lure);
				serverWorld.spawnEntity(newBobber);
				BOBBERS.put(id, newBobber.getUuid());
			}
			return ActionResult.SUCCESS;
		});
		LOGGER.info("Unique fishing rods loaded");
	}
}
