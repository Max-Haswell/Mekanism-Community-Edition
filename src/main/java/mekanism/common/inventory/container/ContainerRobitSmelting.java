package mekanism.common.inventory.container;

import mekanism.common.entity.EntityRobit;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.inventory.Container;
import net.minecraft.inventory.ICrafting;
import net.minecraft.inventory.Slot;
import net.minecraft.inventory.SlotFurnace;
import net.minecraft.item.ItemStack;
import net.minecraft.item.crafting.FurnaceRecipes;
import net.minecraft.tileentity.TileEntityFurnace;

public class ContainerRobitSmelting extends Container
{
	public EntityRobit robit;
	private int lastCookTime = 0;
	private int lastBurnTime = 0;
	private int lastItemBurnTime = 0;

	public ContainerRobitSmelting(InventoryPlayer inventory, EntityRobit entity)
	{
		this.robit = entity;
		this.robit.openInventory();
		this.addSlotToContainer(new Slot(entity, 28, 56, 17));
		this.addSlotToContainer(new Slot(entity, 29, 56, 53));
		this.addSlotToContainer(new SlotFurnace(inventory.player, entity, 30, 116, 35));

		for (int slotY = 0; slotY < 3; ++slotY)
		{
			for (int slotX = 0; slotX < 9; ++slotX)
			{
				this.addSlotToContainer(new Slot(inventory, slotX + slotY * 9 + 9, 8 + slotX * 18, 84 + slotY * 18));
			}
		}

		for (int var5 = 0; var5 < 9; ++var5)
		{
			this.addSlotToContainer(new Slot(inventory, var5, 8 + var5 * 18, 142));
		}

	}

	@Override
	public boolean canInteractWith(EntityPlayer player)
	{
		// TODO gamerforEA add condition [2]
		return !this.robit.isDead && this.robit.canInteractWith(player);
	}

	@Override
	public void addCraftingToCrafters(ICrafting icrafting)
	{
		super.addCraftingToCrafters(icrafting);
		icrafting.sendProgressBarUpdate(this, 0, this.robit.furnaceCookTime);
		icrafting.sendProgressBarUpdate(this, 1, this.robit.furnaceBurnTime);
		icrafting.sendProgressBarUpdate(this, 2, this.robit.currentItemBurnTime);
	}

	@Override
	public void detectAndSendChanges()
	{
		super.detectAndSendChanges();

		for (int i = 0; i < this.crafters.size(); ++i)
		{
			ICrafting icrafting = (ICrafting) this.crafters.get(i);
			if (this.lastCookTime != this.robit.furnaceCookTime)
				icrafting.sendProgressBarUpdate(this, 0, this.robit.furnaceCookTime);

			if (this.lastBurnTime != this.robit.furnaceBurnTime)
				icrafting.sendProgressBarUpdate(this, 1, this.robit.furnaceBurnTime);

			if (this.lastItemBurnTime != this.robit.currentItemBurnTime)
				icrafting.sendProgressBarUpdate(this, 2, this.robit.currentItemBurnTime);
		}

		this.lastCookTime = this.robit.furnaceCookTime;
		this.lastBurnTime = this.robit.furnaceBurnTime;
		this.lastItemBurnTime = this.robit.currentItemBurnTime;
	}

	@Override
	public void updateProgressBar(int i, int j)
	{
		if (i == 0)
			this.robit.furnaceCookTime = j;

		if (i == 1)
			this.robit.furnaceBurnTime = j;

		if (i == 2)
			this.robit.currentItemBurnTime = j;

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
			if (slotID == 2)
			{
				if (!this.mergeItemStack(slotStack, 3, 39, true))
					return null;
			}
			else if (slotID != 1 && slotID != 0)
			{
				if (FurnaceRecipes.smelting().getSmeltingResult(slotStack) != null)
				{
					if (!this.mergeItemStack(slotStack, 0, 1, false))
						return null;
				}
				else if (TileEntityFurnace.isItemFuel(slotStack))
				{
					if (!this.mergeItemStack(slotStack, 1, 2, false))
						return null;
				}
				else if (slotID >= 3 && slotID < 30)
				{
					if (!this.mergeItemStack(slotStack, 30, 39, false))
						return null;
				}
				else if (slotID >= 30 && slotID < 39 && !this.mergeItemStack(slotStack, 3, 30, false))
					return null;
			}
			else if (!this.mergeItemStack(slotStack, 3, 39, false))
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
