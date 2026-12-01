package io.github.zforgo.firqua.assets;

import java.lang.reflect.Modifier;
import java.util.Arrays;
import java.util.Collections;
import java.util.EnumSet;
import java.util.Set;
import java.util.stream.Collectors;

import jakarta.persistence.Entity;

public enum AssetType {

    SOS(SosAsset.class),
    METEO(MeteoAsset.class);

    private final Class<? extends Asset> entityClass;
    private final boolean ipAddressAware;

    AssetType(Class<? extends Asset> entityClass) {
        if (Modifier.isAbstract(entityClass.getModifiers())) {
            throw new IllegalArgumentException(name() + ": " + entityClass.getName() + " is abstract");
        }
        if (!entityClass.isAnnotationPresent(Entity.class)) {
            throw new IllegalArgumentException(name() + ": " + entityClass.getName() + " is not an @Entity");
        }
        this.entityClass = entityClass;
        this.ipAddressAware = IpAddressAware.class.isAssignableFrom(entityClass);
    }

    public static final Set<AssetType> IP_ADDRESS_AWARE = Collections.unmodifiableSet(
            Arrays.stream(values())
                    .filter(t -> t.ipAddressAware)
                    .collect(Collectors.toCollection(() -> EnumSet.noneOf(AssetType.class)))
    );

    public Class<? extends Asset> entityClass() {
        return entityClass;
    }
}
