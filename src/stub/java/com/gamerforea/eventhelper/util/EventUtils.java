package com.gamerforea.eventhelper.util;

import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.world.World;
import net.minecraftforge.common.util.ForgeDirection;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.util.UUID;

/**
 * Зеркало реального util.EventUtils: все публичные статические методы, чьи сигнатуры
 * не содержат bukkit-типов (Action, DamageCause и т.п. — на клиенте org.bukkit нет,
 * поэтому такие перегрузки клиент и вызвать не может). Тела нейтральные: проверки
 * «нельзя» всегда дают false («можно»), права — true. Клиент без EventHelper не защищает.
 */
public final class EventUtils
{
	public static boolean cantBreak(@Nonnull EntityPlayer player, int x, int y, int z)
	{
		return false;
	}

	public static boolean cantBreak(@Nonnull EntityPlayer player, double x, double y, double z)
	{
		return false;
	}

	public static boolean cantBreak(@Nonnull EntityPlayer player, @Nullable World world, int x, int y, int z)
	{
		return false;
	}

	public static boolean cantBreak(@Nonnull EntityPlayer player, @Nullable World world, double x, double y, double z)
	{
		return false;
	}

	public static boolean cantDamage(@Nonnull Entity attacker, @Nonnull Entity victim)
	{
		return false;
	}

	public static boolean cantInteract(@Nonnull EntityPlayer player, @Nullable ItemStack stack, int x, int y, int z, @Nonnull ForgeDirection side)
	{
		return false;
	}

	public static boolean cantInteract(@Nonnull EntityPlayer player, @Nullable World world, @Nullable ItemStack stack, int x, int y, int z, @Nonnull ForgeDirection side)
	{
		return false;
	}

	public static boolean cantFromTo(@Nonnull World world, int fromX, int fromY, int fromZ, int toX, int toY, int toZ)
	{
		return false;
	}

	public static boolean cantFromTo(@Nonnull World world, int fromX, int fromY, int fromZ, @Nonnull ForgeDirection direction)
	{
		return false;
	}

	public static boolean cantTeleport(EntityPlayer player, World toWorld, double toX, double toY, double toZ)
	{
		return false;
	}

	public static boolean cantTeleport(EntityPlayer player, World fromWorld, double fromX, double fromY, double fromZ, World toWorld, double toX, double toY, double toZ)
	{
		return false;
	}

	public static boolean cantTeleport(Entity entity, World toWorld, double toX, double toY, double toZ)
	{
		return false;
	}

	public static boolean cantTeleport(Entity entity, World fromWorld, double fromX, double fromY, double fromZ, World toWorld, double toX, double toY, double toZ)
	{
		return false;
	}

	public static boolean isInPrivate(@Nonnull World world, int x, int y, int z)
	{
		return false;
	}

	public static boolean isInPrivate(@Nonnull Entity entity)
	{
		return false;
	}

	public static boolean isPrivateMember(@Nonnull EntityPlayer player, double x, double y, double z)
	{
		return false;
	}

	public static boolean isPrivateMember(@Nonnull EntityPlayer player, int x, int y, int z)
	{
		return false;
	}

	public static boolean isPrivateMember(@Nonnull EntityPlayer player, @Nullable World world, int x, int y, int z)
	{
		return false;
	}

	public static boolean isPrivateOwner(@Nonnull EntityPlayer player, double x, double y, double z)
	{
		return false;
	}

	public static boolean isPrivateOwner(@Nonnull EntityPlayer player, int x, int y, int z)
	{
		return false;
	}

	public static boolean isPrivateOwner(@Nonnull EntityPlayer player, @Nullable World world, int x, int y, int z)
	{
		return false;
	}

	public static boolean hasPermission(@Nullable EntityPlayer player, @Nonnull String permission)
	{
		return true;
	}

	public static boolean hasPermission(@Nullable UUID playerId, @Nonnull String permission)
	{
		return true;
	}

	public static boolean hasPermission(@Nullable String playerName, @Nonnull String permission)
	{
		return true;
	}
}
