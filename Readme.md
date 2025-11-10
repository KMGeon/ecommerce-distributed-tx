# Saga Pattern - Orchestration 구현

## 목차
- [1. Saga 패턴 개요](#1-saga-패턴-개요)
- [2. Orchestration vs Choreography](#2-orchestration-vs-choreography)
- [3. 시스템 아키텍처](#3-시스템-아키텍처)
- [4. 트랜잭션 플로우](#4-트랜잭션-플로우)
- [5. 보상 트랜잭션](#5-보상-트랜잭션)
- [6. 구현 상세](#6-구현-상세)
- [7. 주요 설계 패턴](#7-주요-설계-패턴)
- [8. API 명세](#8-api-명세)
- [9. 장단점 및 개선사항](#9-장단점-및-개선사항)

---

## 1. Saga 패턴 개요

### 1.1 분산 트랜잭션의 문제

마이크로서비스 아키텍처에서는 각 서비스가 독립적인 데이터베이스를 가지고 있기 때문에, 전통적인 ACID 트랜잭션을 사용할 수 없습니다. 여러 서비스에 걸친 비즈니스 트랜잭션을 처리하려면 분산 트랜잭션 패턴이 필요합니다.

### 1.2 Saga 패턴이란?

Saga는 분산 시스템에서 데이터 일관성을 유지하면서 여러 서비스에 걸친 트랜잭션을 처리하는 패턴입니다. 하나의 큰 트랜잭션을 **여러 개의 로컬 트랜잭션으로 분할**하고, 각 로컬 트랜잭션이 완료되면 다음 트랜잭션을 실행합니다.

만약 어느 단계에서 실패하면, **보상 트랜잭션(Compensating Transaction)**을 통해 이미 완료된 트랜잭션들을 되돌립니다.

### 1.3 Saga의 특징

- **Eventual Consistency**: 최종적 일관성을 보장 (ACID의 즉시 일관성이 아님)
- **Compensating Transaction**: 실패 시 이전 단계를 되돌리는 보상 로직 필요
- **No Isolation**: 중간 단계의 데이터가 다른 트랜잭션에 보일 수 있음

---

## 2. Orchestration vs Choreography

Saga 패턴은 두 가지 구현 방식이 있습니다:

### 2.1 Orchestration (중앙 집중 방식)

- **중앙 Orchestrator**가 모든 트랜잭션의 흐름을 제어
- Orchestrator가 각 참여 서비스에게 명령을 내리고 결과를 받음
- 실패 시 Orchestrator가 보상 트랜잭션을 조율

**장점:**
- 트랜잭션 흐름을 한 곳에서 파악 가능 (가시성 높음)
- 복잡한 비즈니스 로직 관리 용이
- 디버깅과 모니터링이 쉬움

**단점:**
- Orchestrator가 단일 장애점(SPOF)이 될 수 있음
- Orchestrator의 복잡도가 증가할 수 있음

### 2.2 Choreography (이벤트 기반 방식)

- 중앙 조율자 없이 각 서비스가 **이벤트를 발행하고 구독**
- 각 서비스가 자신의 로컬 트랜잭션 완료 후 이벤트 발행
- 다른 서비스가 이벤트를 받아 다음 단계 실행

**장점:**
- 서비스 간 결합도가 낮음
- 단일 장애점 없음

**단점:**
- 전체 트랜잭션 흐름 파악이 어려움
- 디버깅이 복잡함

### 2.3 본 프로젝트의 선택: Orchestration

본 프로젝트는 **Orchestration 방식**을 채택하여 `OrderCoordinator`가 전체 Saga의 흐름을 관리합니다.

---

## 3. 시스템 아키텍처

### 3.1 마이크로서비스 구성

```mermaid
graph TB
    subgraph "Order Service :8080"
        OC[OrderCoordinator<br/>Saga Orchestrator]
        OS[OrderService]
        OR[OrderRepository]
        ODB[(tx_order DB)]
    end

    subgraph "Product Service :8082"
        PC[ProductController]
        PS[ProductService]
        PR[ProductRepository]
        PTH[ProductTransactionHistory]
        PDB[(tx_product DB)]
    end

    subgraph "Point Service :8081"
        POC[PointController]
        POS[PointService]
        POR[PointRepository]
        POTH[PointTransactionHistory]
        PODB[(tx_point DB)]
    end

    subgraph "Infrastructure"
        REDIS[(Redis)]
    end

    OC -->|REST API| PC
    OC -->|REST API| POC
    OC --> OS
    OS --> OR
    OR --> ODB

    PC --> PS
    PS --> PR
    PS --> PTH
    PR --> PDB
    PTH --> PDB

    POC --> POS
    POS --> POR
    POS --> POTH
    POR --> PODB
    POTH --> PODB

    PS -.->|Distributed Lock| REDIS
    POS -.->|Distributed Lock| REDIS
```

### 3.2 각 서비스의 역할

| 서비스 | 포트 | 데이터베이스 | 역할 |
|--------|------|--------------|------|
| **Order Service** | 8080 | tx_order | Saga Orchestrator + 주문 관리 |
| **Point Service** | 8081 | tx_point | 사용자 포인트 관리 |
| **Product Service** | 8082 | tx_product | 상품 재고 관리 |

### 3.3 통신 방식

- **동기 REST API**: `RestClient`를 사용한 HTTP 통신
- **Retry 메커니즘**: Spring Retry로 최대 3회 재시도 (500ms backoff)
- **분산 락**: Redis를 활용한 동시성 제어

---

## 4. 트랜잭션 플로우

### 4.1 Forward Flow (정상 흐름)

```mermaid
sequenceDiagram
    autonumber
    participant Client
    participant OrderController
    participant OrderCoordinator
    participant OrderService
    participant ProductAPI as Product Service
    participant PointAPI as Point Service

    Client->>OrderController: POST /order/place<br/>{orderId}
    OrderController->>OrderCoordinator: placeOrder(command)

    Note over OrderCoordinator: Step 1: Order Request
    OrderCoordinator->>OrderService: request(orderId)
    OrderService->>OrderService: CREATED → REQUEST
    OrderService-->>OrderCoordinator: OK

    Note over OrderCoordinator: Step 2: Product Purchase
    OrderCoordinator->>ProductAPI: POST /product/buy<br/>{requestId, productInfos}
    ProductAPI->>ProductAPI: Check Idempotency
    ProductAPI->>ProductAPI: Acquire Redis Lock
    ProductAPI->>ProductAPI: Deduct Inventory (@Version)
    ProductAPI->>ProductAPI: Record PURCHASE History
    ProductAPI-->>OrderCoordinator: {totalPrice: 300}

    Note over OrderCoordinator: Step 3: Point Deduction
    OrderCoordinator->>PointAPI: POST /point/use<br/>{requestId, userId, amount}
    PointAPI->>PointAPI: Check Idempotency
    PointAPI->>PointAPI: Acquire Redis Lock
    PointAPI->>PointAPI: Deduct Points (@Version)
    PointAPI->>PointAPI: Record USE History
    PointAPI-->>OrderCoordinator: OK

    Note over OrderCoordinator: Step 4: Complete Order
    OrderCoordinator->>OrderService: complete(orderId)
    OrderService->>OrderService: REQUEST → COMPLETED
    OrderService-->>OrderCoordinator: OK

    OrderCoordinator-->>OrderController: Success
    OrderController-->>Client: 200 OK
```

### 4.2 주문 상태 머신

```mermaid
stateDiagram-v2
    [*] --> CREATED: Create Order
    CREATED --> REQUEST: request()
    REQUEST --> COMPLETED: complete()
    REQUEST --> FAIL: fail()
    COMPLETED --> [*]
    FAIL --> [*]

    note right of REQUEST
        트랜잭션 진행 중
        Product 구매 & Point 차감
    end note

    note right of COMPLETED
        모든 트랜잭션 성공
    end note

    note right of FAIL
        보상 트랜잭션 완료
    end note
```

---

## 5. 보상 트랜잭션

### 5.1 Rollback Flow (실패 시)

```mermaid
sequenceDiagram
    autonumber
    participant OrderCoordinator
    participant ProductAPI as Product Service
    participant PointAPI as Point Service
    participant OrderService

    Note over OrderCoordinator: Exception Occurred!<br/>Triggering Rollback...

    Note over OrderCoordinator: Compensation 1: Cancel Product
    OrderCoordinator->>ProductAPI: POST /product/cancel<br/>{requestId}
    ProductAPI->>ProductAPI: Find PURCHASE History

    alt Purchase History Found
        ProductAPI->>ProductAPI: Check Cancel Idempotency
        alt Not Yet Cancelled
            ProductAPI->>ProductAPI: Restore Inventory
            ProductAPI->>ProductAPI: Record CANCEL History
            ProductAPI-->>OrderCoordinator: {totalPrice: 300}
        else Already Cancelled
            ProductAPI-->>OrderCoordinator: {totalPrice: 300}
        end
    else No Purchase History
        ProductAPI-->>OrderCoordinator: {totalPrice: 0}
    end

    Note over OrderCoordinator: Compensation 2: Cancel Point (Conditional)

    alt totalPrice > 0
        OrderCoordinator->>PointAPI: POST /point/cancel<br/>{requestId}
        PointAPI->>PointAPI: Find USE History

        alt Use History Found
            PointAPI->>PointAPI: Check Cancel Idempotency
            alt Not Yet Cancelled
                PointAPI->>PointAPI: Restore Points
                PointAPI->>PointAPI: Record CANCEL History
                PointAPI-->>OrderCoordinator: OK
            else Already Cancelled
                PointAPI-->>OrderCoordinator: OK
            end
        else No Use History
            PointAPI-->>OrderCoordinator: OK (Silent)
        end
    else totalPrice == 0
        Note over OrderCoordinator: Skip Point Cancellation<br/>(Product was not purchased)
    end

    Note over OrderCoordinator: Compensation 3: Mark Order Failed
    OrderCoordinator->>OrderService: fail(orderId)
    OrderService->>OrderService: REQUEST → FAIL
    OrderService-->>OrderCoordinator: OK
```

### 5.2 Backward Compensation 전략

보상 트랜잭션은 **역순**으로 실행됩니다:

1. **Product Cancel** (먼저 실행)
    - 재고를 원복
    - 구매 이력이 있는지 확인하여 `totalPrice` 반환

2. **Point Cancel** (조건부 실행)
    - Product 취소가 성공했고 `totalPrice > 0`인 경우에만 실행
    - 포인트를 원복

3. **Order Fail**
    - 주문 상태를 `FAIL`로 변경

### 5.3 Smart Compensation

```java
// OrderCoordinator.rollback()에서
ProductCancelApiResponse productCancelApiResponse = productApiClient.cancel(...);

// 조건부 보상: Product가 실제로 구매되었을 때만 Point 취소
if (productCancelApiResponse.totalPrice() > 0) {
    pointApiClient.cancel(...);
}
```

이 로직은 불필요한 보상 트랜잭션을 방지합니다:
- Product 구매가 실패했다면 Point도 차감되지 않았으므로 취소할 필요 없음
- API 호출 감소 및 성능 향상

---

## 6. 구현 상세

### 6.1 Orchestrator: OrderCoordinator

**위치**: `order/src/main/java/me/geon/order/application/OrderCoordinator.java`

```java
@Service
@RequiredArgsConstructor
public class OrderCoordinator {
    private final OrderService orderService;
    private final ProductApiClient productApiClient;
    private final PointApiClient pointApiClient;

    public void placeOrder(PlaceOrderCommand command) {
        try {
            // Step 1: Order Request
            orderService.request(command.orderId());

            // Step 2: Product Purchase
            OrderDto orderDto = orderService.get(command.orderId());
            ProductBuyApiRequest productBuyApiRequest = createProductRequest(orderDto);
            ProductBuyApiResponse buyApiResponse = productApiClient.buy(productBuyApiRequest);

            // Step 3: Point Deduction
            PointApiRequest.PointUseRequest pointUseRequest =
                new PointApiRequest.PointUseRequest(
                    command.orderId().toString(),
                    1L,  // userId
                    buyApiResponse.totalPrice()
                );
            pointApiClient.use(pointUseRequest);

            // Step 4: Complete Order
            orderService.complete(command.orderId());

        } catch (Exception ex) {
            // Trigger compensation
            rollback(command);
            throw ex;
        }
    }

    private void rollback(PlaceOrderCommand command) {
        // Compensation 1: Cancel Product
        ProductCancelApiResponse productCancelApiResponse =
            productApiClient.cancel(new ProductCancelApiRequest(command.orderId().toString()));

        // Compensation 2: Cancel Point (Conditional)
        if (productCancelApiResponse.totalPrice() > 0) {
            pointApiClient.cancel(
                new PointApiRequest.PointUseCancelRequest(command.orderId().toString())
            );
        }

        // Compensation 3: Mark Order as Failed
        orderService.fail(command.orderId());
    }
}
```

**핵심 특징:**
- 순차적 단계 실행 (각 단계는 이전 단계의 성공을 전제)
- Exception 발생 시 자동으로 rollback 호출
- 각 참여 서비스에 `orderId`를 requestId로 전달 (correlation ID)

### 6.2 Product Service: 참여자 구현

**위치**: `product/src/main/java/me/geon/product/application/ProductService.java`

#### Forward Transaction: buy()

```java
@Transactional
public ProductBuyResult buy(ProductBuyCommand command) {
    // 1. Idempotency Check
    List<ProductTransactionHistory> history =
        productTransactionHistoryRepository.findAllByRequestIdAndTransactionType(
            command.requestId(),
            ProductTransactionHistory.TransactionType.PURCHASE
        );

    if (!history.isEmpty()) {
        // 이미 구매한 이력 존재 -> 캐시된 결과 반환
        int totalPrice = history.stream()
            .mapToInt(h -> h.getPrice() * h.getQuantity())
            .sum();
        return new ProductBuyResult(totalPrice);
    }

    // 2. Process Purchase
    int totalPrice = 0;
    for (ProductBuyCommand.ProductInfo productInfo : command.productInfos()) {
        Product product = productRepository.findById(productInfo.productId())
            .orElseThrow(() -> new IllegalArgumentException("Product not found"));

        // 3. Deduct Inventory with Optimistic Lock
        product.buy(productInfo.quantity());

        int price = product.getPrice() * productInfo.quantity();
        totalPrice += price;

        // 4. Record Transaction History
        productTransactionHistoryRepository.save(
            new ProductTransactionHistory(
                command.requestId(),
                productInfo.productId(),
                productInfo.quantity(),
                price,
                ProductTransactionHistory.TransactionType.PURCHASE
            )
        );
    }

    return new ProductBuyResult(totalPrice);
}
```

#### Compensation Transaction: cancel()

```java
@Transactional
public ProductCancelResult cancel(ProductCancelCommand command) {
    // 1. Find Purchase History
    List<ProductTransactionHistory> purchaseHistories =
        productTransactionHistoryRepository.findAllByRequestIdAndTransactionType(
            command.requestId(),
            ProductTransactionHistory.TransactionType.PURCHASE
        );

    if (purchaseHistories.isEmpty()) {
        return new ProductCancelResult(0);  // Nothing to cancel
    }

    // 2. Check Cancel Idempotency
    List<ProductTransactionHistory> cancelHistories =
        productTransactionHistoryRepository.findAllByRequestIdAndTransactionType(
            command.requestId(),
            ProductTransactionHistory.TransactionType.CANCEL
        );

    if (!cancelHistories.isEmpty()) {
        // Already cancelled
        int totalPrice = cancelHistories.stream()
            .mapToInt(h -> h.getPrice())
            .sum();
        return new ProductCancelResult(totalPrice);
    }

    // 3. Restore Inventory
    int totalPrice = 0;
    for (ProductTransactionHistory history : purchaseHistories) {
        Product product = productRepository.findById(history.getProductId())
            .orElseThrow();

        product.cancel(history.getQuantity());  // Add back quantity
        totalPrice += history.getPrice();

        // 4. Record Cancel History
        productTransactionHistoryRepository.save(
            new ProductTransactionHistory(
                command.requestId(),
                history.getProductId(),
                history.getQuantity(),
                history.getPrice(),
                ProductTransactionHistory.TransactionType.CANCEL
            )
        );
    }

    return new ProductCancelResult(totalPrice);
}
```

**Product Domain Entity**:

```java
@Entity
public class Product {
    @Id @GeneratedValue
    private Long id;

    private int quantity;
    private int price;

    @Version  // Optimistic Locking
    private Long version;

    public void buy(int quantity) {
        if (this.quantity < quantity) {
            throw new IllegalArgumentException("재고 부족");
        }
        this.quantity -= quantity;
    }

    public void cancel(int quantity) {
        this.quantity += quantity;  // Restore inventory
    }
}
```

### 6.3 Point Service: 참여자 구현

**위치**: `point/src/main/java/me/geon/point/application/PointService.java`

#### Forward Transaction: use()

```java
@Transactional
public void use(PointUseCommand command) {
    // 1. Idempotency Check
    PointTransactionHistory useHistory =
        pointTransactionHistoryRepository.findByRequestIdAndTransactionType(
            command.requestId(),
            PointTransactionHistory.TransactionType.USE
        );

    if (useHistory != null) {
        // Already processed
        return;
    }

    // 2. Find User Point
    Point point = pointRepository.findByUserId(command.userId());
    if (point == null) {
        throw new IllegalArgumentException("Point not found");
    }

    // 3. Deduct Points with Optimistic Lock
    point.use(command.amount());

    // 4. Record Transaction History
    pointTransactionHistoryRepository.save(
        new PointTransactionHistory(
            command.requestId(),
            point.getId(),
            command.amount(),
            PointTransactionHistory.TransactionType.USE
        )
    );
}
```

#### Compensation Transaction: cancel()

```java
@Transactional
public void cancel(PointUseCancelCommand command) {
    // 1. Find Use History
    PointTransactionHistory useHistory =
        pointTransactionHistoryRepository.findByRequestIdAndTransactionType(
            command.requestId(),
            PointTransactionHistory.TransactionType.USE
        );

    if (useHistory == null) {
        // No use history -> nothing to cancel
        return;
    }

    // 2. Check Cancel Idempotency
    PointTransactionHistory cancelHistory =
        pointTransactionHistoryRepository.findByRequestIdAndTransactionType(
            command.requestId(),
            PointTransactionHistory.TransactionType.CANCEL
        );

    if (cancelHistory != null) {
        // Already cancelled
        return;
    }

    // 3. Restore Points
    Point point = pointRepository.findById(useHistory.getPointId())
        .orElseThrow();

    point.cancel(useHistory.getAmount());  // Add back points

    // 4. Record Cancel History
    pointTransactionHistoryRepository.save(
        new PointTransactionHistory(
            command.requestId(),
            point.getId(),
            useHistory.getAmount(),
            PointTransactionHistory.TransactionType.CANCEL
        )
    );
}
```

**Point Domain Entity**:

```java
@Entity
public class Point {
    @Id @GeneratedValue
    private Long id;

    private Long userId;
    private int amount;

    @Version  // Optimistic Locking
    private Long version;

    public void use(int amount) {
        if (this.amount < amount) {
            throw new IllegalArgumentException("포인트 부족");
        }
        this.amount -= amount;
    }

    public void cancel(int amount) {
        this.amount += amount;  // Restore points
    }
}
```

---

## 7. 주요 설계 패턴

### 7.1 Idempotency (멱등성)

동일한 요청을 여러 번 받아도 결과가 동일하도록 보장합니다.

**구현 방법:**
- `requestId` (orderId)로 Transaction History 조회
- 이미 처리된 요청이면 캐시된 결과 반환

```java
// Product Service
List<ProductTransactionHistory> history =
    productTransactionHistoryRepository.findAllByRequestIdAndTransactionType(
        command.requestId(),
        ProductTransactionHistory.TransactionType.PURCHASE
    );

if (!history.isEmpty()) {
    // 이미 처리됨 -> 결과 반환
    return cachedResult;
}
```

**중요성:**
- Network 장애로 인한 재시도 시 중복 실행 방지
- Retry 메커니즘과 함께 사용하여 안정성 향상

### 7.2 Optimistic Locking (낙관적 잠금)

동시성 제어를 위해 JPA의 `@Version`을 사용합니다.

```java
@Entity
public class Product {
    @Version
    private Long version;

    public void buy(int quantity) {
        this.quantity -= quantity;
        // version이 자동으로 증가
    }
}
```

**동작 원리:**
1. Entity를 읽을 때 version 값도 함께 조회
2. Update 시 version을 조건에 포함
   ```sql
   UPDATE product
   SET quantity = ?, version = version + 1
   WHERE id = ? AND version = ?
   ```
3. version이 변경되었다면 (다른 트랜잭션이 수정) `OptimisticLockException` 발생

**장점:**
- Lock을 걸지 않아 성능이 좋음
- Deadlock 발생 안함

**단점:**
- 충돌 시 재시도 필요 (Retry 메커니즘과 함께 사용)

### 7.3 Distributed Locking (분산 락)

Redis를 사용하여 분산 환경에서 동시성을 제어합니다.

**RedisLockService 구현:**

```java
@Component
public class RedisLockService {
    private final RedisTemplate<String, String> redisTemplate;

    public boolean tryLock(String key, String value, Duration timeout) {
        return Boolean.TRUE.equals(
            redisTemplate.opsForValue()
                .setIfAbsent(key, value, timeout)
        );
    }

    public void unlock(String key, String value) {
        String currentValue = redisTemplate.opsForValue().get(key);
        if (value.equals(currentValue)) {
            redisTemplate.delete(key);
        }
    }
}
```

**사용 예시:**

```java
// ProductController
@PostMapping("/buy")
public ResponseEntity<?> buy(@RequestBody ProductBuyApiRequest request) {
    String lockKey = "product:orchestration:" + request.requestId();

    if (!redisLockService.tryLock(lockKey, "value", Duration.ofSeconds(10))) {
        return ResponseEntity.status(HttpStatus.CONFLICT).build();
    }

    try {
        // Business logic
        return ResponseEntity.ok(result);
    } finally {
        redisLockService.unlock(lockKey, "value");
    }
}
```

**Lock Key 전략:**
- Product: `product:orchestration:{requestId}`
- Point: `point:orchestration:{requestId}`
- `requestId` (orderId) 단위로 락을 걸어 동일 주문의 중복 처리 방지

### 7.4 Retry Mechanism (재시도)

API 호출 실패 시 자동으로 재시도합니다.

```java
@Configuration
@EnableRetry
public class RetryConfig {
    // Spring Retry 활성화
}

// API Client에 적용
@Retryable(
    retryFor = {Exception.class},
    maxAttempts = 3,
    backoff = @Backoff(delay = 500)
)
public ProductBuyApiResponse buy(ProductBuyApiRequest request) {
    return restClient.post()
        .uri("/product/buy")
        .body(request)
        .retrieve()
        .body(ProductBuyApiResponse.class);
}
```

**설정:**
- 최대 3회 재시도
- 500ms 간격
- 모든 Exception에 대해 재시도

**주의사항:**
- Idempotency가 보장되어야 안전하게 재시도 가능
- 재시도 횟수와 간격은 비즈니스 요구사항에 맞게 조정

### 7.5 Transaction History (Saga Log)

각 서비스는 트랜잭션 이력을 저장하여 Saga 상태를 추적합니다.

**Product Transaction History:**

```java
@Entity
public class ProductTransactionHistory {
    @Id @GeneratedValue
    private Long id;

    private String requestId;          // Correlation ID
    private Long productId;
    private int quantity;
    private int price;

    @Enumerated(EnumType.STRING)
    private TransactionType transactionType;  // PURCHASE, CANCEL

    private LocalDateTime createdAt;

    public enum TransactionType {
        PURCHASE,  // Forward transaction
        CANCEL     // Compensation transaction
    }
}
```

**Point Transaction History:**

```java
@Entity
public class PointTransactionHistory {
    @Id @GeneratedValue
    private Long id;

    private String requestId;          // Correlation ID
    private Long pointId;
    private int amount;

    @Enumerated(EnumType.STRING)
    private TransactionType transactionType;  // USE, CANCEL

    private LocalDateTime createdAt;

    public enum TransactionType {
        USE,    // Forward transaction
        CANCEL  // Compensation transaction
    }
}
```

**역할:**
1. **Idempotency 구현**: 중복 요청 감지
2. **보상 트랜잭션 가능 여부 판단**: 실제로 실행된 트랜잭션만 보상
3. **감사 및 디버깅**: 전체 Saga 흐름 추적 가능
4. **비즈니스 분석**: 트랜잭션 패턴 분석

---

## 8. API 명세

### 8.1 Order Service API

#### 1) 주문 생성

```http
POST /order/create
Content-Type: application/json

{
  "items": [
    {
      "productId": 1,
      "quantity": 2
    },
    {
      "productId": 2,
      "quantity": 1
    }
  ]
}
```

**Response:**
```json
{
  "orderId": 123
}
```

#### 2) 주문 처리 (Saga 실행)

```http
POST /order/place
Content-Type: application/json

{
  "orderId": 123
}
```

**Success Response (200 OK):**
```json
{
  "message": "Order placed successfully"
}
```

**Failure Response (500 Internal Server Error):**
```json
{
  "message": "Order placement failed",
  "orderId": 123,
  "status": "FAIL"
}
```

### 8.2 Product Service API

#### 1) 상품 구매 (Forward Transaction)

```http
POST /product/buy
Content-Type: application/json

{
  "requestId": "123",
  "productInfos": [
    {
      "productId": 1,
      "quantity": 2
    },
    {
      "productId": 2,
      "quantity": 1
    }
  ]
}
```

**Response:**
```json
{
  "totalPrice": 400
}
```

**특징:**
- Idempotent: 동일 requestId로 재호출 시 캐시된 결과 반환
- Redis 분산 락 사용
- Optimistic locking으로 재고 차감

#### 2) 상품 구매 취소 (Compensation)

```http
POST /product/cancel
Content-Type: application/json

{
  "requestId": "123"
}
```

**Response:**
```json
{
  "totalPrice": 400
}
```

- totalPrice가 0이면 구매 이력 없음 (취소할 것이 없음)
- totalPrice > 0이면 취소 성공

### 8.3 Point Service API

#### 1) 포인트 사용 (Forward Transaction)

```http
POST /point/use
Content-Type: application/json

{
  "requestId": "123",
  "userId": 1,
  "amount": 400
}
```

**Response:** 200 OK (Empty body)

**특징:**
- Idempotent
- Redis 분산 락 사용
- Optimistic locking으로 포인트 차감

#### 2) 포인트 사용 취소 (Compensation)

```http
POST /point/use/cancel
Content-Type: application/json

{
  "requestId": "123"
}
```

**Response:** 200 OK (Empty body)

**특징:**
- USE 이력이 없으면 조용히 성공 반환 (Graceful handling)

---

## 9. 장단점 및 개선사항

### 9.1 현재 구현의 장점

1. **가시성 (Visibility)**
    - OrderCoordinator에서 전체 Saga 흐름을 한눈에 파악 가능
    - 디버깅과 모니터링이 쉬움

2. **명확한 보상 로직**
    - rollback 메서드에 모든 보상 로직이 집중
    - 역순 보상 전략이 명확

3. **강력한 멱등성**
    - Transaction History로 중복 실행 완벽 방지
    - 안전한 재시도 가능

4. **동시성 제어**
    - Optimistic Locking (Entity 레벨)
    - Distributed Locking (API 레벨)
    - 이중 안전장치로 데이터 무결성 보장

5. **Smart Compensation**
    - Product 취소 결과를 보고 Point 취소 여부 결정
    - 불필요한 API 호출 방지

### 9.2 현재 구현의 단점

1. **단일 장애점 (SPOF)**
    - OrderCoordinator가 다운되면 전체 Saga 중단
    - **개선:** Orchestrator 다중화, Saga State를 영속화

2. **동기 통신의 한계**
    - 모든 단계가 순차적으로 실행되어야 함
    - Long-running transaction에 취약
    - **개선:** 비동기 메시징 도입 (Kafka, RabbitMQ)

3. **Saga 상태 복구 불가**
    - Orchestrator가 중간에 죽으면 상태 복구 어려움
    - **개선:** Saga State Table 도입, 각 단계의 상태 저장

4. **타임아웃 처리 부재**
    - 무한정 기다릴 수 있음
    - **개선:** 각 단계별 타임아웃 설정, TTL 관리

5. **격리성 부족 (Isolation)**
    - 중간 상태가 다른 트랜잭션에 보임
    - 예: Product 재고는 차감했지만 Order는 아직 COMPLETED가 아님
    - **개선:** Semantic Lock, Countermeasures 패턴 적용

6. **하드코딩된 값**
    - userId가 1L로 고정
    - **개선:** 실제 사용자 인증 시스템 연동

### 9.3 개선 방안

#### 9.3.1 Saga State 영속화

```java
@Entity
public class SagaState {
    @Id
    private String sagaId;  // orderId

    @Enumerated(EnumType.STRING)
    private SagaStatus status;  // STARTED, PRODUCT_COMPLETED, POINT_COMPLETED, COMPLETED, ROLLING_BACK, FAILED

    private String currentStep;
    private LocalDateTime startedAt;
    private LocalDateTime updatedAt;

    public enum SagaStatus {
        STARTED,
        PRODUCT_COMPLETED,
        POINT_COMPLETED,
        COMPLETED,
        ROLLING_BACK,
        FAILED
    }
}
```

**장점:**
- Orchestrator 재시작 시 중단된 Saga 재개 가능
- 현재 어느 단계인지 명확히 파악
- 장애 복구 시나리오 지원

#### 9.3.2 비동기 메시징

```java
// Event-driven compensation
@EventListener
public void onProductPurchaseFailed(ProductPurchaseFailedEvent event) {
    // Trigger compensation asynchronously
    sagaCompensationService.compensate(event.getSagaId());
}
```

**장점:**
- 느슨한 결합
- 비동기 처리로 성능 향상
- Resilience 향상

#### 9.3.3 Circuit Breaker 적용

```java
@CircuitBreaker(name = "productService", fallbackMethod = "buyFallback")
public ProductBuyApiResponse buy(ProductBuyApiRequest request) {
    // API call
}

private ProductBuyApiResponse buyFallback(ProductBuyApiRequest request, Exception ex) {
    log.error("Circuit breaker opened for product service", ex);
    throw new ServiceUnavailableException("Product service is temporarily unavailable");
}
```

**장점:**
- 장애 전파 방지
- Fast Fail로 사용자 경험 개선

#### 9.3.4 Saga Monitoring Dashboard

- 각 Saga의 현재 상태 시각화
- 실패율, 평균 소요 시간 메트릭 수집
- Alert 설정 (실패율 임계값 초과 시)

#### 9.3.5 Semantic Lock 패턴

```java
// OrderService
public void request(Long orderId) {
    Order order = orderRepository.findById(orderId).orElseThrow();
    order.request();  // CREATED -> REQUEST

    // Semantic Lock: 다른 트랜잭션이 이 Order를 건드리지 못하게
    order.setSagaLocked(true);
    order.setSagaLockTimestamp(LocalDateTime.now());
}
```

**장점:**
- Saga 진행 중 다른 작업이 Order를 수정하는 것을 방지
- Timeout으로 Deadlock 방지

### 9.4 프로덕션 체크리스트

프로덕션 환경에 배포하기 전 고려사항:

- [ ] Saga State 영속화 구현
- [ ] Saga 타임아웃 메커니즘 추가
- [ ] Circuit Breaker 적용
- [ ] 비동기 메시징 도입 검토
- [ ] Monitoring & Alerting 구축
- [ ] Distributed Tracing (Zipkin, Jaeger) 도입
- [ ] 부분 실패 시나리오 테스트
- [ ] 성능 테스트 (Concurrency, Throughput)
- [ ] Chaos Engineering (장애 주입 테스트)
- [ ] SLA 정의 (각 단계의 최대 소요 시간)

---

## 10. 참고자료

### 관련 문서
- [2PC (Two-Phase Commit)](./2PC.md) - 전통적인 분산 트랜잭션 프로토콜
- [TCC (Try-Confirm-Cancel)](./TCC.md) - 또 다른 분산 트랜잭션 패턴

### 외부 자료
- [Saga Pattern - Chris Richardson](https://microservices.io/patterns/data/saga.html)
- [Saga Orchestration vs Choreography](https://blog.couchbase.com/saga-pattern-implement-business-transactions-using-microservices-part/)
- [Event Sourcing and CQRS](https://martinfowler.com/eaaDev/EventSourcing.html)