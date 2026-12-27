package com.neighborsbear.colonydynasty.platform;

import net.minecraft.resources.ResourceLocation;

/** ResourceLocation을 만드는 방법이 마인크래프트 버전마다 다르다. */
public final class Ids {
    private Ids() {
    }

    public static ResourceLocation of(String namespace, String path) {
        return ResourceLocation.fromNamespaceAndPath(namespace, path);
    }
}
