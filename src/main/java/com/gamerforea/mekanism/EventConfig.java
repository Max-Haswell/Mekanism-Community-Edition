package com.gamerforea.mekanism;

import com.gamerforea.eventhelper.config.*;

import static net.minecraftforge.common.config.Configuration.CATEGORY_GENERAL;

@Config(name = "Mekanism")
public final class EventConfig
{
	private static final String CATEGORY_OTHER = "other";
	private static final String CATEGORY_BLACKLISTS = "blacklists";

	@ConfigItemBlockList(name = "formulaicAssemblicator",
						 category = CATEGORY_BLACKLISTS,
						 comment = "Чёрный список блоков для Формульного сборщика",
						 oldName = "formulaicAssemblicatorBlackList",
						 oldCategory = CATEGORY_GENERAL)
	public static final ItemBlockList formulaicAssemblicatorBlackList = new ItemBlockList(true);

	@ConfigItemBlockList(name = "digitalMiner",
						 category = CATEGORY_BLACKLISTS,
						 comment = "Чёрный список блоков для Цифрового шахтёра")
	public static final ItemBlockList digitalMinerBlackList = new ItemBlockList();

	@ConfigBoolean(category = CATEGORY_OTHER,
				   comment = "Включить GUI наковальни для Робита",
				   oldCategory = CATEGORY_GENERAL)
	public static boolean robitRepairGui = true;

	@ConfigBoolean(category = CATEGORY_OTHER,
				   comment = "Расширенные проверки в сетевом коде (больше безопасность, но есть риск поломки какого-то функционала)",
				   oldCategory = CATEGORY_GENERAL)
	public static boolean paranoidNetwork = true;

	public static void init()
	{
		ConfigUtils.readConfig(EventConfig.class);
	}

	static
	{
		init();
	}
}