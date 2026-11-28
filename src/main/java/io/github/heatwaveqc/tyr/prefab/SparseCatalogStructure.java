package io.github.heatwaveqc.tyr.prefab;

import com.prefab.structures.base.Structure;
import com.prefab.structures.config.StructureConfiguration;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import java.util.HashSet;
import java.util.Set;

/** Native Structure hooks only: clearing sparse templates must not erase omitted terrain. */
public final class SparseCatalogStructure extends Structure {
    private transient Set<BlockPos> authored = Set.of();
    @Override
    protected boolean BeforeBuilding(StructureConfiguration config, Level level, BlockPos origin, Player player) {
        var direction = getClearSpace().getShape().getDirection();
        Set<BlockPos> positions = new HashSet<>();
        for (var b : getBlocks()) {
            positions.add(b.getStartingPosition().getRelativePosition(origin, direction, config.houseFacing));
            if (b.getSubBlock() != null)
                positions.add(b.getSubBlock().getStartingPosition().getRelativePosition(origin, direction, config.houseFacing));
        }
        authored = positions;
        return super.BeforeBuilding(config, level, origin, player);
    }
    @Override
    protected Boolean BlockShouldBeClearedDuringConstruction(StructureConfiguration config, Level level, BlockPos origin, BlockPos position) {
        return authored.contains(position) && super.BlockShouldBeClearedDuringConstruction(config, level, origin, position);
    }
}
