package io.github.heatwaveqc.tyr.prefab;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class CatalogManifestTest {
    private static final String HOUSE="{\"id\":\"pack:house\",\"name\":\"House\",\"file\":\"house.gz\",\"sha256\":\""+"a".repeat(64)+"\",\"picture\":\"pack:textures/house.png\"}";
    private String catalog(String entries){return "{\"schema\":1,\"houses\":["+entries+"]}";}
    @Test void acceptsNamespacedEntry(){assertEquals("pack:house",CatalogManifest.parse(catalog(HOUSE)).getFirst().id());}
    @Test void permitsEmpty(){assertTrue(CatalogManifest.parse(catalog("")).isEmpty());}
    @Test void rejectsTraversal(){assertThrows(IllegalArgumentException.class,()->CatalogManifest.parse(catalog(HOUSE.replace("house.gz","../house.gz"))));}
    @Test void rejectsDuplicate(){assertThrows(IllegalArgumentException.class,()->CatalogManifest.parse(catalog(HOUSE+","+HOUSE)));}
    @Test void rejectsInvalidHash(){assertThrows(IllegalArgumentException.class,()->CatalogManifest.parse(catalog(HOUSE.replace("a".repeat(64),"bad"))));}
}
