package com.gamerforea.eventhelper.util;

import com.gamerforea.eventhelper.fake.FakePlayerContainer;
import com.mojang.authlib.GameProfile;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.world.Explosion;
import net.minecraft.world.World;
import net.minecraftforge.common.util.FakePlayer;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;

/**
 * Зеркало реального util.ExplosionByPlayer: конструкторы и статические фабрики с теми же
 * сигнатурами; тела нейтральные — объект создаётся, но НЕ подрывается (на клиенте
 * взрывы — забота сервера). extends Explosion даёт наследование боевых методов.
 */
public final class ExplosionByPlayer extends Explosion
{
	public ExplosionByPlayer(@Nonnull GameProfile modFakeProfile, @Nullable EntityPlayer player, @Nonnull World world, @Nullable Entity exploder, double x, double y, double z, float size)
	{
		super(world, exploder, x, y, z, size);
	}

	public ExplosionByPlayer(@Nonnull FakePlayer modFake, @Nullable EntityPlayer player, @Nonnull World world, @Nullable Entity exploder, double x, double y, double z, float size)
	{
		super(world, exploder, x, y, z, size);
	}

	public ExplosionByPlayer(@Nonnull FakePlayerContainer fake, @Nonnull World world, @Nullable Entity exploder, double x, double y, double z, float size)
	{
		super(world, exploder, x, y, z, size);
	}

	public ExplosionByPlayer(@Nullable EntityPlayer player, @Nonnull World world, @Nullable Entity exploder, double x, double y, double z, float size)
	{
		super(world, exploder, x, y, z, size);
	}

	public static ExplosionByPlayer createExplosion(@Nonnull GameProfile modFakeProfile, @Nullable EntityPlayer player, @Nonnull World world, @Nullable Entity exploder, double x, double y, double z, float size, boolean smoke)
	{
		return new ExplosionByPlayer(modFakeProfile, player, world, exploder, x, y, z, size);
	}

	public static ExplosionByPlayer createExplosion(@Nonnull FakePlayer modFake, @Nullable EntityPlayer player, @Nonnull World world, @Nullable Entity exploder, double x, double y, double z, float size, boolean smoke)
	{
		return new ExplosionByPlayer(modFake, player, world, exploder, x, y, z, size);
	}

	public static ExplosionByPlayer createExplosion(@Nonnull FakePlayerContainer fake, @Nonnull World world, @Nullable Entity exploder, double x, double y, double z, float size, boolean smoke)
	{
		return new ExplosionByPlayer(fake, world, exploder, x, y, z, size);
	}

	public static ExplosionByPlayer createExplosion(@Nonnull EntityPlayer player, @Nonnull World world, @Nullable Entity exploder, double x, double y, double z, float size, boolean smoke)
	{
		return new ExplosionByPlayer(player, world, exploder, x, y, z, size);
	}

	public static ExplosionByPlayer newExplosion(@Nonnull GameProfile modFakeProfile, @Nullable EntityPlayer player, @Nonnull World world, @Nullable Entity exploder, double x, double y, double z, float size, boolean flame, boolean smoke)
	{
		return new ExplosionByPlayer(modFakeProfile, player, world, exploder, x, y, z, size);
	}

	public static ExplosionByPlayer newExplosion(@Nonnull FakePlayer modFake, @Nullable EntityPlayer player, @Nonnull World world, @Nullable Entity exploder, double x, double y, double z, float size, boolean flame, boolean smoke)
	{
		return new ExplosionByPlayer(modFake, player, world, exploder, x, y, z, size);
	}

	public static ExplosionByPlayer newExplosion(@Nonnull FakePlayerContainer fake, @Nonnull World world, @Nullable Entity exploder, double x, double y, double z, float size, boolean flame, boolean smoke)
	{
		return new ExplosionByPlayer(fake, world, exploder, x, y, z, size);
	}

	public static ExplosionByPlayer newExplosion(@Nonnull EntityPlayer player, @Nonnull World world, @Nullable Entity exploder, double x, double y, double z, float size, boolean flame, boolean smoke)
	{
		return new ExplosionByPlayer(player, world, exploder, x, y, z, size);
	}
}
