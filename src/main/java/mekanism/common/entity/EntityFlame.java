package mekanism.common.entity;

import com.gamerforea.eventhelper.fake.FakePlayerContainer;
import com.gamerforea.mekanism.ModUtils;
import cpw.mods.fml.common.registry.IEntityAdditionalSpawnData;
import io.netty.buffer.ByteBuf;
import mekanism.api.Coord4D;
import mekanism.api.MekanismConfig;
import mekanism.api.Pos3D;
import mekanism.api.util.StackUtils;
import mekanism.common.item.ItemFlamethrower;
import mekanism.common.util.MekanismUtils;
import net.minecraft.block.Block;
import net.minecraft.entity.Entity;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.item.ItemStack;
import net.minecraft.item.crafting.FurnaceRecipes;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.*;
import net.minecraft.world.World;
import net.minecraftforge.common.util.ForgeDirection;

import java.util.List;

public class EntityFlame extends Entity implements IEntityAdditionalSpawnData
{
	public static final int LIFESPAN = 80;
	public static final int DAMAGE = 10;
	public Entity owner;
	public ItemFlamethrower.FlamethrowerMode mode;

	// TODO gamerforEA code start
	public final FakePlayerContainer fake = ModUtils.NEXUS_FACTORY.wrapFake(this);
	// TODO gamerforEA code end

	public EntityFlame(World world)
	{
		super(world);
		this.owner = null;
		this.mode = ItemFlamethrower.FlamethrowerMode.COMBAT;
		this.setSize(0.5F, 0.5F);
	}

	public EntityFlame(EntityPlayer player)
	{
		this(player.worldObj);
		Pos3D playerPos = new Pos3D(player).translate(0.0D, 1.6D, 0.0D);
		Pos3D flameVec = new Pos3D(1.0D, 1.0D, 1.0D);
		flameVec.multiply(new Pos3D(player.getLook(90.0F)));
		flameVec.rotateYaw(6.0D);
		Pos3D mergedVec = playerPos.clone().translate(flameVec);
		this.setPosition(mergedVec.xPos, mergedVec.yPos, mergedVec.zPos);
		Pos3D motion = new Pos3D(0.4D, 0.4D, 0.4D);
		motion.multiply(new Pos3D(player.getLookVec()));
		this.setHeading(motion);
		this.motionX = motion.xPos;
		this.motionY = motion.yPos;
		this.motionZ = motion.zPos;
		this.owner = player;
		this.mode = ((ItemFlamethrower) player.getCurrentEquippedItem().getItem()).getMode(player.getCurrentEquippedItem());

		// TODO gamerforEA code start
		this.fake.setRealPlayer(player);
		// TODO gamerforEA code end
	}

	public void setHeading(Pos3D motion)
	{
		float d = MathHelper.sqrt_double(motion.xPos * motion.xPos + motion.zPos * motion.zPos);
		this.prevRotationYaw = this.rotationYaw = (float) (Math.atan2(motion.xPos, motion.zPos) * 180.0D / 3.141592653589793D);
		this.prevRotationPitch = this.rotationPitch = (float) (Math.atan2(motion.yPos, d) * 180.0D / 3.141592653589793D);
	}

	@Override
	public void onUpdate()
	{
		if (!this.isDead)
		{
			++this.ticksExisted;
			this.prevPosX = this.posX;
			this.prevPosY = this.posY;
			this.prevPosZ = this.posZ;
			this.prevRotationPitch = this.rotationPitch;
			this.prevRotationYaw = this.rotationYaw;
			this.posX += this.motionX;
			this.posY += this.motionY;
			this.posZ += this.motionZ;
			this.setPosition(this.posX, this.posY, this.posZ);
			this.calculateVector();
			if (this.ticksExisted > 80)
				this.setDead();
		}
	}

	private void calculateVector()
	{
		Vec3 localVec = Vec3.createVectorHelper(this.posX, this.posY, this.posZ);
		Vec3 motionVec = Vec3.createVectorHelper(this.posX + this.motionX * 2.0D, this.posY + this.motionY * 2.0D, this.posZ + this.motionZ * 2.0D);
		MovingObjectPosition mop = this.worldObj.func_147447_a(localVec, motionVec, true, false, false);
		localVec = Vec3.createVectorHelper(this.posX, this.posY, this.posZ);
		motionVec = Vec3.createVectorHelper(this.posX + this.motionX, this.posY + this.motionY, this.posZ + this.motionZ);
		if (mop != null)
			motionVec = Vec3.createVectorHelper(mop.hitVec.xCoord, mop.hitVec.yCoord, mop.hitVec.zCoord);

		Entity entity = null;
		List<Entity> list = this.worldObj.getEntitiesWithinAABBExcludingEntity(this, this.boundingBox.addCoord(this.motionX, this.motionY, this.motionZ).expand(1.0D, 1.0D, 1.0D));
		double entityDist = 0.0D;

		for (Entity entity1 : list)
		{
			if ((entity1 instanceof EntityItem || entity1.canBeCollidedWith()) && entity1 != this.owner)
			{
				float boundsScale = 0.3F;
				AxisAlignedBB newBounds = entity1.boundingBox.expand(boundsScale, boundsScale, boundsScale);
				MovingObjectPosition movingobjectposition1 = newBounds.calculateIntercept(localVec, motionVec);
				if (movingobjectposition1 != null)
				{
					double dist = localVec.distanceTo(movingobjectposition1.hitVec);
					if (dist < entityDist || entityDist == 0.0D)
					{
						entity = entity1;
						entityDist = dist;
					}
				}
			}
		}

		if (entity != null)
			mop = new MovingObjectPosition(entity);

		if (mop != null && mop.entityHit instanceof EntityPlayer)
		{
			EntityPlayer entityplayer = (EntityPlayer) mop.entityHit;
			if (entityplayer.capabilities.disableDamage || this.owner instanceof EntityPlayer && !((EntityPlayer) this.owner).canAttackPlayer(entityplayer))
				mop = null;
		}

		if (mop != null)
		{
			if (mop.entityHit != null && !mop.entityHit.isImmuneToFire())
			{
				if (mop.entityHit instanceof EntityItem && this.mode != ItemFlamethrower.FlamethrowerMode.COMBAT)
				{
					if (mop.entityHit.ticksExisted > 100 && !this.smeltItem((EntityItem) mop.entityHit))
						this.burn(mop.entityHit);
				}
				else
					this.burn(mop.entityHit);
			}
			else
			{
				this.worldObj.getBlock(mop.blockX, mop.blockY, mop.blockZ);
				this.worldObj.getBlockMetadata(mop.blockX, mop.blockY, mop.blockZ);
				boolean fluid = MekanismUtils.isFluid(this.worldObj, new Coord4D(mop)) || MekanismUtils.isDeadFluid(this.worldObj, new Coord4D(mop));
				Coord4D sideCoord = new Coord4D(mop.blockX, mop.blockY, mop.blockZ, this.worldObj.provider.dimensionId).getFromSide(ForgeDirection.getOrientation(mop.sideHit));
				if (MekanismConfig.general.aestheticWorldDamage && !fluid && (sideCoord.isAirBlock(this.worldObj) || sideCoord.isReplaceable(this.worldObj)) && this.mode != ItemFlamethrower.FlamethrowerMode.COMBAT && !this.smeltBlock(new Coord4D(mop.blockX, mop.blockY, mop.blockZ, this.worldObj.provider.dimensionId)) && this.mode == ItemFlamethrower.FlamethrowerMode.INFERNO && !this.worldObj.isRemote)
					// TODO gamerforEA code start
					if (!this.fake.cantBreak(sideCoord.xCoord, sideCoord.yCoord, sideCoord.zCoord))
						// TODO gamerforEA code end
						this.worldObj.setBlock(sideCoord.xCoord, sideCoord.yCoord, sideCoord.zCoord, Blocks.fire);

				if (fluid)
				{
					this.spawnParticlesAt(new Pos3D(this));
					this.worldObj.playSoundAtEntity(this, "random.fizz", 1.0F, 1.0F);
				}
			}

			this.setDead();
		}

	}

	private boolean smeltItem(EntityItem item)
	{
		ItemStack result = FurnaceRecipes.smelting().getSmeltingResult(item.getEntityItem());
		if (result != null)
		{
			item.setEntityItemStack(StackUtils.size(result, item.getEntityItem().stackSize));
			item.ticksExisted = 0;
			this.spawnParticlesAt(new Pos3D(item));
			this.worldObj.playSoundAtEntity(item, "random.fizz", 1.0F, 1.0F);
			return true;
		}
		else
			return false;
	}

	private boolean smeltBlock(Coord4D block)
	{
		ItemStack stack = block.getStack(this.worldObj);
		if (stack == null)
			return false;
		else
		{
			ItemStack result = FurnaceRecipes.smelting().getSmeltingResult(block.getStack(this.worldObj));
			if (result != null)
			{
				if (!this.worldObj.isRemote)
				{
					Block b = block.getBlock(this.worldObj);
					int meta = block.getMetadata(this.worldObj);
					if (Block.getBlockFromItem(result.getItem()) != Blocks.air)
					{
						// TODO gamerforEA code start
						if (!this.fake.cantBreak(block.xCoord, block.yCoord, block.zCoord))
							// TODO gamerforEA code end
							this.worldObj.setBlock(block.xCoord, block.yCoord, block.zCoord, Block.getBlockFromItem(result.getItem()), result.getItemDamage(), 3);
					}
					// TODO gamerforEA add condition
					else if (!this.fake.cantBreak(block.xCoord, block.yCoord, block.zCoord))
					{
						this.worldObj.setBlockToAir(block.xCoord, block.yCoord, block.zCoord);
						EntityItem item = new EntityItem(this.worldObj, block.xCoord + 0.5D, block.yCoord + 0.5D, block.zCoord + 0.5D, result.copy());
						item.motionX = 0.0D;
						item.motionY = 0.0D;
						item.motionZ = 0.0D;
						this.worldObj.spawnEntityInWorld(item);
					}

					this.worldObj.playAuxSFXAtEntity(null, 2001, block.xCoord, block.yCoord, block.zCoord, Block.getIdFromBlock(b) + (meta << 12));
				}

				this.spawnParticlesAt(new Pos3D(block).translate(0.5D, 0.5D, 0.5D));
				return true;
			}
			else
				return false;
		}
	}

	private void burn(Entity entity)
	{
		// TODO gamerforEA code start
		if (this.fake.cantDamage(entity))
			return;
		// TODO gamerforEA code end

		entity.setFire(20);
		entity.attackEntityFrom(this.getFlamethrowerDamage(), 10.0F);
	}

	private DamageSource getFlamethrowerDamage()
	{
		return this.owner == null ? DamageSource.causeThrownDamage(this, this) : DamageSource.causeThrownDamage(this, this.owner);
	}

	private void spawnParticlesAt(Pos3D pos)
	{
		for (int i = 0; i < 10; ++i)
		{
			this.worldObj.spawnParticle("smoke", pos.xPos + (this.rand.nextFloat() - 0.5D), pos.yPos + (this.rand.nextFloat() - 0.5D), pos.zPos + (this.rand.nextFloat() - 0.5D), 0.0D, 0.0D, 0.0D);
		}

	}

	@Override
	protected void entityInit()
	{
	}

	@Override
	protected void readEntityFromNBT(NBTTagCompound nbtTags)
	{
		this.mode = ItemFlamethrower.FlamethrowerMode.values()[nbtTags.getInteger("mode")];

		// TODO gamerforEA code start
		this.fake.readFromNBT(nbtTags);
		// TODO gamerforEA code end
	}

	@Override
	protected void writeEntityToNBT(NBTTagCompound nbtTags)
	{
		nbtTags.setInteger("mode", this.mode.ordinal());

		// TODO gamerforEA code start
		this.fake.writeToNBT(nbtTags);
		// TODO gamerforEA code end
	}

	@Override
	public void writeSpawnData(ByteBuf dataStream)
	{
		dataStream.writeInt(this.mode.ordinal());
	}

	@Override
	public void readSpawnData(ByteBuf dataStream)
	{
		this.mode = ItemFlamethrower.FlamethrowerMode.values()[dataStream.readInt()];
	}
}
