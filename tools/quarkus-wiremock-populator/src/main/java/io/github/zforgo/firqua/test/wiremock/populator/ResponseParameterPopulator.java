package io.github.zforgo.firqua.test.wiremock.populator;

import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.junit.platform.commons.util.AnnotationUtils;

import com.github.tomakehurst.wiremock.client.ResponseDefinitionBuilder;
import com.github.tomakehurst.wiremock.stubbing.StubMapping;

import io.quarkus.test.junit.callback.QuarkusTestMethodContext;

import io.github.zforgo.firqua.test.wiremock.MappingPopulator;
import io.github.zforgo.firqua.test.wiremock.ResponseParameter;

public class ResponseParameterPopulator implements MappingPopulator {

    private static final String RESPONSE_TEMPLATE = "response-template";

    @Override
    public void populate(StubMapping mapping, Class<?> testClass, QuarkusTestMethodContext context) {
        var classAnnotations = AnnotationUtils.findRepeatableAnnotations(testClass, ResponseParameter.class);
        var methodAnnotations = AnnotationUtils.findRepeatableAnnotations(context.getTestMethod(), ResponseParameter.class);
        Map<String, Object> params = Stream.concat(classAnnotations.stream(), methodAnnotations.stream())
                .collect(
                        Collectors.toMap(
                                ResponseParameter::key,
                                ResponseParameter::parameter,
                                (_, overriding) -> overriding,
                                LinkedHashMap::new
                        )
                );
        if (!params.isEmpty()) {
            var transformers = new LinkedHashSet<>(
                    Optional.ofNullable(mapping.getResponse().getTransformers()).orElse(List.of())
            );
            transformers.add(RESPONSE_TEMPLATE);
            mapping.setResponse(
                    ResponseDefinitionBuilder.like(mapping.getResponse())
                            .withTransformers(transformers.toArray(String[]::new))
                            .withTransformerParameters(params)
                            .build()
            );
        }
    }
}
