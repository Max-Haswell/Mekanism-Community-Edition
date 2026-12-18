package mekanism.common.network;

import com.gamerforea.mekanism.EventConfig;
import com.gamerforea.mekanism.ModUtils;
import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.network.simpleimpl.IMessage;
import cpw.mods.fml.common.network.simpleimpl.IMessageHandler;
import cpw.mods.fml.common.network.simpleimpl.MessageContext;
import io.netty.buffer.ByteBuf;
import mekanism.api.Coord4D;
import mekanism.common.PacketHandler;
import mekanism.common.base.ITileNetwork;
import mekanism.common.network.PacketTileEntity.TileEntityMessage;
import mekanism.common.tile.TileEntityBasicBlock;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.server.MinecraftServer;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.World;

import java.util.ArrayList;

public class PacketTileEntity implements IMessageHandler<TileEntityMessage, IMessage>
{
	@Override
	public IMessage onMessage(TileEntityMessage message, MessageContext context)
	{
		/* TODO gamerforEA code replace, old code:
		TileEntity tile = message.coord4D.getTileEntity(PacketHandler.getPlayer(context).worldObj);
		if (tile instanceof ITileNetwork)
		{
			try
			{
				((ITileNetwork) tile).handlePacketData(message.storedBuffer);
			}
			catch (Exception e)
			{
				e.printStackTrace();
			}

			message.storedBuffer.release();
		} */
		if (message.storedBuffer != null)
			try
			{
				EntityPlayer player = PacketHandler.getPlayer(context);
				ITileNetwork tileNetwork;

				if (EventConfig.paranoidNetwork)
				{
					TileEntity openedTile = ModUtils.getOpenedTile(player);
					if (!(openedTile instanceof ITileNetwork))
						return null;

					tileNetwork = (ITileNetwork) openedTile;
				}
				else
				{
					if (!message.coord4D.exists(player.worldObj))
						return null;

					TileEntity tile = message.coord4D.getTileEntity(player.worldObj);
					if (!(tile instanceof TileEntityBasicBlock))
						return null;

					tileNetwork = (ITileNetwork) tile;
				}

				tileNetwork.handlePacketData(message.storedBuffer);
			}
			catch (Exception e)
			{
				e.printStackTrace();
			}
			finally
			{
				message.storedBuffer.release();
			}
		// TODO gamerforEA code end

		return null;
	}

	public static class TileEntityMessage implements IMessage
	{
		public Coord4D coord4D;

		public ArrayList parameters;

		public ByteBuf storedBuffer = null;

		public TileEntityMessage()
		{
		}

		public TileEntityMessage(Coord4D coord, ArrayList params)
		{
			this.coord4D = coord;
			this.parameters = params;
		}

		@Override
		public void toBytes(ByteBuf dataStream)
		{
			dataStream.writeInt(this.coord4D.xCoord);
			dataStream.writeInt(this.coord4D.yCoord);
			dataStream.writeInt(this.coord4D.zCoord);
			dataStream.writeInt(this.coord4D.dimensionId);

			MinecraftServer server = FMLCommonHandler.instance().getMinecraftServerInstance();

			if (server != null)
			{
				World world = server.worldServerForDimension(this.coord4D.dimensionId);
				PacketHandler.log("Sending TileEntity packet from coordinate " + this.coord4D + " (" + this.coord4D.getTileEntity(world) + ")");
			}

			PacketHandler.encode(new Object[] { this.parameters }, dataStream);
		}

		@Override
		public void fromBytes(ByteBuf dataStream)
		{
			this.coord4D = new Coord4D(dataStream.readInt(), dataStream.readInt(), dataStream.readInt(), dataStream.readInt());
			this.storedBuffer = dataStream.copy();
		}
	}
}
