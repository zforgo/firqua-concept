package io.github.zforgo.firqua.test.wiremock;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import com.github.tomakehurst.wiremock.stubbing.StubMapping;

import io.quarkus.test.junit.callback.QuarkusTestMethodContext;

public class RecordingPopulator implements MappingPopulator {

    record Invocation(StubMapping mapping, Class<?> testClass, QuarkusTestMethodContext context) {}

    static final List<Invocation> INVOCATIONS = new CopyOnWriteArrayList<>();

    @Override
    public void populate(StubMapping mapping, Class<?> testClass, QuarkusTestMethodContext context) {
        INVOCATIONS.add(new Invocation(mapping, testClass, context));
    }
}
