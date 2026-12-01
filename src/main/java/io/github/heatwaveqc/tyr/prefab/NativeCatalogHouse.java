package io.github.heatwaveqc.tyr.prefab;

import com.prefab.ModRegistryBase;
import com.prefab.structures.base.*;
import com.prefab.structures.config.StructureConfiguration;
import com.prefab.structures.config.HouseConfiguration;
import com.prefab.structures.predefined.StructureHouse;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

/**
 * Adapts authored Prefab Structure data to the stock HouseConfiguration return contract.
 * No world writes here: the stock Structure engine owns actual construction.
 */
public final class NativeCatalogHouse extends StructureHouse {
    private final Structure delegate;
    private final CatalogManifest.House metadata;
    public NativeCatalogHouse(HouseCatalog.Entry entry) { delegate = entry.freshStructure(); metadata=entry.metadata(); }
    @Override
    public boolean BuildStructure(StructureConfiguration config, ServerLevel level, BlockPos origin, Player player) {
        NativeMineShaft shaft;
        try {
            if (!(player instanceof ServerPlayer sp) || sp.isSpectator() || sp.serverLevel() != level
                || origin == null || config.houseFacing == null || !config.houseFacing.getAxis().isHorizontal()
                || player.distanceToSqr(origin.getX()+0.5, origin.getY()+0.5, origin.getZ()+0.5) > 64
                || (player.getMainHandItem().getItem() != ModRegistryBase.House
                    && player.getOffhandItem().getItem() != ModRegistryBase.House))
                return reject(player, "Hold a Starter House and select a nearby build site.");
            PlacementProtection protection=new PlacementProtection();
            validate(delegate, config, level, origin,sp,protection);
            if (!(config instanceof HouseConfiguration house)) return reject(player,"Invalid native house configuration.");
            shaft=NativeMineShaft.resolve(metadata.mineShaft(),delegate,house,level,origin,sp,protection);
        } catch (RuntimeException ex) {
            TyrPrefab.LOGGER.warn("Rejected native house before construction", ex);
            return reject(player, "Cannot build: " + ex.getMessage());
        }
        // Native synchronous BuildStructure does its own replacement/protection checks,
        // clear space, rotation, block processing and tile entity initialization.
        try {
            if (!delegate.BuildStructure(config, level, origin, player)) return false;
            if (shaft!=null) shaft.build(level);
            return true;
        } catch (RuntimeException ex) {
            // Native core can partially mutate before failing. Consume the item
            // through its ordinary success transaction; never issue an automatic retry.
            TyrPrefab.LOGGER.error("Native house/shaft interrupted; review world before recovery",ex);
            player.sendSystemMessage(Component.literal("[Tyr Prefab] Construction interrupted; item spent for safe recovery. Contact an operator."));
            return true;
        }
    }
    private static boolean reject(Player player, String reason) {
        player.sendSystemMessage(Component.literal("[Tyr Prefab] " + reason));
        return false;
    }
    private static void validate(Structure structure, StructureConfiguration config, ServerLevel level, BlockPos origin,ServerPlayer player,PlacementProtection protection) {
        BuildClear clear = structure.getClearSpace();
        BuildShape shape = clear.getShape();
        Direction authored = shape.getDirection(), facing = config.houseFacing;
        int w=shape.getWidth(), l=shape.getLength(), h=shape.getHeight();
        if (authored == null || !authored.getAxis().isHorizontal() || w<1 || l<1 || h<0
            || w>128 || l>128 || h>192 || (long)w*l*(h+1)>500000
            || structure.getBlocks()==null || structure.getBlocks().isEmpty() || structure.getBlocks().size()>500000
            || structure.tileEntities==null || structure.entities==null || !structure.entities.isEmpty())
            throw new IllegalArgumentException("Unsupported house footprint or entities");
        // Same corners as the pinned native Structure.BuildStructure.
        checkOffset(clear.getStartingPosition());
        BlockPos a = clear.getStartingPosition().getRelativePosition(origin, authored, facing);
        BlockPos b = a.relative(facing.getCounterClockWise(),w-1)
            .relative(facing.getOpposite(),l-1).above(h);
        BlockPos min = new BlockPos(Math.min(a.getX(),b.getX()),Math.min(a.getY(),b.getY()),Math.min(a.getZ(),b.getZ()));
        BlockPos max = new BlockPos(Math.max(a.getX(),b.getX()),Math.max(a.getY(),b.getY()),Math.max(a.getZ(),b.getZ()));
        protection.check(player,level,min,max);
        // Existing block entities are not construction material, even in a claim you own.
        for (BlockPos p:BlockPos.betweenClosed(min,max)) {
            if (level.getBlockEntity(p)!=null || level.getBlockState(p).getDestroySpeed(level,p)<0)
                throw new IllegalArgumentException("Container or unbreakable block in house footprint at "+p.toShortString());
        }
        for (BuildBlock block: structure.getBlocks()) {
            checkBlock(block, origin, authored, facing, min,max);
            if (block.getSubBlock()!=null) checkBlock(block.getSubBlock(), origin,authored,facing,min,max);
        }
        for (BuildTileEntity tile: structure.tileEntities)
            checkPosition(tile.getStartingPosition(),origin,authored,facing,min,max);
    }
    private static void checkOffset(PositionOffset p) {
        if (p==null || p.getEastOffset()<0 || p.getWestOffset()<0 || p.getNorthOffset()<0 || p.getSouthOffset()<0
            || p.getEastOffset()>256 || p.getWestOffset()>256 || p.getNorthOffset()>256 || p.getSouthOffset()>256
            || p.getHeightOffset() < -256 || p.getHeightOffset()>256)
            throw new IllegalArgumentException("Invalid offset");
    }
    private static void checkBlock(BuildBlock block, BlockPos origin,Direction authored,Direction facing,BlockPos min,BlockPos max) {
        if (block==null || !BuiltInRegistries.BLOCK.containsKey(block.getResourceLocation()))
            throw new IllegalArgumentException("Missing block");
        checkPosition(block.getStartingPosition(),origin,authored,facing,min,max);
    }
    private static void checkPosition(PositionOffset offset,BlockPos origin,Direction authored,Direction facing,BlockPos min,BlockPos max) {
        checkOffset(offset);
        BlockPos p=offset.getRelativePosition(origin,authored,facing);
        if(p.getX()<min.getX() || p.getX()>max.getX() || p.getY()<min.getY() || p.getY()>max.getY()
            || p.getZ()<min.getZ() || p.getZ()>max.getZ()) throw new IllegalArgumentException("Block outside native clear bounds");
    }
}
