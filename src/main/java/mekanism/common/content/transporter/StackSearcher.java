package mekanism.common.content.transporter;

import mekanism.api.util.StackUtils;
import mekanism.common.util.InventoryUtils;
import net.minecraft.inventory.IInventory;
import net.minecraft.inventory.ISidedInventory;
import net.minecraft.item.ItemStack;
import net.minecraftforge.common.util.ForgeDirection;

public class StackSearcher
{
	public int i;
	public int[] slots;
	public IInventory theInventory;
	public ForgeDirection side;

	public StackSearcher(IInventory inventory, ForgeDirection direction)
	{
		this.theInventory = InventoryUtils.checkChestInv(inventory);
		this.side = direction;
		if (!(this.theInventory instanceof ISidedInventory))
			this.i = inventory.getSizeInventory();
		else
		{
			this.slots = ((ISidedInventory) this.theInventory).getAccessibleSlotsFromSide(this.side.getOpposite().ordinal());
			if (this.slots != null)
				this.i = this.slots.length;
		}

	}

	public InvStack takeTopStack(Finder id)
	{
		if (!(this.theInventory instanceof ISidedInventory))
		{
			--this.i;

			while (this.i >= 0)
			{
				if (this.theInventory.getStackInSlot(this.i) != null && id.modifies(this.theInventory.getStackInSlot(this.i)))
				{
					ItemStack toSend = this.theInventory.getStackInSlot(this.i).copy();
					return new InvStack(this.theInventory, this.i, toSend);
				}

				--this.i;
			}
		}
		else if (this.slots != null && this.slots.length != 0)
		{
			--this.i;

			for (; this.i >= 0; --this.i)
			{
				int slotID = this.slots[this.i];
				if (this.theInventory.getStackInSlot(slotID) != null && id.modifies(this.theInventory.getStackInSlot(slotID)))
				{
					ItemStack toSend = this.theInventory.getStackInSlot(slotID);
					if (((ISidedInventory) this.theInventory).canExtractItem(slotID, toSend, this.side.getOpposite().ordinal()))
						return new InvStack(this.theInventory, slotID, toSend);
				}
			}
		}

		return null;
	}

	public InvStack takeDefinedItem(ItemStack type, int min, int max)
	{
		InvStack ret = new InvStack(this.theInventory);
		if (!(this.theInventory instanceof ISidedInventory))
		{
			--this.i;

			for (; this.i >= 0; --this.i)
			{
				ItemStack stack = this.theInventory.getStackInSlot(this.i);
				if (stack != null && StackUtils.equalsWildcard(stack, type))
				{
					// TODO gamerforEA code start
					ItemStack lastStack = ret.getStack();
					if (lastStack != null && !ItemStack.areItemStackTagsEqual(stack, lastStack))
						continue;
					// TODO gamerforEA code end

					int current = ret.getStack() != null ? ret.getStack().stackSize : 0;
					if (current + stack.stackSize <= max)
						ret.appendStack(this.i, stack.copy());
					else
					{
						ItemStack copy = stack.copy();
						copy.stackSize = max - current;
						ret.appendStack(this.i, copy);
					}

					if (ret.getStack() != null && ret.getStack().stackSize == max)
						return ret;
				}
			}
		}
		else
		{
			ISidedInventory sidedInventory = (ISidedInventory) this.theInventory;
			int[] slots = sidedInventory.getAccessibleSlotsFromSide(this.side.getOpposite().ordinal());
			if (slots != null && slots.length != 0)
			{
				--this.i;

				for (; this.i >= 0; --this.i)
				{
					int slotID = slots[this.i];
					ItemStack stack = sidedInventory.getStackInSlot(slotID);
					if (stack != null && StackUtils.equalsWildcard(stack, type))
					{
						// TODO gamerforEA code start
						ItemStack lastStack = ret.getStack();
						if (lastStack != null && !ItemStack.areItemStackTagsEqual(stack, lastStack))
							continue;
						// TODO gamerforEA code end

						int current = ret.getStack() != null ? ret.getStack().stackSize : 0;
						if (current + stack.stackSize <= max)
						{
							ItemStack copy = stack.copy();
							if (sidedInventory.canExtractItem(slotID, copy, this.side.getOpposite().ordinal()))
								ret.appendStack(slotID, copy);
						}
						else
						{
							ItemStack copy = stack.copy();
							if (sidedInventory.canExtractItem(slotID, copy, this.side.getOpposite().ordinal()))
							{
								copy.stackSize = max - current;
								ret.appendStack(slotID, copy);
							}
						}

						if (ret.getStack() != null && ret.getStack().stackSize == max)
							return ret;
					}
				}
			}
		}

		return ret != null && ret.getStack() != null && ret.getStack().stackSize >= min ? ret : null;
	}
}
