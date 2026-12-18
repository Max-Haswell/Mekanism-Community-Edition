package mekanism.common.inventory.container;

import mekanism.common.entity.EntityRobit;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.inventory.Container;
import net.minecraft.inventory.Slot;
import net.minecraft.item.ItemStack;

public class ContainerRobitInventory extends Container
{
	public EntityRobit robit;

	public ContainerRobitInventory(InventoryPlayer inventory, EntityRobit entity)
	{
		this.robit = entity;
		this.robit.openInventory();

		for (int slotY = 0; slotY < 3; ++slotY)
		{
			for (int slotX = 0; slotX < 9; ++slotX)
			{
				this.addSlotToContainer(new Slot(entity, slotX + slotY * 9, 8 + slotX * 18, 18 + slotY * 18));
			}
		}

		for (int slotX = 0; slotX < 3; ++slotX)
		{
			for (int slotY = 0; slotY < 9; ++slotY)
			{
				this.addSlotToContainer(new Slot(inventory, slotY + slotX * 9 + 9, 8 + slotY * 18, 84 + slotX * 18));
			}
		}

		for (int var6 = 0; var6 < 9; ++var6)
		{
			this.addSlotToContainer(new Slot(inventory, var6, 8 + var6 * 18, 142));
		}

	}

	@Override
	public boolean canInteractWith(EntityPlayer player)
	{
		// TODO gamerforEA add condition [2]
		return !this.robit.isDead && this.robit.canInteractWith(player);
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
			if (slotID < 27)
			{
				if (!this.mergeItemStack(slotStack, 27, this.inventorySlots.size(), true))
					return null;
			}
			else if (!this.mergeItemStack(slotStack, 0, 27, false))
				return null;

			if (slotStack.stackSize == 0)
				currentSlot.putStack(null);
			else
				currentSlot.onSlotChanged();

			if (slotStack.stackSize == stack.stackSize)
				return null;

			currentSlot.onPickupFromSlot(player, slotStack);
		}

		return stack;
	}

	@Override
	public void onContainerClosed(EntityPlayer entityplayer)
	{
		super.onContainerClosed(entityplayer);
		this.robit.closeInventory();
	}
}
