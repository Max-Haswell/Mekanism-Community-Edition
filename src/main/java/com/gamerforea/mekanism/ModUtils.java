package com.gamerforea.mekanism;

import com.gamerforea.eventhelper.nexus.ModNexus;
import com.gamerforea.eventhelper.nexus.ModNexusFactory;
import com.gamerforea.eventhelper.nexus.NexusUtils;
import mekanism.common.inventory.container.ContainerFilter;
import mekanism.common.inventory.container.ContainerNull;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.Container;
import net.minecraft.tileentity.TileEntity;

import java.lang.reflect.Field;

@ModNexus(name = "Mekanism", uuid = "3988d02e-5223-48ad-a1a1-713b974085f6")
public final class ModUtils
{
	public static final ModNexusFactory NEXUS_FACTORY = NexusUtils.getFactory();

	public static TileEntity getOpenedTile(EntityPlayer player)
	{
		if (player != null)
		{
			Container container = player.openContainer;
			if (container != null && container != player.inventoryContainer)
			{
				if (container instanceof ContainerNull)
					return ((ContainerNull) container).getTileEntity();
				if (container instanceof ContainerFilter)
					return ((ContainerFilter) container).getTileEntity();
				for (Field field : container.getClass().getDeclaredFields())
				{
					if (TileEntity.class.isAssignableFrom(field.getType()))
					{
						try
						{
							field.setAccessible(true);
							TileEntity tile = (TileEntity) field.get(container);
							if (tile != null)
								return tile;
						}
						catch (IllegalAccessException ignored)
						{
						}
					}
				}
			}
		}
		return null;
	}
}
