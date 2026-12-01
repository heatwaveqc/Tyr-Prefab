package io.github.heatwaveqc.tyr.prefab.mixin;
import com.prefab.structures.base.Structure;
import com.prefab.ModRegistryBase;
import net.minecraft.server.level.ServerPlayer;
import com.prefab.structures.config.HouseConfiguration;
import com.prefab.structures.predefined.StructureHouse;
import io.github.heatwaveqc.tyr.prefab.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;

@Mixin(value=HouseConfiguration.class, remap=false)
public abstract class HouseConfigurationMixin implements HouseSelection {
    @Unique private String tyrPrefab$houseId="";
    @Unique private String tyrPrefab$houseHash="";
    @Override public String tyrPrefab$id(){return tyrPrefab$houseId;}
    @Override public String tyrPrefab$digest(){return tyrPrefab$houseHash;}
    @Override public void tyrPrefab$select(String id,String hash){tyrPrefab$houseId=id;tyrPrefab$houseHash=hash;}
    @Inject(method="WriteToCompoundTag",at=@At("RETURN"))
    private void tyrPrefab$write(CallbackInfoReturnable<CompoundTag> cir){
        if(!tyrPrefab$houseId.isEmpty()){
            cir.getReturnValue().putString("tyr_prefab_house",tyrPrefab$houseId);
            cir.getReturnValue().putString("tyr_prefab_digest",tyrPrefab$houseHash);
        }
    }
    @Inject(method="ReadFromCompoundTag(Lnet/minecraft/nbt/CompoundTag;)Lcom/prefab/structures/config/HouseConfiguration;",at=@At("RETURN"))
    private void tyrPrefab$read(CompoundTag tag,CallbackInfoReturnable<HouseConfiguration> cir){
        if(tag!=null && cir.getReturnValue()!=null && (tag.contains("tyr_prefab_house") || tag.contains("tyr_prefab_digest"))){
            String id=tag.getString("tyr_prefab_house");
            ((HouseSelection)(Object)cir.getReturnValue()).tyrPrefab$select(id.isEmpty()?"!":id,tag.getString("tyr_prefab_digest"));
        }
    }
    @Inject(method="ConfigurationSpecificBuildStructure",at=@At("HEAD"),cancellable=true)
    private void tyrPrefab$guard(Player player,ServerLevel level,BlockPos pos,CallbackInfo ci){
        // The native success handler shrinks whichever hand it resolves, so
        // protect both stock and catalog requests against empty-hand/replayed packets.
        if (!(player instanceof ServerPlayer sp) || sp.isSpectator() || sp.serverLevel()!=level
            || !sp.getServer().isSameThread() || pos==null
            || sp.distanceToSqr(pos.getX()+0.5,pos.getY()+0.5,pos.getZ()+0.5)>64
            || (sp.getMainHandItem().getItem()!=ModRegistryBase.House && sp.getOffhandItem().getItem()!=ModRegistryBase.House)) {
            player.sendSystemMessage(Component.literal("[Tyr Prefab] Hold a Starter House near the selected site."));
            ci.cancel(); return;
        }
        ItemStack held=sp.getMainHandItem().getItem()==ModRegistryBase.House ? sp.getMainHandItem() : sp.getOffhandItem();
        CustomData custom=held.get(DataComponents.CUSTOM_DATA);
        if(custom!=null) {
            CompoundTag tag=custom.copyTag();
            if(tag.contains("tyr_prefab_reward_owner") &&
                (!tag.hasUUID("tyr_prefab_reward_owner") || !sp.getUUID().equals(tag.getUUID("tyr_prefab_reward_owner")))) {
                player.sendSystemMessage(Component.literal("[Tyr Prefab] This personal Starter House reward belongs to another player."));
                ci.cancel(); return;
            }
        }
        if(!tyrPrefab$houseId.isEmpty() && HouseCatalog.find(tyrPrefab$houseId,tyrPrefab$houseHash)==null){
            player.sendSystemMessage(Component.literal("[Tyr Prefab] House unavailable or catalog version mismatch."));
            ci.cancel();
        }
    }
    @Redirect(method="ConfigurationSpecificBuildStructure",at=@At(value="INVOKE",target="Lcom/prefab/structures/predefined/StructureHouse;CreateInstance(Ljava/lang/String;Ljava/lang/Class;)Lcom/prefab/structures/base/Structure;"))
    private Structure tyrPrefab$resolve(String resource,Class<? extends Structure> type){
        if(tyrPrefab$houseId.isEmpty())return Structure.CreateInstance(resource,type);
        return new NativeCatalogHouse(HouseCatalog.find(tyrPrefab$houseId,tyrPrefab$houseHash));
    }
}
