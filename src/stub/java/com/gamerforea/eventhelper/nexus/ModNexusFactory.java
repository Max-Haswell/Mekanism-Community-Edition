package com.gamerforea.eventhelper.nexus;

import com.gamerforea.eventhelper.fake.FakePlayerContainerEntity;
import com.gamerforea.eventhelper.fake.FakePlayerContainerTileEntity;
import com.gamerforea.eventhelper.fake.FakePlayerContainerWorld;
import com.mojang.authlib.GameProfile;
import net.minecraft.entity.Entity;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.World;
import net.minecraftforge.common.util.FakePlayer;

/** Заглушка для клиентской сборки: фейковые игроки не создаются (getFake возвращает null). */
public class ModNexusFactory
{
	private final GameProfile profile;

	public ModNexusFactory(GameProfile profile)
	{
		this.profile = profile;
	}

	public GameProfile getProfile()
	{
		return profile;
	}

	public FakePlayer getFake(World world)
	{
		return null;
	}

	public FakePlayerContainerEntity wrapFake(Entity entity)
	{
		return new FakePlayerContainerEntity();
	}

	public FakePlayerContainerTileEntity wrapFake(TileEntity tile)
	{
		return new FakePlayerContainerTileEntity();
	}

	public FakePlayerContainerWorld wrapFake(World world)
	{
		return new FakePlayerContainerWorld();
	}
}
