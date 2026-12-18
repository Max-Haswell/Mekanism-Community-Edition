package mekanism.common.block;

import buildcraft.api.tools.IToolWrench;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import mekanism.api.Coord4D;
import mekanism.api.MekanismConfig;
import mekanism.api.energy.IEnergizedItem;
import mekanism.api.energy.IStrictEnergyStorage;
import mekanism.client.render.MekanismRenderer;
import mekanism.common.*;
import mekanism.common.base.*;
import mekanism.common.item.ItemBlockMachine;
import mekanism.common.network.PacketLogisticalSorterGui;
import mekanism.common.recipe.ShapedMekanismRecipe;
import mekanism.common.security.ISecurityItem;
import mekanism.common.security.ISecurityTile;
import mekanism.common.tile.*;
import mekanism.common.util.LangUtils;
import mekanism.common.util.MekanismUtils;
import mekanism.common.util.PipeUtils;
import mekanism.common.util.SecurityUtils;
import net.minecraft.block.Block;
import net.minecraft.block.BlockContainer;
import net.minecraft.block.material.Material;
import net.minecraft.client.renderer.texture.IIconRegister;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.inventory.IInventory;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.IIcon;
import net.minecraft.util.MathHelper;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraftforge.common.util.ForgeDirection;
import net.minecraftforge.fluids.Fluid;
import net.minecraftforge.fluids.FluidContainerRegistry;
import net.minecraftforge.fluids.FluidRegistry;
import net.minecraftforge.fluids.FluidStack;

import java.util.*;

public class BlockMachine extends BlockContainer implements ISpecialBounds, IBlockCTM, MekanismRenderer.ICustomBlockIcon
{
	public IIcon[][] icons = new IIcon[16][16];
	public IIcon[][][] factoryIcons = new IIcon[4][16][16];
	public CTMData[][] ctms = new CTMData[16][4];
	public IIcon BASE_ICON;
	public BlockMachine.MachineBlock blockType;

	public BlockMachine(BlockMachine.MachineBlock type)
	{
		super(Material.iron);
		this.setHardness(3.5F);
		this.setResistance(16.0F);
		this.setCreativeTab(Mekanism.tabMekanism);
		this.blockType = type;
	}

	@Override
	@SideOnly(Side.CLIENT)
	public void registerBlockIcons(IIconRegister register)
	{
		this.BASE_ICON = register.registerIcon("mekanism:SteelCasing");
		MekanismRenderer.DefIcon def = MekanismRenderer.DefIcon.getAll(this.BASE_ICON).setOverrides(false);
		switch (this.blockType)
		{
			case MACHINE_BLOCK_1:
				this.ctms[11][0] = new CTMData("ctm/Teleporter", this, Collections.singletonList(11)).addOtherBlockConnectivities(MekanismBlocks.BasicBlock, Collections.singletonList(7)).registerIcons(register);
				MekanismRenderer.loadDynamicTextures(register, "enrichment_chamber/" + BlockMachine.MachineType.ENRICHMENT_CHAMBER.name, this.icons[0], def);
				MekanismRenderer.loadDynamicTextures(register, "osmium_compressor/" + BlockMachine.MachineType.OSMIUM_COMPRESSOR.name, this.icons[1], def);
				MekanismRenderer.loadDynamicTextures(register, "combiner/" + BlockMachine.MachineType.COMBINER.name, this.icons[2], def);
				MekanismRenderer.loadDynamicTextures(register, "crusher/" + BlockMachine.MachineType.CRUSHER.name, this.icons[3], def);

				for (IFactory.RecipeType type : IFactory.RecipeType.values())
				{
					MekanismRenderer.loadDynamicTextures(register, "factory/basic/" + type.getUnlocalizedName().toLowerCase() + "/" + Tier.BaseTier.BASIC.getName() + type.getUnlocalizedName() + BlockMachine.MachineType.BASIC_FACTORY.name, this.factoryIcons[0][type.ordinal()], MekanismRenderer.DefIcon.getActivePair(register.registerIcon("mekanism:factory/basic/BasicFactoryFront"), 2).setOverrides(false), MekanismRenderer.DefIcon.getActivePair(register.registerIcon("mekanism:factory/basic/BasicFactoryTop"), 1).setOverrides(false), MekanismRenderer.DefIcon.getActivePair(register.registerIcon("mekanism:factory/basic/BasicFactoryBottom"), 0).setOverrides(false), MekanismRenderer.DefIcon.getActivePair(register.registerIcon("mekanism:factory/basic/BasicFactorySide"), 3, 4, 5).setOverrides(false));
					MekanismRenderer.loadDynamicTextures(register, "factory/advanced/" + type.getUnlocalizedName().toLowerCase() + "/" + Tier.BaseTier.ADVANCED.getName() + type.getUnlocalizedName() + BlockMachine.MachineType.ADVANCED_FACTORY.name, this.factoryIcons[1][type.ordinal()], MekanismRenderer.DefIcon.getActivePair(register.registerIcon("mekanism:factory/advanced/AdvancedFactoryFront"), 2).setOverrides(false), MekanismRenderer.DefIcon.getActivePair(register.registerIcon("mekanism:factory/advanced/AdvancedFactoryTop"), 1).setOverrides(false), MekanismRenderer.DefIcon.getActivePair(register.registerIcon("mekanism:factory/advanced/AdvancedFactoryBottom"), 0).setOverrides(false), MekanismRenderer.DefIcon.getActivePair(register.registerIcon("mekanism:factory/advanced/AdvancedFactorySide"), 3, 4, 5).setOverrides(false));
					MekanismRenderer.loadDynamicTextures(register, "factory/elite/" + type.getUnlocalizedName().toLowerCase() + "/" + Tier.BaseTier.ELITE.getName() + type.getUnlocalizedName() + BlockMachine.MachineType.ELITE_FACTORY.name, this.factoryIcons[2][type.ordinal()], MekanismRenderer.DefIcon.getActivePair(register.registerIcon("mekanism:factory/elite/EliteFactoryFront"), 2).setOverrides(false), MekanismRenderer.DefIcon.getActivePair(register.registerIcon("mekanism:factory/elite/EliteFactoryTop"), 1).setOverrides(false), MekanismRenderer.DefIcon.getActivePair(register.registerIcon("mekanism:factory/elite/EliteFactoryBottom"), 0).setOverrides(false), MekanismRenderer.DefIcon.getActivePair(register.registerIcon("mekanism:factory/elite/EliteFactorySide"), 3, 4, 5).setOverrides(false));
				}

				MekanismRenderer.loadDynamicTextures(register, "purification_chamber/" + BlockMachine.MachineType.PURIFICATION_CHAMBER.name, this.icons[9], def);
				MekanismRenderer.loadDynamicTextures(register, "energized_smelter/" + BlockMachine.MachineType.ENERGIZED_SMELTER.name, this.icons[10], def);
				this.icons[11][0] = this.ctms[11][0].mainTextureData.icon;
				break;
			case MACHINE_BLOCK_2:
				MekanismRenderer.loadDynamicTextures(register, "chemical_injection_chamber/" + BlockMachine.MachineType.CHEMICAL_INJECTION_CHAMBER.name, this.icons[3], def);
				MekanismRenderer.loadDynamicTextures(register, "precision_sawmill/" + BlockMachine.MachineType.PRECISION_SAWMILL.name, this.icons[5], def);
				break;
			case MACHINE_BLOCK_3:
				this.icons[0][0] = this.BASE_ICON;
				this.icons[2][0] = this.BASE_ICON;
				MekanismRenderer.loadDynamicTextures(register, "oredictionificator/" + BlockMachine.MachineType.OREDICTIONIFICATOR.name, this.icons[3]);
				this.icons[4][0] = this.BASE_ICON;
				MekanismRenderer.loadDynamicTextures(register, "formulaic_assemblicator/" + BlockMachine.MachineType.FORMULAIC_ASSEMBLICATOR.name, this.icons[5]);
				MekanismRenderer.loadDynamicTextures(register, "fuelwood_heater/" + BlockMachine.MachineType.FUELWOOD_HEATER.name, this.icons[6]);
		}

	}

	@Override
	public IIcon getIcon(ItemStack stack, int side)
	{
		BlockMachine.MachineType type = BlockMachine.MachineType.get(stack);
		ItemBlockMachine item = (ItemBlockMachine) stack.getItem();
		return type == BlockMachine.MachineType.BASIC_FACTORY ? this.factoryIcons[0][item.getRecipeType(stack)][side] : type == BlockMachine.MachineType.ADVANCED_FACTORY ? this.factoryIcons[1][item.getRecipeType(stack)][side] : type == BlockMachine.MachineType.ELITE_FACTORY ? this.factoryIcons[2][item.getRecipeType(stack)][side] : this.getIcon(side, stack.getItemDamage());
	}

	@Override
	public void onBlockPlacedBy(World world, int x, int y, int z, EntityLivingBase entityliving, ItemStack itemstack)
	{
		TileEntityBasicBlock tileEntity = (TileEntityBasicBlock) world.getTileEntity(x, y, z);
		int side = MathHelper.floor_double(entityliving.rotationYaw * 4.0F / 360.0F + 0.5D) & 3;
		int height = Math.round(entityliving.rotationPitch);
		int change = 3;
		if (tileEntity != null)
		{
			if (tileEntity.canSetFacing(0) && tileEntity.canSetFacing(1))
				if (height >= 65)
					change = 1;
				else if (height <= -65)
					change = 0;

			if (change != 0 && change != 1)
				switch (side)
				{
					case 0:
						change = 2;
						break;
					case 1:
						change = 5;
						break;
					case 2:
						change = 3;
						break;
					case 3:
						change = 4;
				}

			if (tileEntity instanceof TileEntityLogisticalSorter)
			{
				TileEntityLogisticalSorter transporter = (TileEntityLogisticalSorter) tileEntity;
				if (!transporter.hasInventory())
					for (ForgeDirection dir : ForgeDirection.VALID_DIRECTIONS)
					{
						TileEntity tile = Coord4D.get(transporter).getFromSide(dir).getTileEntity(world);
						if (tile instanceof IInventory)
						{
							change = dir.getOpposite().ordinal();
							break;
						}
					}
			}

			// TODO gamerforEA code start
			if (entityliving instanceof EntityPlayer)
				tileEntity.fake.setProfile(((EntityPlayer) entityliving).getGameProfile());
			// TODO gamerforEA code end

			tileEntity.setFacing((short) change);
			tileEntity.redstone = world.isBlockIndirectlyGettingPowered(x, y, z);
			if (tileEntity instanceof IBoundingBlock)
				((IBoundingBlock) tileEntity).onPlace();

		}
	}

	@Override
	public void breakBlock(World world, int x, int y, int z, Block block, int meta)
	{
		TileEntityBasicBlock tileEntity = (TileEntityBasicBlock) world.getTileEntity(x, y, z);
		if (tileEntity instanceof IBoundingBlock)
			((IBoundingBlock) tileEntity).onBreak();

		super.breakBlock(world, x, y, z, block, meta);
	}

	@Override
	@SideOnly(Side.CLIENT)
	public void randomDisplayTick(World world, int x, int y, int z, Random random)
	{
		TileEntityBasicBlock tileEntity = (TileEntityBasicBlock) world.getTileEntity(x, y, z);
		if (MekanismUtils.isActive(world, x, y, z) && ((IActiveState) tileEntity).renderUpdate() && MekanismConfig.client.machineEffects)
		{
			float xRandom = x + 0.5F;
			float yRandom = y + 0.0F + random.nextFloat() * 6.0F / 16.0F;
			float zRandom = z + 0.5F;
			float iRandom = 0.52F;
			float jRandom = random.nextFloat() * 0.6F - 0.3F;
			int side = tileEntity.facing;
			if (tileEntity instanceof TileEntityMetallurgicInfuser)
				side = ForgeDirection.getOrientation(side).getOpposite().ordinal();

			if (side == 4)
			{
				world.spawnParticle("smoke", xRandom - iRandom, yRandom, zRandom + jRandom, 0.0D, 0.0D, 0.0D);
				world.spawnParticle("reddust", xRandom - iRandom, yRandom, zRandom + jRandom, 0.0D, 0.0D, 0.0D);
			}
			else if (side == 5)
			{
				world.spawnParticle("smoke", xRandom + iRandom, yRandom, zRandom + jRandom, 0.0D, 0.0D, 0.0D);
				world.spawnParticle("reddust", xRandom + iRandom, yRandom, zRandom + jRandom, 0.0D, 0.0D, 0.0D);
			}
			else if (side == 2)
			{
				world.spawnParticle("smoke", xRandom + jRandom, yRandom, zRandom - iRandom, 0.0D, 0.0D, 0.0D);
				world.spawnParticle("reddust", xRandom + jRandom, yRandom, zRandom - iRandom, 0.0D, 0.0D, 0.0D);
			}
			else if (side == 3)
			{
				world.spawnParticle("smoke", xRandom + jRandom, yRandom, zRandom + iRandom, 0.0D, 0.0D, 0.0D);
				world.spawnParticle("reddust", xRandom + jRandom, yRandom, zRandom + iRandom, 0.0D, 0.0D, 0.0D);
			}
		}

	}

	@Override
	public int getLightValue(IBlockAccess world, int x, int y, int z)
	{
		if (MekanismConfig.client.enableAmbientLighting)
		{
			TileEntity tileEntity = world.getTileEntity(x, y, z);
			if (tileEntity instanceof IActiveState && ((IActiveState) tileEntity).getActive() && ((IActiveState) tileEntity).lightUpdate())
				return MekanismConfig.client.ambientLightingLevel;
		}

		return 0;
	}

	@Override
	@SideOnly(Side.CLIENT)
	public IIcon getIcon(int side, int meta)
	{
		switch (this.blockType)
		{
			case MACHINE_BLOCK_1:
				switch (meta)
				{
					case 0:
					case 1:
					case 2:
					case 3:
					case 9:
					case 10:
						return this.icons[meta][side];
					case 4:
					case 5:
					case 6:
					case 7:
					case 8:
					default:
						return this.icons[meta][0] != null ? this.icons[meta][0] : this.BASE_ICON;
				}
			case MACHINE_BLOCK_2:
				switch (meta)
				{
					case 3:
					case 5:
						return this.icons[meta][side];
					default:
						return this.icons[meta][0] != null ? this.icons[meta][0] : this.BASE_ICON;
				}
			case MACHINE_BLOCK_3:
				switch (meta)
				{
					case 3:
					case 5:
					case 6:
						return this.icons[meta][side];
					case 4:
					default:
						return this.icons[meta][0] != null ? this.icons[meta][0] : this.BASE_ICON;
				}
			default:
				return this.BASE_ICON;
		}
	}

	@Override
	@SideOnly(Side.CLIENT)
	public IIcon getIcon(IBlockAccess world, int x, int y, int z, int side)
	{
		int meta = world.getBlockMetadata(x, y, z);
		TileEntityBasicBlock tileEntity = (TileEntityBasicBlock) world.getTileEntity(x, y, z);
		switch (this.blockType)
		{
			case MACHINE_BLOCK_1:
				switch (meta)
				{
					case 0:
					case 1:
					case 2:
					case 3:
					case 9:
					case 10:
						boolean active = MekanismUtils.isActive(world, x, y, z);
						return this.icons[meta][MekanismUtils.getBaseOrientation(side, tileEntity.facing) + (active ? 6 : 0)];
					case 4:
					case 8:
					default:
						return this.icons[meta][0];
					case 5:
					case 6:
					case 7:
						TileEntityFactory factory = (TileEntityFactory) tileEntity;
						boolean active1 = MekanismUtils.isActive(world, x, y, z);
						return this.factoryIcons[factory.tier.ordinal()][factory.recipeType.ordinal()][MekanismUtils.getBaseOrientation(side, tileEntity.facing) + (active1 ? 6 : 0)];
				}
			case MACHINE_BLOCK_2:
				switch (meta)
				{
					case 3:
					case 5:
						boolean active = MekanismUtils.isActive(world, x, y, z);
						return this.icons[meta][MekanismUtils.getBaseOrientation(side, tileEntity.facing) + (active ? 6 : 0)];
					default:
						return this.icons[meta][0];
				}
			case MACHINE_BLOCK_3:
				switch (meta)
				{
					case 3:
					case 5:
					case 6:
						boolean active = MekanismUtils.isActive(world, x, y, z);
						return this.icons[meta][MekanismUtils.getBaseOrientation(side, tileEntity.facing) + (active ? 6 : 0)];
					case 4:
					default:
						return this.icons[meta][0];
				}
			default:
				return null;
		}
	}

	@Override
	public int damageDropped(int i)
	{
		return i;
	}

	@Override
	@SideOnly(Side.CLIENT)
	public void getSubBlocks(Item item, CreativeTabs creativetabs, List list)
	{
		label20:
		for (BlockMachine.MachineType type : BlockMachine.MachineType.getValidMachines())
		{
			if (type.typeBlock == this.blockType && type.isEnabled())
				switch (type)
				{
					case BASIC_FACTORY:
					case ADVANCED_FACTORY:
					case ELITE_FACTORY:
						IFactory.RecipeType[] var13 = IFactory.RecipeType.values();
						int var15 = var13.length;
						int var17 = 0;

						while (true)
						{
							if (var17 >= var15)
								continue label20;

							IFactory.RecipeType recipe = var13[var17];
							ItemStack stack = new ItemStack(item, 1, type.meta);
							((IFactory) stack.getItem()).setRecipeType(recipe.ordinal(), stack);
							list.add(stack);
							++var17;
						}
					case FLUID_TANK:
						ItemBlockMachine itemMachine = (ItemBlockMachine) item;

						for (Tier.FluidTankTier tier : Tier.FluidTankTier.values())
						{
							ItemStack stack = new ItemStack(item, 1, type.meta);
							itemMachine.setBaseTier(stack, tier.getBaseTier());
							list.add(stack);
						}

						if (MekanismConfig.general.prefilledFluidTanks)
							for (Fluid f : FluidRegistry.getRegisteredFluids().values())
							{
								try
								{
									ItemStack filled = new ItemStack(item, 1, type.meta);
									itemMachine.setBaseTier(filled, Tier.BaseTier.ULTIMATE);
									itemMachine.setFluidStack(new FluidStack(f, itemMachine.getCapacity(filled)), filled);
									list.add(filled);
								}
								catch (Exception ignored)
								{
								}
							}
						break;
					default:
						list.add(new ItemStack(item, 1, type.meta));
				}
		}

	}

	@Override
	public boolean onBlockActivated(World world, int x, int y, int z, EntityPlayer entityplayer, int side, float posX, float posY, float posZ)
	{
		if (world.isRemote)
			return true;
		else
		{
			TileEntityBasicBlock tileEntity = (TileEntityBasicBlock) world.getTileEntity(x, y, z);
			int metadata = world.getBlockMetadata(x, y, z);
			if (entityplayer.getCurrentEquippedItem() != null)
			{
				Item tool = entityplayer.getCurrentEquippedItem().getItem();
				if (MekanismUtils.hasUsableWrench(entityplayer, x, y, z))
				{
					if (SecurityUtils.canAccess(entityplayer, tileEntity))
					{
						if (entityplayer.isSneaking())
						{
							this.dismantleBlock(world, x, y, z, false);
							return true;
						}

						if (MekanismUtils.isBCWrench(tool))
							((IToolWrench) tool).wrenchUsed(entityplayer, x, y, z);

						int change = ForgeDirection.ROTATION_MATRIX[ForgeDirection.UP.ordinal()][tileEntity.facing];
						if (tileEntity instanceof TileEntityLogisticalSorter && !((TileEntityLogisticalSorter) tileEntity).hasInventory())
							for (ForgeDirection dir : ForgeDirection.VALID_DIRECTIONS)
							{
								TileEntity tile = Coord4D.get(tileEntity).getFromSide(dir).getTileEntity(world);
								if (tile instanceof IInventory)
								{
									change = dir.getOpposite().ordinal();
									break;
								}
							}

						tileEntity.setFacing((short) change);
						world.notifyBlocksOfNeighborChange(x, y, z, this);
					}
					else
						SecurityUtils.displayNoAccess(entityplayer);

					return true;
				}
			}

			if (tileEntity != null)
			{
				BlockMachine.MachineType type = BlockMachine.MachineType.get(this.blockType, metadata);
				switch (type)
				{
					case FLUID_TANK:
						if (!entityplayer.isSneaking())
						{
							if (SecurityUtils.canAccess(entityplayer, tileEntity))
							{
								if (entityplayer.getCurrentEquippedItem() != null && FluidContainerRegistry.isContainer(entityplayer.getCurrentEquippedItem()))
								{
									if (this.manageInventory(entityplayer, (TileEntityFluidTank) tileEntity))
									{
										entityplayer.inventory.markDirty();
										return true;
									}
								}
								else
									entityplayer.openGui(Mekanism.instance, type.guiId, world, x, y, z);
							}
							else
								SecurityUtils.displayNoAccess(entityplayer);

							return true;
						}
						break;
					case PERSONAL_CHEST:
						if (!entityplayer.isSneaking() && !world.isSideSolid(x, y + 1, z, ForgeDirection.DOWN))
						{
							TileEntityPersonalChest chest = (TileEntityPersonalChest) tileEntity;
							if (SecurityUtils.canAccess(entityplayer, tileEntity))
								MekanismUtils.openPersonalChestGui((EntityPlayerMP) entityplayer, chest, null, true);
							else
								SecurityUtils.displayNoAccess(entityplayer);

							return true;
						}
						break;
					case LOGISTICAL_SORTER:
						if (!entityplayer.isSneaking())
						{
							if (SecurityUtils.canAccess(entityplayer, tileEntity))
								PacketLogisticalSorterGui.LogisticalSorterGuiMessage.openServerGui(PacketLogisticalSorterGui.SorterGuiPacket.SERVER, 0, world, (EntityPlayerMP) entityplayer, Coord4D.get(tileEntity), -1);
							else
								SecurityUtils.displayNoAccess(entityplayer);

							return true;
						}
						break;
					case TELEPORTER:
					case QUANTUM_ENTANGLOPORTER:
						if (!entityplayer.isSneaking())
						{
							String owner = ((ISecurityTile) tileEntity).getSecurity().getOwner();
							if (!MekanismUtils.isOp(entityplayer) && owner != null && !entityplayer.getCommandSenderName().equals(owner))
								SecurityUtils.displayNoAccess(entityplayer);
							else
								entityplayer.openGui(Mekanism.instance, type.guiId, world, x, y, z);

							return true;
						}
						break;
					default:
						if (!entityplayer.isSneaking() && type.guiId != -1)
						{
							if (SecurityUtils.canAccess(entityplayer, tileEntity))
								entityplayer.openGui(Mekanism.instance, type.guiId, world, x, y, z);
							else
								SecurityUtils.displayNoAccess(entityplayer);

							return true;
						}
				}
			}

			return false;
		}
	}

	@Override
	public TileEntity createTileEntity(World world, int metadata)
	{
		return BlockMachine.MachineType.get(this.blockType, metadata) == null ? null : BlockMachine.MachineType.get(this.blockType, metadata).create();
	}

	@Override
	public TileEntity createNewTileEntity(World world, int metadata)
	{
		return null;
	}

	@Override
	public boolean renderAsNormalBlock()
	{
		return false;
	}

	@Override
	public boolean isOpaqueCube()
	{
		return false;
	}

	@Override
	public Item getItemDropped(int i, Random random, int j)
	{
		return null;
	}

	@Override
	public int getRenderType()
	{
		CommonProxy var10000 = Mekanism.proxy;
		return CommonProxy.CTM_RENDER_ID;
	}

	@Override
	public float getPlayerRelativeBlockHardness(EntityPlayer player, World world, int x, int y, int z)
	{
		TileEntity tile = world.getTileEntity(x, y, z);
		return SecurityUtils.canAccess(player, tile) ? super.getPlayerRelativeBlockHardness(player, world, x, y, z) : 0.0F;
	}

	@Override
	public float getExplosionResistance(Entity entity, World world, int x, int y, int z, double explosionX, double explosionY, double explosionZ)
	{
		return BlockMachine.MachineType.get(this.blockType, world.getBlockMetadata(x, y, z)) != BlockMachine.MachineType.PERSONAL_CHEST ? this.blockResistance : -1.0F;
	}

	@Override
	public boolean removedByPlayer(World world, EntityPlayer player, int x, int y, int z, boolean willHarvest)
	{
		if (!player.capabilities.isCreativeMode && !world.isRemote && willHarvest)
		{
			TileEntityBasicBlock tileEntity = (TileEntityBasicBlock) world.getTileEntity(x, y, z);
			float motion = 0.7F;
			double motionX = world.rand.nextFloat() * motion + (1.0F - motion) * 0.5D;
			double motionY = world.rand.nextFloat() * motion + (1.0F - motion) * 0.5D;
			double motionZ = world.rand.nextFloat() * motion + (1.0F - motion) * 0.5D;
			EntityItem entityItem = new EntityItem(world, x + motionX, y + motionY, z + motionZ, this.getPickBlock(null, world, x, y, z, player));
			world.spawnEntityInWorld(entityItem);
		}

		return world.setBlockToAir(x, y, z);
	}

	@Override
	public boolean hasComparatorInputOverride()
	{
		return true;
	}

	@Override
	public int getComparatorInputOverride(World world, int x, int y, int z, int par5)
	{
		TileEntity tileEntity = world.getTileEntity(x, y, z);
		if (tileEntity instanceof TileEntityFluidTank)
			return ((TileEntityFluidTank) tileEntity).getRedstoneLevel();
		else if (tileEntity instanceof TileEntityLaserAmplifier)
		{
			TileEntityLaserAmplifier amplifier = (TileEntityLaserAmplifier) tileEntity;
			return amplifier.outputMode == TileEntityLaserAmplifier.RedstoneOutput.ENERGY_CONTENTS ? amplifier.getRedstoneLevel() : this.isProvidingWeakPower(world, x, y, z, par5);
		}
		else
			return 0;
	}

	private boolean manageInventory(EntityPlayer player, TileEntityFluidTank tileEntity)
	{
		ItemStack itemStack = player.getCurrentEquippedItem();
		if (itemStack != null)
			if (FluidContainerRegistry.isEmptyContainer(itemStack))
			{
				if (tileEntity.fluidTank.getFluid() != null && tileEntity.fluidTank.getFluid().amount >= 1000)
				{
					ItemStack filled = FluidContainerRegistry.fillFluidContainer(tileEntity.fluidTank.getFluid(), itemStack);
					if (filled != null)
					{
						if (player.capabilities.isCreativeMode)
						{
							tileEntity.fluidTank.drain(FluidContainerRegistry.getFluidForFilledItem(filled).amount, true);
							return true;
						}

						if (itemStack.stackSize > 1)
						{
							if (player.inventory.addItemStackToInventory(filled))
							{
								--itemStack.stackSize;
								tileEntity.fluidTank.drain(FluidContainerRegistry.getFluidForFilledItem(filled).amount, true);
							}
						}
						else if (itemStack.stackSize == 1)
						{
							player.setCurrentItemOrArmor(0, filled);
							tileEntity.fluidTank.drain(FluidContainerRegistry.getFluidForFilledItem(filled).amount, true);
							return true;
						}
					}
				}
			}
			else if (FluidContainerRegistry.isFilledContainer(itemStack))
			{
				FluidStack itemFluid = FluidContainerRegistry.getFluidForFilledItem(itemStack);
				int needed = tileEntity.getCurrentNeeded();
				if (tileEntity.fluidTank.getFluid() == null && itemFluid.amount <= tileEntity.fluidTank.getCapacity() || itemFluid.amount <= needed)
				{
					if (tileEntity.fluidTank.getFluid() != null && !tileEntity.fluidTank.getFluid().isFluidEqual(itemFluid))
						return false;

					boolean filled = false;
					if (player.capabilities.isCreativeMode)
						filled = true;
					else
					{
						ItemStack containerItem = itemStack.getItem().getContainerItem(itemStack);
						if (containerItem != null)
						{
							if (itemStack.stackSize == 1)
							{
								player.setCurrentItemOrArmor(0, containerItem);
								filled = true;
							}
							else if (player.inventory.addItemStackToInventory(containerItem))
							{
								--itemStack.stackSize;
								filled = true;
							}
						}
						else
						{
							--itemStack.stackSize;
							if (itemStack.stackSize == 0)
								player.setCurrentItemOrArmor(0, null);

							filled = true;
						}
					}

					if (filled)
					{
						int toFill = Math.min(tileEntity.fluidTank.getCapacity() - tileEntity.fluidTank.getFluidAmount(), itemFluid.amount);
						tileEntity.fluidTank.fill(itemFluid, true);
						if (itemFluid.amount - toFill > 0)
							tileEntity.pushUp(PipeUtils.copy(itemFluid, itemFluid.amount - toFill), true);

						return true;
					}
				}
			}

		return false;
	}

	@Override
	public void onNeighborBlockChange(World world, int x, int y, int z, Block block)
	{
		if (!world.isRemote)
		{
			TileEntity tileEntity = world.getTileEntity(x, y, z);
			if (tileEntity instanceof TileEntityBasicBlock)
				((TileEntityBasicBlock) tileEntity).onNeighborChange(block);

			if (tileEntity instanceof TileEntityLogisticalSorter)
			{
				TileEntityLogisticalSorter sorter = (TileEntityLogisticalSorter) tileEntity;
				if (!sorter.hasInventory())
					for (ForgeDirection dir : ForgeDirection.VALID_DIRECTIONS)
					{
						TileEntity tile = Coord4D.get(tileEntity).getFromSide(dir).getTileEntity(world);
						if (tile instanceof IInventory)
						{
							sorter.setFacing((short) dir.getOpposite().ordinal());
							return;
						}
					}
			}
		}

	}

	@Override
	public ItemStack getPickBlock(MovingObjectPosition target, World world, int x, int y, int z, EntityPlayer player)
	{
		TileEntityBasicBlock tileEntity = (TileEntityBasicBlock) world.getTileEntity(x, y, z);
		ItemStack itemStack = new ItemStack(this, 1, world.getBlockMetadata(x, y, z));
		if (itemStack.stackTagCompound == null)
			itemStack.setTagCompound(new NBTTagCompound());

		if (tileEntity instanceof TileEntityFluidTank)
		{
			ITierItem tierItem = (ITierItem) itemStack.getItem();
			tierItem.setBaseTier(itemStack, ((TileEntityFluidTank) tileEntity).tier.getBaseTier());
		}

		if (tileEntity instanceof ISecurityTile)
		{
			ISecurityItem securityItem = (ISecurityItem) itemStack.getItem();
			if (securityItem.hasSecurity(itemStack))
			{
				securityItem.setOwner(itemStack, ((ISecurityTile) tileEntity).getSecurity().getOwner());
				securityItem.setSecurity(itemStack, ((ISecurityTile) tileEntity).getSecurity().getMode());
			}
		}

		if (tileEntity instanceof IUpgradeTile)
			((IUpgradeTile) tileEntity).getComponent().write(itemStack.stackTagCompound);

		if (tileEntity instanceof ISideConfiguration)
		{
			ISideConfiguration config = (ISideConfiguration) tileEntity;
			config.getConfig().write(itemStack.stackTagCompound);
		}

		if (tileEntity instanceof ISustainedData)
			((ISustainedData) tileEntity).writeSustainedData(itemStack);

		if (tileEntity instanceof IRedstoneControl)
		{
			IRedstoneControl control = (IRedstoneControl) tileEntity;
			itemStack.stackTagCompound.setInteger("controlType", control.getControlType().ordinal());
		}

		if (tileEntity instanceof IStrictEnergyStorage)
		{
			IEnergizedItem energizedItem = (IEnergizedItem) itemStack.getItem();
			energizedItem.setEnergy(itemStack, ((IStrictEnergyStorage) tileEntity).getEnergy());
		}

		if (tileEntity instanceof TileEntityContainerBlock && ((TileEntityContainerBlock) tileEntity).inventory.length > 0)
		{
			ISustainedInventory inventory = (ISustainedInventory) itemStack.getItem();
			inventory.setInventory(((ISustainedInventory) tileEntity).getInventory(), itemStack);
		}

		if (((ISustainedTank) itemStack.getItem()).hasTank(itemStack) && tileEntity instanceof ISustainedTank && ((ISustainedTank) tileEntity).getFluidStack() != null)
			((ISustainedTank) itemStack.getItem()).setFluidStack(((ISustainedTank) tileEntity).getFluidStack(), itemStack);

		if (tileEntity instanceof TileEntityFactory)
		{
			IFactory factoryItem = (IFactory) itemStack.getItem();
			factoryItem.setRecipeType(((TileEntityFactory) tileEntity).recipeType.ordinal(), itemStack);
		}

		return itemStack;
	}

	@Override
	public void onBlockAdded(World world, int x, int y, int z)
	{
		TileEntity tileEntity = world.getTileEntity(x, y, z);
		if (!world.isRemote && tileEntity instanceof TileEntityBasicBlock)
			((TileEntityBasicBlock) tileEntity).onAdded();

	}

	@Override
	public boolean canConnectRedstone(IBlockAccess world, int x, int y, int z, int side)
	{
		BlockMachine.MachineType type = BlockMachine.MachineType.get(this.blockType, world.getBlockMetadata(x, y, z));
		return type == MachineType.LASER_AMPLIFIER;
	}

	public ItemStack dismantleBlock(World world, int x, int y, int z, boolean returnBlock)
	{
		ItemStack itemStack = this.getPickBlock(null, world, x, y, z, null);
		world.setBlockToAir(x, y, z);
		if (!returnBlock)
		{
			float motion = 0.7F;
			double motionX = world.rand.nextFloat() * motion + (1.0F - motion) * 0.5D;
			double motionY = world.rand.nextFloat() * motion + (1.0F - motion) * 0.5D;
			double motionZ = world.rand.nextFloat() * motion + (1.0F - motion) * 0.5D;
			EntityItem entityItem = new EntityItem(world, x + motionX, y + motionY, z + motionZ, itemStack);
			world.spawnEntityInWorld(entityItem);
		}

		return itemStack;
	}

	@Override
	public void setBlockBoundsBasedOnState(IBlockAccess world, int x, int y, int z)
	{
		BlockMachine.MachineType type = BlockMachine.MachineType.get(this.blockType, world.getBlockMetadata(x, y, z));
		if (type != null)
			switch (type)
			{
				case FLUID_TANK:
					this.setBlockBounds(0.125F, 0.0F, 0.125F, 0.875F, 1.0F, 0.875F);
					break;
				case CHARGEPAD:
					this.setBlockBounds(0.0F, 0.0F, 0.0F, 1.0F, 0.06F, 1.0F);
					break;
				default:
					this.setBlockBounds(0.0F, 0.0F, 0.0F, 1.0F, 1.0F, 1.0F);
			}
	}

	@Override
	public AxisAlignedBB getCollisionBoundingBoxFromPool(World world, int x, int y, int z)
	{
		this.setBlockBoundsBasedOnState(world, x, y, z);
		return world.getTileEntity(x, y, z) instanceof TileEntityChargepad ? null : super.getCollisionBoundingBoxFromPool(world, x, y, z);
	}

	@Override
	public boolean isSideSolid(IBlockAccess world, int x, int y, int z, ForgeDirection side)
	{
		BlockMachine.MachineType type = BlockMachine.MachineType.get(this.blockType, world.getBlockMetadata(x, y, z));
		switch (type)
		{
			case FLUID_TANK:
				return side == ForgeDirection.UP || side == ForgeDirection.DOWN;
			case PERSONAL_CHEST:
			case CHARGEPAD:
				return false;
			default:
				return true;
		}
	}

	@Override
	public void setRenderBounds(Block block, int metadata)
	{
	}

	@Override
	public boolean doDefaultBoundSetting(int metadata)
	{
		return false;
	}

	@Override
	public ForgeDirection[] getValidRotations(World world, int x, int y, int z)
	{
		TileEntity tile = world.getTileEntity(x, y, z);
		ForgeDirection[] valid = new ForgeDirection[6];
		if (tile instanceof TileEntityBasicBlock)
		{
			TileEntityBasicBlock basicTile = (TileEntityBasicBlock) tile;

			for (ForgeDirection dir : ForgeDirection.VALID_DIRECTIONS)
			{
				if (basicTile.canSetFacing(dir.ordinal()))
					valid[dir.ordinal()] = dir;
			}
		}

		return valid;
	}

	@Override
	public boolean rotateBlock(World world, int x, int y, int z, ForgeDirection axis)
	{
		TileEntity tile = world.getTileEntity(x, y, z);
		if (tile instanceof TileEntityBasicBlock)
		{
			TileEntityBasicBlock basicTile = (TileEntityBasicBlock) tile;
			if (basicTile.canSetFacing(axis.ordinal()))
			{
				basicTile.setFacing((short) axis.ordinal());
				return true;
			}
		}

		return false;
	}

	@Override
	public int isProvidingWeakPower(IBlockAccess world, int x, int y, int z, int side)
	{
		TileEntity tile = world.getTileEntity(x, y, z);
		return tile instanceof TileEntityLaserAmplifier ? ((TileEntityLaserAmplifier) tile).emittingRedstone ? 15 : 0 : 0;
	}

	@Override
	public CTMData getCTMData(IBlockAccess world, int x, int y, int z, int meta)
	{
		return this.ctms[meta][1] != null && MekanismUtils.isActive(world, x, y, z) ? this.ctms[meta][1] : this.ctms[meta][0];
	}

	@Override
	public boolean shouldRenderBlock(IBlockAccess world, int x, int y, int z, int meta)
	{
		return !BlockMachine.MachineType.get(this, meta).hasModel;
	}

	public enum MachineBlock
	{
		MACHINE_BLOCK_1,
		MACHINE_BLOCK_2,
		MACHINE_BLOCK_3;

		public Block getBlock()
		{
			switch (this)
			{
				case MACHINE_BLOCK_1:
					return MekanismBlocks.MachineBlock;
				case MACHINE_BLOCK_2:
					return MekanismBlocks.MachineBlock2;
				case MACHINE_BLOCK_3:
					return MekanismBlocks.MachineBlock3;
				default:
					return null;
			}
		}
	}

	public enum MachineType
	{
		ENRICHMENT_CHAMBER(BlockMachine.MachineBlock.MACHINE_BLOCK_1, 0, "EnrichmentChamber", 3, TileEntityEnrichmentChamber.class, true, false, true),
		OSMIUM_COMPRESSOR(BlockMachine.MachineBlock.MACHINE_BLOCK_1, 1, "OsmiumCompressor", 4, TileEntityOsmiumCompressor.class, true, false, true),
		COMBINER(BlockMachine.MachineBlock.MACHINE_BLOCK_1, 2, "Combiner", 5, TileEntityCombiner.class, true, false, true),
		CRUSHER(BlockMachine.MachineBlock.MACHINE_BLOCK_1, 3, "Crusher", 6, TileEntityCrusher.class, true, false, true),
		DIGITAL_MINER(BlockMachine.MachineBlock.MACHINE_BLOCK_1, 4, "DigitalMiner", 2, TileEntityDigitalMiner.class, true, true, true),
		BASIC_FACTORY(BlockMachine.MachineBlock.MACHINE_BLOCK_1, 5, "Factory", 11, TileEntityFactory.class, true, false, true),
		ADVANCED_FACTORY(BlockMachine.MachineBlock.MACHINE_BLOCK_1, 6, "Factory", 11, TileEntityAdvancedFactory.class, true, false, true),
		ELITE_FACTORY(BlockMachine.MachineBlock.MACHINE_BLOCK_1, 7, "Factory", 11, TileEntityEliteFactory.class, true, false, true),
		METALLURGIC_INFUSER(BlockMachine.MachineBlock.MACHINE_BLOCK_1, 8, "MetallurgicInfuser", 12, TileEntityMetallurgicInfuser.class, true, true, true),
		PURIFICATION_CHAMBER(BlockMachine.MachineBlock.MACHINE_BLOCK_1, 9, "PurificationChamber", 15, TileEntityPurificationChamber.class, true, false, true),
		ENERGIZED_SMELTER(BlockMachine.MachineBlock.MACHINE_BLOCK_1, 10, "EnergizedSmelter", 16, TileEntityEnergizedSmelter.class, true, false, true),
		TELEPORTER(BlockMachine.MachineBlock.MACHINE_BLOCK_1, 11, "Teleporter", 13, TileEntityTeleporter.class, true, false, false),
		ELECTRIC_PUMP(BlockMachine.MachineBlock.MACHINE_BLOCK_1, 12, "ElectricPump", 17, TileEntityElectricPump.class, true, true, false),
		PERSONAL_CHEST(BlockMachine.MachineBlock.MACHINE_BLOCK_1, 13, "PersonalChest", -1, TileEntityPersonalChest.class, false, true, false),
		CHARGEPAD(BlockMachine.MachineBlock.MACHINE_BLOCK_1, 14, "Chargepad", -1, TileEntityChargepad.class, true, true, false),
		LOGISTICAL_SORTER(BlockMachine.MachineBlock.MACHINE_BLOCK_1, 15, "LogisticalSorter", -1, TileEntityLogisticalSorter.class, false, true, false),
		ROTARY_CONDENSENTRATOR(BlockMachine.MachineBlock.MACHINE_BLOCK_2, 0, "RotaryCondensentrator", 7, TileEntityRotaryCondensentrator.class, true, true, false),
		CHEMICAL_OXIDIZER(BlockMachine.MachineBlock.MACHINE_BLOCK_2, 1, "ChemicalOxidizer", 29, TileEntityChemicalOxidizer.class, true, true, true),
		CHEMICAL_INFUSER(BlockMachine.MachineBlock.MACHINE_BLOCK_2, 2, "ChemicalInfuser", 30, TileEntityChemicalInfuser.class, true, true, false),
		CHEMICAL_INJECTION_CHAMBER(BlockMachine.MachineBlock.MACHINE_BLOCK_2, 3, "ChemicalInjectionChamber", 31, TileEntityChemicalInjectionChamber.class, true, false, true),
		ELECTROLYTIC_SEPARATOR(BlockMachine.MachineBlock.MACHINE_BLOCK_2, 4, "ElectrolyticSeparator", 32, TileEntityElectrolyticSeparator.class, true, true, false),
		PRECISION_SAWMILL(BlockMachine.MachineBlock.MACHINE_BLOCK_2, 5, "PrecisionSawmill", 34, TileEntityPrecisionSawmill.class, true, false, true),
		CHEMICAL_DISSOLUTION_CHAMBER(BlockMachine.MachineBlock.MACHINE_BLOCK_2, 6, "ChemicalDissolutionChamber", 35, TileEntityChemicalDissolutionChamber.class, true, true, true),
		CHEMICAL_WASHER(BlockMachine.MachineBlock.MACHINE_BLOCK_2, 7, "ChemicalWasher", 36, TileEntityChemicalWasher.class, true, true, false),
		CHEMICAL_CRYSTALLIZER(BlockMachine.MachineBlock.MACHINE_BLOCK_2, 8, "ChemicalCrystallizer", 37, TileEntityChemicalCrystallizer.class, true, true, true),
		SEISMIC_VIBRATOR(BlockMachine.MachineBlock.MACHINE_BLOCK_2, 9, "SeismicVibrator", 39, TileEntitySeismicVibrator.class, true, true, false),
		PRESSURIZED_REACTION_CHAMBER(BlockMachine.MachineBlock.MACHINE_BLOCK_2, 10, "PressurizedReactionChamber", 40, TileEntityPRC.class, true, true, false),
		FLUID_TANK(BlockMachine.MachineBlock.MACHINE_BLOCK_2, 11, "FluidTank", 41, TileEntityFluidTank.class, false, true, false),
		FLUIDIC_PLENISHER(BlockMachine.MachineBlock.MACHINE_BLOCK_2, 12, "FluidicPlenisher", 42, TileEntityFluidicPlenisher.class, true, true, false),
		LASER(BlockMachine.MachineBlock.MACHINE_BLOCK_2, 13, "Laser", -1, TileEntityLaser.class, true, true, false),
		LASER_AMPLIFIER(BlockMachine.MachineBlock.MACHINE_BLOCK_2, 14, "LaserAmplifier", 44, TileEntityLaserAmplifier.class, false, true, false),
		LASER_TRACTOR_BEAM(BlockMachine.MachineBlock.MACHINE_BLOCK_2, 15, "LaserTractorBeam", 45, TileEntityLaserTractorBeam.class, false, true, false),
		QUANTUM_ENTANGLOPORTER(BlockMachine.MachineBlock.MACHINE_BLOCK_3, 0, "QuantumEntangloporter", 46, TileEntityQuantumEntangloporter.class, true, true, false),
		SOLAR_NEUTRON_ACTIVATOR(BlockMachine.MachineBlock.MACHINE_BLOCK_3, 1, "SolarNeutronActivator", 47, TileEntitySolarNeutronActivator.class, false, true, false),
		AMBIENT_ACCUMULATOR(BlockMachine.MachineBlock.MACHINE_BLOCK_3, 2, "AmbientAccumulator", 48, TileEntityAmbientAccumulator.class, true, false, false),
		OREDICTIONIFICATOR(BlockMachine.MachineBlock.MACHINE_BLOCK_3, 3, "Oredictionificator", 52, TileEntityOredictionificator.class, false, false, false),
		RESISTIVE_HEATER(BlockMachine.MachineBlock.MACHINE_BLOCK_3, 4, "ResistiveHeater", 53, TileEntityResistiveHeater.class, true, true, false),
		FORMULAIC_ASSEMBLICATOR(BlockMachine.MachineBlock.MACHINE_BLOCK_3, 5, "FormulaicAssemblicator", 56, TileEntityFormulaicAssemblicator.class, true, false, true),
		FUELWOOD_HEATER(BlockMachine.MachineBlock.MACHINE_BLOCK_3, 6, "FuelwoodHeater", 58, TileEntityFuelwoodHeater.class, false, false, false);

		public BlockMachine.MachineBlock typeBlock;
		public int meta;
		public String name;
		public int guiId;
		public double baseEnergy;
		public Class<? extends TileEntity> tileEntityClass;
		public boolean isElectric;
		public boolean hasModel;
		public boolean supportsUpgrades;
		public Collection<ShapedMekanismRecipe> machineRecipes = new HashSet();

		MachineType(BlockMachine.MachineBlock block, int i, String s, int j, Class<? extends TileEntity> tileClass, boolean electric, boolean model, boolean upgrades)
		{
			this.typeBlock = block;
			this.meta = i;
			this.name = s;
			this.guiId = j;
			this.tileEntityClass = tileClass;
			this.isElectric = electric;
			this.hasModel = model;
			this.supportsUpgrades = upgrades;
		}

		public boolean isEnabled()
		{
			return MekanismConfig.machines.isEnabled(this.name);
		}

		public void addRecipes(Collection<ShapedMekanismRecipe> recipes)
		{
			this.machineRecipes.addAll(recipes);
		}

		public void addRecipe(ShapedMekanismRecipe recipe)
		{
			this.machineRecipes.add(recipe);
		}

		public Collection<ShapedMekanismRecipe> getRecipes()
		{
			return this.machineRecipes;
		}

		public static List<BlockMachine.MachineType> getValidMachines()
		{
			List<BlockMachine.MachineType> ret = new ArrayList();

			for (BlockMachine.MachineType type : values())
			{
				if (type != AMBIENT_ACCUMULATOR)
					ret.add(type);
			}

			return ret;
		}

		public static BlockMachine.MachineType get(Block block, int meta)
		{
			return block instanceof BlockMachine ? get(((BlockMachine) block).blockType, meta) : null;
		}

		public static BlockMachine.MachineType get(BlockMachine.MachineBlock block, int meta)
		{
			for (BlockMachine.MachineType type : values())
			{
				if (type.meta == meta && type.typeBlock == block)
					return type;
			}

			return null;
		}

		public TileEntity create()
		{
			try
			{
				return this.tileEntityClass.newInstance();
			}
			catch (Exception var2)
			{
				Mekanism.logger.error("Unable to indirectly create tile entity.");
				var2.printStackTrace();
				return null;
			}
		}

		public double getUsage()
		{
			switch (this)
			{
				case BASIC_FACTORY:
					return MekanismConfig.usage.factoryUsage * 3.0D;
				case ADVANCED_FACTORY:
					return MekanismConfig.usage.factoryUsage * 5.0D;
				case ELITE_FACTORY:
					return MekanismConfig.usage.factoryUsage * 7.0D;
				case FLUID_TANK:
					return 0.0D;
				case PERSONAL_CHEST:
				default:
					return 0.0D;
				case LOGISTICAL_SORTER:
					return 0.0D;
				case TELEPORTER:
					return 12500.0D;
				case QUANTUM_ENTANGLOPORTER:
					return 0.0D;
				case LASER_AMPLIFIER:
					return 0.0D;
				case CHARGEPAD:
					return 25.0D;
				case ENRICHMENT_CHAMBER:
					return MekanismConfig.usage.enrichmentChamberUsage;
				case OSMIUM_COMPRESSOR:
					return MekanismConfig.usage.osmiumCompressorUsage;
				case COMBINER:
					return MekanismConfig.usage.combinerUsage;
				case CRUSHER:
					return MekanismConfig.usage.crusherUsage;
				case DIGITAL_MINER:
					return MekanismConfig.usage.digitalMinerUsage;
				case METALLURGIC_INFUSER:
					return MekanismConfig.usage.metallurgicInfuserUsage;
				case PURIFICATION_CHAMBER:
					return MekanismConfig.usage.purificationChamberUsage;
				case ENERGIZED_SMELTER:
					return MekanismConfig.usage.energizedSmelterUsage;
				case ELECTRIC_PUMP:
					return MekanismConfig.usage.electricPumpUsage;
				case ROTARY_CONDENSENTRATOR:
					return MekanismConfig.usage.rotaryCondensentratorUsage;
				case CHEMICAL_OXIDIZER:
					return MekanismConfig.usage.oxidationChamberUsage;
				case CHEMICAL_INFUSER:
					return MekanismConfig.usage.chemicalInfuserUsage;
				case CHEMICAL_INJECTION_CHAMBER:
					return MekanismConfig.usage.chemicalInjectionChamberUsage;
				case ELECTROLYTIC_SEPARATOR:
					return MekanismConfig.general.FROM_H2 * 2.0D;
				case PRECISION_SAWMILL:
					return MekanismConfig.usage.precisionSawmillUsage;
				case CHEMICAL_DISSOLUTION_CHAMBER:
					return MekanismConfig.usage.chemicalDissolutionChamberUsage;
				case CHEMICAL_WASHER:
					return MekanismConfig.usage.chemicalWasherUsage;
				case CHEMICAL_CRYSTALLIZER:
					return MekanismConfig.usage.chemicalCrystallizerUsage;
				case SEISMIC_VIBRATOR:
					return MekanismConfig.usage.seismicVibratorUsage;
				case PRESSURIZED_REACTION_CHAMBER:
					return MekanismConfig.usage.pressurizedReactionBaseUsage;
				case FLUIDIC_PLENISHER:
					return MekanismConfig.usage.fluidicPlenisherUsage;
				case LASER:
					return MekanismConfig.usage.laserUsage;
				case LASER_TRACTOR_BEAM:
					return 0.0D;
				case SOLAR_NEUTRON_ACTIVATOR:
					return 0.0D;
				case AMBIENT_ACCUMULATOR:
					return 0.0D;
				case RESISTIVE_HEATER:
					return 100.0D;
				case FORMULAIC_ASSEMBLICATOR:
					return MekanismConfig.usage.formulaicAssemblicatorUsage;
			}
		}

		public static void updateAllUsages()
		{
			for (BlockMachine.MachineType type : values())
			{
				type.updateUsage();
			}

		}

		public void updateUsage()
		{
			this.baseEnergy = 400.0D * this.getUsage();
		}

		public String getDescription()
		{
			return LangUtils.localize("tooltip." + this.name);
		}

		public ItemStack getStack()
		{
			return new ItemStack(this.typeBlock.getBlock(), 1, this.meta);
		}

		public static BlockMachine.MachineType get(ItemStack stack)
		{
			return get(Block.getBlockFromItem(stack.getItem()), stack.getItemDamage());
		}
	}
}
