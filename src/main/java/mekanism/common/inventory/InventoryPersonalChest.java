package mekanism.common.inventory;

import mekanism.common.base.ISustainedInventory;
import mekanism.common.block.BlockMachine;
import mekanism.common.item.ItemBlockMachine;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.InventoryBasic;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;

import java.util.UUID;

public class InventoryPersonalChest extends InventoryBasic
{
	public EntityPlayer entityPlayer;
	public ItemStack itemStack;

	public boolean reading;

	// TODO gamerforEA code start
	private static final String NBT_KEY_UID = "UID";
	private final ItemStack stack;

	private static boolean isSameItemInventory(ItemStack base, ItemStack comparison)
	{
		if (base == null || comparison == null)
			return false;

		if (base.getItem() != comparison.getItem())
			return false;

		if (!base.hasTagCompound() || !comparison.hasTagCompound())
			return false;

		String baseUID = base.getTagCompound().getString(NBT_KEY_UID);
		String comparisonUID = comparison.getTagCompound().getString(NBT_KEY_UID);
		return baseUID != null && baseUID.equals(comparisonUID);
	}

	@Override
	public boolean isUseableByPlayer(EntityPlayer player)
	{
		return super.isUseableByPlayer(player) && isSameItemInventory(this.stack, this.getStack());
	}
	// TODO gamerforEA code end

	public InventoryPersonalChest(EntityPlayer player)
	{
		super("PersonalChest", false, 55);
		entityPlayer = player;

		// TODO gamerforEA code start
		stack = getStack();
		if (stack != null && stack.getItem() instanceof ItemBlockMachine && BlockMachine.MachineType.get(stack) == BlockMachine.MachineType.PERSONAL_CHEST)
		{
			if (!stack.hasTagCompound())
				stack.setTagCompound(new NBTTagCompound());
			NBTTagCompound nbt = stack.getTagCompound();
			if (!nbt.hasKey(NBT_KEY_UID))
				nbt.setString(NBT_KEY_UID, UUID.randomUUID().toString());
		}
		// TODO gamerforEA code end

		read();
	}

	public InventoryPersonalChest(ItemStack stack)
	{
		super("PersonalChest", false, 55);
		itemStack = stack;

		// TODO gamerforEA code start
		this.stack = stack;
		// TODO gamerforEA code end

		read();
	}

	@Override
	public void markDirty()
	{
		super.markDirty();

		if(!reading)
		{
			write();
		}
	}

	@Override
	public void openInventory()
	{
		read();
	}

	@Override
	public void closeInventory()
	{
		write();
	}

	public void write()
	{
		// TODO gamerforEA code start
		if (!isUseableByPlayer(entityPlayer))
			return;
		// TODO gamerforEA code end

		NBTTagList tagList = new NBTTagList();

		for(int slotCount = 0; slotCount < getSizeInventory(); slotCount++)
		{
			if(getStackInSlot(slotCount) != null)
			{
				NBTTagCompound tagCompound = new NBTTagCompound();
				tagCompound.setByte("Slot", (byte)slotCount);
				getStackInSlot(slotCount).writeToNBT(tagCompound);
				tagList.appendTag(tagCompound);
			}
		}

		if(getStack() != null)
		{
			if (getStack().getItem() instanceof ISustainedInventory) {
                            ((ISustainedInventory)getStack().getItem()).setInventory(tagList, getStack());
                        } else {
                            System.out.println("Avoiding a server crash as : " + getStack().getItem().getClass().getName() + " is not a sustained inventory.");
                        }
		}
	}

	public void read()
	{
		// TODO gamerforEA code start
		if (!isUseableByPlayer(entityPlayer))
			return;
		// TODO gamerforEA code end

		if(reading)
		{
			return;
		}

                if (getStack() != null && !(getStack().getItem() instanceof ISustainedInventory)) return;
		reading = true;

		NBTTagList tagList = ((ISustainedInventory)getStack().getItem()).getInventory(getStack());

		if(tagList != null)
		{
			for(int tagCount = 0; tagCount < tagList.tagCount(); tagCount++)
			{
				NBTTagCompound tagCompound = (NBTTagCompound)tagList.getCompoundTagAt(tagCount);
				byte slotID = tagCompound.getByte("Slot");

				if(slotID >= 0 && slotID < getSizeInventory())
				{
					setInventorySlotContents(slotID, ItemStack.loadItemStackFromNBT(tagCompound));
				}
			}
		}

		reading = false;
	}

	public ItemStack getStack()
	{
		return itemStack != null ? itemStack : entityPlayer.getCurrentEquippedItem();
	}
}
