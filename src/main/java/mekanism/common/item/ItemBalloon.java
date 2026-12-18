package mekanism.common.item;

import com.gamerforea.eventhelper.util.EventUtils;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import mekanism.api.Coord4D;
import mekanism.api.EnumColor;
import mekanism.api.Pos3D;
import mekanism.common.entity.EntityBalloon;
import mekanism.common.util.LangUtils;
import net.minecraft.block.BlockDispenser;
import net.minecraft.client.renderer.texture.IIconRegister;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.dispenser.BehaviorDefaultDispenseItem;
import net.minecraft.dispenser.IBlockSource;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.MathHelper;
import net.minecraft.util.StatCollector;
import net.minecraft.world.World;
import net.minecraftforge.common.util.ForgeDirection;

import java.util.List;

public class ItemBalloon extends ItemMekanism
{
	public ItemBalloon()
	{
		this.setHasSubtypes(true);
		BlockDispenser.dispenseBehaviorRegistry.putObject(this, new ItemBalloon.DispenserBehavior());
	}

	public EnumColor getColor(ItemStack stack)
	{
		return EnumColor.DYES[stack.getItemDamage()];
	}

	@Override
	public void getSubItems(Item item, CreativeTabs tabs, List list)
	{
		for (int i = 0; i < EnumColor.DYES.length; ++i)
		{
			EnumColor color = EnumColor.DYES[i];
			if (color != null)
			{
				ItemStack stack = new ItemStack(this);
				stack.setItemDamage(i);
				list.add(stack);
			}
		}

	}

	@Override
	public ItemStack onItemRightClick(ItemStack itemstack, World world, EntityPlayer entityplayer)
	{
		if (!world.isRemote)
		{
			Pos3D pos = new Pos3D();
			pos.zPos += 0.3D;
			pos.xPos -= 0.4D;
			pos.rotateYaw(entityplayer.renderYawOffset);
			pos.translate(new Pos3D(entityplayer));

			// TODO gamerforEA code start
			int x = MathHelper.floor_double(pos.xPos - 0.5D);
			int y = MathHelper.floor_double(pos.yPos - 0.25D);
			int z = MathHelper.floor_double(pos.zPos - 0.5D);
			if (EventUtils.cantBreak(entityplayer, x, y, z))
				return itemstack;
			// TODO gamerforEA code end

			world.spawnEntityInWorld(new EntityBalloon(world, pos.xPos - 0.5D, pos.yPos - 0.25D, pos.zPos - 0.5D, this.getColor(itemstack)));
		}

		--itemstack.stackSize;
		return itemstack;
	}

	@Override
	public String getItemStackDisplayName(ItemStack stack)
	{
		EnumColor color = this.getColor(stack);
		String dyeName = color.getDyedName();
		if (StatCollector.canTranslate(this.getUnlocalizedName(stack) + "." + color.dyeName))
			return LangUtils.localize(this.getUnlocalizedName(stack) + "." + color.dyeName);
		else
		{
			if (this.getColor(stack) == EnumColor.BLACK)
				dyeName = EnumColor.DARK_GREY + color.getDyeName();

			return dyeName + " " + LangUtils.localize("tooltip.balloon");
		}
	}

	@Override
	public boolean onItemUse(ItemStack stack, EntityPlayer player, World world, int x, int y, int z, int side, float hitX, float hitY, float hitZ)
	{
		if (player.isSneaking())
		{
			AxisAlignedBB bound = AxisAlignedBB.getBoundingBox(x, y, z, x + 1, y + 3, z + 1);
			List<EntityBalloon> balloonsNear = player.worldObj.getEntitiesWithinAABB(EntityBalloon.class, bound);
			if (balloonsNear.size() > 0)
				return true;
			else
			{
				Coord4D obj = new Coord4D(x, y, z, world.provider.dimensionId);
				if (obj.getBlock(world).isReplaceable(world, x, y, z))
					--obj.yCoord;

				if (!world.isSideSolid(x, y, z, ForgeDirection.UP))
					return true;
				else
				{
					if (this.canReplace(world, obj.xCoord, obj.yCoord + 1, obj.zCoord) && this.canReplace(world, obj.xCoord, obj.yCoord + 2, obj.zCoord))
					{
						// TODO gamerforEA code start
						if (EventUtils.cantBreak(player, obj.xCoord, obj.yCoord + 1, obj.zCoord))
							return false;
						if (EventUtils.cantBreak(player, obj.xCoord, obj.yCoord + 2, obj.zCoord))
							return false;
						// TODO gamerforEA code end

						world.setBlockToAir(obj.xCoord, obj.yCoord + 1, obj.zCoord);
						world.setBlockToAir(obj.xCoord, obj.yCoord + 2, obj.zCoord);
						if (!world.isRemote)
						{
							world.spawnEntityInWorld(new EntityBalloon(world, obj, this.getColor(stack)));
							--stack.stackSize;
						}
					}

					return true;
				}
			}
		}
		else
			return false;
	}

	@Override
	public boolean itemInteractionForEntity(ItemStack stack, EntityPlayer player, EntityLivingBase entity)
	{
		if (!player.isSneaking())
			return false;
		else
		{
			if (!player.worldObj.isRemote)
			{
				AxisAlignedBB bound = AxisAlignedBB.getBoundingBox(entity.posX - 0.2D, entity.posY - 0.5D, entity.posZ - 0.2D, entity.posX + 0.2D, entity.posY + entity.ySize + 4.0D, entity.posZ + 0.2D);

				for (EntityBalloon balloon : (Iterable<EntityBalloon>) player.worldObj.getEntitiesWithinAABB(EntityBalloon.class, bound))
				{
					if (balloon.latchedEntity == entity)
						return true;
				}

				// TODO gamerforEA code start
				int x = MathHelper.floor_double(entity.posX);
				int y = MathHelper.floor_double(entity.posY + entity.height + 1.7000000476837158D);
				int z = MathHelper.floor_double(entity.posZ);
				if (EventUtils.cantBreak(player, x, y, z))
					return false;
				// TODO gamerforEA code end

				player.worldObj.spawnEntityInWorld(new EntityBalloon(entity, this.getColor(stack)));
				--stack.stackSize;
			}

			return true;
		}
	}

	private boolean canReplace(World world, int x, int y, int z)
	{
		return world.isAirBlock(x, y, z) || world.getBlock(x, y, z).isReplaceable(world, x, y, z);
	}

	@Override
	@SideOnly(Side.CLIENT)
	public void registerIcons(IIconRegister register)
	{
	}

	public class DispenserBehavior extends BehaviorDefaultDispenseItem
	{
		@Override
		@SuppressWarnings("incomplete-switch")
		public ItemStack dispenseStack(IBlockSource source, ItemStack stack)
		{
			Coord4D coord = new Coord4D(source.getXInt(), source.getYInt(), source.getZInt(), source.getWorld().provider.dimensionId);
			ForgeDirection side = ForgeDirection.getOrientation(BlockDispenser.func_149937_b(source.getBlockMetadata()).ordinal());
			List<EntityLivingBase> entities = source.getWorld().getEntitiesWithinAABB(EntityLivingBase.class, coord.getFromSide(side).getBoundingBox());
			boolean latched = false;

			for (EntityLivingBase entity : entities)
			{
				AxisAlignedBB bound = AxisAlignedBB.getBoundingBox(entity.posX - 0.2D, entity.posY - 0.5D, entity.posZ - 0.2D, entity.posX + 0.2D, entity.posY + entity.ySize + 4.0D, entity.posZ + 0.2D);
				List<EntityBalloon> balloonsNear = source.getWorld().getEntitiesWithinAABB(EntityBalloon.class, bound);
				boolean hasBalloon = false;

				for (EntityBalloon balloon : balloonsNear)
				{
					if (balloon.latchedEntity == entity)
						hasBalloon = true;
				}

				if (!hasBalloon)
				{
					source.getWorld().spawnEntityInWorld(new EntityBalloon(entity, ItemBalloon.this.getColor(stack)));
					latched = true;
				}
			}

			if (!latched)
			{
				Pos3D pos = new Pos3D(coord);
				switch (side)
				{
					case DOWN:
						pos.translate(0.0D, -2.5D, 0.0D);
						break;
					case UP:
						pos.translate(0.0D, 0.0D, 0.0D);
						break;
					case NORTH:
						pos.translate(0.0D, -1.0D, -0.5D);
						break;
					case SOUTH:
						pos.translate(0.0D, -1.0D, 0.5D);
						break;
					case WEST:
						pos.translate(-0.5D, -1.0D, 0.0D);
						break;
					case EAST:
						pos.translate(0.5D, -1.0D, 0.0D);
				}

				if (!source.getWorld().isRemote)
					source.getWorld().spawnEntityInWorld(new EntityBalloon(source.getWorld(), pos.xPos, pos.yPos, pos.zPos, ItemBalloon.this.getColor(stack)));
			}

			--stack.stackSize;
			return stack;
		}
	}
}
