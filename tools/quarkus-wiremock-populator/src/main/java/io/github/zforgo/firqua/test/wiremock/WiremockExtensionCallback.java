package io.github.zforgo.firqua.test.wiremock;

import java.util.List;
import java.util.ServiceLoader;

import org.junit.platform.commons.util.ClassLoaderUtils;
import org.junit.platform.commons.util.ReflectionUtils;

import com.github.tomakehurst.wiremock.client.WireMock;

import io.quarkiverse.wiremock.devservice.ConnectWireMock;
import io.quarkus.arc.Subclass;
import io.quarkus.test.junit.callback.QuarkusTestAfterConstructCallback;
import io.quarkus.test.junit.callback.QuarkusTestBeforeEachCallback;
import io.quarkus.test.junit.callback.QuarkusTestBeforeTestExecutionCallback;
import io.quarkus.test.junit.callback.QuarkusTestMethodContext;

import static org.junit.platform.commons.util.ReflectionUtils.HierarchyTraversalMode.TOP_DOWN;

public class WiremockExtensionCallback
        implements QuarkusTestAfterConstructCallback, QuarkusTestBeforeEachCallback, QuarkusTestBeforeTestExecutionCallback {

    @Override
    public void afterConstruct(Object testInstance) {
        var testClass = testClassOf(testInstance);
        if (
            !(testClass.isAnnotationPresent(ConnectWireMock.class) || testClass.isAnnotationPresent(ConnectWireMock.List.class))
        ) {
            return;
        }
        var mocks = ReflectionUtils.findFields(
                testClass, f -> WireMock.class.equals(f.getType()), TOP_DOWN
        )
                .stream()
                .map(
                        f -> ReflectionUtils.tryToReadFieldValue(f, testInstance)
                                .andThenTry(o -> (WireMock) o)
                                .getOrThrow(e -> new IllegalStateException("Couldn't access WireMock instance", e))
                )
                .toList();
        if (!mocks.isEmpty()) {
            ClientHolder.store(testClass, mocks);
        }
    }

    @Override
    public void beforeEach(QuarkusTestMethodContext context) {
        var testClass = testClassOf(context.getTestInstance());
        ClientHolder.clients(testClass).ifPresent(WiremockExtensionCallback::resetAll);
    }

    @Override
    public void beforeTestExecution(QuarkusTestMethodContext context) {
        var testClass = testClassOf(context.getTestInstance());
        ClientHolder.clients(testClass).ifPresent(
                clients -> {
                    var populator = MappingPopulator.composite(loadPopulators());
                    clients.forEach(client -> populateClient(client, populator, testClass, context));
                }
        );
    }

    private static Class<?> testClassOf(Object testInstance) {
        var testClass = testInstance.getClass();
        return testInstance instanceof Subclass ? testClass.getSuperclass() : testClass;
    }

    private static List<MappingPopulator> loadPopulators() {
        return ServiceLoader.load(MappingPopulator.class, ClassLoaderUtils.getDefaultClassLoader())
                .stream()
                .map(ServiceLoader.Provider::get)
                .toList();
    }

    private static void resetAll(List<WireMock> clients) {
        clients.forEach(wiremock -> {
            wiremock.resetToDefaultMappings();
            wiremock.resetRequests();
        });
    }

    private static void populateClient(
            WireMock client, MappingPopulator populator, Class<?> testClass, QuarkusTestMethodContext context
    ) {
        client.allStubMappings().getMappings().forEach(m -> {
            populator.populate(m, testClass, context);
            client.removeStubMapping(m);
            client.register(m);
        });
    }
}
