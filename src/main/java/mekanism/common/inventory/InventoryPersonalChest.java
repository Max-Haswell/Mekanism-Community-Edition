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
		this.entityPlayer = player;

		// TODO gamerforEA code start
		this.stack = this.getStack();
		if (this.stack != null && this.stack.getItem() instanceof ItemBlockMachine && BlockMachine.MachineType.get(this.stack) == BlockMachine.MachineType.PERSONAL_CHEST)
		{
			if (!this.stack.hasTagCompound())
				this.stack.setTagCompound(new NBTTagCompound());
			NBTTagCompound nbt = this.stack.getTagCompound();
			if (!nbt.hasKey(NBT_KEY_UID))
				nbt.setString(NBT_KEY_UID, UUID.randomUUID().toString());
		}
		// TODO gamerforEA code end

		this.read();
	}

	public InventoryPersonalChest(ItemStack stack)
	{
		super("PersonalChest", false, 55);
		this.itemStack = stack;

		// TODO gamerforEA code start
		this.stack = stack;
		// TODO gamerforEA code end

		this.read();
	}

	@Override
	public void markDirty()
	{
		super.markDirty();
		if (!this.reading)
			this.write();

	}

	@Override
	public void openInventory()
	{
		this.read();
	}

	@Override
	public void closeInventory()
	{
		this.write();
	}

	public void write()
	{
		// TODO gamerforEA code start
		if (!this.isUseableByPlayer(this.entityPlayer))
			return;
		// TODO gamerforEA code end

		NBTTagList tagList = new NBTTagList();

		for (int slotCount = 0; slotCount < this.getSizeInventory(); ++slotCount)
		{
			if (this.getStackInSlot(slotCount) != null)
			{
				NBTTagCompound tagCompound = new NBTTagCompound();
				tagCompound.setByte("Slot", (byte) slotCount);
				this.getStackInSlot(slotCount).writeToNBT(tagCompound);
				tagList.appendTag(tagCompound);
			}
		}

		if (this.getStack() != null)
			((ISustainedInventory) this.getStack().getItem()).setInventory(tagList, this.getStack());

	}

	public void read()
	{
		// TODO gamerforEA code start
		if (!this.isUseableByPlayer(this.entityPlayer))
			return;
		// TODO gamerforEA code end

		if (!this.reading)
		{
			this.reading = true;
			NBTTagList tagList = ((ISustainedInventory) this.getStack().getItem()).getInventory(this.getStack());
			if (tagList != null)
				for (int tagCount = 0; tagCount < tagList.tagCount(); ++tagCount)
				{
					NBTTagCompound tagCompound = tagList.getCompoundTagAt(tagCount);
					byte slotID = tagCompound.getByte("Slot");
					if (slotID >= 0 && slotID < this.getSizeInventory())
						this.setInventorySlotContents(slotID, ItemStack.loadItemStackFromNBT(tagCompound));
				}

			this.reading = false;
		}
	}

	public ItemStack getStack()
	{
		return this.itemStack != null ? this.itemStack : this.entityPlayer.getCurrentEquippedItem();
	}
}
