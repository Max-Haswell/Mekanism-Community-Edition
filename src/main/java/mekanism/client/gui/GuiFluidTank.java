package mekanism.client.gui;

import cpw.mods.fml.client.FMLClientHandler;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import mekanism.client.gui.element.*;
import mekanism.common.inventory.container.ContainerFluidTank;
import mekanism.common.tile.TileEntityFluidTank;
import mekanism.common.util.LangUtils;
import mekanism.common.util.MekanismUtils;
import net.minecraft.client.settings.GameSettings;
import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.inventory.Slot;
import net.minecraftforge.fluids.FluidTank;
import org.lwjgl.opengl.GL11;

@SideOnly(Side.CLIENT)
public class GuiFluidTank extends GuiMekanism
{
	public TileEntityFluidTank tileEntity;

	public GuiFluidTank(InventoryPlayer inventory, TileEntityFluidTank tentity)
	{
		super(tentity, new ContainerFluidTank(inventory, tentity));
		this.tileEntity = tentity;
		this.guiElements.add(new GuiContainerEditMode(this, this.tileEntity, MekanismUtils.getResource(MekanismUtils.ResourceType.GUI, "GuiBlank.png")));
		this.guiElements.add(new GuiSecurityTab(this, this.tileEntity, MekanismUtils.getResource(MekanismUtils.ResourceType.GUI, "GuiBlank.png")));
		this.guiElements.add(new GuiFluidGauge(new GuiFluidGauge.IFluidInfoHandler()
		{
			@Override
			public FluidTank getTank()
			{
				return GuiFluidTank.this.tileEntity.fluidTank;
			}
		}, GuiGauge.Type.WIDE, this, MekanismUtils.getResource(MekanismUtils.ResourceType.GUI, "GuiBlank.png"), 48, 18));
		this.guiElements.add(new GuiSlot(GuiSlot.SlotType.NORMAL, this, MekanismUtils.getResource(MekanismUtils.ResourceType.GUI, "GuiBlank.png"), 145, 18).with(GuiSlot.SlotOverlay.INPUT));
		this.guiElements.add(new GuiSlot(GuiSlot.SlotType.NORMAL, this, MekanismUtils.getResource(MekanismUtils.ResourceType.GUI, "GuiBlank.png"), 145, 50).with(GuiSlot.SlotOverlay.OUTPUT));
	}

	@Override
	protected void drawGuiContainerForegroundLayer(int mouseX, int mouseY)
	{
		this.fontRendererObj.drawString(this.tileEntity.getInventoryName(), this.xSize / 2 - this.fontRendererObj.getStringWidth(this.tileEntity.getInventoryName()) / 2, 6, 4210752);
		this.fontRendererObj.drawString(LangUtils.localize("container.inventory"), 8, this.ySize - 96 + 2, 4210752);
		super.drawGuiContainerForegroundLayer(mouseX, mouseY);
	}

	@Override
	protected void drawGuiContainerBackgroundLayer(float partialTick, int mouseX, int mouseY)
	{
		this.mc.renderEngine.bindTexture(MekanismUtils.getResource(MekanismUtils.ResourceType.GUI, "GuiBlank.png"));
		GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
		int guiWidth = (this.width - this.xSize) / 2;
		int guiHeight = (this.height - this.ySize) / 2;
		this.drawTexturedModalRect(guiWidth, guiHeight, 0, 0, this.xSize, this.ySize);
		super.drawGuiContainerBackgroundLayer(partialTick, mouseX, mouseY);
	}

	// TODO gamerforEA code start
	@Override
	protected void handleMouseClick(Slot slot, int slotIdx, int ctrlDown, int key)
	{
		if (!isShiftKeyDown())
			super.handleMouseClick(slot, slotIdx, ctrlDown, key);
	}

	@Override
	public void handleMouseInput()
	{
		if (!isShiftKeyDown())
			super.handleMouseInput();
	}

	@Override
	protected void keyTyped(char key, int keyCode)
	{
		GameSettings settings = FMLClientHandler.instance().getClient().gameSettings;
		if (keyCode != settings.keyBindDrop.getKeyCode() && !isShiftKeyDown())
			super.keyTyped(key, keyCode);
	}

	@Override
	protected boolean checkHotbarKeys(int keyCode)
	{
		return false;
	}
	// TODO gamerforEA code end
}
