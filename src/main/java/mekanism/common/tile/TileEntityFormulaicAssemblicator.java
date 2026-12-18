package mekanism.common.tile;

import com.gamerforea.mekanism.EventConfig;
import io.netty.buffer.ByteBuf;
import mekanism.api.EnumColor;
import mekanism.api.IConfigCardAccess;
import mekanism.api.MekanismConfig.usage;
import mekanism.api.transmitters.TransmissionType;
import mekanism.api.util.StackUtils;
import mekanism.common.PacketHandler;
import mekanism.common.SideData;
import mekanism.common.Upgrade;
import mekanism.common.base.IRedstoneControl;
import mekanism.common.base.ISideConfiguration;
import mekanism.common.base.IUpgradeTile;
import mekanism.common.block.BlockMachine.MachineType;
import mekanism.common.content.assemblicator.RecipeFormula;
import mekanism.common.item.ItemCraftingFormula;
import mekanism.common.security.ISecurityTile;
import mekanism.common.tile.component.TileComponentConfig;
import mekanism.common.tile.component.TileComponentEjector;
import mekanism.common.tile.component.TileComponentSecurity;
import mekanism.common.tile.component.TileComponentUpgrade;
import mekanism.common.util.ChargeUtils;
import mekanism.common.util.InventoryUtils;
import mekanism.common.util.MekanismUtils;
import net.minecraft.inventory.InventoryCrafting;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;

import java.util.ArrayList;

public class TileEntityFormulaicAssemblicator extends TileEntityElectricBlock
		implements ISideConfiguration, IUpgradeTile, IRedstoneControl, IConfigCardAccess, ISecurityTile
{
	public InventoryCrafting dummyInv = MekanismUtils.getDummyCraftingInv();

	public double BASE_ENERGY_PER_TICK = usage.metallurgicInfuserUsage;

	public double energyPerTick = this.BASE_ENERGY_PER_TICK;

	public int BASE_TICKS_REQUIRED = 40;

	public int ticksRequired = this.BASE_TICKS_REQUIRED;

	public int operatingTicks;

	public boolean autoMode = false;

	public boolean isRecipe = false;

	public int pulseOperations;

	public RecipeFormula formula;

	public RedstoneControl controlType = RedstoneControl.DISABLED;

	public TileComponentUpgrade upgradeComponent;
	public TileComponentEjector ejectorComponent;
	public TileComponentConfig configComponent;
	public TileComponentSecurity securityComponent;

	public ItemStack lastFormulaStack;
	public boolean needsFormulaUpdate = false;

	public TileEntityFormulaicAssemblicator()
	{
		super("FormulaicAssemblicator", MachineType.FORMULAIC_ASSEMBLICATOR.baseEnergy);

		this.configComponent = new TileComponentConfig(this, TransmissionType.ITEM, TransmissionType.ENERGY);

		this.configComponent.addOutput(TransmissionType.ITEM, new SideData("None", EnumColor.GREY, InventoryUtils.EMPTY));
		this.configComponent.addOutput(TransmissionType.ITEM, new SideData("Input", EnumColor.DARK_RED, new int[] { 3, 4, 5, 6, 7, 8, 9, 10, 11, 12, 13, 14, 15, 16, 17, 18, 19, 20 }));
		this.configComponent.addOutput(TransmissionType.ITEM, new SideData("Output", EnumColor.DARK_BLUE, new int[] { 21, 22, 23, 24, 25, 26 }));
		this.configComponent.addOutput(TransmissionType.ITEM, new SideData("Energy", EnumColor.DARK_GREEN, new int[] { 1 }));

		this.configComponent.setConfig(TransmissionType.ITEM, new byte[] { 0, 0, 0, 3, 1, 2 });
		this.configComponent.setInputConfig(TransmissionType.ENERGY);

		this.inventory = new ItemStack[36];

		this.upgradeComponent = new TileComponentUpgrade(this, 0);

		this.ejectorComponent = new TileComponentEjector(this);
		this.ejectorComponent.setOutputData(TransmissionType.ITEM, this.configComponent.getOutputs(TransmissionType.ITEM).get(2));

		this.securityComponent = new TileComponentSecurity(this);
	}

	@Override
	public void onUpdate()
	{
		super.onUpdate();

		if (!this.worldObj.isRemote)
		{
			ChargeUtils.discharge(1, this);

			if (this.controlType != RedstoneControl.PULSE)
				this.pulseOperations = 0;
			else if (MekanismUtils.canFunction(this))
				this.pulseOperations++;

			RecipeFormula prev = this.formula;

			if (this.inventory[2] != null && this.inventory[2].getItem() instanceof ItemCraftingFormula)
			{
				ItemCraftingFormula item = (ItemCraftingFormula) this.inventory[2].getItem();

				if (this.formula == null || this.lastFormulaStack != this.inventory[2])
					this.loadFormula();
			}
			else
				this.formula = null;

			if (prev != this.formula)
				this.needsFormulaUpdate = true;

			this.lastFormulaStack = this.inventory[2];

			if (this.autoMode && this.formula == null)
				this.toggleAutoMode();

			if (this.autoMode && this.formula != null && (this.controlType == RedstoneControl.PULSE && this.pulseOperations > 0 || MekanismUtils.canFunction(this)))
			{
				boolean canOperate = true;

				if (!this.isRecipe)
					canOperate = this.moveItemsToGrid();

				if (canOperate)
				{
					this.isRecipe = true;

					if (this.operatingTicks >= this.ticksRequired)
					{
						if (this.doSingleCraft())
						{
							this.operatingTicks = 0;

							if (this.pulseOperations > 0)
								this.pulseOperations--;

							this.ejectorComponent.outputItems();
						}
					}
					else if (this.getEnergy() >= this.energyPerTick)
					{
						this.operatingTicks++;
						this.setEnergy(this.getEnergy() - this.energyPerTick);
					}
				}
				else
					this.operatingTicks = 0;
			}
			else
				this.operatingTicks = 0;
		}
	}

	public void loadFormula()
	{
		ItemCraftingFormula item = (ItemCraftingFormula) this.inventory[2].getItem();

		if (item.getInventory(this.inventory[2]) != null && !item.isInvalid(this.inventory[2]))
		{
			RecipeFormula itemFormula = new RecipeFormula(this.worldObj, item.getInventory(this.inventory[2]));

			if (itemFormula.isValidFormula(this.worldObj))
			{
				if (this.formula != null && !this.formula.isFormulaEqual(this.worldObj, itemFormula))
				{
					this.formula = itemFormula;
					this.operatingTicks = 0;
				}
				else if (this.formula == null)
					this.formula = itemFormula;
			}
			else
			{
				this.formula = null;
				item.setInvalid(this.inventory[2], true);
			}
		}
		else
			this.formula = null;
	}

	@Override
	public void markDirty()
	{
		super.markDirty();

		if (this.worldObj != null && !this.worldObj.isRemote)
			if (this.formula == null)
			{
				for (int i = 0; i < 9; i++)
				{
					this.dummyInv.setInventorySlotContents(i, this.inventory[27 + i]);
				}

				ItemStack output = MekanismUtils.findMatchingRecipe(this.dummyInv, this.worldObj);

				// TODO gamerforEA code start
				if (EventConfig.formulaicAssemblicatorBlackList.contains(output))
					output = null;
				// TODO gamerforEA code end

				this.isRecipe = output != null;
			}
			else
				this.isRecipe = this.formula.matches(this.worldObj, this.inventory, 27);
	}

	private boolean doSingleCraft()
	{
		for (int i = 0; i < 9; i++)
		{
			this.dummyInv.setInventorySlotContents(i, this.inventory[27 + i]);
		}

		ItemStack output = MekanismUtils.findMatchingRecipe(this.dummyInv, this.worldObj);

		// TODO gamerforEA code start
		if (EventConfig.formulaicAssemblicatorBlackList.contains(output))
			output = null;
		// TODO gamerforEA code end

		if (output != null && this.tryMoveToOutput(output, false))
		{
			this.tryMoveToOutput(output, true);

			for (int i = 27; i <= 35; i++)
			{
				if (this.inventory[i] != null)
				{
					ItemStack stack = this.inventory[i];

					this.inventory[i].stackSize--;

					if (this.inventory[i].stackSize == 0)
						this.inventory[i] = null;

					if (stack.stackSize == 0 && stack.getItem().hasContainerItem(stack))
					{
						ItemStack container = stack.getItem().getContainerItem(stack);

						if (container != null && container.isItemStackDamageable() && container.getItemDamage() > container.getMaxDamage())
							container = null;

						if (container != null && !stack.getItem().doesContainerItemLeaveCraftingGrid(stack))
							if (!stack.getItem().doesContainerItemLeaveCraftingGrid(stack))
								this.inventory[i] = container.copy();
							else
							{
								boolean move = this.tryMoveToOutput(container.copy(), false);

								if (move)
									this.tryMoveToOutput(container.copy(), true);

								this.inventory[i] = move ? null : container.copy();
							}
					}
				}
			}

			if (this.formula != null)
				this.moveItemsToGrid();

			this.markDirty();

			return true;
		}

		return false;
	}

	private boolean craftSingle()
	{
		if (this.formula != null)
		{
			boolean canOperate = true;

			if (!this.formula.matches(this.worldObj, this.inventory, 27))
				canOperate = this.moveItemsToGrid();

			if (canOperate)
				return this.doSingleCraft();
		}
		else
			return this.doSingleCraft();

		return false;
	}

	private boolean moveItemsToGrid()
	{
		boolean ret = true;

		for (int i = 27; i <= 35; i++)
		{
			if (this.formula.isIngredientInPos(this.worldObj, this.inventory[i], i - 27))
				continue;

			if (this.inventory[i] != null)
			{
				this.inventory[i] = this.tryMoveToInput(this.inventory[i]);
				this.markDirty();

				if (this.inventory[i] != null)
					ret = false;
			}
			else
			{
				boolean found = false;

				for (int j = 3; j <= 20; j++)
				{
					if (this.inventory[j] != null && this.formula.isIngredientInPos(this.worldObj, this.inventory[j], i - 27))
					{
						this.inventory[i] = StackUtils.size(this.inventory[j], 1);
						this.inventory[j].stackSize--;

						if (this.inventory[j].stackSize == 0)
							this.inventory[j] = null;

						this.markDirty();
						found = true;

						break;
					}
				}

				if (!found)
					ret = false;
			}
		}

		return ret;
	}

	private void craftAll()
	{
		while (this.craftSingle())
		{
		}
	}

	private void moveItemsToInput(boolean forcePush)
	{
		for (int i = 27; i <= 35; i++)
		{
			if (this.inventory[i] != null && (forcePush || this.formula != null && !this.formula.isIngredientInPos(this.worldObj, this.inventory[i], i - 27)))
				this.inventory[i] = this.tryMoveToInput(this.inventory[i]);
		}

		this.markDirty();
	}

	private void toggleAutoMode()
	{
		if (this.autoMode)
		{
			this.operatingTicks = 0;
			this.autoMode = false;
		}
		else if (this.formula != null)
		{
			this.moveItemsToInput(false);
			this.autoMode = true;
		}

		this.markDirty();
	}

	private ItemStack tryMoveToInput(ItemStack stack)
	{
		stack = stack.copy();

		for (int i = 3; i <= 20; i++)
		{
			if (this.inventory[i] == null)
			{
				this.inventory[i] = stack;

				return null;
			}
			else if (InventoryUtils.areItemsStackable(stack, this.inventory[i]) && this.inventory[i].stackSize < this.inventory[i].getMaxStackSize())
			{
				int toUse = Math.min(stack.stackSize, this.inventory[i].getMaxStackSize() - this.inventory[i].stackSize);

				this.inventory[i].stackSize += toUse;
				stack.stackSize -= toUse;

				if (stack.stackSize == 0)
					return null;
			}
		}

		return stack;
	}

	private boolean tryMoveToOutput(ItemStack stack, boolean doMove)
	{
		stack = stack.copy();

		for (int i = 21; i <= 26; i++)
		{
			if (this.inventory[i] == null)
			{
				if (doMove)
					this.inventory[i] = stack;

				return true;
			}
			else if (InventoryUtils.areItemsStackable(stack, this.inventory[i]) && this.inventory[i].stackSize < this.inventory[i].getMaxStackSize())
			{
				int toUse = Math.min(stack.stackSize, this.inventory[i].getMaxStackSize() - this.inventory[i].stackSize);

				if (doMove)
					this.inventory[i].stackSize += toUse;

				stack.stackSize -= toUse;

				if (stack.stackSize == 0)
					return true;
			}
		}

		return false;
	}

	private void encodeFormula()
	{
		if (this.inventory[2] != null && this.inventory[2].getItem() instanceof ItemCraftingFormula)
		{
			ItemCraftingFormula item = (ItemCraftingFormula) this.inventory[2].getItem();

			if (item.getInventory(this.inventory[2]) == null)
			{
				RecipeFormula formula = new RecipeFormula(this.worldObj, this.inventory, 27);

				if (formula.isValidFormula(this.worldObj))
					item.setInventory(this.inventory[2], formula.input);
			}
		}
	}

	@Override
	public boolean canSetFacing(int side)
	{
		return side != 0 && side != 1;
	}

	@Override
	public int[] getAccessibleSlotsFromSide(int side)
	{
		return this.configComponent.getOutput(TransmissionType.ITEM, side, this.facing).availableSlots;
	}

	@Override
	public boolean canExtractItem(int slotID, ItemStack itemstack, int side)
	{
		if (slotID == 1)
			return ChargeUtils.canBeOutputted(itemstack, false);
		else
			return slotID >= 21 && slotID <= 26;

	}

	@Override
	public boolean isItemValidForSlot(int slotID, ItemStack itemstack)
	{
		if (slotID >= 3 && slotID <= 20)
			if (this.formula == null)
				return true;
			else
				return this.formula.isIngredient(this.worldObj, itemstack);
		else if (slotID == 1)
			return ChargeUtils.canBeDischarged(itemstack);

		return false;
	}

	@Override
	public void readFromNBT(NBTTagCompound nbtTags)
	{
		super.readFromNBT(nbtTags);

		this.autoMode = nbtTags.getBoolean("autoMode");
		this.operatingTicks = nbtTags.getInteger("operatingTicks");
		this.controlType = RedstoneControl.values()[nbtTags.getInteger("controlType")];
		this.pulseOperations = nbtTags.getInteger("pulseOperations");
	}

	@Override
	public void writeToNBT(NBTTagCompound nbtTags)
	{
		super.writeToNBT(nbtTags);

		nbtTags.setBoolean("autoMode", this.autoMode);
		nbtTags.setInteger("operatingTicks", this.operatingTicks);
		nbtTags.setInteger("controlType", this.controlType.ordinal());
		nbtTags.setInteger("pulseOperations", this.pulseOperations);
	}

	@Override
	public void handlePacketData(ByteBuf dataStream)
	{
		if (!this.worldObj.isRemote)
		{
			int type = dataStream.readInt();

			if (type == 0)
				this.toggleAutoMode();
			else if (type == 1)
				this.encodeFormula();
			else if (type == 2)
				this.craftSingle();
			else if (type == 3)
				this.craftAll();
			else if (type == 4)
				if (this.formula != null)
					this.moveItemsToGrid();
				else
					this.moveItemsToInput(true);

			return;
		}

		super.handlePacketData(dataStream);

		if (this.worldObj.isRemote)
		{
			this.autoMode = dataStream.readBoolean();
			this.operatingTicks = dataStream.readInt();
			this.controlType = RedstoneControl.values()[dataStream.readInt()];
			this.isRecipe = dataStream.readBoolean();

			if (dataStream.readBoolean())
				if (dataStream.readBoolean())
				{
					ItemStack[] inv = new ItemStack[9];

					for (int i = 0; i < 9; i++)
					{
						if (dataStream.readBoolean())
							inv[i] = PacketHandler.readStack(dataStream);
					}

					this.formula = new RecipeFormula(this.worldObj, inv);
				}
				else
					this.formula = null;
		}
	}

	@Override
	public ArrayList getNetworkedData(ArrayList data)
	{
		super.getNetworkedData(data);

		data.add(this.autoMode);
		data.add(this.operatingTicks);
		data.add(this.controlType.ordinal());
		data.add(this.isRecipe);

		if (this.needsFormulaUpdate)
		{
			data.add(true);

			if (this.formula != null)
			{
				data.add(true);

				for (int i = 0; i < 9; i++)
				{
					if (this.formula.input[i] != null)
					{
						data.add(true);
						data.add(this.formula.input[i]);
					}
					else
						data.add(false);
				}
			}
			else
				data.add(false);
		}
		else
			data.add(false);

		this.needsFormulaUpdate = false;

		return data;
	}

	@Override
	public RedstoneControl getControlType()
	{
		return this.controlType;
	}

	@Override
	public void setControlType(RedstoneControl type)
	{
		this.controlType = type;
		MekanismUtils.saveChunk(this);
	}

	@Override
	public boolean canPulse()
	{
		return true;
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
	public TileComponentSecurity getSecurity()
	{
		return this.securityComponent;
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
				break;
		}
	}
}
