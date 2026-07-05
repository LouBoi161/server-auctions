package com.shopmod.block.screen;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.Uuids;

import java.util.UUID;

/**
 * Data sent from server to client when opening the AuctionBlock screen.
 * Contains the block position, owner UUID, and owner username.
 */
public record AuctionBlockData(BlockPos pos, UUID ownerUuid, String ownerName) {
    public static final PacketCodec<RegistryByteBuf, AuctionBlockData> PACKET_CODEC = PacketCodec.tuple(
            BlockPos.PACKET_CODEC, AuctionBlockData::pos,
            Uuids.PACKET_CODEC, AuctionBlockData::ownerUuid,
            PacketCodecs.STRING, AuctionBlockData::ownerName,
            AuctionBlockData::new
    );
}
