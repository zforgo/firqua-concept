package io.github.zforgo.firqua.test.wiremock.populator;

import java.util.List;

import com.github.tomakehurst.wiremock.stubbing.StubMapping;

import io.quarkus.test.junit.callback.QuarkusTestMethodContext;

import io.github.zforgo.firqua.test.wiremock.MappingPopulator;

abstract class PopulatorTestBase {

    protected abstract MappingPopulator populator();

    protected void populate(StubMapping mapping, Class<?> testClass, String methodName) throws NoSuchMethodException {
        var method = testClass.getDeclaredMethod(methodName);
        populator().populate(mapping, testClass, new QuarkusTestMethodContext(null, List.of(), method, null));
    }
}
