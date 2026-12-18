package mekanism.common.inventory.container;

import mekanism.common.entity.EntityRobit;
import mekanism.common.inventory.slot.SlotEnergy;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.inventory.Container;
import net.minecraft.inventory.Slot;
import net.minecraft.item.ItemStack;

public class ContainerRobitMain extends Container
{
	private EntityRobit robit;

	// TODO gamerforEA code start
	public EntityRobit getRobit()
	{
		return this.robit;
	}
	// TODO gamerforEA code end

	public ContainerRobitMain(InventoryPlayer inventory, EntityRobit entity)
	{
		this.robit = entity;
		this.addSlotToContainer(new SlotEnergy.SlotDischarge(entity, 27, 153, 17));
		this.robit.openInventory();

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
	public void onContainerClosed(EntityPlayer entityplayer)
	{
		super.onContainerClosed(entityplayer);
		this.robit.closeInventory();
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
		return null;
	}
}
