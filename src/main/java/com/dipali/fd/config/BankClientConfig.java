package com.dipali.fd.config;

import java.net.http.HttpClient;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

/**
 * The HTTP client used to talk to the bank. Base URL and timeouts come from configuration.
 *
 * Uses Java's HttpClient, which never re-sends a POST by itself. (The older HttpURLConnection
 * can silently retry a POST after a read timeout, which would break "never retry create".)
 */
@Configuration
public class BankClientConfig {

    @Bean
    public RestClient bankRestClient(BankProperties props) {
        HttpClient httpClient = HttpClient.newBuilder()
                .connectTimeout(props.connectTimeout())
                .build();
        JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(httpClient);
        requestFactory.setReadTimeout(props.readTimeout());
        return RestClient.builder()
                .baseUrl(props.baseUrl())
                .requestFactory(requestFactory)
                .build();
    }
}
