package com.gamerforea.eventhelper.config;

import net.minecraft.block.Block;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;

/** Заглушка для клиентской сборки: чёрные списки пусты (всё разрешено). */
public class ItemBlockList
{
	public ItemBlockList()
	{
	}

	public ItemBlockList(boolean allMeta)
	{
	}

	public boolean contains(ItemStack stack)
	{
		return false;
	}

	public boolean contains(Item item, int meta)
	{
		return false;
	}

	public boolean contains(Block block, int meta)
	{
		return false;
	}
}
