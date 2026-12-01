package io.github.heatwaveqc.tyr.prefab;

import com.prefab.PrefabBase;
import com.prefab.structures.base.*;
import com.prefab.structures.config.HouseConfiguration;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.entity.LivingEntity;

/** Geometry and permission preflight only. Prefab owns every shaft world write. */
public record NativeMineShaft(BlockPos hatch, BlockPos bottomLadder, Direction facing, boolean includeChest) {
    private static final ThreadLocal<Boolean> CHEST = new ThreadLocal<>();
    public static boolean chestEnabled(boolean nativeValue) {
        Boolean choice=CHEST.get();
        return nativeValue && (choice==null || choice);
    }
    private static BlockPos transform(int[] delta,BlockPos origin,Direction authored,Direction facing) {
        PositionOffset p=new PositionOffset();
        p.setWestOffset(Math.max(delta[0],0));p.setEastOffset(Math.max(-delta[0],0));
        p.setNorthOffset(Math.max(delta[2],0));p.setSouthOffset(Math.max(-delta[2],0));
        p.setHeightOffset(delta[1]);
        return p.getRelativePosition(origin,authored,facing);
    }
    public static NativeMineShaft resolve(CatalogManifest.MineShaft spec,Structure structure,HouseConfiguration config,
                                          ServerLevel level,BlockPos origin,ServerPlayer player,PlacementProtection protection) {
        if (!config.addMineShaft || spec==null) return null;
        if (!PrefabBase.serverConfiguration.starterHouseOptions.addMineshaft)
            throw new IllegalArgumentException("Native mineshaft option disabled by server");
        Direction authored=structure.getClearSpace().getShape().getDirection();
        Direction face=Direction.byName(spec.ladderFacing());
        BlockPos hatch=transform(spec.hatch(),origin,authored,config.houseFacing);
        BlockPos ladder=transform(spec.bottomLadder(),origin,authored,config.houseFacing);
        BlockPos vector=transform(new int[]{face.getStepX(),0,face.getStepZ()},BlockPos.ZERO,authored,config.houseFacing);
        Direction rotated=Direction.fromDelta(vector.getX(),0,vector.getZ());
        if (rotated==null) throw new IllegalArgumentException("Invalid rotated ladder direction");
        // Verify metadata refers to authored shaft rather than arbitrary world positions.
        boolean hatchFound=false,ladderFound=false;
        for (BuildBlock b:structure.getBlocks()) {
            BlockPos pos=b.getStartingPosition().getRelativePosition(origin,authored,config.houseFacing);
            if (pos.equals(hatch) && b.getResourceLocation().getPath().endsWith("trapdoor")) hatchFound=true;
            if (pos.equals(ladder) && b.getResourceLocation().toString().equals("minecraft:ladder")
                && b.getProperty("facing")!=null && b.getProperty("facing").getValue().equals(spec.ladderFacing())) ladderFound=true;
        }
        if (!hatchFound || !ladderFound) throw new IllegalArgumentException("No authored shaft hatch/ladder");
        BlockPos start=ladder.below();
        int bottom=level.getMinBuildHeight()+21;
        if (start.getY()<bottom+6) throw new IllegalArgumentException("Site too low for native mineshaft");
        // Native ladder walls/torch alcoves fit radius 2; chamber reaches radius 3.
        // Union the conservative horizontal footprint with the house's chunk check.
        BlockPos low=new BlockPos(start.getX()-3,bottom-1,start.getZ()-3);
        BlockPos high=new BlockPos(start.getX()+3,start.getY(),start.getZ()+3);
        protection.check(player,level,low,high);
        // Preserve containers and unbreakable blocks even for creative placement.
        for (BlockPos p:BlockPos.betweenClosed(low,high)) {
            if (level.getBlockEntity(p)!=null || level.getBlockState(p).getDestroySpeed(level,p)<0)
                throw new IllegalArgumentException("Existing container or unbreakable block in shaft footprint");
        }
        if (!level.getEntitiesOfClass(LivingEntity.class,new AABB(low.getX(),low.getY(),low.getZ(),
                high.getX()+1,high.getY()+1,high.getZ()+1),LivingEntity::isAlive).isEmpty())
            throw new IllegalArgumentException("Living entity in shaft footprint");
        if (BuildingMethods.CheckBuildSpaceForAllowedBlockReplacement(level,low,high,player).allowedToReplace!=ReplacementResultType.ALLOWED)
            throw new IllegalArgumentException("Native shaft replacement check denied");
        return new NativeMineShaft(hatch,ladder,rotated,spec.includeChest());
    }
    public void build(ServerLevel level) {
        if (!(level.getBlockState(hatch).getBlock() instanceof TrapDoorBlock)
            || !level.getBlockState(bottomLadder).is(Blocks.LADDER)
            || level.getBlockState(bottomLadder).getValue(LadderBlock.FACING)!=facing)
            throw new IllegalStateException("Native house did not place the authored hatch and ladder");
        CHEST.set(includeChest);
        try {
            BuildingMethods.PlaceMineShaft(level,bottomLadder.below(),facing,true);
        } finally { CHEST.remove(); }
        if (!level.getBlockState(bottomLadder.below()).is(Blocks.LADDER))
            throw new IllegalStateException("Native shaft connection missing");
    }
}
