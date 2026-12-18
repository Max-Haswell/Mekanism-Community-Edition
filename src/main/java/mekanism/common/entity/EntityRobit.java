package mekanism.common.entity;

import cofh.api.energy.IEnergyContainerItem;
import com.gamerforea.eventhelper.fake.FakePlayerContainer;
import com.gamerforea.mekanism.ModUtils;
import com.google.common.base.Objects;
import com.mojang.authlib.GameProfile;
import cpw.mods.fml.common.Optional.Interface;
import ic2.api.item.ElectricItem;
import ic2.api.item.IElectricItem;
import mekanism.api.Coord4D;
import mekanism.api.MekanismConfig;
import mekanism.api.energy.EnergizedItemManager;
import mekanism.api.energy.IEnergizedItem;
import mekanism.common.Mekanism;
import mekanism.common.MekanismItems;
import mekanism.common.RobitAIFollow;
import mekanism.common.RobitAIPickup;
import mekanism.common.base.ISustainedInventory;
import mekanism.common.item.ItemConfigurator;
import mekanism.common.item.ItemRobit;
import mekanism.common.tile.TileEntityChargepad;
import mekanism.common.util.MekanismUtils;
import micdoodle8.mods.galacticraft.api.entity.IEntityBreathable;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityCreature;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.EntityAILookIdle;
import net.minecraft.entity.ai.EntityAISwimming;
import net.minecraft.entity.ai.EntityAIWatchClosest;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.inventory.IInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.item.crafting.FurnaceRecipes;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.server.MinecraftServer;
import net.minecraft.tileentity.TileEntityFurnace;
import net.minecraft.util.DamageSource;
import net.minecraft.util.MathHelper;
import net.minecraft.world.World;
import net.minecraftforge.common.ForgeHooks;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

@Interface(iface = "micdoodle8.mods.galacticraft.api.entity.IEntityBreathable", modid = "Galacticraft API")
public class EntityRobit extends EntityCreature implements IInventory, ISustainedInventory, IEntityBreathable
{
	public double MAX_ELECTRICITY;
	public Coord4D homeLocation;
	public ItemStack[] inventory;
	public int furnaceBurnTime;
	public int currentItemBurnTime;
	public int furnaceCookTime;
	public boolean texTick;

	// TODO gamerforEA code start
	public final FakePlayerContainer fake = ModUtils.NEXUS_FACTORY.wrapFake(this);

	@Override
	public boolean attackEntityFrom(DamageSource source, float damage)
	{
		if (source == DamageSource.outOfWorld)
			return super.attackEntityFrom(source, damage);

		if (this.fake.getProfile() == null)
			return super.attackEntityFrom(source, damage);

		Entity damager = source.getEntity();
		if (damager instanceof EntityPlayer)
		{
			EntityPlayer damagerPlayer = (EntityPlayer) damager;
			if (this.canInteractWith(damagerPlayer))
				return super.attackEntityFrom(source, damage);
		}

		return false;
	}
	// TODO gamerforEA code end

	public EntityRobit(World world)
	{
		super(world);
		this.MAX_ELECTRICITY = 100000.0D;
		this.inventory = new ItemStack[31];
		this.furnaceBurnTime = 0;
		this.currentItemBurnTime = 0;
		this.furnaceCookTime = 0;
		this.setSize(0.5F, 0.5F);
		this.getNavigator().setAvoidsWater(true);
		this.tasks.addTask(1, new RobitAIPickup(this, 1.0F));
		this.tasks.addTask(2, new RobitAIFollow(this, 1.0F, 4.0F, 2.0F));
		this.tasks.addTask(3, new EntityAIWatchClosest(this, EntityPlayer.class, 8.0F));
		this.tasks.addTask(3, new EntityAILookIdle(this));
		this.tasks.addTask(4, new EntityAISwimming(this));
		this.setAlwaysRenderNameTag(true);
	}

	public EntityRobit(World world, double x, double y, double z)
	{
		this(world);
		this.setPosition(x, y, z);
		this.prevPosX = x;
		this.prevPosY = y;
		this.prevPosZ = z;
	}

	@Override
	protected void applyEntityAttributes()
	{
		super.applyEntityAttributes();
		this.getEntityAttribute(SharedMonsterAttributes.movementSpeed).setBaseValue(0.3D);
		this.getEntityAttribute(SharedMonsterAttributes.maxHealth).setBaseValue(1.0D);
	}

	@Override
	public boolean isAIEnabled()
	{
		return true;
	}

	@Override
	protected boolean canDespawn()
	{
		return false;
	}

	@Override
	protected void updateAITick()
	{
	}

	@Override
	protected void entityInit()
	{
		super.entityInit();
		this.dataWatcher.addObject(12, "");
		this.dataWatcher.addObject(13, "");
		this.dataWatcher.addObject(14, (byte) 0);
		this.dataWatcher.addObject(15, "");
		this.dataWatcher.addObject(16, (byte) 0);
	}

	public double getRoundedTravelEnergy()
	{
		return new BigDecimal(this.getDistance(this.prevPosX, this.prevPosY, this.prevPosZ) * 1.5D).setScale(2, RoundingMode.HALF_EVEN).doubleValue();
	}

	@Override
	public void onEntityUpdate()
	{
		if (!this.worldObj.isRemote && this.getFollowing() && this.getOwner() != null && this.getDistanceSqToEntity(this.getOwner()) > 4.0D && !this.getNavigator().noPath() && this.getEnergy() > 0.0D)
			this.setEnergy(this.getEnergy() - this.getRoundedTravelEnergy());

		super.onEntityUpdate();
		if (!this.worldObj.isRemote)
		{
			if (this.getDropPickup())
				this.collectItems();

			if (this.homeLocation == null)
			{
				this.setDead();
				return;
			}

			if (!(this.homeLocation.getTileEntity(MinecraftServer.getServer().worldServerForDimension(this.homeLocation.dimensionId)) instanceof TileEntityChargepad))
			{
				this.drop();
				this.setDead();
				return;
			}

			if (this.getEnergy() == 0.0D && !this.isOnChargepad())
				this.goHome();

			if (this.inventory[27] != null && this.getEnergy() < this.MAX_ELECTRICITY)
				if (this.inventory[27].getItem() instanceof IEnergizedItem)
					this.setEnergy(this.getEnergy() + EnergizedItemManager.discharge(this.inventory[27], this.MAX_ELECTRICITY - this.getEnergy()));
				else if (MekanismUtils.useIC2() && this.inventory[27].getItem() instanceof IElectricItem)
				{
					IElectricItem item = (IElectricItem) this.inventory[27].getItem();
					if (item.canProvideEnergy(this.inventory[27]))
					{
						double gain = ElectricItem.manager.discharge(this.inventory[27], (this.MAX_ELECTRICITY - this.getEnergy()) * MekanismConfig.general.TO_IC2, 4, true, true, false) * MekanismConfig.general.FROM_IC2;
						this.setEnergy(this.getEnergy() + gain);
					}
				}
				else if (MekanismUtils.useRF() && this.inventory[27].getItem() instanceof IEnergyContainerItem)
				{
					ItemStack itemStack = this.inventory[27];
					IEnergyContainerItem item = (IEnergyContainerItem) this.inventory[27].getItem();
					int itemEnergy = (int) Math.round(Math.min(Math.sqrt(item.getMaxEnergyStored(itemStack)), item.getEnergyStored(itemStack)));
					int toTransfer = (int) Math.round(Math.min(itemEnergy, (this.MAX_ELECTRICITY - this.getEnergy()) * MekanismConfig.general.TO_TE));
					this.setEnergy(this.getEnergy() + item.extractEnergy(itemStack, toTransfer, false) * MekanismConfig.general.FROM_TE);
				}
				else if (this.inventory[27].getItem() == Items.redstone && this.getEnergy() + MekanismConfig.general.ENERGY_PER_REDSTONE <= this.MAX_ELECTRICITY)
				{
					this.setEnergy(this.getEnergy() + MekanismConfig.general.ENERGY_PER_REDSTONE);
					--this.inventory[27].stackSize;
					if (this.inventory[27].stackSize <= 0)
						this.inventory[27] = null;
				}

			if (this.furnaceBurnTime > 0)
				--this.furnaceBurnTime;

			if (!this.worldObj.isRemote)
			{
				if (this.furnaceBurnTime == 0 && this.canSmelt())
				{
					this.currentItemBurnTime = this.furnaceBurnTime = TileEntityFurnace.getItemBurnTime(this.inventory[29]);
					if (this.furnaceBurnTime > 0 && this.inventory[29] != null)
					{
						--this.inventory[29].stackSize;
						if (this.inventory[29].stackSize == 0)
							this.inventory[29] = this.inventory[29].getItem().getContainerItem(this.inventory[29]);
					}
				}

				if (this.furnaceBurnTime > 0 && this.canSmelt())
				{
					++this.furnaceCookTime;
					if (this.furnaceCookTime == 200)
					{
						this.furnaceCookTime = 0;
						this.smeltItem();
					}
				}
				else
					this.furnaceCookTime = 0;
			}
		}

	}

	private void collectItems()
	{
		List<EntityItem> items = this.worldObj.getEntitiesWithinAABB(EntityItem.class, this.boundingBox.expand(1.5D, 1.5D, 1.5D));
		if (items != null && !items.isEmpty())
			for (EntityItem item : items)
			{
				// TODO gamerforEA code start
				if (item.isDead)
					continue;
				// TODO gamerforEA code end

				if (item.delayBeforeCanPickup <= 0 && !(item.getEntityItem().getItem() instanceof ItemRobit))
					for (int i = 0; i < 27; ++i)
					{
						ItemStack stack = this.inventory[i];
						if (stack == null)
						{
							this.inventory[i] = item.getEntityItem();
							this.onItemPickup(item, item.getEntityItem().stackSize);
							item.setDead();
							this.playSound("random.pop", 1.0F, ((this.rand.nextFloat() - this.rand.nextFloat()) * 0.7F + 1.0F) * 2.0F);
							break;
						}

						if (stack.isItemEqual(item.getEntityItem()) && stack.stackSize < stack.getMaxStackSize())
						{
							// TODO gamerforEA code start
							if (!ItemStack.areItemStackTagsEqual(stack, item.getEntityItem()))
								continue;
							// TODO gamerforEA code end

							int needed = stack.getMaxStackSize() - stack.stackSize;
							int toAdd = Math.min(needed, item.getEntityItem().stackSize);
							stack.stackSize += toAdd;
							ItemStack var10000 = item.getEntityItem();
							var10000.stackSize -= toAdd;
							this.onItemPickup(item, toAdd);
							if (item.getEntityItem().stackSize == 0)
								item.setDead();

							this.playSound("random.pop", 1.0F, ((this.rand.nextFloat() - this.rand.nextFloat()) * 0.7F + 1.0F) * 2.0F);
							break;
						}
					}
			}
	}

	public void goHome()
	{
		this.setFollowing(false);
		if (this.worldObj.provider.dimensionId != this.homeLocation.dimensionId)
			this.travelToDimension(this.homeLocation.dimensionId);

		this.setPositionAndUpdate(this.homeLocation.xCoord + 0.5D, this.homeLocation.yCoord + 0.3D, this.homeLocation.zCoord + 0.5D);
		this.motionX = 0.0D;
		this.motionY = 0.0D;
		this.motionZ = 0.0D;
	}

	private boolean canSmelt()
	{
		if (this.inventory[28] == null)
			return false;
		else
		{
			ItemStack itemstack = FurnaceRecipes.smelting().getSmeltingResult(this.inventory[28]);
			if (itemstack == null)
				return false;
			else if (this.inventory[30] == null)
				return true;
			else if (!this.inventory[30].isItemEqual(itemstack))
				return false;
			else
			{
				int result = this.inventory[30].stackSize + itemstack.stackSize;
				return result <= this.getInventoryStackLimit() && result <= itemstack.getMaxStackSize();
			}
		}
	}

	public void smeltItem()
	{
		if (this.canSmelt())
		{
			ItemStack itemstack = FurnaceRecipes.smelting().getSmeltingResult(this.inventory[28]);
			if (this.inventory[30] == null)
				this.inventory[30] = itemstack.copy();
			else if (this.inventory[30].isItemEqual(itemstack))
				this.inventory[30].stackSize += itemstack.stackSize;

			--this.inventory[28].stackSize;
			if (this.inventory[28].stackSize <= 0)
				this.inventory[28] = null;
		}

	}

	public boolean isOnChargepad()
	{
		int x = MathHelper.floor_double(this.posX);
		int y = MathHelper.floor_double(this.posY);
		int z = MathHelper.floor_double(this.posZ);
		return this.worldObj.getTileEntity(x, y, z) instanceof TileEntityChargepad;
	}

	// TODO gamerforEA code start
	public boolean canInteractWith(EntityPlayer player)
	{
		if (this.isDead)
			return false;
		GameProfile profile = this.fake.getProfile();
		return profile == null || Objects.equal(profile.getId(), player.getGameProfile().getId());
	}
	// TODO gamerforEA code end

	@Override
	public boolean interact(EntityPlayer player)
	{
		// TODO gamerforEA code start
		if (!this.canInteractWith(player))
			return false;
		// TODO gamerforEA code end

		if (player.isSneaking())
		{
			ItemStack itemStack = player.getCurrentEquippedItem();
			if (itemStack != null && itemStack.getItem() instanceof ItemConfigurator)
			{
				if (!this.worldObj.isRemote)
					this.drop();

				this.setDead();
				player.swingItem();
				return true;
			}
		}
		else
			player.openGui(Mekanism.instance, 21, this.worldObj, this.getEntityId(), 0, 0);

		return false;
	}

	public void drop()
	{
		EntityItem entityItem = new EntityItem(this.worldObj, this.posX, this.posY + 0.3D, this.posZ, new ItemStack(MekanismItems.Robit));
		ItemRobit item = (ItemRobit) entityItem.getEntityItem().getItem();
		item.setEnergy(entityItem.getEntityItem(), this.getEnergy());
		item.setInventory(this.getInventory(), entityItem.getEntityItem());
		item.setName(entityItem.getEntityItem(), this.getCommandSenderName());
		float k = 0.05F;
		entityItem.motionX = 0.0D;
		entityItem.motionY = this.rand.nextGaussian() * k + 0.20000000298023224D;
		entityItem.motionZ = 0.0D;
		this.worldObj.spawnEntityInWorld(entityItem);
	}

	@Override
	public void writeEntityToNBT(NBTTagCompound nbtTags)
	{
		super.writeEntityToNBT(nbtTags);
		nbtTags.setDouble("electricityStored", this.getEnergy());
		nbtTags.setString("name", this.getName());
		if (this.getOwnerName() != null)
			nbtTags.setString("owner", this.getOwnerName());

		nbtTags.setBoolean("follow", this.getFollowing());
		nbtTags.setBoolean("dropPickup", this.getDropPickup());
		this.homeLocation.write(nbtTags);
		NBTTagList tagList = new NBTTagList();

		for (int slotCount = 0; slotCount < this.inventory.length; ++slotCount)
		{
			if (this.inventory[slotCount] != null)
			{
				NBTTagCompound tagCompound = new NBTTagCompound();
				tagCompound.setByte("Slot", (byte) slotCount);
				this.inventory[slotCount].writeToNBT(tagCompound);
				tagList.appendTag(tagCompound);
			}
		}

		nbtTags.setTag("Items", tagList);

		// TODO gamerforEA code start
		this.fake.writeToNBT(nbtTags);
		// TODO gamerforEA code end
	}

	@Override
	public void readEntityFromNBT(NBTTagCompound nbtTags)
	{
		super.readEntityFromNBT(nbtTags);
		this.setEnergy(nbtTags.getDouble("electricityStored"));
		this.setName(nbtTags.getString("name"));
		if (nbtTags.hasKey("owner"))
			this.setOwner(nbtTags.getString("owner"));

		this.setFollowing(nbtTags.getBoolean("follow"));
		this.setDropPickup(nbtTags.getBoolean("dropPickup"));
		this.homeLocation = Coord4D.read(nbtTags);
		NBTTagList tagList = nbtTags.getTagList("Items", 10);
		this.inventory = new ItemStack[this.getSizeInventory()];

		for (int tagCount = 0; tagCount < tagList.tagCount(); ++tagCount)
		{
			NBTTagCompound tagCompound = tagList.getCompoundTagAt(tagCount);
			byte slotID = tagCompound.getByte("Slot");
			if (slotID >= 0 && slotID < this.inventory.length)
				this.inventory[slotID] = ItemStack.loadItemStackFromNBT(tagCompound);
		}

		// TODO gamerforEA code start
		this.fake.readFromNBT(nbtTags);
		// TODO gamerforEA code end
	}

	@Override
	protected void damageEntity(DamageSource damageSource, float amount)
	{
		amount = ForgeHooks.onLivingHurt(this, damageSource, amount);
		if (amount > 0.0F)
		{
			amount = this.applyArmorCalculations(damageSource, amount);
			amount = this.applyPotionDamageCalculations(damageSource, amount);
			float j = this.getHealth();
			this.setEnergy(Math.max(0.0D, this.getEnergy() - amount * 1000.0F));
			this.func_110142_aN().func_94547_a(damageSource, j, amount);
		}
	}

	@Override
	protected void onDeathUpdate()
	{
	}

	public void setHome(Coord4D home)
	{
		this.homeLocation = home;
	}

	@Override
	public boolean canBePushed()
	{
		return this.getEnergy() > 0.0D;
	}

	public double getEnergy()
	{
		try
		{
			return Double.parseDouble(this.dataWatcher.getWatchableObjectString(12));
		}
		catch (Exception var2)
		{
			return 0.0D;
		}
	}

	public void setEnergy(double energy)
	{
		this.dataWatcher.updateObject(12, Double.toString(Math.max(Math.min(energy, this.MAX_ELECTRICITY), 0.0D)));
	}

	public EntityPlayer getOwner()
	{
		return this.worldObj.getPlayerEntityByName(this.getOwnerName());
	}

	public String getOwnerName()
	{
		return this.dataWatcher.getWatchableObjectString(13);
	}

	public void setOwner(String username)
	{
		this.dataWatcher.updateObject(13, username);
	}

	public boolean getFollowing()
	{
		return this.dataWatcher.getWatchableObjectByte(14) == 1;
	}

	public void setFollowing(boolean follow)
	{
		this.dataWatcher.updateObject(14, (byte) (follow ? 1 : 0));
	}

	public String getName()
	{
		return this.dataWatcher.getWatchableObjectString(15);
	}

	public void setName(String name)
	{
		this.dataWatcher.updateObject(15, name);
	}

	public boolean getDropPickup()
	{
		return this.dataWatcher.getWatchableObjectByte(16) == 1;
	}

	public void setDropPickup(boolean pickup)
	{
		this.dataWatcher.updateObject(16, (byte) (pickup ? 1 : 0));
	}

	@Override
	public int getSizeInventory()
	{
		return this.inventory.length;
	}

	@Override
	public ItemStack getStackInSlot(int slotID)
	{
		return this.inventory[slotID];
	}

	@Override
	public ItemStack decrStackSize(int slotID, int amount)
	{
		if (this.getStackInSlot(slotID) != null)
		{
			if (this.getStackInSlot(slotID).stackSize <= amount)
			{
				ItemStack tempStack = this.getStackInSlot(slotID);
				this.setInventorySlotContents(slotID, null);
				return tempStack;
			}
			else
			{
				ItemStack tempStack = this.getStackInSlot(slotID).splitStack(amount);
				if (this.getStackInSlot(slotID).stackSize == 0)
					this.setInventorySlotContents(slotID, null);

				return tempStack;
			}
		}
		else
			return null;
	}

	@Override
	public ItemStack getStackInSlotOnClosing(int slotID)
	{
		if (this.getStackInSlot(slotID) != null)
		{
			ItemStack tempStack = this.getStackInSlot(slotID);
			this.setInventorySlotContents(slotID, null);
			return tempStack;
		}
		else
			return null;
	}

	@Override
	public void setInventorySlotContents(int slotID, ItemStack itemstack)
	{
		this.inventory[slotID] = itemstack;
		if (itemstack != null && itemstack.stackSize > this.getInventoryStackLimit())
			itemstack.stackSize = this.getInventoryStackLimit();

	}

	@Override
	public String getInventoryName()
	{
		return "Robit";
	}

	@Override
	public boolean hasCustomInventoryName()
	{
		return true;
	}

	@Override
	public int getInventoryStackLimit()
	{
		return 64;
	}

	@Override
	public void markDirty()
	{
	}

	@Override
	public boolean isUseableByPlayer(EntityPlayer entityplayer)
	{
		return true;
	}

	@Override
	public void openInventory()
	{
	}

	@Override
	public void closeInventory()
	{
	}

	@Override
	public boolean isItemValidForSlot(int i, ItemStack itemstack)
	{
		return true;
	}

	@Override
	public void setInventory(NBTTagList nbtTags, Object... data)
	{
		if (nbtTags != null && nbtTags.tagCount() != 0)
		{
			this.inventory = new ItemStack[this.getSizeInventory()];

			for (int slots = 0; slots < nbtTags.tagCount(); ++slots)
			{
				NBTTagCompound tagCompound = nbtTags.getCompoundTagAt(slots);
				byte slotID = tagCompound.getByte("Slot");
				if (slotID >= 0 && slotID < this.inventory.length)
					this.inventory[slotID] = ItemStack.loadItemStackFromNBT(tagCompound);
			}

		}
	}

	@Override
	public NBTTagList getInventory(Object... data)
	{
		NBTTagList tagList = new NBTTagList();

		for (int slots = 0; slots < this.inventory.length; ++slots)
		{
			if (this.inventory[slots] != null)
			{
				NBTTagCompound tagCompound = new NBTTagCompound();
				tagCompound.setByte("Slot", (byte) slots);
				this.inventory[slots].writeToNBT(tagCompound);
				tagList.appendTag(tagCompound);
			}
		}

		return tagList;
	}

	@Override
	public String getCommandSenderName()
	{
		return this.getName().isEmpty() ? "Robit" : this.getName();
	}

	@Override
	public float getShadowSize()
	{
		return 0.25F;
	}

	@Override
	public boolean canBreath()
	{
		return true;
	}
}
