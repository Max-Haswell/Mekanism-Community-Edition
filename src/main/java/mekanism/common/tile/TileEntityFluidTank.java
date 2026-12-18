package mekanism.common.tile;

import io.netty.buffer.ByteBuf;
import mekanism.api.Coord4D;
import mekanism.api.IConfigurable;
import mekanism.api.MekanismConfig;
import mekanism.api.Range4D;
import mekanism.common.Mekanism;
import mekanism.common.Tier;
import mekanism.common.base.*;
import mekanism.common.network.PacketTileEntity;
import mekanism.common.security.ISecurityTile;
import mekanism.common.tile.component.TileComponentSecurity;
import mekanism.common.util.*;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.MathHelper;
import net.minecraftforge.common.util.ForgeDirection;
import net.minecraftforge.fluids.*;

import java.util.ArrayList;

public class TileEntityFluidTank extends TileEntityContainerBlock
		implements IActiveState, IConfigurable, IFluidHandler, ISustainedTank, IFluidContainerManager, ITankManager,
		ISecurityTile, ITierUpgradeable
{
	public boolean isActive;
	public boolean clientActive;
	public FluidTank fluidTank;
	public FluidContainerUtils.ContainerEditMode editMode = FluidContainerUtils.ContainerEditMode.BOTH;
	public Tier.FluidTankTier tier = Tier.FluidTankTier.BASIC;
	public int updateDelay;
	public int prevAmount;
	public int valve;
	public Fluid valveFluid;
	public float prevScale;
	public boolean needsPacket;
	public int currentRedstoneLevel;
	public TileComponentSecurity securityComponent = new TileComponentSecurity(this);

	public TileEntityFluidTank()
	{
		super("FluidTank");
		this.fluidTank = new FluidTank(this.tier.storage);
		this.inventory = new ItemStack[2];
	}

	@Override
	public boolean upgrade(Tier.BaseTier upgradeTier)
	{
		if (upgradeTier.ordinal() != this.tier.ordinal() + 1)
		{
			return false;
		}
		else
		{
			this.tier = Tier.FluidTankTier.values()[upgradeTier.ordinal()];
			this.fluidTank.setCapacity(this.tier.storage);
			Mekanism.packetHandler.sendToReceivers(new PacketTileEntity.TileEntityMessage(Coord4D.get(this), this.getNetworkedData(new ArrayList())), new Range4D(Coord4D.get(this)));
			this.markDirty();
			return true;
		}
	}

	@Override
	public boolean canSetFacing(int facing)
	{
		return false;
	}

	@Override
	public void onUpdate()
	{
		if (this.worldObj.isRemote)
		{
			if (this.updateDelay > 0)
			{
				--this.updateDelay;
				if (this.updateDelay == 0 && this.clientActive != this.isActive)
				{
					this.isActive = this.clientActive;
					MekanismUtils.updateBlock(this.worldObj, this.xCoord, this.yCoord, this.zCoord);
				}
			}

			float targetScale = (float) (this.fluidTank.getFluid() != null ? this.fluidTank.getFluid().amount : 0) / (float) this.fluidTank.getCapacity();
			if ((double) Math.abs(this.prevScale - targetScale) > 0.01D)
			{
				this.prevScale = (9.0F * this.prevScale + targetScale) / 10.0F;
			}
		}
		else
		{
			if (this.updateDelay > 0)
			{
				--this.updateDelay;
				if (this.updateDelay == 0 && this.clientActive != this.isActive)
				{
					this.needsPacket = true;
				}
			}

			if (this.valve > 0)
			{
				--this.valve;
				if (this.valve == 0)
				{
					this.valveFluid = null;
					this.needsPacket = true;
				}
			}

			if (this.fluidTank.getFluidAmount() != this.prevAmount)
			{
				MekanismUtils.saveChunk(this);
				this.needsPacket = true;
			}

			this.prevAmount = this.fluidTank.getFluidAmount();
			if (this.inventory[0] != null)
			{
				this.manageInventory();
			}

			if (this.isActive)
			{
				this.activeEmit();
			}

			int newRedstoneLevel = this.getRedstoneLevel();
			if (newRedstoneLevel != this.currentRedstoneLevel)
			{
				this.markDirty();
				this.currentRedstoneLevel = newRedstoneLevel;
			}

			if (this.needsPacket)
			{
				Mekanism.packetHandler.sendToAllAround(new PacketTileEntity.TileEntityMessage(Coord4D.get(this), this.getNetworkedData(new ArrayList())), Coord4D.get(this).getTargetPoint(50.0D));
			}

			this.needsPacket = false;
		}

	}

	@Override
	public String getInventoryName()
	{
		return LangUtils.localize("tile.FluidTank" + this.tier.getBaseTier().getName() + ".name");
	}

	private void activeEmit()
	{
		if (this.fluidTank.getFluid() != null)
		{
			TileEntity tileEntity = Coord4D.get(this).getFromSide(ForgeDirection.DOWN).getTileEntity(this.worldObj);
			if (tileEntity instanceof IFluidHandler)
			{
				FluidStack toDrain = new FluidStack(this.fluidTank.getFluid(), Math.min(this.tier.output, this.fluidTank.getFluidAmount()));
				this.fluidTank.drain(((IFluidHandler) tileEntity).fill(ForgeDirection.UP, toDrain, true), true);
			}
		}

	}

	private void manageInventory()
	{
		if (this.inventory[0] != null)
		{
			if (this.inventory[0].getItem() instanceof IFluidContainerItem)
			{
				if (this.editMode == FluidContainerUtils.ContainerEditMode.FILL && this.fluidTank.getFluidAmount() > 0)
				{
					// TODO gamerforEA code replace, old code:
					// FluidContainerUtils.handleContainerItemFill(this, this.fluidTank, 0, 1);
					ItemStack prevStack = this.inventory[0];
					if (prevStack.stackSize > 1)
					{
						prevStack = prevStack.copy();
						this.inventory[0].stackSize = 1;
					}

					FluidContainerUtils.handleContainerItemFill(this, this.fluidTank, 0, 1);

					if (prevStack.stackSize > 1)
					{
						ItemStack newStack = this.inventory[0];
						if (newStack == null || newStack.stackSize <= 0)
						{
							this.inventory[0] = prevStack;
							prevStack.stackSize--;
						}
						else
							this.worldObj.spawnEntityInWorld(new EntityItem(this.worldObj, this.xCoord, this.yCoord + 0.5, this.zCoord, newStack.copy()));
					}
					// TODO gamerforEA code end
				}
				else if (this.editMode == FluidContainerUtils.ContainerEditMode.EMPTY)
				{
					FluidStack ret = FluidContainerUtils.handleContainerItemEmpty(this, this.inventory, this.fluidTank.getFluid(), this.getCurrentNeeded(), 0, 1, null);
					if (ret != null)
					{
						this.fluidTank.setFluid(PipeUtils.copy(ret, Math.min(this.fluidTank.getCapacity(), ret.amount)));
						int rejects = Math.max(0, ret.amount - this.fluidTank.getCapacity());
						if (rejects > 0)
						{
							this.pushUp(PipeUtils.copy(ret, rejects), true);
						}
					}
				}
			}
			else if (!FluidContainerRegistry.isEmptyContainer(this.inventory[0]) || this.editMode != FluidContainerUtils.ContainerEditMode.BOTH && this.editMode != FluidContainerUtils.ContainerEditMode.FILL)
			{
				if (FluidContainerRegistry.isFilledContainer(this.inventory[0]) && (this.editMode == FluidContainerUtils.ContainerEditMode.BOTH || this.editMode == FluidContainerUtils.ContainerEditMode.EMPTY))
				{
					FluidStack ret = FluidContainerUtils.handleRegistryItemEmpty(this, this.inventory, this.fluidTank.getFluid(), this.getCurrentNeeded(), 0, 1, null);
					if (ret != null)
					{
						this.fluidTank.setFluid(PipeUtils.copy(ret, Math.min(this.fluidTank.getCapacity(), ret.amount)));
						int rejects = Math.max(0, ret.amount - this.fluidTank.getCapacity());
						if (rejects > 0)
						{
							this.pushUp(PipeUtils.copy(ret, rejects), true);
						}
					}
				}
			}
			else
			{
				FluidContainerUtils.handleRegistryItemFill(this, this.fluidTank, 0, 1);
			}
		}

	}

	public int pushUp(FluidStack fluid, boolean doFill)
	{
		Coord4D up = Coord4D.get(this).getFromSide(ForgeDirection.UP);
		if (up.getTileEntity(this.worldObj) instanceof TileEntityFluidTank)
		{
			IFluidHandler handler = (IFluidHandler) up.getTileEntity(this.worldObj);
			if (handler.canFill(ForgeDirection.DOWN, fluid.getFluid()))
			{
				return handler.fill(ForgeDirection.DOWN, fluid, doFill);
			}
		}

		return 0;
	}

	@Override
	public boolean canExtractItem(int slotID, ItemStack itemstack, int side)
	{
		return slotID == 1;
	}

	@Override
	public boolean isItemValidForSlot(int slotID, ItemStack itemstack)
	{
		if (slotID == 0)
		{
			if (itemstack.getItem() instanceof IFluidContainerItem)
			{
				return true;
			}

			if (FluidContainerRegistry.isFilledContainer(itemstack))
			{
				FluidStack stack = FluidContainerRegistry.getFluidForFilledItem(itemstack);
				if (this.fluidTank.getFluid() == null || this.fluidTank.getFluid().isFluidEqual(stack))
				{
					return this.editMode == FluidContainerUtils.ContainerEditMode.EMPTY || this.editMode == FluidContainerUtils.ContainerEditMode.BOTH;
				}
			}
			else if (FluidContainerRegistry.isEmptyContainer(itemstack))
			{
				return this.editMode == FluidContainerUtils.ContainerEditMode.FILL || this.editMode == FluidContainerUtils.ContainerEditMode.BOTH;
			}
		}

		return false;
	}

	@Override
	public int[] getAccessibleSlotsFromSide(int side)
	{
		return side == 0 ? new int[] { 1 } : side == 1 ? new int[] { 0 } : InventoryUtils.EMPTY;
	}

	@Override
	public void writeToNBT(NBTTagCompound nbtTags)
	{
		super.writeToNBT(nbtTags);
		nbtTags.setInteger("tier", this.tier.ordinal());
		nbtTags.setBoolean("isActive", this.isActive);
		nbtTags.setInteger("editMode", this.editMode.ordinal());
		if (this.fluidTank.getFluid() != null)
		{
			nbtTags.setTag("fluidTank", this.fluidTank.writeToNBT(new NBTTagCompound()));
		}

	}

	@Override
	public void readFromNBT(NBTTagCompound nbtTags)
	{
		super.readFromNBT(nbtTags);
		this.tier = Tier.FluidTankTier.values()[nbtTags.getInteger("tier")];
		this.clientActive = this.isActive = nbtTags.getBoolean("isActive");
		this.editMode = FluidContainerUtils.ContainerEditMode.values()[nbtTags.getInteger("editMode")];
		if (nbtTags.hasKey("fluidTank"))
		{
			this.fluidTank.setCapacity(this.tier.storage);
			this.fluidTank.readFromNBT(nbtTags.getCompoundTag("fluidTank"));
		}

	}

	@Override
	public void handlePacketData(ByteBuf dataStream)
	{
		super.handlePacketData(dataStream);
		if (this.worldObj.isRemote)
		{
			this.tier = Tier.FluidTankTier.values()[dataStream.readInt()];
			this.fluidTank.setCapacity(this.tier.storage);
			this.clientActive = dataStream.readBoolean();
			this.valve = dataStream.readInt();
			this.editMode = FluidContainerUtils.ContainerEditMode.values()[dataStream.readInt()];
			if (this.valve > 0)
			{
				this.valveFluid = FluidRegistry.getFluid(dataStream.readInt());
			}
			else
			{
				this.valveFluid = null;
			}

			if (dataStream.readInt() == 1)
			{
				this.fluidTank.setFluid(new FluidStack(FluidRegistry.getFluid(dataStream.readInt()), dataStream.readInt()));
			}
			else
			{
				this.fluidTank.setFluid(null);
			}

			if (this.updateDelay == 0 && this.clientActive != this.isActive)
			{
				this.updateDelay = MekanismConfig.general.UPDATE_DELAY;
				this.isActive = this.clientActive;
				MekanismUtils.updateBlock(this.worldObj, this.xCoord, this.yCoord, this.zCoord);
			}
		}

	}

	public int getRedstoneLevel()
	{
		double fractionFull = (double) ((float) this.fluidTank.getFluidAmount() / (float) this.fluidTank.getCapacity());
		return MathHelper.floor_float((float) (fractionFull * 14.0D)) + (fractionFull > 0.0D ? 1 : 0);
	}

	public int getCurrentNeeded()
	{
		int needed = this.fluidTank.getCapacity() - this.fluidTank.getFluidAmount();
		Coord4D top = Coord4D.get(this).getFromSide(ForgeDirection.UP);
		TileEntity topTile = top.getTileEntity(this.worldObj);
		if (topTile instanceof TileEntityFluidTank)
		{
			TileEntityFluidTank topTank = (TileEntityFluidTank) topTile;
			if (this.fluidTank.getFluid() != null && topTank.fluidTank.getFluid() != null && this.fluidTank.getFluid().getFluid() != topTank.fluidTank.getFluid().getFluid())
			{
				return needed;
			}

			needed += topTank.getCurrentNeeded();
		}

		return needed;
	}

	@Override
	public ArrayList getNetworkedData(ArrayList data)
	{
		super.getNetworkedData(data);
		data.add(this.tier.ordinal());
		data.add(this.isActive);
		data.add(this.valve);
		data.add(this.editMode.ordinal());
		if (this.valve > 0)
		{
			data.add(this.valveFluid.getID());
		}

		if (this.fluidTank.getFluid() != null)
		{
			data.add(1);
			data.add(this.fluidTank.getFluid().getFluidID());
			data.add(this.fluidTank.getFluid().amount);
		}
		else
		{
			data.add(0);
		}

		return data;
	}

	@Override
	public void setActive(boolean active)
	{
		this.isActive = active;
		if (this.clientActive != active && this.updateDelay == 0)
		{
			Mekanism.packetHandler.sendToReceivers(new PacketTileEntity.TileEntityMessage(Coord4D.get(this), this.getNetworkedData(new ArrayList())), new Range4D(Coord4D.get(this)));
			this.updateDelay = 10;
			this.clientActive = active;
		}

	}

	@Override
	public boolean getActive()
	{
		return this.isActive;
	}

	@Override
	public boolean renderUpdate()
	{
		return false;
	}

	@Override
	public boolean lightUpdate()
	{
		return true;
	}

	@Override
	public boolean onSneakRightClick(EntityPlayer player, int side)
	{
		if (!this.worldObj.isRemote)
		{
			this.setActive(!this.getActive());
			this.worldObj.playSoundEffect((double) this.xCoord, (double) this.yCoord, (double) this.zCoord, "random.click", 0.3F, 1.0F);
		}

		return true;
	}

	@Override
	public boolean onRightClick(EntityPlayer player, int side)
	{
		return false;
	}

	@Override
	public int fill(ForgeDirection from, FluidStack resource, boolean doFill)
	{
		if (resource != null && this.canFill(from, resource.getFluid()))
		{
			int filled = this.fluidTank.fill(resource, doFill);
			if (filled < resource.amount && !this.isActive)
			{
				filled += this.pushUp(PipeUtils.copy(resource, resource.amount - filled), doFill);
			}

			if (filled > 0 && from == ForgeDirection.UP)
			{
				if (this.valve == 0)
				{
					this.needsPacket = true;
				}

				this.valve = 20;
				this.valveFluid = resource.getFluid();
			}

			return filled;
		}
		else
		{
			return 0;
		}
	}

	@Override
	public FluidStack drain(ForgeDirection from, FluidStack resource, boolean doDrain)
	{
		return resource != null && this.canDrain(from, resource.getFluid()) ? this.fluidTank.drain(resource.amount, doDrain) : null;
	}

	@Override
	public FluidStack drain(ForgeDirection from, int maxDrain, boolean doDrain)
	{
		return this.canDrain(from, null) ? this.fluidTank.drain(maxDrain, doDrain) : null;
	}

	@Override
	public boolean canFill(ForgeDirection from, Fluid fluid)
	{
		if (from == ForgeDirection.DOWN)
		{
			TileEntity tile = Coord4D.get(this).getFromSide(ForgeDirection.DOWN).getTileEntity(this.worldObj);
			if (this.isActive && !(tile instanceof TileEntityFluidTank))
			{
				return false;
			}
		}

		return this.fluidTank.getFluid() == null || this.fluidTank.getFluid().getFluid() == fluid;
	}

	@Override
	public boolean canDrain(ForgeDirection from, Fluid fluid)
	{
		return this.fluidTank != null && (fluid == null || this.fluidTank.getFluid() != null && this.fluidTank.getFluid().getFluid() == fluid) && (!this.isActive || from != ForgeDirection.DOWN);
	}

	@Override
	public FluidTankInfo[] getTankInfo(ForgeDirection from)
	{
		return new FluidTankInfo[] { this.fluidTank.getInfo() };
	}

	@Override
	public void setFluidStack(FluidStack fluidStack, Object... data)
	{
		this.fluidTank.setFluid(fluidStack);
	}

	@Override
	public FluidStack getFluidStack(Object... data)
	{
		return this.fluidTank.getFluid();
	}

	@Override
	public boolean hasTank(Object... data)
	{
		return true;
	}

	@Override
	public FluidContainerUtils.ContainerEditMode getContainerEditMode()
	{
		return this.editMode;
	}

	@Override
	public void setContainerEditMode(FluidContainerUtils.ContainerEditMode mode)
	{
		this.editMode = mode;
	}

	@Override
	public Object[] getTanks()
	{
		return new Object[] { this.fluidTank };
	}

	@Override
	public TileComponentSecurity getSecurity()
	{
		return this.securityComponent;
	}
}
