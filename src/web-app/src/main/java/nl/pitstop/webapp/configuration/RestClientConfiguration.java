package nl.pitstop.webapp.configuration;

import java.time.Duration;

import org.springframework.beans.factory.config.ConfigurableBeanFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Scope;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.http.converter.json.JacksonJsonHttpMessageConverter;
import org.springframework.web.client.RestClient;

import tools.jackson.databind.json.JsonMapper;

/**
 * Every REST client gets its own, fresh
 * {@link RestClient.Builder} (prototype scope), on which it sets its base URL.
 *
 * <p>Why not Spring Boot's own {@code RestClient.Builder}: in Boot 4 that lives in the separate
 * {@code spring-boot-restclient} module, which is not in the approved library list. {@code RestClient}
 * and the HTTP Interface clients themselves are part of {@code spring-web} (already on the classpath via
 * {@code spring-boot-starter-webmvc}), so this small builder bean is all the WebApp needs.
 */
@Configuration(proxyBeanMethods = false)
class RestClientConfiguration {

    /** 100 seconds; the JDK HTTP client has no read timeout by default. */
    static final Duration READ_TIMEOUT = Duration.ofSeconds(100);

    @Bean
    @Scope(ConfigurableBeanFactory.SCOPE_PROTOTYPE)
    RestClient.Builder restClientBuilder(JsonMapper jsonMapper) {
        JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory();
        requestFactory.setReadTimeout(READ_TIMEOUT);
        return RestClient.builder()
                .requestFactory(requestFactory)
                // Boot's JsonMapper (the one MVC uses), so unknown JSON properties are ignored.
                .configureMessageConverters(converters ->
                        converters.withJsonConverter(new JacksonJsonHttpMessageConverter(jsonMapper)));
    }
}
