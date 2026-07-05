package com.shopmod.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.shopmod.block.screen.AuctionBlockScreenHandler;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.screen.slot.Slot;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

@Environment(EnvType.CLIENT)
public class AuctionBlockScreen extends HandledScreen<AuctionBlockScreenHandler> {
    private static final Identifier TEXTURE = Identifier.of("minecraft", "textures/gui/container/generic_54.png");
    private final int rows;

    public AuctionBlockScreen(AuctionBlockScreenHandler handler, PlayerInventory inventory, Text title) {
        super(handler, inventory, title);
        this.rows = handler.getInventorySize() / 9;
        this.backgroundHeight = 114 + this.rows * 18;
        this.playerInventoryTitleY = this.backgroundHeight - 94;
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        this.renderBackground(context, mouseX, mouseY, delta);
        super.render(context, mouseX, mouseY, delta);
        this.drawMouseoverTooltip(context, mouseX, mouseY);
    }

    @Override
    protected void drawBackground(DrawContext context, float delta, int mouseX, int mouseY) {
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
        int x = (this.width - this.backgroundWidth) / 2;
        int y = (this.height - this.backgroundHeight) / 2;
        context.drawTexture(net.minecraft.client.render.RenderLayer::getGuiTextured, TEXTURE, x, y, 0.0F, 0.0F, this.backgroundWidth, this.rows * 18 + 17, 256, 256);
        context.drawTexture(net.minecraft.client.render.RenderLayer::getGuiTextured, TEXTURE, x, y + this.rows * 18 + 17, 0.0F, 126.0F, this.backgroundWidth, 96, 256, 256);
    }


    @Override
    protected java.util.List<Text> getTooltipFromItem(net.minecraft.item.ItemStack stack) {
        java.util.List<Text> tooltip = new java.util.ArrayList<>(super.getTooltipFromItem(stack));
        if (this.focusedSlot != null && this.focusedSlot.hasStack() && net.minecraft.item.ItemStack.areEqual(this.focusedSlot.getStack(), stack) && this.focusedSlot.id < this.handler.getInventorySize()) {
            double price = this.handler.getPrice(this.focusedSlot.getIndex());
            if (price > 0) {
                tooltip.add(Text.literal("§8----------------------"));
                tooltip.add(Text.literal("§eSeller: §f" + this.handler.getOwnerName()));
                String priceStr = "$" + String.format(java.util.Locale.US, "%.2f", price);
                tooltip.add(Text.literal("§ePrice: §f" + priceStr));
                if (this.handler.isOwner(this.client.player)) {
                    tooltip.add(Text.literal("§6§l[Your Listing]"));
                    tooltip.add(Text.literal("§dRight-Click to change price"));
                    tooltip.add(Text.literal("§dLeft-Click to take back"));
                } else {
                    tooltip.add(Text.literal("§aClick to buy"));
                }
            }
        }
        return tooltip;
    }
    
    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 1) { // Right click
            Slot hoveredSlot = null;
            for (Slot slot : this.handler.slots) {
                if (this.isPointWithinBounds(slot.x, slot.y, 16, 16, mouseX, mouseY)) {
                    hoveredSlot = slot;
                    break;
                }
            }
            // Only handle right-click on block inventory slots
            if (hoveredSlot != null && hoveredSlot.id < this.handler.getInventorySize()) {
                if (this.handler.isOwner(this.client.player)) {
                    int slotIndex = hoveredSlot.getIndex();
                    if (!hoveredSlot.getStack().isEmpty()) {
                        double currentPrice = this.handler.getPrice(slotIndex);
                        this.client.setScreen(new SetPriceScreen(this, slotIndex, currentPrice));
                        return true;
                    }
                }
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }
}
