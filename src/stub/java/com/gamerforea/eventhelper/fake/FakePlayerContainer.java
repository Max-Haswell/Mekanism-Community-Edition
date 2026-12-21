package com.gamerforea.eventhelper.fake;

import com.gamerforea.eventhelper.util.ExplosionByPlayer;
import com.mojang.authlib.GameProfile;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.world.World;
import net.minecraftforge.common.util.FakePlayer;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;

/**
 * Зеркало реального com.gamerforea.eventhelper.fake.FakePlayerContainer (EventHelper 1.13.12):
 * все публичные члены идентичны настоящим (сигнатуры совпадают байт в байт), тела — нейтральные.
 * Клиентский прогон идёт без защиты («можно»), чтобы моды вроде Railcraft могли звать
 * настоящие методы без NoSuchMethodError, когда настоящий EventHelper не установлен.
 */
public abstract class FakePlayerContainer
{
	public GameProfile profile;

	protected FakePlayerContainer(@Nonnull FakePlayer modFake)
	{
		this.profile = modFake == null ? null : modFake.getGameProfile();
	}

	protected FakePlayerContainer(@Nullable FakePlayerContainer fake)
	{
		this.profile = fake == null ? null : fake.profile;
	}

	protected FakePlayerContainer(@Nullable GameProfile modFakeProfile)
	{
		this.profile = modFakeProfile;
	}

	@Nullable
	public abstract World getWorld();

	@Nullable
	public final EntityPlayer get()
	{
		return null;
	}

	@Nullable
	public final FakePlayer getPlayer()
	{
		return null;
	}

	public final void setRealPlayer(@Nullable Entity entity)
	{
		if (entity instanceof EntityPlayer)
		{
			this.setProfile((EntityPlayer) entity);
		}
	}

	public final void setRealPlayer(@Nullable EntityPlayer player)
	{
		this.setProfile(player);
	}

	public final void setParent(@Nullable FakePlayerContainer container)
	{
		this.profile = container == null ? null : container.profile;
	}

	@Nullable
	public final GameProfile getProfile()
	{
		return this.profile;
	}

	public final void setProfile(@Nullable Entity entity)
	{
		this.setProfile(entity instanceof EntityPlayer ? (EntityPlayer) entity : null);
	}

	public final void setProfile(@Nullable EntityPlayer player)
	{
		this.setProfile(player == null ? null : player.getGameProfile());
	}

	public final void setProfile(@Nullable GameProfile profile)
	{
		this.profile = profile == null || !profile.isComplete() ? null : profile;
	}

	public final boolean cantBreak(int x, int y, int z)
	{
		return false;
	}

	public final boolean cantBreak(double x, double y, double z)
	{
		return false;
	}

	public final boolean cantDamage(@Nonnull Entity target)
	{
		return false;
	}

	@Nonnull
	public final ExplosionByPlayer createExplosion(@Nullable Entity entityIn, double x, double y, double z, float strength, boolean isSmoking)
	{
		return new ExplosionByPlayer(this.profile, null, this.getWorld(), entityIn, x, y, z, strength);
	}

	@Nonnull
	public final ExplosionByPlayer newExplosion(@Nullable Entity entityIn, double x, double y, double z, float strength, boolean isFlaming, boolean isSmoking)
	{
		return new ExplosionByPlayer(this.profile, null, this.getWorld(), entityIn, x, y, z, strength);
	}

	public final void writeToNBT(NBTTagCompound nbt)
	{
	}

	public final void readFromNBT(NBTTagCompound nbt)
	{
	}
}
