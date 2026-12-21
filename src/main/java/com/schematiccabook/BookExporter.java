package com.schematiccabook;

import fi.dy.masa.litematica.materials.MaterialListBase;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ServerboundEditBookPacket;
import net.minecraft.server.network.Filterable;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.WritableBookContent;

import java.util.List;
import java.util.Optional;

public final class BookExporter {
	private BookExporter() {
	}

	/**
	 * Finds a Book and Quill in the player's inventory.
	 * Priority: selected hotbar slot -> offhand -> other hotbar slots -> main inventory (9..35).
	 *
	 * @return inventory slot index, or -1 if none found.
	 */
	public static int findWritableBookSlot(Minecraft mc) {
		if (mc == null || mc.player == null) {
			return -1;
		}

		Inventory inventory = mc.player.getInventory();
		int selected = inventory.getSelectedSlot();

		if (isWritableBook(inventory.getItem(selected))) {
			return selected;
		}

		if (isWritableBook(inventory.getItem(Inventory.SLOT_OFFHAND))) {
			return Inventory.SLOT_OFFHAND;
		}

		for (int i = 0; i < Inventory.SELECTION_SIZE; i++) {
			if (i != selected && isWritableBook(inventory.getItem(i))) {
				return i;
			}
		}

		for (int i = Inventory.SELECTION_SIZE; i < Inventory.INVENTORY_SIZE; i++) {
			if (isWritableBook(inventory.getItem(i))) {
				return i;
			}
		}

		return -1;
	}

	public static boolean hasWritableBook(Minecraft mc) {
		return findWritableBookSlot(mc) != -1;
	}

	public static void exportToBook(MaterialListBase materialList) {
		Minecraft mc = Minecraft.getInstance();
		LocalPlayer player = mc.player;
		ClientPacketListener connection = mc.getConnection();

		if (player == null || connection == null) {
			return;
		}

		int bookSlot = findWritableBookSlot(mc);
		if (bookSlot == -1) {
			sendActionBar(player, Component.translatable("schematiccabook.message.no_book"));
			return;
		}

		MaterialListFormatter.FormatResult result = MaterialListFormatter.formatMaterialList(materialList);
		if (result.pages().isEmpty()) {
			sendActionBar(player, Component.translatable("schematiccabook.message.empty_list"));
			return;
		}

		List<String> pages = result.pages();
		List<Filterable<String>> filterablePages = pages.stream()
				.map(Filterable::passThrough)
				.toList();
		WritableBookContent content = new WritableBookContent(filterablePages);

		Inventory inventory = player.getInventory();
		boolean directVanillaSlot = Inventory.isHotbarSlot(bookSlot) || bookSlot == Inventory.SLOT_OFFHAND;

		if (directVanillaSlot) {
			ItemStack stack = inventory.getItem(bookSlot);
			stack.set(DataComponents.WRITABLE_BOOK_CONTENT, content);
			connection.send(new ServerboundEditBookPacket(bookSlot, pages, Optional.empty()));
		} else {
			// Vanilla ServerGamePacketListenerImpl.handleEditBook only accepts hotbar (0..8) or offhand (40).
			// Temporarily swap the main-inventory book into the selected hotbar slot using standard vanilla SWAP,
			// send the standard ServerboundEditBookPacket, and swap it back.
			MultiPlayerGameMode gameMode = mc.gameMode;
			if (gameMode == null) {
				sendActionBar(player, Component.translatable("schematiccabook.message.not_in_game"));
				return;
			}

			int hotbarSlot = inventory.getSelectedSlot();
			int containerId = player.inventoryMenu.containerId;

			gameMode.handleContainerInput(containerId, bookSlot, hotbarSlot, ContainerInput.SWAP, player);

			ItemStack swappedStack = inventory.getItem(hotbarSlot);
			if (isWritableBook(swappedStack)) {
				swappedStack.set(DataComponents.WRITABLE_BOOK_CONTENT, content);
			}
			connection.send(new ServerboundEditBookPacket(hotbarSlot, pages, Optional.empty()));

			gameMode.handleContainerInput(containerId, bookSlot, hotbarSlot, ContainerInput.SWAP, player);
		}

		int pageCount = pages.size();
		if (result.truncated()) {
			sendActionBar(player, Component.translatable(
					"schematiccabook.message.exported_truncated",
					pageCount,
					Math.min(100, SchematicBookConfig.get().maxPages)
			));
		} else if (pageCount == 1) {
			sendActionBar(player, Component.translatable("schematiccabook.message.exported_singular"));
		} else {
			sendActionBar(player, Component.translatable("schematiccabook.message.exported", pageCount));
		}
	}

	/**
	 * Saves updated pages to a Book and Quill currently held in the given hand,
	 * updating the local ItemStack and sending the vanilla ServerboundEditBookPacket.
	 */
	public static WritableBookContent saveBookInHand(Player player, InteractionHand hand, ItemStack bookStack, List<String> pages) {
		List<Filterable<String>> filterablePages = pages.stream()
				.map(Filterable::passThrough)
				.toList();
		WritableBookContent content = new WritableBookContent(filterablePages);

		if (bookStack != null && !bookStack.isEmpty()) {
			bookStack.set(DataComponents.WRITABLE_BOOK_CONTENT, content);
		}

		Minecraft mc = Minecraft.getInstance();
		ClientPacketListener connection = mc.getConnection();
		if (player != null && connection != null) {
			int slot = (hand == InteractionHand.MAIN_HAND)
					? player.getInventory().getSelectedSlot()
					: Inventory.SLOT_OFFHAND;
			connection.send(new ServerboundEditBookPacket(slot, pages, Optional.empty()));
		}

		return content;
	}

	private static boolean isWritableBook(ItemStack stack) {
		return stack != null && !stack.isEmpty() && stack.is(Items.WRITABLE_BOOK);
	}

	private static void sendActionBar(LocalPlayer player, Component message) {
		player.sendOverlayMessage(message);
	}
}
