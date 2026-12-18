package mekanism.common.util;

import mekanism.api.EnumColor;
import mekanism.api.util.StackUtils;
import mekanism.common.base.ISideConfiguration;
import mekanism.common.content.transporter.Finder;
import mekanism.common.content.transporter.InvStack;
import mekanism.common.tile.TileEntityBin;
import mekanism.common.tile.TileEntityLogisticalSorter;
import net.minecraft.inventory.IInventory;
import net.minecraft.inventory.ISidedInventory;
import net.minecraft.inventory.InventoryLargeChest;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.tileentity.TileEntityChest;
import net.minecraftforge.common.util.ForgeDirection;

public final class InventoryUtils
{
	public static final int[] EMPTY = new int[0];

	public static int[] getIntRange(int start, int end)
	{
		int[] ret = new int[1 + end - start];

		for (int i = start; i <= end; ret[i - start] = i++)
		{
		}

		return ret;
	}

	public static IInventory checkChestInv(IInventory inv)
	{
		if (inv instanceof TileEntityChest)
		{
			TileEntityChest main = (TileEntityChest) inv;
			TileEntityChest adj = null;
			if (main.adjacentChestXNeg != null)
				adj = main.adjacentChestXNeg;
			else if (main.adjacentChestXPos != null)
				adj = main.adjacentChestXPos;
			else if (main.adjacentChestZNeg != null)
				adj = main.adjacentChestZNeg;
			else if (main.adjacentChestZPos != null)
				adj = main.adjacentChestZPos;

			if (adj != null)
				return new InventoryLargeChest("", main, adj);
		}

		return inv;
	}

	// TODO gamerforEA use maxStackSize variable for size limit, replace getInventoryStackLimit()
	public static ItemStack putStackInInventory(IInventory inv, ItemStack stack, int side, boolean force)
	{
		inv = checkChestInv(inv);
		if (force && inv instanceof TileEntityLogisticalSorter)
			return ((TileEntityLogisticalSorter) inv).sendHome(stack.copy());
		else
		{
			ItemStack toInsert = stack.copy();

			// TODO gamerforEA code replace, old code: int maxStackSize = inv.getInventoryStackLimit();
			int maxStackSize = Math.min(toInsert.getMaxStackSize(), inv.getInventoryStackLimit());
			// TODO gamerforEA code end

			if (!(inv instanceof ISidedInventory))
			{
				for (int i = 0; i <= inv.getSizeInventory() - 1; ++i)
				{
					if (force || inv.isItemValidForSlot(i, toInsert))
					{
						ItemStack inSlot = inv.getStackInSlot(i);

						if (inSlot == null)
						{
							if (toInsert.stackSize <= maxStackSize)
							{
								inv.setInventorySlotContents(i, toInsert);
								inv.markDirty();
								return null;
							}

							int rejects = toInsert.stackSize - maxStackSize;
							ItemStack toSet = toInsert.copy();
							toSet.stackSize = maxStackSize;
							ItemStack remains = toInsert.copy();
							remains.stackSize = rejects;
							inv.setInventorySlotContents(i, toSet);
							inv.markDirty();
							toInsert = remains;
						}
						else if (areItemsStackable(toInsert, inSlot) && inSlot.stackSize < Math.min(inSlot.getMaxStackSize(), maxStackSize))
						{
							int max = Math.min(inSlot.getMaxStackSize(), maxStackSize);
							if (inSlot.stackSize + toInsert.stackSize <= max)
							{
								ItemStack toSet = toInsert.copy();
								toSet.stackSize += inSlot.stackSize;
								inv.setInventorySlotContents(i, toSet);
								inv.markDirty();
								return null;
							}

							int rejects = inSlot.stackSize + toInsert.stackSize - max;
							ItemStack toSet = toInsert.copy();
							toSet.stackSize = max;
							ItemStack remains = toInsert.copy();
							remains.stackSize = rejects;
							inv.setInventorySlotContents(i, toSet);
							inv.markDirty();
							toInsert = remains;
						}
					}
				}
			}
			else
			{
				ISidedInventory sidedInventory = (ISidedInventory) inv;
				int[] slots = sidedInventory.getAccessibleSlotsFromSide(ForgeDirection.OPPOSITES[side]);
				if (slots != null && slots.length != 0)
				{
					if (force && sidedInventory instanceof TileEntityBin && ForgeDirection.OPPOSITES[side] == 0)
						slots = sidedInventory.getAccessibleSlotsFromSide(1);

					for (int get = 0; get <= slots.length - 1; ++get)
					{
						int slotID = slots[get];
						if (force || sidedInventory.isItemValidForSlot(slotID, toInsert) && sidedInventory.canInsertItem(slotID, toInsert, ForgeDirection.OPPOSITES[side]))
						{
							ItemStack inSlot = inv.getStackInSlot(slotID);
							if (inSlot == null)
							{
								if (toInsert.stackSize <= maxStackSize)
								{
									inv.setInventorySlotContents(slotID, toInsert);
									inv.markDirty();
									return null;
								}

								int rejects = toInsert.stackSize - maxStackSize;
								ItemStack toSet = toInsert.copy();
								toSet.stackSize = maxStackSize;
								ItemStack remains = toInsert.copy();
								remains.stackSize = rejects;
								inv.setInventorySlotContents(slotID, toSet);
								inv.markDirty();
								toInsert = remains;
							}
							else if (areItemsStackable(toInsert, inSlot) && inSlot.stackSize < Math.min(inSlot.getMaxStackSize(), maxStackSize))
							{
								int max = Math.min(inSlot.getMaxStackSize(), maxStackSize);
								if (inSlot.stackSize + toInsert.stackSize <= max)
								{
									ItemStack toSet = toInsert.copy();
									toSet.stackSize += inSlot.stackSize;
									inv.setInventorySlotContents(slotID, toSet);
									inv.markDirty();
									return null;
								}

								int rejects = inSlot.stackSize + toInsert.stackSize - max;
								ItemStack toSet = toInsert.copy();
								toSet.stackSize = max;
								ItemStack remains = toInsert.copy();
								remains.stackSize = rejects;
								inv.setInventorySlotContents(slotID, toSet);
								inv.markDirty();
								toInsert = remains;
							}
						}
					}
				}
			}

			return toInsert;
		}
	}

	public static boolean areItemsStackable(ItemStack toInsert, ItemStack inSlot)
	{
		return inSlot.isItemEqual(toInsert) && ItemStack.areItemStackTagsEqual(inSlot, toInsert);
	}

	public static InvStack takeTopItem(IInventory inventory, int side, int amount)
	{
		inventory = checkChestInv(inventory);
		if (!(inventory instanceof ISidedInventory))
		{
			for (int i = inventory.getSizeInventory() - 1; i >= 0; --i)
			{
				if (inventory.getStackInSlot(i) != null && inventory.getStackInSlot(i).stackSize > 0)
				{
					ItemStack toSend = inventory.getStackInSlot(i).copy();
					toSend.stackSize = Math.min(amount, toSend.stackSize);
					return new InvStack(inventory, i, toSend);
				}
			}
		}
		else
		{
			ISidedInventory sidedInventory = (ISidedInventory) inventory;
			int[] slots = sidedInventory.getAccessibleSlotsFromSide(ForgeDirection.OPPOSITES[side]);
			if (slots != null)
				for (int get = slots.length - 1; get >= 0; --get)
				{
					int slotID = slots[get];
					if (sidedInventory.getStackInSlot(slotID) != null && sidedInventory.getStackInSlot(slotID).stackSize > 0)
					{
						ItemStack toSend = sidedInventory.getStackInSlot(slotID).copy();
						toSend.stackSize = Math.min(amount, toSend.stackSize);
						if (sidedInventory.canExtractItem(slotID, toSend, ForgeDirection.OPPOSITES[side]))
							return new InvStack(inventory, slotID, toSend);
					}
				}
		}

		return null;
	}

	public static InvStack takeDefinedItem(IInventory inventory, int side, ItemStack type, int min, int max)
	{
		inventory = checkChestInv(inventory);
		InvStack ret = new InvStack(inventory);
		if (!(inventory instanceof ISidedInventory))
			for (int i = inventory.getSizeInventory() - 1; i >= 0; --i)
			{
				ItemStack stack = inventory.getStackInSlot(i);
				if (stack != null && StackUtils.equalsWildcard(stack, type))
				{
					// TODO gamerforEA code start
					ItemStack lastStack = ret.getStack();
					if (lastStack != null && !ItemStack.areItemStackTagsEqual(stack, lastStack))
						continue;
					// TODO gamerforEA code end

					int current = ret.getStack() != null ? ret.getStack().stackSize : 0;
					if (current + stack.stackSize <= max)
						ret.appendStack(i, stack.copy());
					else
					{
						ItemStack copy = stack.copy();
						copy.stackSize = max - current;
						ret.appendStack(i, copy);
					}

					if (ret.getStack() != null && ret.getStack().stackSize == max)
						return ret;
				}
			}
		else
		{
			ISidedInventory sidedInventory = (ISidedInventory) inventory;
			int[] slots = sidedInventory.getAccessibleSlotsFromSide(ForgeDirection.OPPOSITES[side]);
			if (slots != null && slots.length != 0)
				for (int get = slots.length - 1; get >= 0; --get)
				{
					int slotID = slots[get];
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
							if (sidedInventory.canExtractItem(slotID, copy, ForgeDirection.OPPOSITES[side]))
								ret.appendStack(slotID, copy);
						}
						else
						{
							ItemStack copy = stack.copy();
							if (sidedInventory.canExtractItem(slotID, copy, ForgeDirection.OPPOSITES[side]))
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

		return ret != null && ret.getStack() != null && ret.getStack().stackSize >= min ? ret : null;
	}

	public static InvStack takeTopStack(IInventory inventory, int side, Finder id)
	{
		inventory = checkChestInv(inventory);
		if (!(inventory instanceof ISidedInventory))
		{
			for (int i = inventory.getSizeInventory() - 1; i >= 0; --i)
			{
				if (inventory.getStackInSlot(i) != null && id.modifies(inventory.getStackInSlot(i)))
				{
					ItemStack toSend = inventory.getStackInSlot(i).copy();
					return new InvStack(inventory, i, toSend);
				}
			}
		}
		else
		{
			ISidedInventory sidedInventory = (ISidedInventory) inventory;
			int[] slots = sidedInventory.getAccessibleSlotsFromSide(ForgeDirection.OPPOSITES[side]);
			if (slots != null && slots.length != 0)
				for (int get = slots.length - 1; get >= 0; --get)
				{
					int slotID = slots[get];
					if (sidedInventory.getStackInSlot(slotID) != null && id.modifies(sidedInventory.getStackInSlot(slotID)))
					{
						ItemStack toSend = sidedInventory.getStackInSlot(slotID);
						if (sidedInventory.canExtractItem(slotID, toSend, ForgeDirection.OPPOSITES[side]))
							return new InvStack(inventory, slotID, toSend);
					}
				}
		}

		return null;
	}

	// TODO gamerforEA use maxStackSize variable for size limit, replace getInventoryStackLimit()
	public static boolean canInsert(TileEntity tileEntity, EnumColor color, ItemStack stack, int side, boolean force)
	{
		if (!(tileEntity instanceof IInventory))
			return false;
		else if (force && tileEntity instanceof TileEntityLogisticalSorter)
			return ((TileEntityLogisticalSorter) tileEntity).canSendHome(stack);
		else
		{
			if (!force && tileEntity instanceof ISideConfiguration)
			{
				ISideConfiguration config = (ISideConfiguration) tileEntity;
				int tileSide = config.getOrientation();
				EnumColor configColor = config.getEjector().getInputColor(ForgeDirection.getOrientation(MekanismUtils.getBaseOrientation(side, tileSide)).getOpposite());
				if (config.getEjector().hasStrictInput() && configColor != null && configColor != color)
					return false;
			}

			IInventory inv = checkChestInv((IInventory) tileEntity);

			// TODO gamerforEA code replace, old code: int maxStackSize = inv.getInventoryStackLimit();
			int maxStackSize = Math.min(stack.getMaxStackSize(), inv.getInventoryStackLimit());
			// TODO gamerforEA code end

			if (!(inv instanceof ISidedInventory))
			{
				for (int i = 0; i <= inv.getSizeInventory() - 1; ++i)
				{
					if (force || inv.isItemValidForSlot(i, stack))
					{
						ItemStack inSlot = inv.getStackInSlot(i);
						if (inSlot == null)
						{
							if (stack.stackSize <= maxStackSize)
								return true;

							int rejects = stack.stackSize - maxStackSize;
							if (rejects < stack.stackSize)
								return true;
						}
						else if (areItemsStackable(stack, inSlot) && inSlot.stackSize < Math.min(inSlot.getMaxStackSize(), maxStackSize))
						{
							int max = Math.min(inSlot.getMaxStackSize(), maxStackSize);
							if (inSlot.stackSize + stack.stackSize <= max)
								return true;

							int rejects = inSlot.stackSize + stack.stackSize - max;
							if (rejects < stack.stackSize)
								return true;
						}
					}
				}
			}
			else
			{
				ISidedInventory sidedInventory = (ISidedInventory) inv;
				int[] slots = sidedInventory.getAccessibleSlotsFromSide(ForgeDirection.OPPOSITES[side]);
				if (slots != null && slots.length != 0)
				{
					if (force && sidedInventory instanceof TileEntityBin && ForgeDirection.OPPOSITES[side] == 0)
						slots = sidedInventory.getAccessibleSlotsFromSide(1);

					for (int get = 0; get <= slots.length - 1; ++get)
					{
						int slotID = slots[get];
						if (force || sidedInventory.isItemValidForSlot(slotID, stack) && sidedInventory.canInsertItem(slotID, stack, ForgeDirection.OPPOSITES[side]))
						{
							ItemStack inSlot = inv.getStackInSlot(slotID);
							if (inSlot == null)
							{
								if (stack.stackSize <= maxStackSize)
									return true;

								int rejects = stack.stackSize - maxStackSize;
								if (rejects < stack.stackSize)
									return true;
							}
							else if (areItemsStackable(stack, inSlot) && inSlot.stackSize < Math.min(inSlot.getMaxStackSize(), maxStackSize))
							{
								int max = Math.min(inSlot.getMaxStackSize(), maxStackSize);
								if (inSlot.stackSize + stack.stackSize <= max)
									return true;

								int rejects = inSlot.stackSize + stack.stackSize - max;
								if (rejects < stack.stackSize)
									return true;
							}
						}
					}
				}
			}

			return false;
		}
	}
}
