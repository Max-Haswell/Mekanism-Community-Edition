package mekanism.common.inventory.container;

import invtweaks.api.container.ChestContainer;
import mekanism.common.block.BlockMachine;
import mekanism.common.inventory.slot.SlotPersonalChest;
import mekanism.common.tile.TileEntityPersonalChest;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.inventory.Container;
import net.minecraft.inventory.IInventory;
import net.minecraft.inventory.Slot;
import net.minecraft.item.ItemStack;

@ChestContainer(isLargeChest = true)
public class ContainerPersonalChest extends Container
{
	private TileEntityPersonalChest tileEntity;
	private IInventory itemInventory;
	private boolean isBlock;

	// TODO gamerforEA code start
	private final int itemStackSlot;
	// TODO gamerforEA code end

	public ContainerPersonalChest(InventoryPlayer inventory, TileEntityPersonalChest tentity, IInventory inv, boolean b)
	{
		this.tileEntity = tentity;
		this.itemInventory = inv;
		this.isBlock = b;
		if (this.isBlock)
		{
			this.tileEntity.open(inventory.player);
			this.tileEntity.openInventory();
		}
		else
			this.itemInventory.openInventory();

		for (int slotY = 0; slotY < 6; ++slotY)
		{
			for (int slotX = 0; slotX < 9; ++slotX)
			{
				this.addSlotToContainer(new SlotPersonalChest(this.getInv(), slotX + slotY * 9, 8 + slotX * 18, 26 + slotY * 18));
			}
		}

		for (int slotX = 0; slotX < 3; ++slotX)
		{
			for (int slotY = 0; slotY < 9; ++slotY)
			{
				this.addSlotToContainer(new SlotPersonalChest(inventory, slotY + slotX * 9 + 9, 8 + slotY * 18, 148 + slotX * 18));
			}
		}

		// TODO gamerforEA code start
		int currentSlot = inventory.currentItem;
		int slotNumber = -1;
		// TODO gamerforEA code end

		for (int slotX = 0; slotX < 9; ++slotX)
		{
			Slot slot = this.addSlotToContainer(new SlotPersonalChest(inventory, slotX, 8 + slotX * 18, 206));

			// TODO gamerforEA code start
			if (slot.getSlotIndex() == currentSlot)
				slotNumber = slot.slotNumber;
			// TODO gamerforEA code end
		}

		// TODO gamerforEA code start
		this.itemStackSlot = slotNumber;
		// TODO gamerforEA code end
	}

	public IInventory getInv()
	{
		return this.isBlock ? this.tileEntity : this.itemInventory;
	}

	@Override
	public void onContainerClosed(EntityPlayer entityplayer)
	{
		super.onContainerClosed(entityplayer);
		if (this.isBlock)
		{
			this.tileEntity.close(entityplayer);
			this.tileEntity.closeInventory();
		}
		else
			this.itemInventory.closeInventory();
	}

	@Override
	public boolean canInteractWith(EntityPlayer player)
	{
		// TODO gamerforEA code replace, old code:
		// return !this.isBlock || this.tileEntity.isUseableByPlayer(player);
		return this.isBlock ? this.tileEntity.isUseableByPlayer(player) : this.itemInventory.isUseableByPlayer(player);
		// TODO gamerforEA code end
	}

	@Override
	public ItemStack transferStackInSlot(EntityPlayer player, int slotID)
	{
		// TODO gamerforEA code start
		if (slotID == this.itemStackSlot)
			return null;
		if (!this.canInteractWith(player))
			return null;
		// TODO gamerforEA code end

		ItemStack stack = null;
		Slot currentSlot = (Slot) this.inventorySlots.get(slotID);
		if (currentSlot != null && currentSlot.getHasStack())
		{
			ItemStack slotStack = currentSlot.getStack();
			stack = slotStack.copy();
			if (slotID < 54)
			{
				if (!this.mergeItemStack(slotStack, 54, this.inventorySlots.size(), true))
					return null;
			}
			else if (!this.mergeItemStack(slotStack, 0, 54, false))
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
	public ItemStack slotClick(int slotNumber, int destSlot, int modifier, EntityPlayer player)
	{
		// TODO gamerforEA code start
		if (slotNumber == this.itemStackSlot)
			return null;
		if (modifier == 2 && destSlot == this.itemStackSlot)
			return null;
		if (!this.canInteractWith(player))
			return null;
		// TODO gamerforEA code end

		if (modifier == 2 && destSlot >= 0 && destSlot < 9)
		{
			ItemStack itemStack = player.inventory.getStackInSlot(destSlot);
			if (BlockMachine.MachineType.get(itemStack) == BlockMachine.MachineType.PERSONAL_CHEST)
				return null;
		}

		return super.slotClick(slotNumber, destSlot, modifier, player);
	}
}
