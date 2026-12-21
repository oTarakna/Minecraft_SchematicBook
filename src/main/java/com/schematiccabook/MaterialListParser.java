package com.schematiccabook;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.WritableBookContent;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class MaterialListParser {
	private static final Pattern CHECKBOX_LINE_PATTERN = Pattern.compile("^\\s*\\[([ xX])]\\s+(.+?)\\s*$");
	private static final Pattern TOTAL_X_PATTERN = Pattern.compile("(?i)\\bx(\\d+)\\b");
	private static final Pattern PACKS_PATTERN = Pattern.compile("(\\d+)\\s*[^\\d\\s+]+(?:\\s*\\+\\s*(\\d+))?");
	private static final Pattern PLAIN_NUMBER_PATTERN = Pattern.compile("^\\s*(\\d+)\\s*$");
	private static final Pattern INLINE_COUNT_SUFFIX = Pattern.compile("^(.+?)\\s+(?:x(\\d+)|(\\d+))\\s*$");

	private MaterialListParser() {
	}

	public record ParsedEntry(boolean checked, String itemId, long totalCount, String fallbackName) {
		public ParsedEntry withChecked(boolean newChecked) {
			return new ParsedEntry(newChecked, itemId, totalCount, fallbackName);
		}

		public ItemStack resolveStack() {
			Item resolved = resolveItem(itemId, fallbackName);
			if (resolved == null || resolved == Items.AIR) {
				return ItemStack.EMPTY;
			}
			return new ItemStack(resolved);
		}

		public String displayName() {
			ItemStack stack = resolveStack();
			if (!stack.isEmpty()) {
				return stack.getHoverName().getString();
			}
			if (fallbackName != null && !fallbackName.isBlank()) {
				return fallbackName;
			}
			return itemId != null ? itemId : "?";
		}
	}

	public static boolean isLitematicaBook(WritableBookContent content) {
		if (content == null) {
			return false;
		}
		List<String> pages = content.getPages(false).toList();
		return isLitematicaBook(pages);
	}

	public static boolean isLitematicaBook(List<String> pages) {
		if (pages == null || pages.isEmpty()) {
			return false;
		}
		String firstPage = pages.getFirst();
		if (firstPage == null || firstPage.isBlank()) {
			return false;
		}
		for (String rawLine : firstPage.split("\\R")) {
			String trimmed = rawLine.trim();
			if (!trimmed.isEmpty()) {
				return trimmed.startsWith(MaterialListFormatter.BOOK_HEADER);
			}
		}
		return false;
	}

	public static List<ParsedEntry> parsePages(List<String> pages) {
		List<ParsedEntry> result = new ArrayList<>();
		if (pages == null || pages.isEmpty()) {
			return result;
		}

		List<String> allLines = new ArrayList<>();
		for (String page : pages) {
			if (page == null) {
				continue;
			}
			for (String line : page.split("\\R")) {
				allLines.add(line);
			}
		}

		int i = 0;
		while (i < allLines.size()) {
			String line = allLines.get(i);
			String trimmed = line.trim();

			if (trimmed.isEmpty() || trimmed.startsWith(MaterialListFormatter.BOOK_HEADER)) {
				i++;
				continue;
			}

			Matcher checkboxMatcher = CHECKBOX_LINE_PATTERN.matcher(line);
			if (!checkboxMatcher.matches()) {
				i++;
				continue;
			}

			boolean checked = !checkboxMatcher.group(1).equals(" ");
			String rawItemSpec = checkboxMatcher.group(2).trim();

			// Peek next non-empty line to see if it's the quantity line (not another checkbox or header)
			String quantityLine = null;
			int nextIndex = i + 1;
			while (nextIndex < allLines.size() && allLines.get(nextIndex).trim().isEmpty()) {
				nextIndex++;
			}
			if (nextIndex < allLines.size()) {
				String candidate = allLines.get(nextIndex);
				if (!CHECKBOX_LINE_PATTERN.matcher(candidate).matches()
						&& !candidate.trim().startsWith(MaterialListFormatter.BOOK_HEADER)) {
					quantityLine = candidate;
					i = nextIndex + 1;
				} else {
					i++;
				}
			} else {
				i++;
			}

			String itemId = rawItemSpec;
			long inlineCount = -1;

			// Support single-line edits like "[ ] minecraft:hopper x138"
			if (quantityLine == null) {
				Matcher inlineMatcher = INLINE_COUNT_SUFFIX.matcher(rawItemSpec);
				if (inlineMatcher.matches()) {
					itemId = inlineMatcher.group(1).trim();
					String countGroup = inlineMatcher.group(2) != null ? inlineMatcher.group(2) : inlineMatcher.group(3);
					inlineCount = parseLongSafe(countGroup, 1L);
				}
			}

			Item resolved = resolveItem(itemId, itemId);
			int maxStack = (resolved != null && resolved != Items.AIR)
					? Math.max(1, new ItemStack(resolved).getMaxStackSize())
					: 64;

			long totalCount;
			if (quantityLine != null) {
				totalCount = parseQuantityLine(quantityLine, maxStack);
			} else if (inlineCount > 0) {
				totalCount = inlineCount;
			} else {
				totalCount = 1L;
			}

			String canonicalId = (resolved != null && resolved != Items.AIR)
					? BuiltInRegistries.ITEM.getKey(resolved).toString()
					: itemId;

			result.add(new ParsedEntry(checked, canonicalId, totalCount, itemId));
		}

		return result;
	}

	private static long parseQuantityLine(String line, int maxStack) {
		Matcher totalMatcher = TOTAL_X_PATTERN.matcher(line);
		if (totalMatcher.find()) {
			return Math.max(1L, parseLongSafe(totalMatcher.group(1), 1L));
		}

		Matcher plainMatcher = PLAIN_NUMBER_PATTERN.matcher(line);
		if (plainMatcher.matches()) {
			return Math.max(1L, parseLongSafe(plainMatcher.group(1), 1L));
		}

		Matcher packsMatcher = PACKS_PATTERN.matcher(line);
		if (packsMatcher.find()) {
			long packs = parseLongSafe(packsMatcher.group(1), 0L);
			long remainder = packsMatcher.group(2) != null ? parseLongSafe(packsMatcher.group(2), 0L) : 0L;
			return Math.max(1L, packs * Math.max(1, maxStack) + remainder);
		}

		return 1L;
	}

	private static long parseLongSafe(String value, long fallback) {
		try {
			return Long.parseLong(value);
		} catch (NumberFormatException e) {
			return fallback;
		}
	}

	public static Item resolveItem(String itemId, String fallbackName) {
		if (itemId != null && !itemId.isBlank()) {
			Identifier id = Identifier.tryParse(itemId.trim());
			if (id == null && !itemId.contains(":")) {
				id = Identifier.tryParse("minecraft:" + itemId.trim().toLowerCase());
			}
			if (id != null) {
				Optional<Item> opt = BuiltInRegistries.ITEM.getOptional(id);
				if (opt.isPresent() && opt.get() != Items.AIR) {
					return opt.get();
				}
			}
		}

		// Fallback by localized display name (case-insensitive)
		String searchName = (fallbackName != null && !fallbackName.isBlank()) ? fallbackName.trim() : itemId;
		if (searchName != null && !searchName.isBlank()) {
			for (Item item : BuiltInRegistries.ITEM) {
				if (item == Items.AIR) {
					continue;
				}
				String localized = item.getName(item.getDefaultInstance()).getString();
				if (localized.equalsIgnoreCase(searchName)) {
					return item;
				}
			}
		}

		return null;
	}
}
