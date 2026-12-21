package com.schematiccabook;

import net.fabricmc.api.ClientModInitializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class SchematicBookMod implements ClientModInitializer {
	public static final String MOD_ID = "schematiccabook";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	@Override
	public void onInitializeClient() {
		SchematicBookConfig.load();
		LOGGER.info("Schematic Book initialized (pack symbol: {})", SchematicBookConfig.get().packSymbol);
	}
}
