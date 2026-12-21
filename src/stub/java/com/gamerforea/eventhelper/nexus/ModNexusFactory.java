package com.gamerforea.eventhelper.nexus;

import com.gamerforea.eventhelper.fake.FakePlayerContainerEntity;
import com.gamerforea.eventhelper.fake.FakePlayerContainerTileEntity;
import com.gamerforea.eventhelper.fake.FakePlayerContainerWorld;
import com.mojang.authlib.GameProfile;
import net.minecraft.entity.Entity;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.util.FakePlayer;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.nio.charset.StandardCharsets;
import java.util.UUID;

/**
 * Зеркало реального nexus.ModNexusFactory: wrapFake зовёт настоящие конструкторы
 * (GameProfile, X) — так же, как это делает настоящий EventHelper и Railcraft.
 */
public class ModNexusFactory
{
	@Nullable
	private final GameProfile modFakeProfile;

	public ModNexusFactory(@Nullable GameProfile modFakeProfile)
	{
		this.modFakeProfile = modFakeProfile;
	}

	@Nullable
	public GameProfile getProfile()
	{
		return this.modFakeProfile;
	}

	@Nullable
	public FakePlayer getFake(@Nonnull World world)
	{
		// Настоящий FastUtils.getFake строит FakePlayer только для WorldServer
		// (конструктор Forge требует WorldServer). На клиентском мире (WorldClient)
		// фейк невозможен и у настоящего EventHelper — возвращаем null, вызывающий
		// код CE обрабатывает null (player используется лишь в cantDamage/cantBreak).
		if (world instanceof WorldServer)
		{
			GameProfile profile = this.modFakeProfile;
			if (profile == null || !profile.isComplete())
			{
				byte[] bytes = "[EventHelper]".getBytes(StandardCharsets.UTF_8);
				profile = new GameProfile(UUID.nameUUIDFromBytes(bytes), "[EventHelper]");
			}
			return new FakePlayer((WorldServer) world, profile);
		}
		return null;
	}

	@Nonnull
	public FakePlayerContainerEntity wrapFake(@Nonnull Entity entity)
	{
		return new FakePlayerContainerEntity(this.modFakeProfile, entity);
	}

	@Nonnull
	public FakePlayerContainerTileEntity wrapFake(@Nonnull TileEntity tile)
	{
		return new FakePlayerContainerTileEntity(this.modFakeProfile, tile);
	}

	@Nonnull
	public FakePlayerContainerWorld wrapFake(@Nonnull World world)
	{
		return new FakePlayerContainerWorld(this.modFakeProfile, world);
	}
}
