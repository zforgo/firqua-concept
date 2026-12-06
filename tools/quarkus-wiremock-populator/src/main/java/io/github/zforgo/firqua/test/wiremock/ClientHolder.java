package io.github.zforgo.firqua.test.wiremock;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import com.github.tomakehurst.wiremock.client.WireMock;

class ClientHolder {

    private record Description(Class<?> cls, List<WireMock> clients) {}

    private static final Set<Description> STORE = ConcurrentHashMap.newKeySet();

    public static void store(Class<?> cls, List<WireMock> instances) {
        STORE.add(new Description(cls, instances));
    }

    public static Optional<List<WireMock>> clients(Class<?> cls) {
        return STORE.stream()
                .filter(d -> d.cls.equals(cls))
                .findFirst()
                .map(Description::clients);
    }
}
