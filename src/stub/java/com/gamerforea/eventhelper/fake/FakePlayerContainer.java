package com.gamerforea.eventhelper.fake;

import com.mojang.authlib.GameProfile;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.world.World;
import net.minecraftforge.common.util.FakePlayer;

/**
 * Заглушка для клиентской сборки: проверки EventHelper не выполняются
 * (cantBreak/cantDamage всегда false, профиль не сохраняется).
 */
public class FakePlayerContainer
{
	public FakePlayerContainer()
	{
	}

	public World getWorld()
	{
		return null;
	}

	public EntityPlayer get()
	{
		return null;
	}

	public FakePlayer getPlayer()
	{
		return null;
	}

	public void setRealPlayer(Entity entity)
	{
	}

	public void setRealPlayer(EntityPlayer player)
	{
	}

	public GameProfile getProfile()
	{
		return null;
	}

	public void setProfile(GameProfile profile)
	{
	}

	public void setProfile(Entity entity)
	{
	}

	public void setProfile(EntityPlayer player)
	{
	}

	public boolean cantBreak(int x, int y, int z)
	{
		return false;
	}

	public boolean cantBreak(double x, double y, double z)
	{
		return false;
	}

	public boolean cantDamage(Entity entity)
	{
		return false;
	}

	public void reset()
	{
	}

	public void writeToNBT(NBTTagCompound nbtTags)
	{
	}

	public void readFromNBT(NBTTagCompound nbtTags)
	{
	}
}
