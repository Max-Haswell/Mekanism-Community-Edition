package mekanism.common.inventory.container;

import mekanism.common.tile.TileEntityContainerBlock;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.inventory.Container;
import net.minecraft.inventory.Slot;
import net.minecraft.item.ItemStack;

public class ContainerFilter extends Container
{
	private TileEntityContainerBlock tileEntity;

	// TODO gamerforEA code start
	public TileEntityContainerBlock getTileEntity()
	{
		return this.tileEntity;
	}
	// TODO gamerforEA code end

	public ContainerFilter(InventoryPlayer inventory, TileEntityContainerBlock tile)
	{
		this.tileEntity = tile;

		int slotY;

		for (slotY = 0; slotY < 3; slotY++)
		{
			for (int slotX = 0; slotX < 9; slotX++)
			{
				this.addSlotToContainer(new Slot(inventory, slotX + slotY * 9 + 9, 8 + slotX * 18, 84 + slotY * 18));
			}
		}

		for (slotY = 0; slotY < 9; slotY++)
		{
			this.addSlotToContainer(new Slot(inventory, slotY, 8 + slotY * 18, 142));
		}

		this.tileEntity.open(inventory.player);
		this.tileEntity.openInventory();
	}

	@Override
	public void onContainerClosed(EntityPlayer entityplayer)
	{
		super.onContainerClosed(entityplayer);

		this.tileEntity.close(entityplayer);
		this.tileEntity.closeInventory();
	}

	@Override
	public boolean canInteractWith(EntityPlayer entityplayer)
	{
		return this.tileEntity.isUseableByPlayer(entityplayer);
	}

	@Override
	public ItemStack transferStackInSlot(EntityPlayer player, int slotID)
	{
		ItemStack stack = null;
		Slot currentSlot = (Slot) this.inventorySlots.get(slotID);

		if (currentSlot != null && currentSlot.getHasStack())
		{
			ItemStack slotStack = currentSlot.getStack();
			stack = slotStack.copy();

			if (slotID >= 0 && slotID <= 26)
			{
				if (!this.mergeItemStack(slotStack, 27, this.inventorySlots.size(), false))
				{
					return null;
				}
			}
			else if (slotID > 26)
			{
				if (!this.mergeItemStack(slotStack, 0, 26, false))
				{
					return null;
				}
			}
			else
			{
				if (!this.mergeItemStack(slotStack, 0, this.inventorySlots.size(), true))
				{
					return null;
				}
			}

			if (slotStack.stackSize == 0)
			{
				currentSlot.putStack(null);
			}
			else
			{
				currentSlot.onSlotChanged();
			}

			if (slotStack.stackSize == stack.stackSize)
			{
				return null;
			}

			currentSlot.onPickupFromSlot(player, slotStack);
		}

		return stack;
	}
}
