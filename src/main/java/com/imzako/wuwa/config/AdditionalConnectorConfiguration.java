package com.imzako.wuwa.config;

import org.apache.catalina.connector.Connector;
import org.springframework.boot.tomcat.servlet.TomcatServletWebServerFactory;
import org.springframework.boot.web.server.WebServerFactoryCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
class AdditionalConnectorConfiguration {

    @Bean
    WebServerFactoryCustomizer<TomcatServletWebServerFactory> configPortConnector(WuwaProperties properties) {
        return factory -> {
            Connector configConnector = new Connector(TomcatServletWebServerFactory.DEFAULT_PROTOCOL);
            configConnector.setPort(properties.configPort());

            Connector controlConnector = new Connector(TomcatServletWebServerFactory.DEFAULT_PROTOCOL);
            controlConnector.setPort(properties.controlPort());
            controlConnector.setProperty("address", properties.controlHost());

            factory.addAdditionalConnectors(configConnector, controlConnector);
        };
    }
}
