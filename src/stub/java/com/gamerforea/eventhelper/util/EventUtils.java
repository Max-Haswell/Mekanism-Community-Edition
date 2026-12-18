package com.gamerforea.eventhelper.util;

import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;

/**
 * Заглушка для клиентской сборки: проверки защиты регионов не выполняются
 * (cantBreak/cantDamage всегда false — разрешено). Серверная логика
 * выполняется на сервере, где установлен настоящий EventHelper.
 */
public final class EventUtils
{
	private EventUtils()
	{
	}

	public static boolean cantBreak(EntityPlayer player, int x, int y, int z)
	{
		return false;
	}

	public static boolean cantBreak(EntityPlayer player, double x, double y, double z)
	{
		return false;
	}

	public static boolean cantDamage(Entity source, Entity target)
	{
		return false;
	}
}
