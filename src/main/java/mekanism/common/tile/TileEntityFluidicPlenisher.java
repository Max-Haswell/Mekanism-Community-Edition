package mekanism.common.tile;

import io.netty.buffer.ByteBuf;
import mekanism.api.Coord4D;
import mekanism.api.EnumColor;
import mekanism.api.IConfigurable;
import mekanism.api.MekanismConfig;
import mekanism.common.Upgrade;
import mekanism.common.base.IRedstoneControl;
import mekanism.common.base.ISustainedTank;
import mekanism.common.base.IUpgradeTile;
import mekanism.common.block.BlockMachine;
import mekanism.common.integration.IComputerIntegration;
import mekanism.common.security.ISecurityTile;
import mekanism.common.tile.component.TileComponentSecurity;
import mekanism.common.tile.component.TileComponentUpgrade;
import mekanism.common.util.*;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.util.ChatComponentText;
import net.minecraftforge.common.util.ForgeDirection;
import net.minecraftforge.fluids.*;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.Set;

public class TileEntityFluidicPlenisher extends TileEntityElectricBlock
		implements IComputerIntegration, IConfigurable, IFluidHandler, ISustainedTank, IUpgradeTile, IRedstoneControl,
		ISecurityTile
{
	public Set<Coord4D> activeNodes = new HashSet();
	public Set<Coord4D> usedNodes = new HashSet();
	public boolean finishedCalc = false;
	public FluidTank fluidTank = new FluidTank(10000);
	public double BASE_ENERGY_PER_TICK = MekanismConfig.usage.fluidicPlenisherUsage;
	public double energyPerTick;
	public int BASE_TICKS_REQUIRED;
	public int ticksRequired;
	public int operatingTicks;
	public IRedstoneControl.RedstoneControl controlType;
	private static EnumSet<ForgeDirection> dirs = EnumSet.complementOf(EnumSet.of(ForgeDirection.UP, ForgeDirection.UNKNOWN));
	public TileComponentUpgrade upgradeComponent;
	public TileComponentSecurity securityComponent;
	private static final String[] methods = { "reset" };

	public TileEntityFluidicPlenisher()
	{
		super("FluidicPlenisher", BlockMachine.MachineType.FLUIDIC_PLENISHER.baseEnergy);
		this.energyPerTick = this.BASE_ENERGY_PER_TICK;
		this.BASE_TICKS_REQUIRED = 20;
		this.ticksRequired = this.BASE_TICKS_REQUIRED;
		this.controlType = IRedstoneControl.RedstoneControl.DISABLED;
		this.upgradeComponent = new TileComponentUpgrade(this, 3);
		this.securityComponent = new TileComponentSecurity(this);
		this.inventory = new ItemStack[4];
	}

	@Override
	public void onUpdate()
	{
		if (!this.worldObj.isRemote)
		{
			ChargeUtils.discharge(2, this);
			if (this.inventory[0] != null)
				if (this.inventory[0].getItem() instanceof IFluidContainerItem)
					FluidContainerUtils.handleContainerItemEmpty(this, this.fluidTank, 0, 1, new FluidContainerUtils.FluidChecker()
					{
						@Override
						public boolean isValid(Fluid f)
						{
							return f.canBePlacedInWorld();
						}
					});
				else if (FluidContainerRegistry.isFilledContainer(this.inventory[0]))
					FluidContainerUtils.handleRegistryItemEmpty(this, this.fluidTank, 0, 1, new FluidContainerUtils.FluidChecker()
					{
						@Override
						public boolean isValid(Fluid f)
						{
							return f.canBePlacedInWorld();
						}
					});

			if (MekanismUtils.canFunction(this) && this.getEnergy() >= this.energyPerTick && this.fluidTank.getFluid() != null && this.fluidTank.getFluid().getFluid().canBePlacedInWorld())
			{
				if (!this.finishedCalc)
					this.setEnergy(this.getEnergy() - this.energyPerTick);

				if (this.operatingTicks + 1 < this.ticksRequired)
					++this.operatingTicks;
				else
				{
					if (!this.finishedCalc)
						this.doPlenish();
					else
					{
						Coord4D below = Coord4D.get(this).getFromSide(ForgeDirection.DOWN);
						if (this.canReplace(below, false, false) && this.fluidTank.getFluidAmount() >= 1000 && this.fluidTank.getFluid().getFluid().canBePlacedInWorld())
						{
							this.worldObj.setBlock(below.xCoord, below.yCoord, below.zCoord, MekanismUtils.getFlowingBlock(this.fluidTank.getFluid().getFluid()), 0, 3);
							this.setEnergy(this.getEnergy() - this.energyPerTick);
							this.fluidTank.drain(1000, true);
						}
					}

					this.operatingTicks = 0;
				}
			}
		}

	}

	private void doPlenish()
	{
		if (this.usedNodes.size() >= MekanismConfig.general.maxPlenisherNodes)
			this.finishedCalc = true;
		else
		{
			if (this.activeNodes.isEmpty())
			{
				if (!this.usedNodes.isEmpty())
				{
					this.finishedCalc = true;
					return;
				}

				Coord4D below = Coord4D.get(this).getFromSide(ForgeDirection.DOWN);
				if (!this.canReplace(below, true, true))
				{
					this.finishedCalc = true;
					return;
				}

				this.activeNodes.add(below);
			}

			Set<Coord4D> toRemove = new HashSet();

			for (Coord4D coord : this.activeNodes)
			{
				if (coord.exists(this.worldObj))
				{
					if (this.canReplace(coord, true, false))
					{
						this.worldObj.setBlock(coord.xCoord, coord.yCoord, coord.zCoord, MekanismUtils.getFlowingBlock(this.fluidTank.getFluid().getFluid()), 0, 3);
						this.fluidTank.drain(1000, true);
					}

					for (ForgeDirection dir : dirs)
					{
						Coord4D sideCoord = coord.getFromSide(dir);
						if (sideCoord.exists(this.worldObj) && this.canReplace(sideCoord, true, true))
							this.activeNodes.add(sideCoord);
					}

					toRemove.add(coord);
					break;
				}

				toRemove.add(coord);
			}

			for (Coord4D coord : toRemove)
			{
				this.activeNodes.remove(coord);
				this.usedNodes.add(coord);
			}

		}
	}

	public boolean canReplace(Coord4D coord, boolean checkNodes, boolean isPathfinding)
	{
		boolean result = (!checkNodes || !this.usedNodes.contains(coord)) && (coord.isAirBlock(this.worldObj) || MekanismUtils.isDeadFluid(this.worldObj, coord) || (MekanismUtils.isFluid(this.worldObj, coord) ? isPathfinding : coord.getBlock(this.worldObj).isReplaceable(this.worldObj, coord.xCoord, coord.yCoord, coord.zCoord)));

		// TODO gamerforEA code start
		result &= !this.fake.cantBreak(coord.xCoord, coord.yCoord, coord.zCoord);
		// TODO gamerforEA code end

		return result;
	}

	@Override
	public void handlePacketData(ByteBuf dataStream)
	{
		super.handlePacketData(dataStream);
		if (this.worldObj.isRemote)
		{
			this.finishedCalc = dataStream.readBoolean();
			this.controlType = IRedstoneControl.RedstoneControl.values()[dataStream.readInt()];
			if (dataStream.readInt() == 1)
				this.fluidTank.setFluid(new FluidStack(dataStream.readInt(), dataStream.readInt()));
			else
				this.fluidTank.setFluid(null);

			MekanismUtils.updateBlock(this.worldObj, this.xCoord, this.yCoord, this.zCoord);
		}

	}

	@Override
	public ArrayList getNetworkedData(ArrayList data)
	{
		super.getNetworkedData(data);
		data.add(this.finishedCalc);
		data.add(this.controlType.ordinal());
		if (this.fluidTank.getFluid() != null)
		{
			data.add(1);
			data.add(this.fluidTank.getFluid().getFluidID());
			data.add(this.fluidTank.getFluid().amount);
		}
		else
			data.add(0);

		return data;
	}

	@Override
	public void writeToNBT(NBTTagCompound nbtTags)
	{
		super.writeToNBT(nbtTags);
		nbtTags.setInteger("operatingTicks", this.operatingTicks);
		nbtTags.setBoolean("finishedCalc", this.finishedCalc);
		nbtTags.setInteger("controlType", this.controlType.ordinal());
		if (this.fluidTank.getFluid() != null)
			nbtTags.setTag("fluidTank", this.fluidTank.writeToNBT(new NBTTagCompound()));

		NBTTagList activeList = new NBTTagList();

		for (Coord4D wrapper : this.activeNodes)
		{
			NBTTagCompound tagCompound = new NBTTagCompound();
			wrapper.write(tagCompound);
			activeList.appendTag(tagCompound);
		}

		if (activeList.tagCount() != 0)
			nbtTags.setTag("activeNodes", activeList);

		NBTTagList usedList = new NBTTagList();

		for (Coord4D obj : this.usedNodes)
		{
			activeList.appendTag(obj.write(new NBTTagCompound()));
		}

		if (activeList.tagCount() != 0)
			nbtTags.setTag("usedNodes", usedList);
	}

	@Override
	public void readFromNBT(NBTTagCompound nbtTags)
	{
		super.readFromNBT(nbtTags);
		this.operatingTicks = nbtTags.getInteger("operatingTicks");
		this.finishedCalc = nbtTags.getBoolean("finishedCalc");
		this.controlType = IRedstoneControl.RedstoneControl.values()[nbtTags.getInteger("controlType")];
		if (nbtTags.hasKey("fluidTank"))
			this.fluidTank.readFromNBT(nbtTags.getCompoundTag("fluidTank"));

		if (nbtTags.hasKey("activeNodes"))
		{
			NBTTagList tagList = nbtTags.getTagList("activeNodes", 10);

			for (int i = 0; i < tagList.tagCount(); ++i)
			{
				this.activeNodes.add(Coord4D.read(tagList.getCompoundTagAt(i)));
			}
		}

		if (nbtTags.hasKey("usedNodes"))
		{
			NBTTagList tagList = nbtTags.getTagList("usedNodes", 10);

			for (int i = 0; i < tagList.tagCount(); ++i)
			{
				this.usedNodes.add(Coord4D.read(tagList.getCompoundTagAt(i)));
			}
		}
	}

	@Override
	public boolean isItemValidForSlot(int slotID, ItemStack itemstack)
	{
		return slotID != 1 && (slotID == 0 ? FluidContainerRegistry.isFilledContainer(itemstack) : slotID == 2 && ChargeUtils.canBeDischarged(itemstack));
	}

	@Override
	public boolean canExtractItem(int slotID, ItemStack itemstack, int side)
	{
		return slotID == 2 ? ChargeUtils.canBeOutputted(itemstack, false) : slotID == 1;
	}

	@Override
	public EnumSet<ForgeDirection> getConsumingSides()
	{
		return EnumSet.of(ForgeDirection.getOrientation(this.facing).getOpposite());
	}

	@Override
	public boolean canSetFacing(int side)
	{
		return side != 0 && side != 1;
	}

	@Override
	public int[] getAccessibleSlotsFromSide(int side)
	{
		return side == 1 ? new int[] { 0 } : side == 0 ? new int[] { 1 } : new int[] { 2 };
	}

	@Override
	public FluidTankInfo[] getTankInfo(ForgeDirection direction)
	{
		return direction == ForgeDirection.UP ? new FluidTankInfo[] { this.fluidTank.getInfo() } : PipeUtils.EMPTY;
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
	public FluidStack drain(ForgeDirection from, FluidStack resource, boolean doDrain)
	{
		return this.fluidTank.getFluid() != null && this.fluidTank.getFluid().getFluid() == resource.getFluid() && from == ForgeDirection.UP ? this.drain(from, resource.amount, doDrain) : null;
	}

	@Override
	public int fill(ForgeDirection from, FluidStack resource, boolean doFill)
	{
		return from == ForgeDirection.UP && resource.getFluid().canBePlacedInWorld() ? this.fluidTank.fill(resource, true) : 0;
	}

	@Override
	public FluidStack drain(ForgeDirection from, int maxDrain, boolean doDrain)
	{
		return null;
	}

	@Override
	public boolean canFill(ForgeDirection from, Fluid fluid)
	{
		return from == ForgeDirection.UP && fluid.canBePlacedInWorld();
	}

	@Override
	public boolean canDrain(ForgeDirection from, Fluid fluid)
	{
		return false;
	}

	@Override
	public boolean onSneakRightClick(EntityPlayer player, int side)
	{
		this.activeNodes.clear();
		this.usedNodes.clear();
		this.finishedCalc = false;
		player.addChatMessage(new ChatComponentText(EnumColor.DARK_BLUE + "[Mekanism] " + EnumColor.GREY + LangUtils.localize("tooltip.configurator.plenisherReset")));
		return true;
	}

	@Override
	public boolean onRightClick(EntityPlayer player, int side)
	{
		return false;
	}

	@Override
	public String[] getMethods()
	{
		return methods;
	}

	@Override
	public Object[] invoke(int method, Object[] arguments) throws Exception
	{
		if (method == 0)
		{
			this.activeNodes.clear();
			this.usedNodes.clear();
			this.finishedCalc = false;
			return new Object[] { "Plenisher calculation reset." };
		}
		throw new NoSuchMethodException();
	}

	@Override
	public TileComponentUpgrade getComponent()
	{
		return this.upgradeComponent;
	}

	@Override
	public void recalculateUpgradables(Upgrade upgrade)
	{
		super.recalculateUpgradables(upgrade);
		switch (upgrade)
		{
			case SPEED:
				this.ticksRequired = MekanismUtils.getTicks(this, this.BASE_TICKS_REQUIRED);
			case ENERGY:
				this.energyPerTick = MekanismUtils.getEnergyPerTick(this, this.BASE_ENERGY_PER_TICK);
				this.maxEnergy = MekanismUtils.getMaxEnergy(this, this.BASE_MAX_ENERGY);
			default:
		}
	}

	@Override
	public IRedstoneControl.RedstoneControl getControlType()
	{
		return this.controlType;
	}

	@Override
	public void setControlType(IRedstoneControl.RedstoneControl type)
	{
		this.controlType = type;
	}

	@Override
	public boolean canPulse()
	{
		return false;
	}

	@Override
	public TileComponentSecurity getSecurity()
	{
		return this.securityComponent;
	}
}
