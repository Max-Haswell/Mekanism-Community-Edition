package mekanism.common;

import com.gamerforea.eventhelper.util.EventUtils;
import com.gamerforea.mekanism.ModUtils;
import mekanism.api.Coord4D;
import mekanism.api.MekanismConfig;
import mekanism.api.Pos3D;
import mekanism.api.lasers.ILaserReceptor;
import mekanism.common.tile.TileEntityBasicBlock;
import net.minecraft.block.Block;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.DamageSource;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.Vec3;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.util.ForgeDirection;
import net.minecraftforge.event.world.BlockEvent.BreakEvent;

import javax.annotation.Nullable;
import java.util.List;

public class LaserManager
{
	// TODO gamerforEA code start
	public static LaserManager.LaserInfo fireLaser(Pos3D from, ForgeDirection direction, double energy, World world)
	{
		return fireLaser(null, from, direction, energy, world);
	}

	public static List<ItemStack> breakBlock(Coord4D blockCoord, boolean dropAtBlock, World world)
	{
		return breakBlock(null, blockCoord, dropAtBlock, world);
	}

	private static EntityPlayer getPlayer(TileEntity tile)
	{
		return tile instanceof TileEntityBasicBlock ? ((TileEntityBasicBlock) tile).fake.get() : null;
	}
	// TODO gamerforEA code end

	public static LaserManager.LaserInfo fireLaser(TileEntity from, ForgeDirection direction, double energy, World world)
	{
		// TODO gamerforEA code replace, old code:
		// return fireLaser(new Pos3D(from).centre().translate(direction, 0.501D), direction, energy, world);
		EntityPlayer player = getPlayer(from);
		return fireLaser(player, new Pos3D(from).centre().translate(direction, 0.501D), direction, energy, world);
		// TODO gamerforEA code end
	}

	// TODO gamerforEA add EntityPlayer parameter
	public static LaserManager.LaserInfo fireLaser(
			@Nullable EntityPlayer player, Pos3D from, ForgeDirection direction, double energy, World world)
	{
		Pos3D to = from.clone().translate(direction, MekanismConfig.general.laserRange - 0.002D);
		MovingObjectPosition mop = world.rayTraceBlocks(Vec3.createVectorHelper(from.xPos, from.yPos, from.zPos), Vec3.createVectorHelper(to.xPos, to.yPos, to.zPos));
		if (mop != null)
		{
			to = new Pos3D(mop.hitVec);
			Coord4D toCoord = new Coord4D(mop.blockX, mop.blockY, mop.blockZ, world.provider.dimensionId);
			TileEntity tile = toCoord.getTileEntity(world);
			if (tile instanceof ILaserReceptor && !((ILaserReceptor) tile).canLasersDig())
				((ILaserReceptor) tile).receiveLaserEnergy(energy, ForgeDirection.getOrientation(mop.sideHit));
		}

		from.translateExcludingSide(direction, -0.1D);
		to.translateExcludingSide(direction, 0.1D);
		boolean foundEntity = false;

		List<Entity> entities = world.getEntitiesWithinAABB(Entity.class, Pos3D.getAABB(from, to));
		if (!entities.isEmpty())
		{
			// TODO gamerforEA code start
			if (player == null)
				player = ModUtils.NEXUS_FACTORY.getFake(world);
			// TODO gamerforEA code end

			for (Entity e : entities)
			{
				// TODO gamerforEA code start
				if (EventUtils.cantDamage(player, e))
					continue;
				// TODO gamerforEA code end

				foundEntity = true;
				if (!e.isImmuneToFire())
					e.setFire((int) (energy / 1000.0D));

				if (energy > 256.0D)
					e.attackEntityFrom(DamageSource.generic, (float) energy / 1000.0F);
			}
		}

		return new LaserManager.LaserInfo(mop, foundEntity);
	}

	// TODO gamerforEA add EntityPlayer parameter
	public static List<ItemStack> breakBlock(
			@Nullable EntityPlayer player, Coord4D blockCoord, boolean dropAtBlock, World world)
	{
		if (!MekanismConfig.general.aestheticWorldDamage)
			return null;

		// TODO gamerforEA code start
		if (player == null)
			player = ModUtils.NEXUS_FACTORY.getFake(world);

		if (EventUtils.cantBreak(player, blockCoord.xCoord, blockCoord.yCoord, blockCoord.zCoord))
			return null;
		// TODO gamerforEA code end

		List<ItemStack> ret = null;
		Block blockHit = blockCoord.getBlock(world);
		int meta = blockCoord.getMetadata(world);
		EntityPlayer dummy = Mekanism.proxy.getDummyPlayer((WorldServer) world, (double) blockCoord.xCoord, (double) blockCoord.yCoord, (double) blockCoord.zCoord).get();
		BreakEvent event = new BreakEvent(blockCoord.xCoord, blockCoord.yCoord, blockCoord.zCoord, world, blockHit, meta, dummy);
		MinecraftForge.EVENT_BUS.post(event);
		if (event.isCanceled())
			return null;

		if (dropAtBlock)
			blockHit.dropBlockAsItem(world, blockCoord.xCoord, blockCoord.yCoord, blockCoord.zCoord, blockCoord.getMetadata(world), 0);
		else
			ret = blockHit.getDrops(world, blockCoord.xCoord, blockCoord.yCoord, blockCoord.zCoord, blockCoord.getMetadata(world), 0);

		blockHit.breakBlock(world, blockCoord.xCoord, blockCoord.yCoord, blockCoord.zCoord, blockHit, blockCoord.getMetadata(world));
		world.setBlockToAir(blockCoord.xCoord, blockCoord.yCoord, blockCoord.zCoord);
		world.playAuxSFX(2001, blockCoord.xCoord, blockCoord.yCoord, blockCoord.zCoord, Block.getIdFromBlock(blockHit));
		return ret;
	}

	public static MovingObjectPosition fireLaserClient(TileEntity from, ForgeDirection direction, double energy, World world)
	{
		return fireLaserClient(new Pos3D(from).centre().translate(direction, 0.501D), direction, energy, world);
	}

	public static MovingObjectPosition fireLaserClient(Pos3D from, ForgeDirection direction, double energy, World world)
	{
		Pos3D to = from.clone().translate(direction, MekanismConfig.general.laserRange - 0.002D);
		MovingObjectPosition mop = world.rayTraceBlocks(Vec3.createVectorHelper(from.xPos, from.yPos, from.zPos), Vec3.createVectorHelper(to.xPos, to.yPos, to.zPos));
		if (mop != null)
			to = new Pos3D(mop.hitVec);

		from.translate(direction, -0.501D);
		Mekanism.proxy.renderLaser(world, from, to, direction, energy);
		return mop;
	}

	public static class LaserInfo
	{
		public MovingObjectPosition movingPos;
		public boolean foundEntity;

		public LaserInfo(MovingObjectPosition mop, boolean b)
		{
			this.movingPos = mop;
			this.foundEntity = b;
		}
	}
}
