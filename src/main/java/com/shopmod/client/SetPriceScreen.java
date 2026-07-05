package com.shopmod.client;

import com.shopmod.network.SetPricePayload;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;

@Environment(EnvType.CLIENT)
public class SetPriceScreen extends Screen {
    private final AuctionBlockScreen parent;
    private final int slotIndex;
    private final double initialPrice;
    private TextFieldWidget priceField;

    public SetPriceScreen(AuctionBlockScreen parent, int slotIndex, double initialPrice) {
        super(Text.literal("Set Price"));
        this.parent = parent;
        this.slotIndex = slotIndex;
        this.initialPrice = initialPrice;
    }

    @Override
    protected void init() {
        super.init();
        
        this.priceField = new TextFieldWidget(this.textRenderer, this.width / 2 - 50, this.height / 2 - 10, 100, 20, Text.literal("Price"));
        this.priceField.setText(initialPrice > 0 ? String.valueOf(initialPrice) : "");
        this.addDrawableChild(this.priceField);
        this.setInitialFocus(this.priceField);

        this.addDrawableChild(ButtonWidget.builder(Text.literal("Confirm"), button -> {
            try {
                double price = Double.parseDouble(this.priceField.getText().trim());
                if (price >= 0) {
                    // Get block position from the handler
                    BlockPos pos = parent.getScreenHandler().getBlockPos();
                    ClientPlayNetworking.send(new SetPricePayload(pos, slotIndex, price));
                    this.client.setScreen(parent);
                }
            } catch (NumberFormatException e) {
                // Invalid price
            }
        }).dimensions(this.width / 2 - 50, this.height / 2 + 15, 100, 20).build());
        
        this.addDrawableChild(ButtonWidget.builder(Text.literal("Cancel"), button -> {
            this.client.setScreen(parent);
        }).dimensions(this.width / 2 - 50, this.height / 2 + 40, 100, 20).build());
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        this.renderBackground(context, mouseX, mouseY, delta);
        context.drawCenteredTextWithShadow(this.textRenderer, this.title, this.width / 2, this.height / 2 - 30, 0xFFFFFF);
        super.render(context, mouseX, mouseY, delta);
    }
    
    @Override
    public void close() {
        this.client.setScreen(parent);
    }
}
