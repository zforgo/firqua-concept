package io.github.zforgo.firqua.test.wiremock;

import java.lang.reflect.Method;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;

import com.github.tomakehurst.wiremock.admin.model.ListStubMappingsResult;
import com.github.tomakehurst.wiremock.client.WireMock;
import com.github.tomakehurst.wiremock.stubbing.StubMapping;

import io.quarkiverse.wiremock.devservice.ConnectWireMock;
import io.quarkus.arc.Subclass;
import io.quarkus.test.junit.callback.QuarkusTestMethodContext;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class WiremockExtensionCallbackTest {

    private final WiremockExtensionCallback callback = new WiremockExtensionCallback();

    @BeforeEach
    void clearRecordedInvocations() {
        RecordingPopulator.INVOCATIONS.clear();
    }

    @Nested
    @DisplayName("Without @ConnectWireMock the callback is skipped")
    class SkippedExecution {

        static class NotAnnotated {

            WireMock wireMock = mock(WireMock.class);
        }

        static class NotAnnotatedLifecycle {

            WireMock wireMock = mock(WireMock.class);
        }

        static class NotAnnotatedArcSubclass extends NotAnnotatedSuper implements Subclass {}

        static class NotAnnotatedSuper {

            WireMock wireMock = mock(WireMock.class);
        }

        static class NullClientField {

            @SuppressWarnings("unused")
            WireMock wireMock;
        }

        @Test
        @DisplayName("afterConstruct doesn't store WireMock clients and doesn't touch them")
        void afterConstructSkipped() {
            var instance = new NotAnnotated();

            callback.afterConstruct(instance);

            assertTrue(ClientHolder.clients(NotAnnotated.class).isEmpty());
            verifyNoInteractions(instance.wireMock);
        }

        @Test
        @DisplayName("Whole lifecycle (afterConstruct, beforeEach, beforeTestExecution) leaves clients untouched")
        void wholeLifecycleSkipped() throws Exception {
            var instance = new NotAnnotatedLifecycle();
            var context = contextOf(instance);

            callback.afterConstruct(instance);
            callback.beforeEach(context);
            callback.beforeTestExecution(context);

            assertAll(
                    () -> assertTrue(ClientHolder.clients(NotAnnotatedLifecycle.class).isEmpty()),
                    () -> verifyNoInteractions(instance.wireMock),
                    () -> assertTrue(RecordingPopulator.INVOCATIONS.isEmpty(), "No populator should be invoked")
            );
        }

        @Test
        @DisplayName("ArC subclass of a non-annotated test class is skipped as well")
        void arcSubclassSkipped() throws Exception {
            var instance = new NotAnnotatedArcSubclass();
            var context = contextOf(instance);

            callback.afterConstruct(instance);
            callback.beforeEach(context);
            callback.beforeTestExecution(context);

            assertAll(
                    () -> assertTrue(ClientHolder.clients(NotAnnotatedSuper.class).isEmpty()),
                    () -> assertTrue(ClientHolder.clients(NotAnnotatedArcSubclass.class).isEmpty()),
                    () -> verifyNoInteractions(instance.wireMock),
                    () -> assertTrue(RecordingPopulator.INVOCATIONS.isEmpty())
            );
        }

        @Test
        @DisplayName("Uninitialized WireMock field doesn't break a non-annotated test (fields aren't read)")
        void nullFieldIgnored() throws Exception {
            var instance = new NullClientField();
            var context = contextOf(instance);

            callback.afterConstruct(instance);
            callback.beforeEach(context);
            callback.beforeTestExecution(context);

            assertTrue(ClientHolder.clients(NullClientField.class).isEmpty());
        }
    }

    @Nested
    @DisplayName("With @ConnectWireMock")
    class ActiveExecution {

        static class Base {

            WireMock baseClient = mock(WireMock.class);
        }

        @ConnectWireMock
        static class StoreFixture extends Base {

            WireMock ownClient = mock(WireMock.class);

            @SuppressWarnings("unused")
            String notAClient = "ignored";
        }

        @ConnectWireMock
        static class NoClientFixture {

            @SuppressWarnings("unused")
            String notAClient = "ignored";
        }

        @ConnectWireMock
        static class NotConstructedFixture {

            WireMock wireMock = mock(WireMock.class);
        }

        @ConnectWireMock
        static class ResetFixture {

            WireMock first = mock(WireMock.class);
            WireMock second = mock(WireMock.class);
        }

        @ConnectWireMock
        static class PopulateFixture {

            WireMock wireMock = mock(WireMock.class);

            void testMethod() {
            }
        }

        @ConnectWireMock
        static class BodyFileFixture {

            WireMock wireMock = mock(WireMock.class);

            @BodyFile("response.json")
            void testMethod() {
            }
        }

        @ConnectWireMock
        @BodyFile("class.json")
        @ResponseParameter(key = "id", parameter = "1")
        @ResponseParameter(key = "name", parameter = "class-name")
        static class CombinedFixture {

            WireMock wireMock = mock(WireMock.class);

            @BodyFile("method.json")
            @ResponseParameter(key = "name", parameter = "method-name")
            @ResponseParameter(key = "extra", parameter = "x")
            void testMethod() {
            }
        }

        @ConnectWireMock
        static class ArcSuper {

            WireMock wireMock = mock(WireMock.class);
        }

        static class ArcSubclass extends ArcSuper implements Subclass {}

        @ConnectWireMock(restClient = "first")
        @ConnectWireMock(restClient = "second")
        static class RepeatedAnnotationFixture {

            @SuppressWarnings("unused")
            WireMock wireMock = mock(WireMock.class);
        }

        @Test
        @DisplayName("afterConstruct stores every WireMock field, inherited ones first")
        void storesClientsTopDown() {
            var instance = new StoreFixture();

            callback.afterConstruct(instance);

            var clients = ClientHolder.clients(StoreFixture.class).orElseThrow();
            assertAll(
                    () -> assertEquals(2, clients.size()),
                    () -> assertSame(instance.baseClient, clients.getFirst()),
                    () -> assertSame(instance.ownClient, clients.get(1))
            );
            verifyNoInteractions(instance.baseClient, instance.ownClient);
        }

        @Test
        @DisplayName("afterConstruct stores nothing when there is no WireMock field")
        void noClientField() {
            callback.afterConstruct(new NoClientFixture());

            assertTrue(ClientHolder.clients(NoClientFixture.class).isEmpty());
        }

        @Test
        @DisplayName("beforeEach / beforeTestExecution do nothing when afterConstruct didn't store clients")
        void notConstructed() throws Exception {
            var instance = new NotConstructedFixture();
            var context = contextOf(instance);

            callback.beforeEach(context);
            callback.beforeTestExecution(context);

            verifyNoInteractions(instance.wireMock);
            assertTrue(RecordingPopulator.INVOCATIONS.isEmpty());
        }

        @Test
        @DisplayName("beforeEach resets mappings and requests of every client")
        void resetsClients() throws Exception {
            var instance = new ResetFixture();
            callback.afterConstruct(instance);

            callback.beforeEach(contextOf(instance));

            for (var client : List.of(instance.first, instance.second)) {
                verify(client).resetToDefaultMappings();
                verify(client).resetRequests();
            }
        }

        @Test
        @DisplayName("beforeTestExecution runs populators then re-registers every mapping")
        void populatesMappings() throws Exception {
            var instance = new PopulateFixture();
            var first = get("/first").willReturn(aResponse().withStatus(200)).build();
            var second = get("/second").willReturn(aResponse().withStatus(204)).build();
            stubMappings(instance.wireMock, first, second);
            callback.afterConstruct(instance);
            var context = contextOf(instance, PopulateFixture.class.getDeclaredMethod("testMethod"));

            callback.beforeTestExecution(context);

            var invocations = RecordingPopulator.INVOCATIONS;
            assertAll(
                    () -> assertEquals(2, invocations.size()),
                    () -> assertSame(first, invocations.getFirst().mapping()),
                    () -> assertSame(second, invocations.get(1).mapping()),
                    () -> invocations.forEach(i -> {
                        assertSame(PopulateFixture.class, i.testClass());
                        assertSame(context, i.context());
                    })
            );
            InOrder order = inOrder(instance.wireMock);
            order.verify(instance.wireMock).allStubMappings();
            order.verify(instance.wireMock).removeStubMapping(first);
            order.verify(instance.wireMock).register(first);
            order.verify(instance.wireMock).removeStubMapping(second);
            order.verify(instance.wireMock).register(second);
            verify(instance.wireMock, never()).resetToDefaultMappings();
        }

        @Test
        @DisplayName("beforeTestExecution applies the built-in populators loaded via ServiceLoader")
        void appliesBuiltInPopulators() throws Exception {
            var instance = new BodyFileFixture();
            var mapping = get("/body").willReturn(aResponse().withStatus(200)).build();
            stubMappings(instance.wireMock, mapping);
            callback.afterConstruct(instance);

            callback.beforeTestExecution(contextOf(instance, BodyFileFixture.class.getDeclaredMethod("testMethod")));

            verify(instance.wireMock).register(mapping);
            assertEquals("response.json", mapping.getResponse().getBodyFileName());
        }

        @Test
        @DisplayName("beforeTestExecution applies @BodyFile and repeated @ResponseParameter from class and method")
        void appliesCombinedAnnotations() throws Exception {
            var instance = new CombinedFixture();
            var mapping = get("/combined").willReturn(aResponse().withStatus(200)).build();
            stubMappings(instance.wireMock, mapping);
            callback.afterConstruct(instance);

            callback.beforeTestExecution(contextOf(instance, CombinedFixture.class.getDeclaredMethod("testMethod")));

            verify(instance.wireMock).register(mapping);
            var response = mapping.getResponse();
            assertAll(
                    () -> assertEquals(200, response.getStatus()),
                    () -> assertEquals("method.json", response.getBodyFileName()),
                    () -> assertEquals(List.of("response-template"), response.getTransformers()),
                    () -> assertEquals(
                            Map.of("id", "1", "name", "method-name", "extra", "x"),
                            Map.copyOf(response.getTransformerParameters())
                    )
            );
        }

        @Test
        @DisplayName("ArC subclass instance is resolved to the annotated test class")
        void arcSubclassResolved() throws Exception {
            var instance = new ArcSubclass();
            stubMappings(instance.wireMock);

            callback.afterConstruct(instance);
            callback.beforeEach(contextOf(instance));
            callback.beforeTestExecution(contextOf(instance));

            assertAll(
                    () -> assertSame(instance.wireMock, ClientHolder.clients(ArcSuper.class).orElseThrow().getFirst()),
                    () -> assertTrue(ClientHolder.clients(ArcSubclass.class).isEmpty()),
                    () -> verify(instance.wireMock).resetToDefaultMappings(),
                    () -> verify(instance.wireMock).resetRequests(),
                    () -> verify(instance.wireMock).allStubMappings()
            );
        }

        @Test
        @DisplayName("Repeated @ConnectWireMock (container annotation) still activates the callback")
        void repeatedAnnotation() {
            var instance = new RepeatedAnnotationFixture();

            callback.afterConstruct(instance);

            assertTrue(ClientHolder.clients(RepeatedAnnotationFixture.class).isPresent());
        }
    }

    private static void stubMappings(WireMock client, StubMapping... mappings) {
        when(client.allStubMappings()).thenReturn(new ListStubMappingsResult(List.of(mappings), null));
    }

    private static QuarkusTestMethodContext contextOf(Object instance) throws NoSuchMethodException {
        return contextOf(instance, Object.class.getMethod("toString"));
    }

    private static QuarkusTestMethodContext contextOf(Object instance, Method method) {
        return new QuarkusTestMethodContext(instance, List.of(), method, null);
    }
}
