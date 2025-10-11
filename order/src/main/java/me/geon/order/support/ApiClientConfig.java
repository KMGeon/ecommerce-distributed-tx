package me.geon.order.support;

import me.geon.order.infrastructure.point.PointApiClient;
import me.geon.order.infrastructure.product.ProductApiClient;
import org.springframework.beans.factory.annotation.Configurable;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestClient;

@Configuration
public class ApiClientConfig {
    @Bean
    public PointApiClient pointApiClient(){
        return new PointApiClient(
                RestClient.builder()
                        .baseUrl("http://localhost:8081")
                        .build()
        );
    }

    @Bean
    public ProductApiClient productApiClient(){
        return new ProductApiClient(
                RestClient.builder()
                        .baseUrl("http://localhost:8082")
                        .build()
        );
    }
}
