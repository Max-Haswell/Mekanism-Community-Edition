package mekanism.common.inventory.container;

import com.gamerforea.mekanism.EventConfig;
import mekanism.common.entity.EntityRobit;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.inventory.ContainerRepair;
import net.minecraft.item.ItemStack;

public class ContainerRobitRepair extends ContainerRepair
{
	public EntityRobit robit;

	public ContainerRobitRepair(InventoryPlayer inventory, EntityRobit entity)
	{
		super(inventory, entity.worldObj, 0, 0, 0, inventory.player);
		this.robit = entity;
	}

	@Override
	public boolean canInteractWith(EntityPlayer entityplayer)
	{
		// TODO gamerforEA code start
		if (!EventConfig.robitRepairGui)
			return false;
		// TODO gamerforEA code end

		return !this.robit.isDead;
	}

	// TODO gamerforEA code start
	@Override
	public ItemStack slotClick(int p_75144_1_, int p_75144_2_, int p_75144_3_, EntityPlayer p_75144_4_)
	{
		if (!EventConfig.robitRepairGui)
			return null;
		return super.slotClick(p_75144_1_, p_75144_2_, p_75144_3_, p_75144_4_);
	}

	@Override
	public ItemStack transferStackInSlot(EntityPlayer p_82846_1_, int p_82846_2_)
	{
		if (!EventConfig.robitRepairGui)
			return null;
		return super.transferStackInSlot(p_82846_1_, p_82846_2_);
	}
	// TODO gamerforEA code end
}
