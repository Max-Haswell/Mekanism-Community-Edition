package mekanism.common.tile;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import io.netty.buffer.ByteBuf;
import mekanism.api.*;
import mekanism.api.gas.*;
import mekanism.api.infuse.InfuseObject;
import mekanism.api.infuse.InfuseRegistry;
import mekanism.api.transmitters.TransmissionType;
import mekanism.api.util.StackUtils;
import mekanism.client.HolidayManager;
import mekanism.common.*;
import mekanism.common.base.*;
import mekanism.common.block.BlockMachine;
import mekanism.common.integration.IComputerIntegration;
import mekanism.common.network.PacketTileEntity;
import mekanism.common.recipe.RecipeHandler;
import mekanism.common.recipe.inputs.InfusionInput;
import mekanism.common.recipe.machines.AdvancedMachineRecipe;
import mekanism.common.recipe.machines.BasicMachineRecipe;
import mekanism.common.recipe.machines.MetallurgicInfuserRecipe;
import mekanism.common.security.ISecurityTile;
import mekanism.common.tile.component.TileComponentConfig;
import mekanism.common.tile.component.TileComponentEjector;
import mekanism.common.tile.component.TileComponentSecurity;
import mekanism.common.tile.component.TileComponentUpgrade;
import mekanism.common.util.*;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.StatCollector;
import net.minecraftforge.common.util.ForgeDirection;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;

public class TileEntityFactory extends TileEntityNoisyElectricBlock
		implements IComputerIntegration, ISideConfiguration, IUpgradeTile, IRedstoneControl, IGasHandler,
		ITubeConnection, IConfigCardAccess.ISpecialConfigData, ISecurityTile, ITierUpgradeable
{
	public Tier.FactoryTier tier;
	public int[] progress;
	public int BASE_MAX_INFUSE;
	public int maxInfuse;
	public int BASE_TICKS_REQUIRED;
	public int ticksRequired;
	public double BASE_ENERGY_PER_TICK;
	public double energyPerTick;
	public double secondaryEnergyPerTick;
	public int secondaryEnergyThisTick;
	public int RECIPE_TICKS_REQUIRED;
	public int recipeTicks;
	public boolean clientActive;
	public boolean isActive;
	public int updateDelay;
	public IFactory.RecipeType recipeType;
	public InfuseStorage infuseStored;
	public double prevEnergy;
	public GasTank gasTank;
	public boolean sorting;
	public boolean upgraded;
	public double lastUsage;
	@SideOnly(Side.CLIENT)
	public SoundWrapper[] sounds;
	public IRedstoneControl.RedstoneControl controlType;
	public TileComponentUpgrade upgradeComponent;
	public TileComponentEjector ejectorComponent;
	public TileComponentConfig configComponent;
	public TileComponentSecurity securityComponent;
	private static final String[] methods = { "getEnergy", "getProgress", "facing", "canOperate", "getMaxEnergy", "getEnergyNeeded" };

	public TileEntityFactory()
	{
		this(Tier.FactoryTier.BASIC, BlockMachine.MachineType.BASIC_FACTORY);
		this.configComponent = new TileComponentConfig(this, TransmissionType.ITEM, TransmissionType.ENERGY, TransmissionType.GAS);
		this.configComponent.addOutput(TransmissionType.ITEM, new SideData("None", EnumColor.GREY, InventoryUtils.EMPTY));
		this.configComponent.addOutput(TransmissionType.ITEM, new SideData("Input", EnumColor.DARK_RED, new int[] { 5, 6, 7 }));
		this.configComponent.addOutput(TransmissionType.ITEM, new SideData("Output", EnumColor.DARK_BLUE, new int[] { 8, 9, 10 }));
		this.configComponent.addOutput(TransmissionType.ITEM, new SideData("Energy", EnumColor.DARK_GREEN, new int[] { 1 }));
		this.configComponent.addOutput(TransmissionType.ITEM, new SideData("Extra", EnumColor.PURPLE, new int[] { 4 }));
		this.configComponent.setConfig(TransmissionType.ITEM, new byte[] { (byte) 4, (byte) 0, (byte) 0, (byte) 3, (byte) 1, (byte) 2 });
		this.configComponent.addOutput(TransmissionType.GAS, new SideData("None", EnumColor.GREY, InventoryUtils.EMPTY));
		this.configComponent.addOutput(TransmissionType.GAS, new SideData("Gas", EnumColor.DARK_RED, new int[] { 0 }));
		this.configComponent.fillConfig(TransmissionType.GAS, 1);
		this.configComponent.setCanEject(TransmissionType.GAS, false);
		this.configComponent.setInputConfig(TransmissionType.ENERGY);
		this.upgradeComponent = new TileComponentUpgrade(this, 0);
		this.upgradeComponent.setSupported(Upgrade.MUFFLING);
		this.ejectorComponent = new TileComponentEjector(this);
		this.ejectorComponent.setOutputData(TransmissionType.ITEM, this.configComponent.getOutputs(TransmissionType.ITEM).get(2));
	}

	public TileEntityFactory(Tier.FactoryTier type, BlockMachine.MachineType machine)
	{
		super("null", machine.name, machine.baseEnergy);
		this.BASE_MAX_INFUSE = 1000;
		this.maxInfuse = this.BASE_MAX_INFUSE;
		this.BASE_TICKS_REQUIRED = 200;
		this.ticksRequired = 200;
		this.BASE_ENERGY_PER_TICK = MekanismConfig.usage.factoryUsage;
		this.energyPerTick = MekanismConfig.usage.factoryUsage;
		this.secondaryEnergyPerTick = 0.0D;
		this.RECIPE_TICKS_REQUIRED = 40;
		this.recipeType = IFactory.RecipeType.SMELTING;
		this.infuseStored = new InfuseStorage();
		this.controlType = IRedstoneControl.RedstoneControl.DISABLED;
		this.securityComponent = new TileComponentSecurity(this);
		this.tier = type;
		this.inventory = new ItemStack[5 + type.processes * 2];
		this.progress = new int[type.processes];
		this.isActive = false;
		this.gasTank = new GasTank(TileEntityAdvancedElectricMachine.MAX_GAS * this.tier.processes);
		this.maxInfuse = this.BASE_MAX_INFUSE * this.tier.processes;
	}

	@Override
	public boolean upgrade(Tier.BaseTier upgradeTier)
	{
		if (upgradeTier.ordinal() == this.tier.ordinal() + 1 && this.tier != Tier.FactoryTier.ELITE)
		{
			this.worldObj.setBlockToAir(this.xCoord, this.yCoord, this.zCoord);
			this.worldObj.setBlock(this.xCoord, this.yCoord, this.zCoord, MekanismBlocks.MachineBlock, 5 + this.tier.ordinal() + 1, 3);
			TileEntityFactory factory = (TileEntityFactory) this.worldObj.getTileEntity(this.xCoord, this.yCoord, this.zCoord);
			factory.facing = this.facing;
			factory.clientFacing = this.clientFacing;
			factory.ticker = this.ticker;
			factory.redstone = this.redstone;
			factory.redstoneLastTick = this.redstoneLastTick;
			factory.doAutoSync = this.doAutoSync;
			factory.electricityStored = this.electricityStored;
			factory.soundURL = this.soundURL;

			if (this.tier.processes >= 0)
				System.arraycopy(this.progress, 0, factory.progress, 0, this.tier.processes);

			factory.recipeTicks = this.recipeTicks;
			factory.clientActive = this.clientActive;
			factory.isActive = this.isActive;
			factory.updateDelay = this.updateDelay;
			factory.prevEnergy = this.prevEnergy;
			factory.gasTank.setGas(this.gasTank.getGas());
			factory.sorting = this.sorting;
			factory.controlType = this.controlType;
			factory.upgradeComponent.readFrom(this.upgradeComponent);
			factory.ejectorComponent.readFrom(this.ejectorComponent);
			factory.configComponent.readFrom(this.configComponent);
			factory.ejectorComponent.setOutputData(TransmissionType.ITEM, factory.configComponent.getOutputs(TransmissionType.ITEM).get(2));
			factory.recipeType = this.recipeType;
			factory.upgradeComponent.setSupported(Upgrade.GAS, this.recipeType.fuelEnergyUpgrades());
			factory.securityComponent.readFrom(this.securityComponent);

			if (this.tier.processes + 5 >= 0)
				System.arraycopy(this.inventory, 0, factory.inventory, 0, this.tier.processes + 5);

			for (int i = 0; i < this.tier.processes; ++i)
			{
				int output = this.getOutputSlot(i);
				if (this.inventory[output] != null)
				{
					int newOutput = 5 + factory.tier.processes + i;
					factory.inventory[newOutput] = this.inventory[output];
				}
			}

			for (Upgrade upgrade : factory.upgradeComponent.getSupportedTypes())
			{
				factory.recalculateUpgradables(upgrade);
			}

			factory.upgraded = true;
			factory.markDirty();
			Mekanism.packetHandler.sendToReceivers(new PacketTileEntity.TileEntityMessage(Coord4D.get(factory), factory.getNetworkedData(new ArrayList())), new Range4D(Coord4D.get(factory)));
			return true;
		}
		else
			return false;
	}

	@Override
	public void onUpdate()
	{
		super.onUpdate();
		if (this.worldObj.isRemote && this.updateDelay > 0)
		{
			--this.updateDelay;
			if (this.updateDelay == 0 && this.clientActive != this.isActive)
			{
				this.isActive = this.clientActive;
				MekanismUtils.updateBlock(this.worldObj, this.xCoord, this.yCoord, this.zCoord);
			}
		}

		if (!this.worldObj.isRemote)
		{
			if (this.ticker == 1)
				this.worldObj.notifyBlocksOfNeighborChange(this.xCoord, this.yCoord, this.zCoord, this.getBlockType());

			if (this.updateDelay > 0)
			{
				--this.updateDelay;
				if (this.updateDelay == 0 && this.clientActive != this.isActive)
					Mekanism.packetHandler.sendToReceivers(new PacketTileEntity.TileEntityMessage(Coord4D.get(this), this.getNetworkedData(new ArrayList())), new Range4D(Coord4D.get(this)));
			}

			ChargeUtils.discharge(1, this);
			this.handleSecondaryFuel();
			this.sortInventory();
			if (this.inventory[2] != null && this.inventory[3] == null)
			{
				IFactory.RecipeType toSet = null;

				for (IFactory.RecipeType type : IFactory.RecipeType.values())
				{
					if (this.inventory[2].isItemEqual(type.getStack()))
					{
						toSet = type;
						break;
					}
				}

				if (toSet != null && this.recipeType != toSet)
				{
					if (this.recipeTicks < this.RECIPE_TICKS_REQUIRED)
						++this.recipeTicks;
					else
					{
						this.recipeTicks = 0;
						ItemStack returnStack = this.getMachineStack();
						if (returnStack.stackTagCompound == null)
							returnStack.setTagCompound(new NBTTagCompound());

						this.upgradeComponent.write(returnStack.stackTagCompound);
						this.upgradeComponent.setSupported(Upgrade.GAS, toSet.fuelEnergyUpgrades());
						this.upgradeComponent.read(this.inventory[2].stackTagCompound);
						this.inventory[2] = null;
						this.inventory[3] = returnStack;
						this.recipeType = toSet;
						this.gasTank.setGas(null);
						this.secondaryEnergyPerTick = this.getSecondaryEnergyPerTick(this.recipeType);
						this.worldObj.notifyBlocksOfNeighborChange(this.xCoord, this.yCoord, this.zCoord, this.getBlockType());
						MekanismUtils.saveChunk(this);
					}
				}
				else
					this.recipeTicks = 0;
			}
			else
				this.recipeTicks = 0;

			double prev = this.getEnergy();
			this.secondaryEnergyThisTick = this.recipeType.fuelEnergyUpgrades() ? StatUtils.inversePoisson(this.secondaryEnergyPerTick) : (int) Math.ceil(this.secondaryEnergyPerTick);

			for (int process = 0; process < this.tier.processes; ++process)
			{
				if (MekanismUtils.canFunction(this) && this.canOperate(this.getInputSlot(process), this.getOutputSlot(process)) && this.getEnergy() >= this.energyPerTick && this.gasTank.getStored() >= this.secondaryEnergyThisTick)
					if (this.progress[process] + 1 < this.ticksRequired)
					{
						++this.progress[process];
						this.gasTank.draw(this.secondaryEnergyThisTick, true);
						this.electricityStored -= this.energyPerTick;
					}
					else if (this.progress[process] + 1 >= this.ticksRequired)
					{
						this.operate(this.getInputSlot(process), this.getOutputSlot(process));
						this.progress[process] = 0;
						this.gasTank.draw(this.secondaryEnergyThisTick, true);
						this.electricityStored -= this.energyPerTick;
					}

				if (!this.canOperate(this.getInputSlot(process), this.getOutputSlot(process)) && (!this.recipeType.usesFuel() || !this.recipeType.hasRecipe(this.inventory[this.getInputSlot(process)])))
					this.progress[process] = 0;
			}

			boolean hasOperation = false;

			for (int i = 0; i < this.tier.processes; ++i)
			{
				if (this.canOperate(this.getInputSlot(i), this.getOutputSlot(i)))
				{
					hasOperation = true;
					break;
				}
			}

			if (MekanismUtils.canFunction(this) && hasOperation && this.getEnergy() >= this.energyPerTick && this.gasTank.getStored() >= this.secondaryEnergyThisTick)
				this.setActive(true);
			else if (this.prevEnergy >= this.getEnergy())
				this.setActive(false);

			if (this.infuseStored.amount <= 0)
			{
				this.infuseStored.amount = 0;
				this.infuseStored.type = null;
			}

			this.lastUsage = prev - this.getEnergy();
			this.prevEnergy = this.getEnergy();
		}

	}

	@Override
	public EnumSet<ForgeDirection> getConsumingSides()
	{
		return this.configComponent.getSidesForData(TransmissionType.ENERGY, this.facing, 1);
	}

	public void sortInventory()
	{
		if (this.sorting)
		{
			boolean didOp = false;
			int[] inputSlots = null;
			List<TileEntityFactory.InvID> invStacks = new ArrayList();
			if (this.tier == Tier.FactoryTier.BASIC)
				inputSlots = new int[] { 5, 6, 7 };
			else if (this.tier == Tier.FactoryTier.ADVANCED)
				inputSlots = new int[] { 5, 6, 7, 8, 9 };
			else if (this.tier == Tier.FactoryTier.ELITE)
				inputSlots = new int[] { 5, 6, 7, 8, 9, 10, 11 };

			for (int id : inputSlots)
			{
				invStacks.add(TileEntityFactory.InvID.get(id, this.inventory));
			}

			for (TileEntityFactory.InvID invID1 : invStacks)
			{
				for (TileEntityFactory.InvID invID2 : invStacks)
				{
					if (invID1.ID != invID2.ID && !StackUtils.diffIgnoreNull(invID1.stack, invID2.stack) && Math.abs(invID1.size() - invID2.size()) >= 2)
					{
						// TODO gamerforEA code start
						if (invID1.stack != null && invID2.stack != null)
							if (!ItemStack.areItemStackTagsEqual(invID1.stack, invID2.stack))
								continue;
						// TODO gamerforEA code end

						List<ItemStack> evened = StackUtils.even(this.inventory[invID1.ID], this.inventory[invID2.ID]);
						this.inventory[invID1.ID] = evened.get(0);
						this.inventory[invID2.ID] = evened.get(1);
						didOp = true;
						break;
					}
				}

				if (didOp)
				{
					this.markDirty();
					break;
				}
			}
		}

	}

	public double getSecondaryEnergyPerTick(IFactory.RecipeType type)
	{
		return MekanismUtils.getSecondaryEnergyPerTickMean(this, type.getSecondaryEnergyPerTick());
	}

	public void handleSecondaryFuel()
	{
		if (this.inventory[4] != null)
			if (this.recipeType.usesFuel() && this.gasTank.getNeeded() > 0)
			{
				if (this.inventory[4].getItem() instanceof IGasItem)
				{
					GasStack gas = ((IGasItem) this.inventory[4].getItem()).getGas(this.inventory[4]);
					if (gas != null && this.recipeType.isValidGas(gas.getGas()))
					{
						GasStack removed = GasTransmission.removeGas(this.inventory[4], this.gasTank.getGasType(), this.gasTank.getNeeded());
						this.gasTank.receive(removed, true);
					}

					return;
				}

				GasStack stack = this.recipeType.getItemGas(this.inventory[4]);
				int gasNeeded = this.gasTank.getNeeded();
				if (stack != null && stack.amount <= gasNeeded)
				{
					this.gasTank.receive(stack, true);
					--this.inventory[4].stackSize;
					if (this.inventory[4].stackSize == 0)
						this.inventory[4] = null;
				}
			}
			else if (this.recipeType == IFactory.RecipeType.INFUSING && InfuseRegistry.getObject(this.inventory[4]) != null)
			{
				InfuseObject infuse = InfuseRegistry.getObject(this.inventory[4]);
				if ((this.infuseStored.type == null || this.infuseStored.type == infuse.type) && this.infuseStored.amount + infuse.stored <= this.maxInfuse)
				{
					this.infuseStored.amount += infuse.stored;
					this.infuseStored.type = infuse.type;
					--this.inventory[4].stackSize;
					if (this.inventory[4].stackSize <= 0)
						this.inventory[4] = null;
				}
			}

	}

	public ItemStack getMachineStack()
	{
		return this.recipeType.getStack();
	}

	@Override
	public boolean canExtractItem(int slotID, ItemStack itemstack, int side)
	{
		return slotID == 1 ? ChargeUtils.canBeOutputted(itemstack, false) : this.tier == Tier.FactoryTier.BASIC && slotID >= 8 && slotID <= 10 || this.tier == Tier.FactoryTier.ADVANCED && slotID >= 10 && slotID <= 14 || this.tier == Tier.FactoryTier.ELITE && slotID >= 12 && slotID <= 18;
	}

	@Override
	public boolean isItemValidForSlot(int slotID, ItemStack itemstack)
	{
		if (this.tier == Tier.FactoryTier.BASIC)
		{
			if (slotID >= 8 && slotID <= 10)
				return false;

			if (slotID >= 5 && slotID <= 7)
				return this.recipeType.getAnyRecipe(itemstack, this.gasTank.getGasType(), this.infuseStored) != null;
		}
		else if (this.tier == Tier.FactoryTier.ADVANCED)
		{
			if (slotID >= 10 && slotID <= 14)
				return false;

			if (slotID >= 5 && slotID <= 9)
				return this.recipeType.getAnyRecipe(itemstack, this.gasTank.getGasType(), this.infuseStored) != null;
		}
		else if (this.tier == Tier.FactoryTier.ELITE)
		{
			if (slotID >= 12 && slotID <= 18)
				return false;

			if (slotID >= 5 && slotID <= 11)
				return this.recipeType.getAnyRecipe(itemstack, this.gasTank.getGasType(), this.infuseStored) != null;
		}

		if (slotID == 0)
			return itemstack.getItem() == MekanismItems.SpeedUpgrade || itemstack.getItem() == MekanismItems.EnergyUpgrade;
		else if (slotID == 1)
			return ChargeUtils.canBeDischarged(itemstack);
		else
		{
			if (slotID == 4)
			{
				if (this.recipeType.usesFuel())
					return this.recipeType.getItemGas(itemstack) != null;

				if (this.recipeType == IFactory.RecipeType.INFUSING)
					return InfuseRegistry.getObject(itemstack) != null && (this.infuseStored.type == null || this.infuseStored.type == InfuseRegistry.getObject(itemstack).type);
			}

			return false;
		}
	}

	public int getScaledProgress(int i, int process)
	{
		return this.progress[process] * i / this.ticksRequired;
	}

	public int getScaledInfuseLevel(int i)
	{
		return this.infuseStored.amount * i / this.maxInfuse;
	}

	public int getScaledGasLevel(int i)
	{
		return this.gasTank.getStored() * i / this.gasTank.getMaxGas();
	}

	public int getScaledRecipeProgress(int i)
	{
		return this.recipeTicks * i / this.RECIPE_TICKS_REQUIRED;
	}

	public boolean canOperate(int inputSlot, int outputSlot)
	{
		if (this.inventory[inputSlot] == null)
			return false;
		else if (this.recipeType.usesFuel())
		{
			AdvancedMachineRecipe<?> recipe = this.recipeType.getRecipe(this.inventory[inputSlot], this.gasTank.getGasType());
			return recipe != null && recipe.canOperate(this.inventory, inputSlot, outputSlot, this.gasTank, this.secondaryEnergyThisTick);
		}
		else if (this.recipeType == IFactory.RecipeType.INFUSING)
		{
			InfusionInput input = new InfusionInput(this.infuseStored, this.inventory[inputSlot]);
			MetallurgicInfuserRecipe recipe = RecipeHandler.getMetallurgicInfuserRecipe(input);
			return recipe != null && recipe.canOperate(this.inventory, inputSlot, outputSlot, this.infuseStored);
		}
		else
		{
			BasicMachineRecipe<?> recipe = this.recipeType.getRecipe(this.inventory[inputSlot]);
			return recipe != null && recipe.canOperate(this.inventory, inputSlot, outputSlot);
		}
	}

	public void operate(int inputSlot, int outputSlot)
	{
		if (this.canOperate(inputSlot, outputSlot))
		{
			if (this.recipeType.usesFuel())
			{
				AdvancedMachineRecipe<?> recipe = this.recipeType.getRecipe(this.inventory[inputSlot], this.gasTank.getGasType());
				recipe.operate(this.inventory, inputSlot, outputSlot, this.gasTank, this.secondaryEnergyThisTick);
			}
			else if (this.recipeType == IFactory.RecipeType.INFUSING)
			{
				InfusionInput input = new InfusionInput(this.infuseStored, this.inventory[inputSlot]);
				MetallurgicInfuserRecipe recipe = RecipeHandler.getMetallurgicInfuserRecipe(input);
				recipe.output(this.inventory, inputSlot, outputSlot, this.infuseStored);
			}
			else
			{
				BasicMachineRecipe<?> recipe = this.recipeType.getRecipe(this.inventory[inputSlot]);
				recipe.operate(this.inventory, inputSlot, outputSlot);
			}

			this.markDirty();
			this.ejectorComponent.outputItems();
		}
	}

	@Override
	public void handlePacketData(ByteBuf dataStream)
	{
		if (!this.worldObj.isRemote)
		{
			int type = dataStream.readInt();
			if (type == 0)
				this.sorting = !this.sorting;
			else if (type == 1)
			{
				this.gasTank.setGas(null);
				this.infuseStored.amount = 0;
				this.infuseStored.type = null;
			}

		}
		else
		{
			super.handlePacketData(dataStream);
			if (this.worldObj.isRemote)
			{
				this.clientActive = dataStream.readBoolean();
				IFactory.RecipeType oldRecipe = this.recipeType;
				this.recipeType = IFactory.RecipeType.values()[dataStream.readInt()];
				this.upgradeComponent.setSupported(Upgrade.GAS, this.recipeType.fuelEnergyUpgrades());
				if (this.recipeType != oldRecipe)
					this.secondaryEnergyPerTick = this.getSecondaryEnergyPerTick(this.recipeType);

				this.recipeTicks = dataStream.readInt();
				this.controlType = IRedstoneControl.RedstoneControl.values()[dataStream.readInt()];
				this.sorting = dataStream.readBoolean();
				this.upgraded = dataStream.readBoolean();
				this.lastUsage = dataStream.readDouble();
				this.infuseStored.amount = dataStream.readInt();
				this.infuseStored.type = InfuseRegistry.get(PacketHandler.readString(dataStream));

				for (int i = 0; i < this.tier.processes; ++i)
				{
					this.progress[i] = dataStream.readInt();
				}

				if (dataStream.readBoolean())
					this.gasTank.setGas(new GasStack(dataStream.readInt(), dataStream.readInt()));
				else
					this.gasTank.setGas(null);

				if (this.updateDelay == 0 && this.clientActive != this.isActive)
				{
					this.updateDelay = MekanismConfig.general.UPDATE_DELAY;
					this.isActive = this.clientActive;
					MekanismUtils.updateBlock(this.worldObj, this.xCoord, this.yCoord, this.zCoord);
				}

				if (this.upgraded)
				{
					this.markDirty();
					MekanismUtils.updateBlock(this.worldObj, this.xCoord, this.yCoord, this.zCoord);
					this.upgraded = false;
				}
			}

		}
	}

	@Override
	public void readFromNBT(NBTTagCompound nbtTags)
	{
		super.readFromNBT(nbtTags);
		this.clientActive = this.isActive = nbtTags.getBoolean("isActive");
		IFactory.RecipeType oldRecipe = this.recipeType;
		this.recipeType = IFactory.RecipeType.values()[nbtTags.getInteger("recipeType")];
		this.upgradeComponent.setSupported(Upgrade.GAS, this.recipeType.fuelEnergyUpgrades());
		if (this.recipeType != oldRecipe)
			this.secondaryEnergyPerTick = this.getSecondaryEnergyPerTick(this.recipeType);

		this.recipeTicks = nbtTags.getInteger("recipeTicks");
		this.controlType = IRedstoneControl.RedstoneControl.values()[nbtTags.getInteger("controlType")];
		this.sorting = nbtTags.getBoolean("sorting");
		this.infuseStored.amount = nbtTags.getInteger("infuseStored");
		this.infuseStored.type = InfuseRegistry.get(nbtTags.getString("type"));

		for (int i = 0; i < this.tier.processes; ++i)
		{
			this.progress[i] = nbtTags.getInteger("progress" + i);
		}

		this.gasTank.read(nbtTags.getCompoundTag("gasTank"));
	}

	@Override
	public void writeToNBT(NBTTagCompound nbtTags)
	{
		super.writeToNBT(nbtTags);
		nbtTags.setBoolean("isActive", this.isActive);
		nbtTags.setInteger("recipeType", this.recipeType.ordinal());
		nbtTags.setInteger("recipeTicks", this.recipeTicks);
		nbtTags.setInteger("controlType", this.controlType.ordinal());
		nbtTags.setBoolean("sorting", this.sorting);
		nbtTags.setInteger("infuseStored", this.infuseStored.amount);
		if (this.infuseStored.type != null)
			nbtTags.setString("type", this.infuseStored.type.name);
		else
			nbtTags.setString("type", "null");

		for (int i = 0; i < this.tier.processes; ++i)
		{
			nbtTags.setInteger("progress" + i, this.progress[i]);
		}

		nbtTags.setTag("gasTank", this.gasTank.write(new NBTTagCompound()));
	}

	@Override
	public ArrayList getNetworkedData(ArrayList data)
	{
		super.getNetworkedData(data);
		data.add(this.isActive);
		data.add(this.recipeType.ordinal());
		data.add(this.recipeTicks);
		data.add(this.controlType.ordinal());
		data.add(this.sorting);
		data.add(this.upgraded);
		data.add(this.lastUsage);
		data.add(this.infuseStored.amount);
		if (this.infuseStored.type != null)
			data.add(this.infuseStored.type.name);
		else
			data.add("null");

		data.add(this.progress);
		if (this.gasTank.getGas() != null)
		{
			data.add(Boolean.TRUE);
			data.add(this.gasTank.getGas().getGas().getID());
			data.add(this.gasTank.getStored());
		}
		else
			data.add(Boolean.FALSE);

		this.upgraded = false;
		return data;
	}

	public int getInputSlot(int operation)
	{
		return 5 + operation;
	}

	public int getOutputSlot(int operation)
	{
		return 5 + this.tier.processes + operation;
	}

	@Override
	public String getInventoryName()
	{
		return StatCollector.canTranslate("tile." + this.tier.getBaseTier().getName() + this.recipeType.getUnlocalizedName() + "Factory") ? LangUtils.localize("tile." + this.tier.getBaseTier().getName() + this.recipeType.getUnlocalizedName() + "Factory") : this.tier.getBaseTier().getLocalizedName() + " " + this.recipeType.getLocalizedName() + " " + super.getInventoryName();
	}

	@Override
	public String[] getMethods()
	{
		return methods;
	}

	@Override
	public Object[] invoke(int method, Object[] arguments) throws Exception
	{
		switch (method)
		{
			case 0:
				return new Object[] { this.electricityStored };
			case 1:
				if (arguments[0] == null)
					return new Object[] { "Please provide a target operation." };
				else if (!(arguments[0] instanceof Double) && !(arguments[0] instanceof Integer))
					return new Object[] { "Invalid characters." };
				else
				{
					if ((Integer) arguments[0] >= 0 && (Integer) arguments[0] <= this.progress.length)
						return new Object[] { this.progress[(Integer) arguments[0]] };

					return new Object[] { "No such operation found." };
				}
			case 2:
				return new Object[] { this.facing };
			case 3:
				if (arguments[0] == null)
					return new Object[] { "Please provide a target operation." };
				else if (!(arguments[0] instanceof Double) && !(arguments[0] instanceof Integer))
					return new Object[] { "Invalid characters." };
				else
				{
					if ((Integer) arguments[0] >= 0 && (Integer) arguments[0] <= this.progress.length)
						return new Object[] { this.canOperate(this.getInputSlot((Integer) arguments[0]), this.getOutputSlot((Integer) arguments[0])) };

					return new Object[] { "No such operation found." };
				}
			case 4:
				return new Object[] { this.getMaxEnergy() };
			case 5:
				return new Object[] { this.getMaxEnergy() - this.getEnergy() };
			default:
				throw new NoSuchMethodException();
		}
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
	public int[] getAccessibleSlotsFromSide(int side)
	{
		return this.configComponent.getOutput(TransmissionType.ITEM, side, this.facing).availableSlots;
	}

	@Override
	public boolean canSetFacing(int side)
	{
		return side != 0 && side != 1;
	}

	@Override
	public TileComponentConfig getConfig()
	{
		return this.configComponent;
	}

	@Override
	public int getOrientation()
	{
		return this.facing;
	}

	@Override
	@SideOnly(Side.CLIENT)
	public SoundWrapper getSound()
	{
		return this.sounds[this.recipeType.ordinal()];
	}

	@Override
	@SideOnly(Side.CLIENT)
	public void initSounds()
	{
		this.sounds = new SoundWrapper[IFactory.RecipeType.values().length];

		for (IFactory.RecipeType type : IFactory.RecipeType.values())
		{
			this.sounds[type.ordinal()] = new SoundWrapper(this, this, HolidayManager.filterSound(type.getSound()));
		}

	}

	@Override
	public boolean renderUpdate()
	{
		return true;
	}

	@Override
	public boolean lightUpdate()
	{
		return true;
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
		MekanismUtils.saveChunk(this);
	}

	@Override
	public boolean canPulse()
	{
		return false;
	}

	@Override
	public TileComponentUpgrade getComponent()
	{
		return this.upgradeComponent;
	}

	@Override
	public TileComponentEjector getEjector()
	{
		return this.ejectorComponent;
	}

	@Override
	public int receiveGas(ForgeDirection side, GasStack stack, boolean doTransfer)
	{
		return this.canReceiveGas(side, stack.getGas()) ? this.gasTank.receive(stack, doTransfer) : 0;
	}

	@Override
	public int receiveGas(ForgeDirection side, GasStack stack)
	{
		return this.receiveGas(side, stack, true);
	}

	@Override
	public boolean canReceiveGas(ForgeDirection side, Gas type)
	{
		return this.configComponent.getOutput(TransmissionType.GAS, side.ordinal(), this.facing).hasSlot(0) && this.recipeType.canReceiveGas(side, type);
	}

	@Override
	public boolean canTubeConnect(ForgeDirection side)
	{
		return this.recipeType.canTubeConnect(side) && this.configComponent.getOutput(TransmissionType.GAS, side.ordinal(), this.facing).hasSlot(0);
	}

	@Override
	public GasStack drawGas(ForgeDirection side, int amount, boolean doTransfer)
	{
		return null;
	}

	@Override
	public GasStack drawGas(ForgeDirection side, int amount)
	{
		return this.drawGas(side, amount, true);
	}

	@Override
	public boolean canDrawGas(ForgeDirection side, Gas type)
	{
		return false;
	}

	@SuppressWarnings("incomplete-switch")
	@Override
	public void recalculateUpgradables(Upgrade upgrade)
	{
		super.recalculateUpgradables(upgrade);
		switch (upgrade)
		{
			case GAS:
				this.secondaryEnergyPerTick = this.getSecondaryEnergyPerTick(this.recipeType);
				break;
			case SPEED:
				this.ticksRequired = MekanismUtils.getTicks(this, this.BASE_TICKS_REQUIRED);
				this.energyPerTick = MekanismUtils.getEnergyPerTick(this, this.BASE_ENERGY_PER_TICK);
				this.secondaryEnergyPerTick = this.getSecondaryEnergyPerTick(this.recipeType);
				break;
			case ENERGY:
				this.energyPerTick = MekanismUtils.getEnergyPerTick(this, this.BASE_ENERGY_PER_TICK);
				this.maxEnergy = MekanismUtils.getMaxEnergy(this, this.BASE_MAX_ENERGY);
		}
	}

	@Override
	public NBTTagCompound getConfigurationData(NBTTagCompound nbtTags)
	{
		nbtTags.setBoolean("sorting", this.sorting);
		return nbtTags;
	}

	@Override
	public void setConfigurationData(NBTTagCompound nbtTags)
	{
		this.sorting = nbtTags.getBoolean("sorting");
	}

	@Override
	public String getDataType()
	{
		return this.tier.getBaseTier().getLocalizedName() + " " + this.recipeType.getLocalizedName() + " " + super.getInventoryName();
	}

	@Override
	public TileComponentSecurity getSecurity()
	{
		return this.securityComponent;
	}

	public static class InvID
	{
		public ItemStack stack;
		public int ID;

		public InvID(ItemStack s, int i)
		{
			this.stack = s;
			this.ID = i;
		}

		public int size()
		{
			return this.stack != null ? this.stack.stackSize : 0;
		}

		public Item item()
		{
			return this.stack != null ? this.stack.getItem() : null;
		}

		public static TileEntityFactory.InvID get(int id, ItemStack[] inv)
		{
			return new TileEntityFactory.InvID(inv[id], id);
		}
	}
}
