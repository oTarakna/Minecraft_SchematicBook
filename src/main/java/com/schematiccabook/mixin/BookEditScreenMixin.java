package com.schematiccabook.mixin;

import com.schematiccabook.MaterialListParser;
import com.schematiccabook.client.ClipboardScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.MultiLineEditBox;
import net.minecraft.client.gui.screens.inventory.BookEditScreen;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

@Mixin(BookEditScreen.class)
public abstract class BookEditScreenMixin {
	@Shadow
	@Final
	private Player owner;

	@Shadow
	@Final
	private ItemStack book;

	@Shadow
	@Final
	private InteractionHand hand;

	@Shadow
	@Final
	private List<String> pages;

	@Shadow
	private MultiLineEditBox page;

	@Unique
	private boolean schematiccabook$redirected = false;

	@Inject(method = "init", at = @At("HEAD"), cancellable = true)
	private void schematiccabook$interceptLitematicaBook(CallbackInfo ci) {
		if (ClipboardScreen.consumeBypassNextBookEdit()) {
			return;
		}

		if (MaterialListParser.isLitematicaBook(this.pages)) {
			this.schematiccabook$redirected = true;
			ci.cancel();
			Minecraft.getInstance().gui.setScreen(
					new ClipboardScreen(this.owner, this.book, this.hand, this.pages)
			);
		}
	}

	@Inject(method = "setInitialFocus", at = @At("HEAD"), cancellable = true)
	private void schematiccabook$skipFocusWhenRedirected(CallbackInfo ci) {
		if (this.schematiccabook$redirected || this.page == null) {
			ci.cancel();
		}
	}
}
