package io.github.zforgo.firqua.test.wiremock.populator;

import org.junit.platform.commons.util.AnnotationUtils;

import com.github.tomakehurst.wiremock.client.ResponseDefinitionBuilder;
import com.github.tomakehurst.wiremock.stubbing.StubMapping;

import io.quarkus.test.junit.callback.QuarkusTestMethodContext;

import io.github.zforgo.firqua.test.wiremock.BodyFile;
import io.github.zforgo.firqua.test.wiremock.MappingPopulator;

public class BodyFilePopulator implements MappingPopulator {

    @Override
    public void populate(StubMapping mapping, Class<?> testClass, QuarkusTestMethodContext context) {
        AnnotationUtils.findAnnotation(context.getTestMethod(), BodyFile.class)
                .or(() -> AnnotationUtils.findAnnotation(testClass, BodyFile.class))
                .ifPresent(
                        ann -> mapping.setResponse(
                                ResponseDefinitionBuilder.like(mapping.getResponse())
                                        .withBodyFile(ann.value())
                                        .build()
                        )
                );
    }
}
