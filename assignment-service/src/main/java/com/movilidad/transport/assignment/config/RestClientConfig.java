package com.movilidad.transport.assignment.config;

import com.movilidad.transport.assignment.client.ForwardCallerContextInterceptor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.ClientHttpRequestFactory;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

/**
 * Un RestClient por servicio remoto, cada uno con su URL base fija. Asi los clientes solo
 * declaran la ruta del recurso y no repiten configuracion de transporte.
 */
@Configuration
public class RestClientConfig {

    @Bean
    public ClientHttpRequestFactory clientHttpRequestFactory(ExternalServicesProperties properties) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(properties.connectTimeout());
        factory.setReadTimeout(properties.readTimeout());
        return factory;
    }

    @Bean
    public RestClient orderRestClient(ExternalServicesProperties properties,
                                      ClientHttpRequestFactory requestFactory) {
        return build(properties.order().baseUrl(), requestFactory);
    }

    @Bean
    public RestClient driverRestClient(ExternalServicesProperties properties,
                                       ClientHttpRequestFactory requestFactory) {
        return build(properties.driver().baseUrl(), requestFactory);
    }

    private RestClient build(String baseUrl, ClientHttpRequestFactory requestFactory) {
        return RestClient.builder()
                .baseUrl(baseUrl)
                .requestFactory(requestFactory)
                .requestInterceptor(new ForwardCallerContextInterceptor())
                .build();
    }
}
