package io.github.heatwaveqc.tyr.prefab;

import java.util.HashSet;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.neoforged.fml.ModList;

/** Native Prefab checks non-air blocks; FTB Chunks also protects empty space. */
public final class PlacementProtection {
    private final Set<Long> checkedChunks = new HashSet<>();
    public void check(ServerPlayer player, ServerLevel level, BlockPos min, BlockPos max) {
        if (min.getY()<level.getMinBuildHeight() || max.getY()>=level.getMaxBuildHeight()
            || !level.getWorldBorder().isWithinBounds(min) || !level.getWorldBorder().isWithinBounds(max)
            || !level.hasChunksAt(min,max)) throw new IllegalArgumentException("Unloaded or out-of-world footprint");
        for (int cx=Math.floorDiv(min.getX(),16);cx<=Math.floorDiv(max.getX(),16);cx++)
            for (int cz=Math.floorDiv(min.getZ(),16);cz<=Math.floorDiv(max.getZ(),16);cz++) {
                long key=((long)cx<<32) ^ (cz & 0xffffffffL);
                if (!checkedChunks.add(key)) continue;
                BlockPos sample=new BlockPos(Math.max(min.getX(),cx*16),min.getY(),Math.max(min.getZ(),cz*16));
                if (!claimAllows(player,sample)) throw new IllegalArgumentException("Protected chunk "+cx+","+cz);
            }
    }
    private static boolean claimAllows(ServerPlayer player, BlockPos pos) {
        if (!ModList.get().isLoaded("ftbchunks")) return true;
        try {
            Class<?> api=Class.forName("dev.ftb.mods.ftbchunks.api.FTBChunksAPI");
            Object instance=api.getMethod("api").invoke(null);
            Object manager=Class.forName("dev.ftb.mods.ftbchunks.api.FTBChunksAPI$API").getMethod("getManager").invoke(instance);
            Class<?> managerType=Class.forName("dev.ftb.mods.ftbchunks.api.ClaimedChunkManager");
            Class<?> protection=Class.forName("dev.ftb.mods.ftbchunks.api.Protection");
            Object edit=protection.getField("EDIT_BLOCK").get(null);
            return Boolean.FALSE.equals(managerType.getMethod("shouldPreventInteraction",Entity.class,InteractionHand.class,
                BlockPos.class,protection,Entity.class).invoke(manager,player,InteractionHand.MAIN_HAND,pos,edit,null));
        } catch (ReflectiveOperationException | RuntimeException ex) {
            TyrPrefab.LOGGER.warn("FTB Chunks claim API unavailable; refusing placement",ex);
            return false;
        }
    }
}
