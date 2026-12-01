package io.github.heatwaveqc.tyr.prefab.mixin;
import com.prefab.config.ModConfiguration;
import com.prefab.structures.base.BuildingMethods;
import io.github.heatwaveqc.tyr.prefab.NativeMineShaft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
@Mixin(value=BuildingMethods.class,remap=false)
public abstract class BuildingMethodsMixin {
    @Redirect(method="PlaceMineShaft",at=@At(value="FIELD",target="Lcom/prefab/config/ModConfiguration;includeMineshaftChest:Z",opcode=180))
    private static boolean tyrPrefab$shaftChest(ModConfiguration config) {
        return NativeMineShaft.chestEnabled(config.includeMineshaftChest);
    }
}
