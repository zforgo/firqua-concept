package io.github.zforgo.firqua.test.wiremock.populator;

import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.github.tomakehurst.wiremock.stubbing.StubMapping;

import io.github.zforgo.firqua.test.wiremock.BodyFile;
import io.github.zforgo.firqua.test.wiremock.MappingPopulator;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

class BodyFilePopulatorTest extends PopulatorTestBase {

    private final BodyFilePopulator populator = new BodyFilePopulator();

    @SuppressWarnings("unused")
    static class ClassNotAnnotated {

        void plain() {
        }

        @BodyFile("method.json")
        void annotated() {
        }
    }

    @SuppressWarnings("unused")
    @BodyFile("class.json")
    static class ClassAnnotated {

        void plain() {
        }

        @BodyFile("method.json")
        void annotated() {
        }
    }

    @Test
    @DisplayName("Without @BodyFile the response is left untouched")
    void noAnnotation() throws Exception {
        var mapping = mapping();
        var original = mapping.getResponse();

        populate(mapping, ClassNotAnnotated.class, "plain");

        assertSame(original, mapping.getResponse());
    }

    @Test
    @DisplayName("@BodyFile on the test class is applied")
    void classLevel() throws Exception {
        var mapping = mapping();

        populate(mapping, ClassAnnotated.class, "plain");

        assertEquals("class.json", mapping.getResponse().getBodyFileName());
    }

    @Test
    @DisplayName("@BodyFile on the test method is applied")
    void methodLevel() throws Exception {
        var mapping = mapping();

        populate(mapping, ClassNotAnnotated.class, "annotated");

        assertEquals("method.json", mapping.getResponse().getBodyFileName());
    }

    @Test
    @DisplayName("@BodyFile on the method overrides the one on the class")
    void methodOverridesClass() throws Exception {
        var mapping = mapping();

        populate(mapping, ClassAnnotated.class, "annotated");

        assertEquals("method.json", mapping.getResponse().getBodyFileName());
    }

    @Test
    @DisplayName("Other response properties are preserved")
    void preservesResponse() throws Exception {
        var mapping = mapping();

        populate(mapping, ClassAnnotated.class, "annotated");

        var response = mapping.getResponse();
        assertAll(
                () -> assertEquals(201, response.getStatus()),
                () -> assertEquals("application/json", response.getHeaders().getHeader("Content-Type").firstValue()),
                () -> assertEquals(List.of("other"), response.getTransformers())
        );
    }

    private static StubMapping mapping() {
        return get("/resource")
                .willReturn(
                        aResponse().withStatus(201).withHeader("Content-Type", "application/json").withTransformers("other")
                )
                .build();
    }

    @Override
    protected MappingPopulator populator() {
        return populator;
    }
}
