package com.gamerforea.eventhelper.fake;

import com.mojang.authlib.GameProfile;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.World;
import net.minecraftforge.common.util.FakePlayer;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;

/**
 * Зеркало реального FakePlayerContainerTileEntity: три настоящих конструктора
 * (FakePlayer|FakePlayerContainer|GameProfile, TileEntity) — Railcraft зовёт
 * именно (GameProfile, TileEntity); безаргументный оставлен для ядра CE.
 */
public final class FakePlayerContainerTileEntity extends FakePlayerContainer
{
	@Nullable
	private final TileEntity tile;

	public FakePlayerContainerTileEntity()
	{
		super((GameProfile) null);
		this.tile = null;
	}

	public FakePlayerContainerTileEntity(@Nonnull FakePlayer modFake, @Nonnull TileEntity tile)
	{
		super(modFake);
		this.tile = tile;
	}

	public FakePlayerContainerTileEntity(@Nonnull FakePlayerContainer fake, @Nonnull TileEntity tile)
	{
		super(fake);
		this.tile = tile;
	}

	public FakePlayerContainerTileEntity(@Nonnull GameProfile modFakeProfile, @Nonnull TileEntity tile)
	{
		super(modFakeProfile);
		this.tile = tile;
	}

	@Override
	public final World getWorld()
	{
		return this.tile == null ? null : this.tile.getWorldObj();
	}
}
