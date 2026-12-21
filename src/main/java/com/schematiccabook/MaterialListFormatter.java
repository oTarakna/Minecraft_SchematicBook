package com.schematiccabook;

import fi.dy.masa.litematica.materials.MaterialListBase;
import fi.dy.masa.litematica.materials.MaterialListEntry;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

public final class MaterialListFormatter {
	private static final String CHECKBOX_PREFIX = "[ ] ";
	private static final String QUANTITY_INDENT = "  ";
	private static final int VANILLA_MAX_PAGES = 100;

	private MaterialListFormatter() {
	}

	public record FormatResult(List<String> pages, boolean truncated, int exportedItemCount) {
	}

	public static FormatResult formatMaterialList(MaterialListBase materialList) {
		SchematicBookConfig config = SchematicBookConfig.get();
		int maxChars = Math.max(10, config.maxCharsPerLine);
		int maxLines = Math.max(2, config.maxLinesPerPage);
		int maxPages = Math.min(VANILLA_MAX_PAGES, Math.max(1, config.maxPages));
		String packSymbol = (config.packSymbol == null || config.packSymbol.isEmpty()) ? "▣" : config.packSymbol;

		List<MaterialListEntry> entries = materialList.getMaterialsFiltered(true);
		if (entries == null || entries.isEmpty()) {
			entries = materialList.getMaterialsAll();
		}

		if (entries == null || entries.isEmpty()) {
			return new FormatResult(List.of(), false, 0);
		}

		boolean preferMissing = materialList.getCountMissing() > 0;
		long multiplier = Math.max(1, materialList.getMultiplier());

		List<String> pages = new ArrayList<>();
		StringBuilder currentPage = new StringBuilder();
		int currentLineCount = 0;
		boolean truncated = false;
		int exportedItems = 0;

		for (MaterialListEntry entry : entries) {
			if (entry == null) {
				continue;
			}

			long baseCount = preferMissing ? entry.getCountMissing() : entry.getCountTotal();
			if (baseCount <= 0) {
				continue;
			}

			long totalCount = baseCount * multiplier;
			ItemStack stack = entry.getStack();
			if (stack == null || stack.isEmpty()) {
				continue;
			}

			String itemName = stack.getHoverName().getString().replace('\n', ' ').trim();
			int maxStack = Math.max(1, stack.getMaxStackSize());

			String nameLine = formatNameLine(itemName, maxChars);
			String quantityLine = formatQuantityLine(totalCount, maxStack, packSymbol, maxChars);

			// Each item entry takes 2 lines: "[ ] Name" + "  2▣ +10"
			if (currentLineCount + 2 > maxLines) {
				if (pages.size() >= maxPages - 1) {
					truncated = true;
					break;
				}
				pages.add(currentPage.toString());
				currentPage.setLength(0);
				currentLineCount = 0;
			}

			if (currentLineCount > 0) {
				currentPage.append('\n');
			}
			currentPage.append(nameLine).append('\n').append(quantityLine);
			currentLineCount += 2;
			exportedItems++;
		}

		if (currentLineCount > 0 && pages.size() < maxPages) {
			pages.add(currentPage.toString());
		}

		return new FormatResult(pages, truncated, exportedItems);
	}

	public static String formatQuantity(long total, int maxStack, String packSymbol) {
		int safeMaxStack = Math.max(1, maxStack);
		if (safeMaxStack <= 1) {
			return String.valueOf(total);
		}

		long packs = total / safeMaxStack;
		long remainder = total % safeMaxStack;

		if (packs > 0 && remainder > 0) {
			return packs + packSymbol + " +" + remainder;
		} else if (packs > 0) {
			return packs + packSymbol;
		} else {
			return String.valueOf(remainder);
		}
	}

	static String formatNameLine(String itemName, int maxChars) {
		int available = Math.max(1, maxChars - CHECKBOX_PREFIX.length());
		if (itemName.length() <= available) {
			return CHECKBOX_PREFIX + itemName;
		}
		if (available == 1) {
			return CHECKBOX_PREFIX + itemName.substring(0, 1);
		}
		return CHECKBOX_PREFIX + itemName.substring(0, available - 1).trim() + "…";
	}

	static String formatQuantityLine(long total, int maxStack, String packSymbol, int maxChars) {
		String line = QUANTITY_INDENT + formatQuantity(total, maxStack, packSymbol);
		if (line.length() <= maxChars) {
			return line;
		}
		return line.substring(0, maxChars);
	}
}
