package com.schematiccabook.client;

import com.schematiccabook.BookExporter;
import com.schematiccabook.MaterialListFormatter;
import com.schematiccabook.MaterialListParser;
import com.schematiccabook.SchematicBookConfig;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.BookEditScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.WritableBookContent;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;

public class ClipboardScreen extends Screen {
	private static boolean bypassNextBookEdit = false;

	public static boolean consumeBypassNextBookEdit() {
		if (bypassNextBookEdit) {
			bypassNextBookEdit = false;
			return true;
		}
		return false;
	}

	private static final int ITEMS_PER_PAGE = 7;

	// Clipboard geometry (Create-inspired proportions, wider so full item names fit cleanly)
	private static final int BOARD_WIDTH = 216;
	private static final int BOARD_HEIGHT = 230;
	private static final int PAPER_INSET_X = 11;
	private static final int PAPER_INSET_TOP = 16;
	private static final int PAPER_INSET_BOTTOM = 12;

	private static final int ROW_HEIGHT = 25;
	private static final int LIST_TOP_OFFSET = 28;
	private static final int CHECKBOX_SIZE = 10;

	// Warm Create-clipboard palette
	private static final int COLOR_OUTLINE = 0xFF2B1806;
	private static final int COLOR_WOOD_BASE = 0xFF6F481B;
	private static final int COLOR_WOOD_LIGHT = 0xFF8C5E28;
	private static final int COLOR_WOOD_DARK = 0xFF513310;
	private static final int COLOR_PAPER_BG = 0xFFF7F2DF;
	private static final int COLOR_PAPER_BORDER = 0xFFD9CFAF;
	private static final int COLOR_PAPER_SHADOW = 0xFFC1B48E;

	private static final int COLOR_CLIP_OUTLINE = 0xFF2B2B2B;
	private static final int COLOR_CLIP_LIGHT = 0xFFEAEAEA;
	private static final int COLOR_CLIP_MID = 0xFFC7C7C7;
	private static final int COLOR_CLIP_DARK = 0xFF8D8D8D;

	private static final int COLOR_TEXT_DARK = 0xFF221C14;
	private static final int COLOR_TEXT_GRAY = 0xFF8B8477;
	private static final int COLOR_TEXT_CHECKED = 0xFF8E8778;
	private static final int COLOR_CHECKBOX_BORDER = 0xFF7B7465;
	private static final int COLOR_CHECKBOX_FILL = 0xFFFCF9EE;
	private static final int COLOR_CHECK_MARK = 0xFF2E7D32;
	private static final int COLOR_ROW_HOVER = 0x16000000;

	private final Player owner;
	private final ItemStack book;
	private final InteractionHand hand;
	private final List<MaterialListParser.ParsedEntry> entries;
	private List<String> currentRawPages;
	private int currentPage = 0;

	private int boardLeft;
	private int boardTop;

	private Button prevPageButton;
	private Button nextPageButton;
	private Button clearCheckedButton;
	private Button plainTextButton;

	public ClipboardScreen(Player owner, ItemStack book, InteractionHand hand, List<String> rawPages) {
		super(Component.translatable("schematiccabook.clipboard.title"));
		this.owner = owner;
		this.book = book;
		this.hand = hand;
		this.currentRawPages = new ArrayList<>(rawPages);
		this.entries = new ArrayList<>(MaterialListParser.parsePages(rawPages));
	}

	@Override
	protected void init() {
		super.init();

		this.boardLeft = (this.width - BOARD_WIDTH) / 2;
		this.boardTop = Math.max(18, (this.height - BOARD_HEIGHT) / 2 + 4);

		int sideX = this.boardLeft + BOARD_WIDTH + 6;
		int sideButtonSize = 20;
		int navY = this.boardTop + BOARD_HEIGHT - 96;

		// Side buttons: Previous Page, Next Page, Clear Checked, Plain Text Mode
		this.prevPageButton = this.addRenderableWidget(
				Button.builder(Component.literal("◀"), btn -> this.previousPage())
						.bounds(sideX, navY, sideButtonSize, sideButtonSize)
						.tooltip(Tooltip.create(Component.translatable("schematiccabook.clipboard.button.prev_page")))
						.build()
		);

		this.nextPageButton = this.addRenderableWidget(
				Button.builder(Component.literal("▶"), btn -> this.nextPage())
						.bounds(sideX, navY + 24, sideButtonSize, sideButtonSize)
						.tooltip(Tooltip.create(Component.translatable("schematiccabook.clipboard.button.next_page")))
						.build()
		);

		this.clearCheckedButton = this.addRenderableWidget(
				Button.builder(Component.literal("✕"), btn -> this.clearCheckedItems())
						.bounds(sideX, navY + 52, sideButtonSize, sideButtonSize)
						.tooltip(Tooltip.create(Component.translatable("schematiccabook.clipboard.button.clear_checked")))
						.build()
		);

		this.plainTextButton = this.addRenderableWidget(
				Button.builder(Component.literal("✎"), btn -> this.openPlainTextMode())
						.bounds(sideX, navY + 76, sideButtonSize, sideButtonSize)
						.tooltip(Tooltip.create(Component.translatable("schematiccabook.clipboard.button.plain_text")))
						.build()
		);

		this.updateButtonStates();
	}

	private int getTotalPages() {
		if (this.entries.isEmpty()) {
			return 1;
		}
		return (this.entries.size() + ITEMS_PER_PAGE - 1) / ITEMS_PER_PAGE;
	}

	private void updateButtonStates() {
		int totalPages = this.getTotalPages();
		if (this.currentPage >= totalPages) {
			this.currentPage = Math.max(0, totalPages - 1);
		}
		if (this.prevPageButton != null) {
			this.prevPageButton.active = this.currentPage > 0;
		}
		if (this.nextPageButton != null) {
			this.nextPageButton.active = this.currentPage < totalPages - 1;
		}
		if (this.clearCheckedButton != null) {
			boolean anyChecked = this.entries.stream().anyMatch(MaterialListParser.ParsedEntry::checked);
			this.clearCheckedButton.active = anyChecked;
		}
	}

	private void previousPage() {
		if (this.currentPage > 0) {
			this.currentPage--;
			this.updateButtonStates();
		}
	}

	private void nextPage() {
		if (this.currentPage < this.getTotalPages() - 1) {
			this.currentPage++;
			this.updateButtonStates();
		}
	}

	private void clearCheckedItems() {
		int before = this.entries.size();
		this.entries.removeIf(MaterialListParser.ParsedEntry::checked);
		int removed = before - this.entries.size();
		if (removed > 0) {
			this.persistChanges();
			this.updateButtonStates();
			Minecraft mc = Minecraft.getInstance();
			if (mc.player != null) {
				mc.player.sendOverlayMessage(Component.translatable("schematiccabook.clipboard.cleared", removed));
			}
		}
	}

	private void openPlainTextMode() {
		WritableBookContent content = BookExporter.saveBookInHand(this.owner, this.hand, this.book, this.currentRawPages);
		bypassNextBookEdit = true;
		Minecraft.getInstance().gui.setScreen(new BookEditScreen(this.owner, this.book, this.hand, content));
	}

	private void persistChanges() {
		MaterialListFormatter.FormatResult serialized = MaterialListFormatter.serializeEntries(this.entries);
		this.currentRawPages = new ArrayList<>(serialized.pages());
		BookExporter.saveBookInHand(this.owner, this.hand, this.book, this.currentRawPages);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
		super.extractRenderState(graphics, mouseX, mouseY, partialTick);

		this.drawClipboardFrame(graphics);
		this.drawPageHeader(graphics);
		this.drawEntries(graphics, mouseX, mouseY);
		this.drawBottomPageArrows(graphics, mouseX, mouseY);
	}

	private void drawClipboardFrame(GuiGraphicsExtractor graphics) {
		int left = this.boardLeft;
		int top = this.boardTop;
		int right = left + BOARD_WIDTH;
		int bottom = top + BOARD_HEIGHT;

		// Outer dark wood outline
		graphics.fill(left - 1, top - 1, right + 1, bottom + 1, COLOR_OUTLINE);
		// Main wooden board
		graphics.fill(left, top, right, bottom, COLOR_WOOD_BASE);
		// Wooden bevel highlights & shadows
		graphics.fill(left + 1, top + 1, right - 1, top + 3, COLOR_WOOD_LIGHT);
		graphics.fill(left + 1, top + 1, left + 3, bottom - 1, COLOR_WOOD_LIGHT);
		graphics.fill(left + 1, bottom - 3, right - 1, bottom - 1, COLOR_WOOD_DARK);
		graphics.fill(right - 3, top + 1, right - 1, bottom - 1, COLOR_WOOD_DARK);

		// Parchment paper sheet
		int paperLeft = left + PAPER_INSET_X;
		int paperTop = top + PAPER_INSET_TOP;
		int paperRight = right - PAPER_INSET_X;
		int paperBottom = bottom - PAPER_INSET_BOTTOM;

		graphics.fill(paperLeft + 2, paperTop + 2, paperRight + 2, paperBottom + 2, COLOR_WOOD_DARK);
		graphics.fill(paperLeft, paperTop, paperRight, paperBottom, COLOR_PAPER_BG);
		graphics.outline(paperLeft, paperTop, paperRight - paperLeft, paperBottom - paperTop, COLOR_PAPER_BORDER);
		graphics.horizontalLine(paperLeft + 1, paperRight - 2, paperBottom - 1, COLOR_PAPER_SHADOW);
		graphics.verticalLine(paperRight - 1, paperTop + 1, paperBottom - 1, COLOR_PAPER_SHADOW);

		// Top metal clip (Create clipboard style)
		int clipWidth = 82;
		int clipHeight = 14;
		int clipLeft = left + (BOARD_WIDTH - clipWidth) / 2;
		int clipTop = top - 2;
		int clipRight = clipLeft + clipWidth;
		int clipBottom = clipTop + clipHeight;

		// Clip top loop
		int loopW = 22;
		int loopLeft = left + (BOARD_WIDTH - loopW) / 2;
		int loopTop = top - 10;
		graphics.fill(loopLeft - 1, loopTop - 1, loopLeft + loopW + 1, clipTop + 1, COLOR_CLIP_OUTLINE);
		graphics.fill(loopLeft, loopTop, loopLeft + loopW, clipTop + 1, COLOR_CLIP_MID);
		graphics.fill(loopLeft + 2, loopTop + 1, loopLeft + loopW - 2, loopTop + 3, COLOR_CLIP_LIGHT);
		// Hole in the clip loop
		graphics.fill(loopLeft + 6, loopTop + 3, loopLeft + loopW - 6, clipTop - 1, COLOR_CLIP_OUTLINE);
		graphics.fill(loopLeft + 7, loopTop + 4, loopLeft + loopW - 7, clipTop - 2, 0xFF454545);

		// Clip bar
		graphics.fill(clipLeft - 1, clipTop - 1, clipRight + 1, clipBottom + 1, COLOR_CLIP_OUTLINE);
		graphics.fill(clipLeft, clipTop, clipRight, clipBottom, COLOR_CLIP_MID);
		graphics.fill(clipLeft + 1, clipTop + 1, clipRight - 1, clipTop + 4, COLOR_CLIP_LIGHT);
		graphics.fill(clipLeft + 1, clipBottom - 3, clipRight - 1, clipBottom, COLOR_CLIP_DARK);
	}

	private void drawPageHeader(GuiGraphicsExtractor graphics) {
		Component pageLabel = Component.translatable(
				"schematiccabook.clipboard.page_indicator",
				this.currentPage + 1,
				this.getTotalPages()
		);
		int textW = this.font.width(pageLabel);
		int textX = this.boardLeft + BOARD_WIDTH - PAPER_INSET_X - textW - 2;
		int textY = this.boardTop - 11;
		graphics.text(this.font, pageLabel, textX, textY, 0xFFEBE4D1, true);
	}

	private void drawEntries(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
		int paperLeft = this.boardLeft + PAPER_INSET_X;
		int paperRight = this.boardLeft + BOARD_WIDTH - PAPER_INSET_X;
		int startY = this.boardTop + LIST_TOP_OFFSET;

		if (this.entries.isEmpty()) {
			Component emptyMsg = Component.translatable("schematiccabook.clipboard.empty");
			int msgW = this.font.width(emptyMsg);
			int cx = paperLeft + (paperRight - paperLeft - msgW) / 2;
			int cy = this.boardTop + BOARD_HEIGHT / 2 - 4;
			graphics.text(this.font, emptyMsg, cx, cy, COLOR_TEXT_GRAY, false);
			return;
		}

		int startIndex = this.currentPage * ITEMS_PER_PAGE;
		int endIndex = Math.min(this.entries.size(), startIndex + ITEMS_PER_PAGE);
		String packSymbol = SchematicBookConfig.get().packSymbol;
		if (packSymbol == null || packSymbol.isEmpty()) {
			packSymbol = "▣";
		}

		for (int i = startIndex; i < endIndex; i++) {
			int rowIndex = i - startIndex;
			int rowTop = startY + rowIndex * ROW_HEIGHT;
			int rowBottom = rowTop + ROW_HEIGHT - 2;
			int rowLeft = paperLeft + 6;
			int rowRight = paperRight - 6;

			boolean hovered = mouseX >= rowLeft && mouseX <= rowRight && mouseY >= rowTop && mouseY <= rowBottom;
			if (hovered) {
				graphics.fill(rowLeft, rowTop, rowRight, rowBottom, COLOR_ROW_HOVER);
			}

			MaterialListParser.ParsedEntry entry = this.entries.get(i);
			ItemStack stack = entry.resolveStack();
			boolean checked = entry.checked();

			// Checkbox
			int cbX = rowLeft + 2;
			int cbY = rowTop + 6;
			graphics.fill(cbX, cbY, cbX + CHECKBOX_SIZE, cbY + CHECKBOX_SIZE, COLOR_CHECKBOX_FILL);
			graphics.outline(cbX, cbY, CHECKBOX_SIZE, CHECKBOX_SIZE, checked ? COLOR_CHECK_MARK : COLOR_CHECKBOX_BORDER);
			if (checked) {
				// Crisp pixel checkmark
				graphics.fill(cbX + 2, cbY + 5, cbX + 4, cbY + 7, COLOR_CHECK_MARK);
				graphics.fill(cbX + 3, cbY + 6, cbX + 5, cbY + 8, COLOR_CHECK_MARK);
				graphics.fill(cbX + 4, cbY + 5, cbX + 6, cbY + 7, COLOR_CHECK_MARK);
				graphics.fill(cbX + 5, cbY + 4, cbX + 7, cbY + 6, COLOR_CHECK_MARK);
				graphics.fill(cbX + 6, cbY + 3, cbX + 8, cbY + 5, COLOR_CHECK_MARK);
				graphics.fill(cbX + 7, cbY + 2, cbX + 9, cbY + 4, COLOR_CHECK_MARK);
			}

			// Real item icon
			int iconX = cbX + CHECKBOX_SIZE + 5;
			int iconY = rowTop + 3;
			if (!stack.isEmpty()) {
				graphics.item(stack, iconX, iconY);
			}

			// Text area
			int textX = iconX + 20;
			int maxTextWidth = rowRight - textX - 2;

			// Line 1: Full official item name (slightly scaled down only if very long, never cut!)
			String fullName = entry.displayName();
			Component nameComponent = checked
					? Component.literal(fullName).withStyle(ChatFormatting.STRIKETHROUGH)
					: Component.literal(fullName);
			int nameColor = checked ? COLOR_TEXT_CHECKED : COLOR_TEXT_DARK;
			int nameWidth = this.font.width(nameComponent);

			if (nameWidth <= maxTextWidth) {
				graphics.text(this.font, nameComponent, textX, rowTop + 2, nameColor, false);
			} else {
				float scale = Math.max(0.68f, (float) maxTextWidth / (float) nameWidth);
				graphics.pose().pushMatrix();
				graphics.pose().translate(textX, rowTop + 2 + (1.0f - scale) * 4.0f);
				graphics.pose().scale(scale, scale);
				graphics.text(this.font, nameComponent, 0, 0, nameColor, false);
				graphics.pose().popMatrix();
			}

			// Line 2: Dark total (x138) + gray separator & stack count ( | 2▣ +10)
			int maxStack = stack.isEmpty() ? 64 : Math.max(1, stack.getMaxStackSize());
			String totalPart = "x" + entry.totalCount();
			String packPart = " | " + MaterialListFormatter.formatQuantity(entry.totalCount(), maxStack, packSymbol);

			int totalColor = checked ? COLOR_TEXT_CHECKED : COLOR_TEXT_DARK;
			int packColor = COLOR_TEXT_GRAY;

			int line2Y = rowTop + 13;
			graphics.text(this.font, totalPart, textX, line2Y, totalColor, false);
			int totalW = this.font.width(totalPart);
			graphics.text(this.font, packPart, textX + totalW, line2Y, packColor, false);

			// Full hover tooltip
			if (hovered) {
				List<Component> tooltip = new ArrayList<>();
				tooltip.add(Component.literal(fullName).withStyle(ChatFormatting.WHITE));
				tooltip.add(Component.literal(totalPart + " (" + MaterialListFormatter.formatQuantity(entry.totalCount(), maxStack, packSymbol) + ")")
						.withStyle(ChatFormatting.GRAY));
				if (entry.itemId() != null && !entry.itemId().isBlank()) {
					tooltip.add(Component.literal(entry.itemId()).withStyle(ChatFormatting.DARK_GRAY));
				}
				tooltip.add(Component.translatable(checked
						? "schematiccabook.clipboard.tooltip.uncheck"
						: "schematiccabook.clipboard.tooltip.check").withStyle(ChatFormatting.YELLOW));
				graphics.setComponentTooltipForNextFrame(this.font, tooltip, mouseX, mouseY);
			}
		}
	}

	private void drawBottomPageArrows(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
		int arrowY = this.boardTop + BOARD_HEIGHT - PAPER_INSET_BOTTOM - 14;
		int leftArrowX = this.boardLeft + PAPER_INSET_X + 12;
		int rightArrowX = this.boardLeft + BOARD_WIDTH - PAPER_INSET_X - 24;

		if (this.currentPage > 0) {
			boolean hoverLeft = mouseX >= leftArrowX - 2 && mouseX <= leftArrowX + 14 && mouseY >= arrowY - 2 && mouseY <= arrowY + 11;
			graphics.text(this.font, "«", leftArrowX, arrowY, hoverLeft ? COLOR_TEXT_DARK : COLOR_TEXT_GRAY, false);
		}
		if (this.currentPage < this.getTotalPages() - 1) {
			boolean hoverRight = mouseX >= rightArrowX - 2 && mouseX <= rightArrowX + 14 && mouseY >= arrowY - 2 && mouseY <= arrowY + 11;
			graphics.text(this.font, "»", rightArrowX, arrowY, hoverRight ? COLOR_TEXT_DARK : COLOR_TEXT_GRAY, false);
		}
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		if (super.mouseClicked(event, doubleClick)) {
			return true;
		}

		if (event.button() != 0) {
			return false;
		}

		double mouseX = event.x();
		double mouseY = event.y();

		// Bottom page arrow clicks
		int arrowY = this.boardTop + BOARD_HEIGHT - PAPER_INSET_BOTTOM - 14;
		int leftArrowX = this.boardLeft + PAPER_INSET_X + 12;
		int rightArrowX = this.boardLeft + BOARD_WIDTH - PAPER_INSET_X - 24;

		if (this.currentPage > 0
				&& mouseX >= leftArrowX - 2 && mouseX <= leftArrowX + 14
				&& mouseY >= arrowY - 2 && mouseY <= arrowY + 11) {
			this.playClickSound();
			this.previousPage();
			return true;
		}
		if (this.currentPage < this.getTotalPages() - 1
				&& mouseX >= rightArrowX - 2 && mouseX <= rightArrowX + 14
				&& mouseY >= arrowY - 2 && mouseY <= arrowY + 11) {
			this.playClickSound();
			this.nextPage();
			return true;
		}

		// Row checkbox toggle clicks
		int paperLeft = this.boardLeft + PAPER_INSET_X;
		int paperRight = this.boardLeft + BOARD_WIDTH - PAPER_INSET_X;
		int startY = this.boardTop + LIST_TOP_OFFSET;
		int startIndex = this.currentPage * ITEMS_PER_PAGE;
		int endIndex = Math.min(this.entries.size(), startIndex + ITEMS_PER_PAGE);

		for (int i = startIndex; i < endIndex; i++) {
			int rowIndex = i - startIndex;
			int rowTop = startY + rowIndex * ROW_HEIGHT;
			int rowBottom = rowTop + ROW_HEIGHT - 2;
			int rowLeft = paperLeft + 6;
			int rowRight = paperRight - 6;

			if (mouseX >= rowLeft && mouseX <= rowRight && mouseY >= rowTop && mouseY <= rowBottom) {
				MaterialListParser.ParsedEntry current = this.entries.get(i);
				this.entries.set(i, current.withChecked(!current.checked()));
				this.playClickSound();
				this.persistChanges();
				this.updateButtonStates();
				return true;
			}
		}

		return false;
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
		if (scrollY < 0) {
			this.nextPage();
			return true;
		} else if (scrollY > 0) {
			this.previousPage();
			return true;
		}
		return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		int key = event.key();
		if (key == GLFW.GLFW_KEY_LEFT || key == GLFW.GLFW_KEY_PAGE_UP) {
			this.previousPage();
			return true;
		}
		if (key == GLFW.GLFW_KEY_RIGHT || key == GLFW.GLFW_KEY_PAGE_DOWN) {
			this.nextPage();
			return true;
		}
		return super.keyPressed(event);
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	private void playClickSound() {
		Minecraft.getInstance().getSoundManager().play(
				SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F)
		);
	}
}
