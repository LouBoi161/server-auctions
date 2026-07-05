package com.shopmod.network;

import com.shopmod.ShopMod;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;

public record SetPricePayload(BlockPos pos, int slot, double price) implements CustomPayload {
    public static final CustomPayload.Id<SetPricePayload> ID = new CustomPayload.Id<>(Identifier.of(ShopMod.MOD_ID, "set_price"));
    
    public static final PacketCodec<RegistryByteBuf, SetPricePayload> CODEC = PacketCodec.tuple(
            BlockPos.PACKET_CODEC, SetPricePayload::pos,
            PacketCodecs.INTEGER, SetPricePayload::slot,
            PacketCodecs.DOUBLE, SetPricePayload::price,
            SetPricePayload::new
    );

    @Override
    public Id<? extends CustomPayload> getId() {
        return ID;
    }
}
