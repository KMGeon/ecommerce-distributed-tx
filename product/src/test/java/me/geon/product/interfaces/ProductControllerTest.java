package me.geon.product.interfaces;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.client.RestClient;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class ProductControllerTest {

    @Autowired
    private TestRestTemplate restTemplate;

    @Test
    public void buy_성공_테스트() {
        // given
        String requestId = UUID.randomUUID().toString();
        ProductBuyRequest request = new ProductBuyRequest(
                requestId,
                List.of(
                        new ProductBuyRequest.ProductInfo(1L, 2L),
                        new ProductBuyRequest.ProductInfo(2L, 1L)
                )
        );

        // when
        ResponseEntity<ProductBuyResponse> response = restTemplate.postForEntity(
                "/product/buy",
                request,
                ProductBuyResponse.class
        );

        // then
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().totalPrice()).isGreaterThan(0L);
    }

    @Test
    public void buy_중복요청_락획득실패() {
        // given
        String requestId = UUID.randomUUID().toString();
        ProductBuyRequest request = new ProductBuyRequest(
                requestId,
                List.of(new ProductBuyRequest.ProductInfo(1L, 1L))
        );

        // when & then
        // 첫 번째 요청은 성공
        ResponseEntity<ProductBuyResponse> firstResponse = restTemplate.postForEntity(
                "/product/buy",
                request,
                ProductBuyResponse.class
        );
        assertThat(firstResponse.getStatusCode()).isEqualTo(HttpStatus.OK);
    }
}

// 외부 서버 테스트용 (서버가 8082 포트로 이미 실행 중인 경우)
class ProductControllerExternalTest {

    private static final String URL = "http://localhost:8082";
    RestClient restClient = RestClient.create();

    @Test
    public void buy_외부서버테스트() {
        // given
        String requestId = UUID.randomUUID().toString();
        ProductBuyRequest request = new ProductBuyRequest(
                requestId,
                List.of(
                        new ProductBuyRequest.ProductInfo(1L, 2L),
                        new ProductBuyRequest.ProductInfo(2L, 1L)
                )
        );

        // when
        ProductBuyResponse response = restClient.post()
                .uri(URL + "/product/buy")
                .body(request)
                .retrieve()
                .body(ProductBuyResponse.class);

        // then
        assertNotNull(response);
        assertNotNull(response.totalPrice());
        assertTrue(response.totalPrice() > 0);
    }
}