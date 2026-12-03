package com.example.taskmanagement.web;

import org.springframework.boot.jackson.autoconfigure.JsonMapperBuilderCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import tools.jackson.databind.cfg.CoercionAction;
import tools.jackson.databind.cfg.CoercionInputShape;

/**
 * JSON の受け取りを、厳格にする設定(docs/tech-stack.md 10.3 章)。
 *
 * <p>実測で、Jackson 3 は、既定では、{"title": 123} の 123 を、文字列 "123" に、自動で変換することを確認した。
 * 型の違う入力を、黙って受け入れないよう、「文字列の項目に、数値・真偽値は入れない」と設定する(400 になる)。
 * 未知の項目の拒否は、application.yml(spring.jackson.deserialization.fail-on-unknown-properties)で設定している。
 */
@Configuration
public class JacksonStrictConfig {

    @Bean
    public JsonMapperBuilderCustomizer rejectScalarToStringCoercion() {
        return builder -> builder.withCoercionConfig(String.class, config -> config
                .setCoercion(CoercionInputShape.Integer, CoercionAction.Fail)
                .setCoercion(CoercionInputShape.Float, CoercionAction.Fail)
                .setCoercion(CoercionInputShape.Boolean, CoercionAction.Fail));
    }
}
