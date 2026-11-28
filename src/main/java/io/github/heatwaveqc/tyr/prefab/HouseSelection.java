package io.github.heatwaveqc.tyr.prefab;
/** Extra data on the native configuration, not an enum ordinal or a file path. */
public interface HouseSelection {
    String tyrPrefab$id();
    String tyrPrefab$digest();
    void tyrPrefab$select(String id, String digest);
}
