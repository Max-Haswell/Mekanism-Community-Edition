package mekanism.common.inventory.container;

import mekanism.common.tile.TileEntityContainerBlock;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.Container;

public class ContainerNull extends Container
{
	private TileEntityContainerBlock tileEntity;

	// TODO gamerforEA code start
	public TileEntityContainerBlock getTileEntity()
	{
		return this.tileEntity;
	}
	// TODO gamerforEA code end

	public ContainerNull(EntityPlayer player, TileEntityContainerBlock tile)
	{
		this.tileEntity = tile;

		if (this.tileEntity != null)
		{
			this.tileEntity.open(player);
			this.tileEntity.openInventory();
		}
	}

	public ContainerNull(TileEntityContainerBlock tile)
	{
		this.tileEntity = tile;
	}

	public ContainerNull()
	{
	}

	@Override
	public void onContainerClosed(EntityPlayer entityplayer)
	{
		super.onContainerClosed(entityplayer);

		if (this.tileEntity != null)
		{
			this.tileEntity.close(entityplayer);
			this.tileEntity.closeInventory();
		}
	}

	@Override
	public boolean canInteractWith(EntityPlayer entityplayer)
	{
		if (this.tileEntity != null)
		{
			return this.tileEntity.isUseableByPlayer(entityplayer);
		}

		return true;
	}
}
