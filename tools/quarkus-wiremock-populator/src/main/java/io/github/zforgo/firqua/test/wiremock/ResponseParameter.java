package io.github.zforgo.firqua.test.wiremock;

import java.lang.annotation.ElementType;
import java.lang.annotation.Repeatable;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

@Target({ ElementType.TYPE, ElementType.METHOD })
@Retention(RetentionPolicy.RUNTIME)
@Repeatable(ResponseParameter.ResponseParameters.class)
public @interface ResponseParameter {

    String key();

    String parameter();

    @Target({ ElementType.TYPE, ElementType.METHOD })
    @Retention(RetentionPolicy.RUNTIME)
    @interface ResponseParameters {

        ResponseParameter[] value();
    }
}
