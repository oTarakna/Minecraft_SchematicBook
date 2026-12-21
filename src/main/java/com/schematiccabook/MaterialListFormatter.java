package com.schematiccabook;

import fi.dy.masa.litematica.materials.MaterialListBase;
import fi.dy.masa.litematica.materials.MaterialListEntry;
import fi.dy.masa.litematica.materials.MaterialListSorter;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

public final class MaterialListFormatter {
	public static final String BOOK_HEADER = "[LITEMATICA]";
	private static final String UNCHECKED_PREFIX = "[ ] ";
	private static final String CHECKED_PREFIX = "[x] ";
	private static final String QUANTITY_INDENT = "  ";
	private static final int VANILLA_MAX_PAGES = 100;
	private static final int VANILLA_MAX_PAGE_CHARS = 1024;

	private MaterialListFormatter() {
	}

	public record FormatResult(List<String> pages, boolean truncated, int exportedItemCount) {
	}

	public static FormatResult formatMaterialList(MaterialListBase materialList) {
		List<MaterialListEntry> entries = materialList.getMaterialsFiltered(true);
		if (entries == null || entries.isEmpty()) {
			entries = materialList.getMaterialsAll();
		}

		if (entries == null || entries.isEmpty()) {
			return new FormatResult(List.of(), false, 0);
		}

		// Sort using Litematica's own active MaterialListSorter (respects column & ascending/descending order)
		List<MaterialListEntry> sortedEntries = new ArrayList<>(entries);
		sortedEntries.sort(new MaterialListSorter(materialList));

		boolean preferMissing = materialList.getCountMissing() > 0;
		long multiplier = Math.max(1, materialList.getMultiplier());

		List<MaterialListParser.ParsedEntry> parsedEntries = new ArrayList<>();
		for (MaterialListEntry entry : sortedEntries) {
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

			Identifier itemKey = BuiltInRegistries.ITEM.getKey(stack.getItem());
			String itemId = itemKey.toString();
			String fallbackName = stack.getHoverName().getString().replace('\n', ' ').trim();

			parsedEntries.add(new MaterialListParser.ParsedEntry(false, itemId, totalCount, fallbackName));
		}

		if (parsedEntries.isEmpty()) {
			return new FormatResult(List.of(), false, 0);
		}

		return serializeEntries(parsedEntries);
	}

	/**
	 * Serializes a list of checklist entries into vanilla Book and Quill pages
	 * starting with the [LITEMATICA] header so both vanilla players and ClipboardScreen can read them.
	 */
	public static FormatResult serializeEntries(List<MaterialListParser.ParsedEntry> entries) {
		SchematicBookConfig config = SchematicBookConfig.get();
		int maxChars = Math.max(10, config.maxCharsPerLine);
		int maxLines = Math.max(2, config.maxLinesPerPage);
		int maxPages = Math.min(VANILLA_MAX_PAGES, Math.max(1, config.maxPages));
		String packSymbol = (config.packSymbol == null || config.packSymbol.isEmpty()) ? "▣" : config.packSymbol;

		if (entries == null || entries.isEmpty()) {
			return new FormatResult(List.of(BOOK_HEADER), false, 0);
		}

		List<String> pages = new ArrayList<>();
		StringBuilder currentPage = new StringBuilder(BOOK_HEADER);
		int currentVisualLines = 1;
		boolean truncated = false;
		int exportedItems = 0;

		for (MaterialListParser.ParsedEntry entry : entries) {
			ItemStack stack = entry.resolveStack();
			int maxStack = stack.isEmpty() ? 64 : Math.max(1, stack.getMaxStackSize());

			String prefix = entry.checked() ? CHECKED_PREFIX : UNCHECKED_PREFIX;
			String idOrName = (entry.itemId() != null && !entry.itemId().isBlank())
					? entry.itemId()
					: entry.fallbackName();

			String itemLine = prefix + idOrName;
			String quantityLine = formatVanillaQuantityLine(entry.totalCount(), maxStack, packSymbol);
			String block = itemLine + "\n" + quantityLine;

			int blockVisualLines = estimateVisualLines(itemLine, maxChars)
					+ estimateVisualLines(quantityLine, maxChars);

			boolean exceedsLines = currentVisualLines > 0 && (currentVisualLines + blockVisualLines > maxLines);
			boolean exceedsChars = currentPage.length() > 0 && (currentPage.length() + 1 + block.length() > VANILLA_MAX_PAGE_CHARS);

			if (exceedsLines || exceedsChars) {
				if (pages.size() >= maxPages - 1) {
					truncated = true;
					break;
				}
				pages.add(currentPage.toString());
				currentPage.setLength(0);
				currentVisualLines = 0;
			}

			if (currentPage.length() > 0) {
				currentPage.append('\n');
			}
			currentPage.append(block);
			currentVisualLines += blockVisualLines;
			exportedItems++;
		}

		if (currentPage.length() > 0 && pages.size() < maxPages) {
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

	/**
	 * Formats the second line of an item entry in the vanilla book:
	 * e.g. "  x138 | 2▣ +10" or "  x10 | 10" or "  x3".
	 */
	public static String formatVanillaQuantityLine(long total, int maxStack, String packSymbol) {
		String stackPart = formatQuantity(total, maxStack, packSymbol);
		if (maxStack <= 1) {
			return QUANTITY_INDENT + "x" + total;
		}
		return QUANTITY_INDENT + "x" + total + " | " + stackPart;
	}

	private static int estimateVisualLines(String line, int maxCharsPerLine) {
		if (line.isEmpty()) {
			return 1;
		}
		return Math.max(1, (line.length() + maxCharsPerLine - 1) / maxCharsPerLine);
	}
}
