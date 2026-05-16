//
//package com.sky.config;
//
//import org.springframework.context.annotation.Bean;
//import org.springframework.context.annotation.Configuration;
//import springfox.documentation.builders.ApiInfoBuilder;
//import springfox.documentation.builders.ParameterBuilder;
//import springfox.documentation.builders.PathSelectors;
//import springfox.documentation.builders.RequestHandlerSelectors;
//import springfox.documentation.schema.ModelRef;
//import springfox.documentation.service.ApiInfo;
//import springfox.documentation.service.Contact;
//import springfox.documentation.spi.DocumentationType;
//import springfox.documentation.spring.web.plugins.Docket;
//
//import java.util.Collections;
//
//@Configuration
//public class OpenApiConfiguration {
//
//    @Bean
//    public Docket defaultApi() {
//        ParameterBuilder tokenParam = new ParameterBuilder();
//        tokenParam.name("authentication")
//                .description("用户令牌")
//                .parameterType("header")
//                .defaultValue("")
//                .required(false)
//                .modelRef(new ModelRef("string"))
//                .order(1);
//
//        return new Docket(DocumentationType.SWAGGER_2)
//                .apiInfo(apiInfo())
//                .select()
//                .apis(RequestHandlerSelectors.basePackage("com.sky.controller"))
//                .paths(PathSelectors.any())
//                .build()
//                .globalOperationParameters(Collections.singletonList(tokenParam.build()));
//    }
//
//    private ApiInfo apiInfo() {
//        return new ApiInfoBuilder()
//                .title("天穹外卖 - API 文档")
//                .description("集成 AI 智能点餐助手")
//                .contact(new Contact("Sky", "", ""))
//                .version("1.0")
//                .build();
//    }
//}
//
