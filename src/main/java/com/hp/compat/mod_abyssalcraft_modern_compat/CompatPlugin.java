package com.hp.compat.mod_abyssalcraft_modern_compat;

import java.util.function.BiConsumer;

public interface CompatPlugin {
    boolean canLoad();
    default void preInit(BiConsumer<String,Object> messages) {}
    default void init(BiConsumer<String,Object> messages) {}
    default void postInit(BiConsumer<String,Object> messages) {}
}
