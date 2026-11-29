package io.github.heatwaveqc.tyr.prefab.mixin;
import com.prefab.gui.controls.ExtendedButton;
import com.prefab.gui.controls.GuiCheckBox;
import com.prefab.gui.GuiUtils;
import com.prefab.structures.base.Structure;
import com.prefab.structures.config.HouseConfiguration;
import com.prefab.structures.config.HouseConfiguration.HouseStyle;
import com.prefab.structures.gui.GuiHouse;
import com.prefab.structures.gui.GuiStructure;
import com.prefab.structures.predefined.StructureHouse;
import io.github.heatwaveqc.tyr.prefab.*;
import java.util.*;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;

@Mixin(value=GuiHouse.class,remap=false)
public abstract class GuiHouseMixin extends GuiStructure {
    protected GuiHouseMixin(){super("Tyr Prefab");}
    @Shadow private ExtendedButton btnHouseStyle,btnGlassColor,btnBedColor;
    @Shadow private GuiCheckBox btnAddChest,btnAddChestContents,btnAddMineShaft;
    @Shadow private HouseConfiguration specificConfiguration;
    @Shadow private ArrayList<HouseStyle> availableHouseStyles;
    @Unique private HouseSelection tyrPrefab$selection(){return (HouseSelection)(Object)specificConfiguration;}
    @Inject(method="Initialize",at=@At("RETURN"))
    private void tyrPrefab$restore(CallbackInfo ci){
        if(btnHouseStyle==null || specificConfiguration==null || availableHouseStyles==null || availableHouseStyles.isEmpty())return;
        HouseSelection s=tyrPrefab$selection();
        HouseCatalog.Entry entry=HouseCatalog.find(s.tyrPrefab$id(),s.tyrPrefab$digest());
        if(entry!=null)tyrPrefab$set(entry);else s.tyrPrefab$select("","");
    }
    // Native layout only omits the style row if the stock list has exactly one item.
    @Redirect(method="Initialize",at=@At(value="INVOKE",target="Ljava/util/ArrayList;size()I",ordinal=1))
    private int tyrPrefab$layout(ArrayList<?> stock){return stock.size()+HouseCatalog.entries().size();}
    @Redirect(method="postButtonRender",at=@At(value="INVOKE",target="Ljava/util/ArrayList;size()I",ordinal=0))
    private int tyrPrefab$labelLayout(ArrayList<?> stock){return stock.size()+HouseCatalog.entries().size();}
    @Inject(method="buttonClicked",at=@At("HEAD"),cancellable=true)
    private void tyrPrefab$cycle(AbstractButton button,CallbackInfo ci){
        if(button!=btnHouseStyle || availableHouseStyles.isEmpty())return;
        List<HouseCatalog.Entry> entries=HouseCatalog.entries();
        if(entries.isEmpty())return;
        HouseSelection s=tyrPrefab$selection();
        if(s.tyrPrefab$id().isEmpty()){
            if(specificConfiguration.houseStyle!=availableHouseStyles.getLast())return;
            tyrPrefab$set(entries.getFirst());
        }else{
            int index=-1;
            for(int i=0;i<entries.size();i++)if(entries.get(i).metadata().id().equals(s.tyrPrefab$id()))index=i;
            if(index>=0 && index+1<entries.size())tyrPrefab$set(entries.get(index+1));
            else tyrPrefab$stock();
        }
        ci.cancel();
    }
    @Unique private void tyrPrefab$set(HouseCatalog.Entry entry){
        Structure preview;
        try { preview=entry.freshStructure(); }
        catch(RuntimeException e){TyrPrefab.LOGGER.warn("Invalid house preview",e);tyrPrefab$stock();return;}
        tyrPrefab$selection().tyrPrefab$select(entry.metadata().id(),entry.metadata().sha256());
        selectedStructure=preview;
        btnHouseStyle.setMessage(Component.literal(entry.metadata().name()));
        tyrPrefab$authoredControls(false);
        if(btnAddMineShaft!=null) {
            btnAddMineShaft.active=entry.metadata().mineShaft()!=null;
            if(!btnAddMineShaft.active) btnAddMineShaft.setIsChecked(false);
        }
    }
    @Unique private void tyrPrefab$stock(){
        tyrPrefab$selection().tyrPrefab$select("","");
        specificConfiguration.houseStyle=availableHouseStyles.getFirst();
        selectedStructure=Structure.CreateInstance(specificConfiguration.houseStyle.getStructureLocation(),StructureHouse.class);
        GuiUtils.setButtonText(btnHouseStyle,specificConfiguration.houseStyle.getDisplayName());
        tyrPrefab$authoredControls(true);
    }
    @Unique private void tyrPrefab$authoredControls(boolean active){
        if(btnGlassColor!=null)btnGlassColor.active=active;
        if(btnBedColor!=null)btnBedColor.active=active;
        if(btnAddChest!=null)btnAddChest.active=active;
        if(btnAddChestContents!=null)btnAddChestContents.active=active;
        if(btnAddMineShaft!=null)btnAddMineShaft.active=active;
    }
    @Redirect(method="preButtonRender",at=@At(value="INVOKE",target="Lcom/prefab/structures/config/HouseConfiguration$HouseStyle;getHousePicture()Lnet/minecraft/resources/ResourceLocation;"))
    private ResourceLocation tyrPrefab$picture(HouseStyle stock){
        HouseSelection s=tyrPrefab$selection();
        HouseCatalog.Entry entry=HouseCatalog.find(s.tyrPrefab$id(),s.tyrPrefab$digest());
        return entry==null?stock.getHousePicture():ResourceLocation.parse(entry.metadata().picture());
    }
}
