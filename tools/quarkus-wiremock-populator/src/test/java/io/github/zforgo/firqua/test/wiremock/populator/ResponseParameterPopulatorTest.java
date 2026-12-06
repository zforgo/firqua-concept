package io.github.zforgo.firqua.test.wiremock.populator;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.github.tomakehurst.wiremock.stubbing.StubMapping;

import io.github.zforgo.firqua.test.wiremock.MappingPopulator;
import io.github.zforgo.firqua.test.wiremock.ResponseParameter;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertIterableEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ResponseParameterPopulatorTest extends PopulatorTestBase {

    private static final String RESPONSE_TEMPLATE = "response-template";

    private final ResponseParameterPopulator populator = new ResponseParameterPopulator();

    @SuppressWarnings("unused")
    static class NotAnnotated {

        void plain() {
        }

        @ResponseParameter(key = "id", parameter = "42")
        void single() {
        }

        @ResponseParameter(key = "id", parameter = "42")
        @ResponseParameter(key = "name", parameter = "device")
        void repeated() {
        }

        @ResponseParameter(key = "id", parameter = "first")
        @ResponseParameter(key = "id", parameter = "second")
        void duplicatedKey() {
        }
    }

    @Test
    @DisplayName("Without @ResponseParameter the response is left untouched")
    void noAnnotation() throws Exception {
        var mapping = mapping();
        var original = mapping.getResponse();

        populate(mapping, NotAnnotated.class, "plain");

        assertSame(original, mapping.getResponse());
    }

    @Test
    @DisplayName("Single @ResponseParameter on the method is applied")
    void singleOnMethod() throws Exception {
        var mapping = mapping();

        populate(mapping, NotAnnotated.class, "single");

        assertParameters(mapping, Map.of("id", "42"));
    }

    @Test
    @DisplayName("Repeated @ResponseParameter on the method are all applied")
    void repeatedOnMethod() throws Exception {
        var mapping = mapping();

        populate(mapping, NotAnnotated.class, "repeated");

        assertParameters(mapping, Map.of("id", "42", "name", "device"));
    }

    @Test
    @DisplayName("Later declaration wins when the same key is repeated on one element")
    void duplicatedKeyOnSameElement() throws Exception {
        var mapping = mapping();

        populate(mapping, NotAnnotated.class, "duplicatedKey");

        assertParameters(mapping, Map.of("id", "second"));
    }

    @SuppressWarnings("unused")
    @ResponseParameter(key = "id", parameter = "1")
    static class SingleOnClass {

        void plain() {
        }
    }

    @Test
    @DisplayName("Single @ResponseParameter on the class is applied")
    void singleOnClass() throws Exception {
        var mapping = mapping();

        populate(mapping, SingleOnClass.class, "plain");

        assertParameters(mapping, Map.of("id", "1"));
    }

    @Test
    @DisplayName("Transformers already defined on the stub are kept")
    void keepsExistingTransformers() throws Exception {
        var mapping = get("/resource").willReturn(aResponse().withTransformers("other")).build();

        populate(mapping, SingleOnClass.class, "plain");

        var transformers = mapping.getResponse().getTransformers();
        assertAll(
                () -> assertTrue(transformers.contains("other"), "existing transformer dropped: " + transformers),
                () -> assertTrue(transformers.contains(RESPONSE_TEMPLATE), "response-template missing: " + transformers)
        );
    }

    @Test
    @DisplayName("Other response properties are preserved")
    void preservesResponse() throws Exception {
        var mapping = mapping();

        populate(mapping, SingleOnClass.class, "plain");

        var response = mapping.getResponse();
        assertAll(
                () -> assertEquals(201, response.getStatus()),
                () -> assertEquals("application/json", response.getHeaders().getHeader("Content-Type").firstValue()),
                () -> assertEquals("{\"id\":\"{{parameters.id}}\"}", response.getBody())
        );
    }

    @SuppressWarnings("unused")
    @ResponseParameter(key = "id", parameter = "1")
    @ResponseParameter(key = "name", parameter = "class-name")
    @ResponseParameter(key = "status", parameter = "ACTIVE")
    static class RepeatedOnClass {

        void plain() {
        }

        @ResponseParameter(key = "extra", parameter = "x")
        void additional() {
        }

        @ResponseParameter(key = "name", parameter = "method-name")
        @ResponseParameter(key = "extra", parameter = "x")
        void overriding() {
        }
    }

    @Test
    @DisplayName("Repeated @ResponseParameter on the class are all applied")
    void repeatedOnClass() throws Exception {
        var mapping = mapping();

        populate(mapping, RepeatedOnClass.class, "plain");

        assertParameters(mapping, Map.of("id", "1", "name", "class-name", "status", "ACTIVE"));
    }

    @Test
    @DisplayName("Class and method parameters are merged")
    void classAndMethodMerged() throws Exception {
        var mapping = mapping();

        populate(mapping, RepeatedOnClass.class, "additional");

        assertParameters(mapping, Map.of("id", "1", "name", "class-name", "status", "ACTIVE", "extra", "x"));
    }

    @Test
    @DisplayName("Method parameter overrides the class parameter with the same key")
    void methodOverridesClass() throws Exception {
        var mapping = mapping();

        populate(mapping, RepeatedOnClass.class, "overriding");

        assertParameters(mapping, Map.of("id", "1", "name", "method-name", "status", "ACTIVE", "extra", "x"));
    }

    @Test
    @DisplayName("Existing transformer parameters are kept, annotation values override them")
    void mergesExistingParameters() throws Exception {
        var mapping = get("/resource")
                .willReturn(
                        aResponse().withTransformers(RESPONSE_TEMPLATE)
                                .withTransformerParameters(Map.of("existing", "kept", "name", "stub"))
                )
                .build();

        populate(mapping, RepeatedOnClass.class, "plain");

        assertParameters(mapping, Map.of("existing", "kept", "id", "1", "name", "class-name", "status", "ACTIVE"));
    }

    private static void assertParameters(StubMapping mapping, Map<String, Object> expected) {
        var response = mapping.getResponse();
        assertAll(
                () -> assertIterableEquals(List.of(RESPONSE_TEMPLATE), response.getTransformers()),
                () -> assertEquals(expected, Map.copyOf(response.getTransformerParameters()))
        );
    }

    private static StubMapping mapping() {
        return get("/resource")
                .willReturn(
                        aResponse().withStatus(201)
                                .withHeader("Content-Type", "application/json")
                                .withBody("{\"id\":\"{{parameters.id}}\"}")
                )
                .build();
    }

    @Override
    protected MappingPopulator populator() {
        return populator;
    }
}
