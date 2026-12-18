package mekanism.client.gui;

import cpw.mods.fml.client.FMLClientHandler;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import mekanism.api.gas.GasTank;
import mekanism.api.util.ListUtils;
import mekanism.client.gui.element.*;
import mekanism.common.inventory.container.ContainerChemicalWasher;
import mekanism.common.tile.TileEntityChemicalWasher;
import mekanism.common.util.LangUtils;
import mekanism.common.util.MekanismUtils;
import net.minecraft.client.settings.GameSettings;
import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.inventory.Slot;
import net.minecraftforge.fluids.FluidTank;
import org.lwjgl.opengl.GL11;

import java.util.List;

@SideOnly(Side.CLIENT)
public class GuiChemicalWasher extends GuiMekanism
{
	public TileEntityChemicalWasher tileEntity;

	public GuiChemicalWasher(InventoryPlayer inventory, TileEntityChemicalWasher tentity)
	{
		super(tentity, new ContainerChemicalWasher(inventory, tentity));
		this.tileEntity = tentity;
		this.guiElements.add(new GuiSecurityTab(this, this.tileEntity, MekanismUtils.getResource(MekanismUtils.ResourceType.GUI, "GuiChemicalWasher.png")));
		this.guiElements.add(new GuiRedstoneControl(this, this.tileEntity, MekanismUtils.getResource(MekanismUtils.ResourceType.GUI, "GuiChemicalWasher.png")));
		this.guiElements.add(new GuiUpgradeTab(this, this.tileEntity, MekanismUtils.getResource(MekanismUtils.ResourceType.GUI, "GuiChemicalWasher.png")));
		this.guiElements.add(new GuiBucketIO(this, MekanismUtils.getResource(MekanismUtils.ResourceType.GUI, "GuiChemicalWasher.png")));
		this.guiElements.add(new GuiEnergyInfo(new GuiElement.IInfoHandler()
		{
			@Override
			public List<String> getInfo()
			{
				String usage = MekanismUtils.getEnergyDisplay(GuiChemicalWasher.this.tileEntity.clientEnergyUsed);
				return ListUtils.asList(LangUtils.localize("gui.using") + ": " + usage + "/t", LangUtils.localize("gui.needed") + ": " + MekanismUtils.getEnergyDisplay(GuiChemicalWasher.this.tileEntity.getMaxEnergy() - GuiChemicalWasher.this.tileEntity.getEnergy()));
			}
		}, this, MekanismUtils.getResource(MekanismUtils.ResourceType.GUI, "GuiChemicalWasher.png")));
		this.guiElements.add(new GuiFluidGauge(new GuiFluidGauge.IFluidInfoHandler()
		{
			@Override
			public FluidTank getTank()
			{
				return GuiChemicalWasher.this.tileEntity.fluidTank;
			}
		}, GuiGauge.Type.STANDARD, this, MekanismUtils.getResource(MekanismUtils.ResourceType.GUI, "GuiChemicalWasher.png"), 5, 4));
		this.guiElements.add(new GuiGasGauge(new GuiGasGauge.IGasInfoHandler()
		{
			@Override
			public GasTank getTank()
			{
				return GuiChemicalWasher.this.tileEntity.inputTank;
			}
		}, GuiGauge.Type.STANDARD, this, MekanismUtils.getResource(MekanismUtils.ResourceType.GUI, "GuiChemicalWasher.png"), 26, 13));
		this.guiElements.add(new GuiGasGauge(new GuiGasGauge.IGasInfoHandler()
		{
			@Override
			public GasTank getTank()
			{
				return GuiChemicalWasher.this.tileEntity.outputTank;
			}
		}, GuiGauge.Type.STANDARD, this, MekanismUtils.getResource(MekanismUtils.ResourceType.GUI, "GuiChemicalWasher.png"), 133, 13));
		this.guiElements.add(new GuiSlot(GuiSlot.SlotType.NORMAL, this, MekanismUtils.getResource(MekanismUtils.ResourceType.GUI, "GuiChemicalWasher.png"), 154, 4).with(GuiSlot.SlotOverlay.POWER));
		this.guiElements.add(new GuiSlot(GuiSlot.SlotType.NORMAL, this, MekanismUtils.getResource(MekanismUtils.ResourceType.GUI, "GuiChemicalWasher.png"), 154, 55).with(GuiSlot.SlotOverlay.MINUS));
		this.guiElements.add(new GuiProgress(new GuiProgress.IProgressInfoHandler()
		{
			@Override
			public double getProgress()
			{
				return GuiChemicalWasher.this.tileEntity.isActive ? 1.0D : 0.0D;
			}
		}, GuiProgress.ProgressBar.LARGE_RIGHT, this, MekanismUtils.getResource(MekanismUtils.ResourceType.GUI, "GuiChemicalWasher.png"), 62, 38));
	}

	@Override
	protected void drawGuiContainerForegroundLayer(int mouseX, int mouseY)
	{
		int xAxis = mouseX - (this.width - this.xSize) / 2;
		int yAxis = mouseY - (this.height - this.ySize) / 2;
		this.fontRendererObj.drawString(this.tileEntity.getInventoryName(), 45, 4, 4210752);
		if (xAxis >= 116 && xAxis <= 168 && yAxis >= 76 && yAxis <= 80)
			this.drawCreativeTabHoveringText(MekanismUtils.getEnergyDisplay(this.tileEntity.getEnergy()), xAxis, yAxis);

		super.drawGuiContainerForegroundLayer(mouseX, mouseY);
	}

	@Override
	protected void drawGuiContainerBackgroundLayer(float partialTick, int mouseX, int mouseY)
	{
		this.mc.renderEngine.bindTexture(MekanismUtils.getResource(MekanismUtils.ResourceType.GUI, "GuiChemicalWasher.png"));
		GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
		int guiWidth = (this.width - this.xSize) / 2;
		int guiHeight = (this.height - this.ySize) / 2;
		this.drawTexturedModalRect(guiWidth, guiHeight, 0, 0, this.xSize, this.ySize);
		int displayInt = this.tileEntity.getScaledEnergyLevel(52);
		this.drawTexturedModalRect(guiWidth + 116, guiHeight + 76, 176, 0, displayInt, 4);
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
