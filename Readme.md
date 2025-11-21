# E-Commerce 분산 트랜잭션 패턴

이 프로젝트는 마이크로서비스 환경에서의 **분산 트랜잭션 패턴**들을 이커머스 주문 처리 시나리오로 구현합니다.

## 목차
- [1. 분산 트랜잭션 개요](#1-분산-트랜잭션-개요)
- [2. 분산 트랜잭션 패턴 비교](#2-분산-트랜잭션-패턴-비교)
- [3. 2PC (Two-Phase Commit)](#3-2pc-two-phase-commit)
- [4. TCC (Try-Confirm-Cancel)](#4-tcc-try-confirm-cancel)
- [5. Saga Pattern](#5-saga-pattern)
- [6. 본 프로젝트: Saga Choreography 구현](#6-본-프로젝트-saga-choreography-구현)
- [7. 실행 방법](#7-실행-방법)

---

## 1. 분산 트랜잭션 개요

### 왜 분산 트랜잭션이 필요한가?

마이크로서비스 아키텍처에서는 각 서비스가 독립적인 데이터베이스를 가지므로, 전통적인 ACID 트랜잭션을 사용할 수 없습니다.

**실제 온라인 쇼핑몰 주문 처리 과정:**
1. 주문 정보를 주문 DB에 저장
2. 재고를 재고 DB에서 차감
3. 포인트를 회원 DB에서 차감

만약 3번에서 실패하면? 1, 2번은 이미 완료되어 데이터 불일치가 발생합니다.

### 해결 방안

```mermaid
flowchart LR
    subgraph 패턴["분산 트랜잭션 패턴"]
        A[2PC] --> D[강한 일관성]
        B[TCC] --> E[예약 기반]
        C[Saga] --> F[최종 일관성]
    end

    style A fill:#ff9999
    style B fill:#99ff99
    style C fill:#9999ff
```

---

## 2. 분산 트랜잭션 패턴 비교

### 패턴별 특징 요약

| 특성 | 2PC | TCC | Saga |
|------|-----|-----|------|
| **일관성** | 강한 일관성 | 강한 일관성 | 최종 일관성 |
| **성능** | 낮음 (락 점유) | 중간 | 높음 |
| **복잡도** | 낮음 | 높음 (3단계 API) | 중간 |
| **격리성** | 높음 | 높음 | 낮음 |
| **장애 복구** | 어려움 | 중간 | 유연함 |
| **적합 환경** | 단일 애플리케이션 | 예약 시스템 | MSA |

### 패턴 선택 가이드

```mermaid
flowchart TD
    A[분산 트랜잭션 필요] --> B{강한 일관성이<br/>반드시 필요한가?}
    B -->|Yes| C{리소스 예약이<br/>필요한가?}
    B -->|No| D[Saga 패턴]
    C -->|Yes| E[TCC 패턴]
    C -->|No| F[2PC]

    D --> G{서비스 간<br/>결합도?}
    G -->|낮게 유지| H[Choreography]
    G -->|높아도 됨| I[Orchestration]

    style H fill:#9999ff,color:#fff
    style I fill:#99ff99,color:#fff
    style E fill:#ffff99
    style F fill:#ff9999
```

---

## 3. 2PC (Two-Phase Commit)

### 개념

2PC는 **"전부 성공하거나, 전부 실패하거나"**를 보장하는 프로토콜입니다.

```mermaid
sequenceDiagram
    participant C as Coordinator
    participant P1 as Participant 1
    participant P2 as Participant 2

    Note over C,P2: Phase 1: Prepare
    C->>P1: PREPARE
    C->>P2: PREPARE
    P1->>P1: 작업 수행 (커밋 X)
    P2->>P2: 작업 수행 (커밋 X)
    P1-->>C: YES
    P2-->>C: YES

    Note over C,P2: Phase 2: Commit
    C->>P1: COMMIT
    C->>P2: COMMIT
    P1->>P1: 커밋 확정
    P2->>P2: 커밋 확정
    P1-->>C: ACK
    P2-->>C: ACK
```

### 장단점

**장점:**
- 강한 데이터 일관성 보장
- 구현이 상대적으로 단순

**단점:**
- 성능 오버헤드 (락 장시간 점유)
- 단일 장애점 (Coordinator)
- 데드락 위험성 높음

### Java 구현 (Atomikos)

```java
@Transactional(transactionManager = "jtaTransactionManager")
public void processOrder(OrderRequest request) {
    // 주문 DB에 저장
    orderRepository.save(new Order(request));

    // 재고 DB에서 차감
    stockRepository.decreaseStock(request.getProductId(), request.getQuantity());

    // 어느 하나라도 실패하면 Atomikos가 2PC를 통해 롤백
}
```

> 상세 내용: [docs/2PC.md](docs/2PC.md)

---

## 4. TCC (Try-Confirm-Cancel)

### 개념

TCC는 트랜잭션을 **Try, Confirm, Cancel** 세 단계로 분리하여 애플리케이션 레이어에서 관리합니다.

```mermaid
sequenceDiagram
    participant Client
    participant Order as Order Service
    participant Product as Product Service
    participant Point as Point Service

    Client->>Order: 주문 요청

    Note over Order,Point: Try Phase (예약)
    Order->>Product: 재고 예약
    Product-->>Order: 예약 성공
    Order->>Point: 포인트 예약
    Point-->>Order: 예약 성공

    Note over Order,Point: Confirm Phase (확정)
    Order->>Product: 재고 확정
    Order->>Point: 포인트 확정

    Order-->>Client: 주문 완료
```

### 3단계 동작

| 단계 | 설명 | 예시 |
|------|------|------|
| **Try** | 리소스 예약/검증 | 재고 10개 예약 |
| **Confirm** | 예약 확정 | 예약된 재고 확정 차감 |
| **Cancel** | 예약 취소 | 예약된 재고 원복 |

### 장단점

**장점:**
- 2PC 대비 성능 우수 (락 장시간 점유 X)
- 장애복구와 재시도 처리에 유연

**단점:**
- 모든 API가 멱등적이어야 함
- 설계와 구현 복잡도 높음
- 3개의 API를 모두 구현해야 함

> 상세 내용: [docs/TCC.md](docs/TCC.md)

---

## 5. Saga Pattern

### 개념

Saga는 하나의 큰 트랜잭션을 **여러 로컬 트랜잭션으로 분할**하고, 실패 시 **보상 트랜잭션**으로 롤백합니다.

### 특징

- **Eventual Consistency**: 최종적 일관성 보장
- **Compensating Transaction**: 실패 시 이전 단계를 되돌림
- **No Isolation**: 중간 상태가 다른 트랜잭션에 보일 수 있음

### Orchestration vs Choreography

```mermaid
flowchart TB
    subgraph Orchestration["Orchestration (중앙 집중)"]
        direction TB
        OC[Orchestrator] --> S1[Service 1]
        OC --> S2[Service 2]
        OC --> S3[Service 3]
    end

    subgraph Choreography["Choreography (이벤트 기반)"]
        direction TB
        C1[Service 1] -->|Event| C2[Service 2]
        C2 -->|Event| C3[Service 3]
        C3 -->|Event| C1
    end

    style OC fill:#ff9999
```

| 방식 | 장점 | 단점 |
|------|------|------|
| **Orchestration** | 전체 흐름 파악 용이, 디버깅 쉬움 | 단일 장애점, Orchestrator 복잡도 |
| **Choreography** | 느슨한 결합, 단일 장애점 없음 | 전체 흐름 파악 어려움, 디버깅 복잡 |

> Orchestration 상세 내용: [docs/SAGA_ORCHESTRATION.md](docs/SAGA_ORCHESTRATION.md)

---

## 6. 본 프로젝트: Saga Choreography 구현

현재 브랜치는 **Saga Pattern - Choreography** 방식을 구현합니다.

### 아키텍처

```mermaid
flowchart TB
    subgraph Services
        ORDER[Order Service<br/>Port 8083]
        PRODUCT[Product Service<br/>Port 8082]
        POINT[Point Service<br/>Port 8081]
    end

    subgraph Kafka[Kafka Broker :9092]
        T1([order-placed])
        T2([quantity-decreased])
        T3([quantity-decreased-fail])
        T4([point-used])
        T5([point-use-fail])
    end

    ORDER -->|publish| T1
    PRODUCT -->|publish| T2
    PRODUCT -->|publish| T3
    POINT -->|publish| T4
    POINT -->|publish| T5

    T1 -->|consume| PRODUCT
    T2 -->|consume| POINT
    T3 -->|consume| ORDER
    T4 -->|consume| ORDER
    T5 -->|consume| PRODUCT
```

### 기술 스택

- **Spring Boot 3.5.6** + Java 17
- **Spring Kafka** - 이벤트 메시징
- **Spring Data JPA** - 데이터 접근
- **MySQL 8.0** - 데이터베이스
- **Redis 7.0** - 분산 락

---

### 이벤트 흐름

#### 성공 시나리오 (Happy Path)

```mermaid
sequenceDiagram
    participant O as Order Service
    participant K as Kafka
    participant P as Product Service
    participant PT as Point Service

    O->>O: 주문 생성 (CREATED → REQUEST)
    O->>K: OrderPlacedEvent
    Note over K: topic: order-placed

    K->>P: consume (groupId: order-placed-consumer)
    P->>P: 재고 차감
    P->>K: QuantityDecreasedEvent
    Note over K: topic: quantity-decreased

    K->>PT: consume (groupId: quantity-decreased-consumer)
    PT->>PT: 포인트 사용
    PT->>K: PointUsedEvent
    Note over K: topic: point-used

    K->>O: consume (groupId: point-used-consumer)
    O->>O: 주문 완료 (COMPLETED)
```

#### 실패 시나리오 - 포인트 부족

```mermaid
sequenceDiagram
    participant O as Order Service
    participant K as Kafka
    participant P as Product Service
    participant PT as Point Service

    O->>O: 주문 생성 (CREATED → REQUEST)
    O->>K: OrderPlacedEvent
    Note over K: topic: order-placed

    K->>P: consume (groupId: order-placed-consumer)
    P->>P: 재고 차감 성공
    P->>K: QuantityDecreasedEvent
    Note over K: topic: quantity-decreased

    K->>PT: consume (groupId: quantity-decreased-consumer)
    PT->>PT: 포인트 사용 실패 (잔액 부족)
    PT->>K: PointUsedFailEvent
    Note over K: topic: point-use-fail

    K->>P: consume (groupId: point-use-fail-consumer)
    P->>P: 재고 복원 (보상 트랜잭션)
    P->>K: QuantityDecreasedFailEvent
    Note over K: topic: quantity-decreased-fail

    K->>O: consume (groupId: quantity-decreased-fail-consumer)
    O->>O: 주문 실패 (FAILED)
```

---

### Kafka 토픽 및 Consumer Group

```mermaid
flowchart LR
    subgraph Topics[Kafka Topics]
        T1[order-placed]
        T2[quantity-decreased]
        T3[quantity-decreased-fail]
        T4[point-used]
        T5[point-use-fail]
    end

    subgraph Producers[Producers]
        OP[OrderPlacedProducer]
        QDP[QuantityDecreaseProducer]
        QDFP[QuantityDecreaseFailProducer]
        PUP[PointUsedProducer]
        PUFP[PointUsedFailProducer]
    end

    subgraph Consumers[Consumers + GroupId]
        OPC[OrderPlacedConsumer<br/>group: order-placed-consumer]
        QDC[QuantityDecreasedConsumer<br/>group: quantity-decreased-consumer]
        QDFC[QuantityDecreasedFailConsumer<br/>group: quantity-decreased-fail-consumer]
        PUC[PointUsedConsumer<br/>group: point-used-consumer]
        PUFC[PointUseFailConsumer<br/>group: point-use-fail-consumer]
    end

    OP --> T1
    QDP --> T2
    QDFP --> T3
    PUP --> T4
    PUFP --> T5

    T1 --> OPC
    T2 --> QDC
    T3 --> QDFC
    T4 --> PUC
    T5 --> PUFC
```

### 상세 토픽 정보

| 토픽명 | Producer | Consumer | GroupId | 이벤트 타입 |
|--------|----------|----------|---------|-------------|
| `order-placed` | OrderPlacedProducer | OrderPlacedConsumer | `order-placed-consumer` | OrderPlacedEvent |
| `quantity-decreased` | QuantityDecreaseProducer | QuantityDecreasedConsumer | `quantity-decreased-consumer` | QuantityDecreasedEvent |
| `quantity-decreased-fail` | QuantityDecreaseFailProducer | QuantityDecreasedFailConsumer | `quantity-decreased-fail-consumer` | QuantityDecreasedFailEvent |
| `point-used` | PointUsedProducer | PointUsedConsumer | `point-used-consumer` | PointUsedEvent |
| `point-use-fail` | PointUsedFailProducer | PointUseFailConsumer | `point-use-fail-consumer` | PointUsedFailEvent |

---

### 이벤트 구조

```mermaid
classDiagram
    class OrderPlacedEvent {
        +Long orderId
        +List~ProductInfo~ productInfos
    }

    class ProductInfo {
        +Long productId
        +Long quantity
    }

    class QuantityDecreasedEvent {
        +Long orderId
        +Long totalPrice
    }

    class QuantityDecreasedFailEvent {
        +Long orderId
    }

    class PointUsedEvent {
        +Long orderId
    }

    class PointUsedFailEvent {
        +Long orderId
    }

    OrderPlacedEvent --> ProductInfo
```

### 이벤트 JSON 예시

**OrderPlacedEvent**
```json
{
  "orderId": 1,
  "productInfos": [
    { "productId": 1, "quantity": 2 },
    { "productId": 2, "quantity": 1 }
  ]
}
```

**QuantityDecreasedEvent**
```json
{
  "orderId": 1,
  "totalPrice": 500
}
```

---

### 보상 트랜잭션

Saga에서 실패가 발생했을 때 이전에 완료된 로컬 트랜잭션을 취소하는 역방향 트랜잭션입니다.

```mermaid
flowchart TD
    A[Point Service: 포인트 사용 실패] -->|PointUsedFailEvent| B[Kafka]
    B -->|topic: point-use-fail| C[Product Service]
    C -->|재고 복원 cancel| D[Product: 재고 원복]
    D -->|QuantityDecreasedFailEvent| E[Kafka]
    E -->|topic: quantity-decreased-fail| F[Order Service]
    F -->|주문 상태 변경| G[Order: FAILED]

    style A fill:#ff6b6b,color:#fff
    style G fill:#ff6b6b,color:#fff
    style D fill:#4ecdc4,color:#fff
```

### 핵심 설계 패턴

#### 1. 멱등성 (Idempotency)

```java
// ProductService.buy()
if (productTransactionHistoryRepository.findByRequestId(requestId).isPresent()) {
    return; // 이미 처리된 요청
}
```

#### 2. 낙관적 락 (Optimistic Locking)

```java
@Entity
public class Product {
    @Version
    private Long version;
    // ...
}
```

#### 3. 트랜잭션 안전성

```java
// OrderService - 커밋 후 이벤트 발행
TransactionSynchronizationManager.registerSynchronization(
    new TransactionSynchronization() {
        @Override
        public void afterCommit() {
            orderPlacedProducer.send(event);
        }
    }
);
```

---

### 마이크로서비스 구성

| 서비스 | 포트 | 데이터베이스 | 역할 |
|--------|------|--------------|------|
| **Order Service** | 8083 | tx_order | 주문 관리, Saga 시작점 |
| **Product Service** | 8082 | tx_product | 상품 재고 관리 |
| **Point Service** | 8081 | tx_point | 사용자 포인트 관리 |

---

## 7. 실행 방법

### 1. 인프라 실행

```bash
docker-compose up -d
```

이 명령은 다음을 실행합니다:
- MySQL 8.0 (Port 3306)
- Redis 7.0 (Port 6379)
- Zookeeper (Port 2181)
- Kafka (Port 9092)

### 2. 데이터베이스 생성

```sql
CREATE DATABASE tx_order;
CREATE DATABASE tx_product;
CREATE DATABASE tx_point;
```

### 3. 마이크로서비스 실행

```bash
# Order Service
./gradlew :order:bootRun

# Product Service
./gradlew :product:bootRun

# Point Service
./gradlew :point:bootRun
```

### 4. API 테스트

**주문 생성:**
```http
POST http://localhost:8083/order/create
Content-Type: application/json

{
  "userId": 1,
  "orderItems": [
    { "productId": 1, "quantity": 2 }
  ]
}
```

**주문 처리:**
```http
POST http://localhost:8083/order/place
Content-Type: application/json

{
  "orderId": 1
}
```

---

## 프로젝트 구조

```
ecommerce-distributed-tx/
├── order/                          # Order 마이크로서비스
│   └── src/main/java/me/geon/order/
│       ├── application/            # 서비스 계층
│       ├── domain/                 # 도메인 엔티티
│       ├── infrastructure/         # Kafka Producer
│       └── interfaces/             # Controller, Consumer
│
├── product/                        # Product 마이크로서비스
├── point/                          # Point 마이크로서비스
├── monolithic/                     # 모놀리식 버전 (참고용)
│
├── docs/                           # 분산 트랜잭션 패턴 문서
│   ├── 2PC.md
│   ├── TCC.md
│   └── SAGA_ORCHESTRATION.md
│
└── docker-compose.yml              # 인프라 설정
```

---

## 개선 가능 사항

1. **Dead Letter Queue (DLQ)** - 실패한 메시지 처리
2. **Saga 타임아웃** - 일정 시간 응답이 없는 Saga 처리
3. **분산 추적** - Sleuth/Zipkin을 통한 트레이싱
4. **Circuit Breaker** - 장애 전파 방지
5. **이벤트 소싱** - 이벤트 기반 상태 관리

---

## 참고 자료

- [Microservices Patterns - Chris Richardson](https://microservices.io/patterns/data/saga.html)
- [Spring Kafka Documentation](https://docs.spring.io/spring-kafka/docs/current/reference/html/)
- [Atomikos Documentation](https://www.atomikos.com/Documentation/WebHome)