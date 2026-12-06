package io.github.zforgo.firqua.test.wiremock;

import java.util.List;

import com.github.tomakehurst.wiremock.stubbing.StubMapping;

import io.quarkus.test.junit.callback.QuarkusTestMethodContext;

public interface MappingPopulator {

    void populate(StubMapping mapping, Class<?> testClass, QuarkusTestMethodContext context);

    static MappingPopulator composite(List<MappingPopulator> populators) {
        return (mapping, testClass, context) -> populators.forEach(p -> p.populate(mapping, testClass, context));
    }
}
