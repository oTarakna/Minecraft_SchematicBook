package com.schematiccabook.mixin;

import com.schematiccabook.BookExporter;
import fi.dy.masa.litematica.gui.GuiMainMenu;
import fi.dy.masa.litematica.gui.GuiMaterialList;
import fi.dy.masa.litematica.gui.widgets.WidgetListMaterialList;
import fi.dy.masa.litematica.gui.widgets.WidgetMaterialListEntry;
import fi.dy.masa.litematica.materials.MaterialListBase;
import fi.dy.masa.litematica.materials.MaterialListEntry;
import fi.dy.masa.malilib.gui.GuiListBase;
import fi.dy.masa.malilib.gui.button.ButtonGeneric;
import fi.dy.masa.malilib.util.StringUtils;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = GuiMaterialList.class, remap = false)
public abstract class GuiMaterialListMixin extends GuiListBase<MaterialListEntry, WidgetMaterialListEntry, WidgetListMaterialList> {
	@Shadow
	@Final
	private MaterialListBase materialList;

	protected GuiMaterialListMixin(int listX, int listY) {
		super(listX, listY);
	}

	@Inject(method = "createButtons", at = @At("TAIL"))
	private void schematiccabook$addToBookButton(CallbackInfo ci) {
		String label = StringUtils.translate("schematiccabook.gui.button.to_book");
		int buttonWidth = this.getStringWidth(label) + 16;

		// Position directly to the left of Litematica's bottom-right Main Menu button
		String mainMenuLabel = StringUtils.translate(
				GuiMainMenu.ButtonListenerChangeMenu.ButtonType.MAIN_MENU.getLabelKey()
		);
		int mainMenuWidth = this.getStringWidth(mainMenuLabel) + 20;

		int x = this.getScreenWidth() - mainMenuWidth - 10 - buttonWidth - 4;
		int y = this.getScreenHeight() - 36;

		ButtonGeneric toBookButton = new ButtonGeneric(x, y, buttonWidth, 20, label);
		boolean hasBook = BookExporter.hasWritableBook(Minecraft.getInstance());
		toBookButton.setEnabled(hasBook);

		if (!hasBook) {
			toBookButton.setHoverStrings(StringUtils.translate("schematiccabook.gui.button.to_book.tooltip.no_book"));
		}

		this.addButton(toBookButton, (button, mouseButton) -> {
			if (BookExporter.hasWritableBook(Minecraft.getInstance())) {
				BookExporter.exportToBook(this.materialList);
			} else {
				toBookButton.setEnabled(false);
				BookExporter.exportToBook(this.materialList);
			}
		});
	}
}
