# TCC (Try-Confirm-Cancel) 정리

## TCC란?

TCC는 분산 시스템에서 데이터 정합성을 보장하기 위해 사용하는 분산 트랜잭션 처리 방식 중 하나입니다.

전통적인 트랜잭션은 데이터베이스의 롤백, 커밋에 의존하는 반면 TCC에서는 트랜잭션을 애플리케이션 레이어에서 논리적으로 관리하며 전체 과정을 Try, Confirm, Cancel 세 단계로 분리하여 처리합니다.

![img.png](../img/TCC.png)

## TCC의 3단계

### 1. Try 단계
- 리소스를 점유 가능한지 검사
- 점유가 가능하다면 임시로 예약

### 2. Confirm 단계
- 예약된 리소스를 확정
- 실제로 데이터베이스에 반영

### 3. Cancel 단계
- 예약 도중에 에러가 발생했을 때 예약 상태를 취소
- 원복 처리

## TCC 동작 예시

1. 클라이언트에서 주문과 결제 요청
2. Order 서버가 코디네이터가 되어:
   - Product 서버로 재고 예약 요청
   - Point 서버에 사용 예약 요청
3. 예약에 모두 성공하면 순차적으로 확정 요청
4. 예약 도중 실패하면 예약했던 항목들을 모두 취소
   - 예: 재고 예약 성공 → 포인트 예약 실패 → 재고 예약 취소

## TCC의 특징

- 각 단계의 API가 멱등하게 설계되어야 함
- 예기치 않은 장애나 네트워크 장애 상황에서도 데이터 정합성이 깨지지 않도록 보장

## 장점

### 1. 확장성과 성능에 유리
- 전통적인 2PC처럼 전역 트랜잭션을 유지하지 않음
- 각 서비스가 로컬 트랜잭션만 처리
- DB 커넥션이나 락을 장시간 점유하지 않아 성능상 유리
- Long 트랜잭션에도 비교적 안전하게 대응 가능

### 2. 장애복구와 재시도 처리에 유연
- 장애 발생 시 각 단계의 상태를 기준으로 처리
- 비즈니스 정책에 따라 Confirm/Cancel을 유연하게 결정 가능

## 단점

- 모든 단계의 API를 멱등적으로 설계해야 함
- 네트워크 오류 발생 시 재시도 등의 설계 필요
- 기존 시스템에 비해 설계와 구현이 복잡해짐


## 현재 프로젝트 TCC 설명

### 1. 정상 케이스 (Happy Path)

사용자가 주문을 생성하고 결제를 진행하는 가장 일반적인 성공 시나리오입니다.

```mermaid
sequenceDiagram
    participant Client
    participant OrderController
    participant OrderCoordinator
    participant OrderService
    participant ProductAPI
    participant PointAPI
    
    Note over Client,PointAPI: 1. 주문 생성 단계
    Client->>OrderController: POST /order (상품정보)
    OrderController->>OrderService: createOrder()
    OrderService->>OrderService: Order 생성 (CREATED 상태)
    OrderController-->>Client: orderId 반환
    
    Note over Client,PointAPI: 2. TRY 단계 (리소스 예약)
    Client->>OrderController: POST /order/place (orderId)
    OrderController->>OrderCoordinator: placeOrder()
    OrderCoordinator->>OrderService: reserve(orderId)
    OrderService->>OrderService: Order: CREATED → RESERVED
    
    OrderCoordinator->>ProductAPI: reserve(재고예약)
    ProductAPI->>ProductAPI: Product: 재고 예약 (RESERVED)
    ProductAPI-->>OrderCoordinator: 예약 성공, 총액 반환
    
    OrderCoordinator->>PointAPI: reserve(포인트예약)
    PointAPI->>PointAPI: Point: 포인트 예약 (RESERVED)
    PointAPI-->>OrderCoordinator: 예약 성공
    
    Note over Client,PointAPI: 3. CONFIRM 단계 (예약 확정)
    OrderCoordinator->>ProductAPI: confirm(재고확정)
    ProductAPI->>ProductAPI: Product: RESERVED → CONFIRMED
    ProductAPI->>ProductAPI: 실제 재고 차감
    ProductAPI-->>OrderCoordinator: 확정 완료
    
    OrderCoordinator->>PointAPI: confirm(포인트확정)
    PointAPI->>PointAPI: Point: RESERVED → CONFIRMED  
    PointAPI->>PointAPI: 실제 포인트 차감
    PointAPI-->>OrderCoordinator: 확정 완료
    
    OrderCoordinator->>OrderService: confirm(주문확정)
    OrderService->>OrderService: Order: RESERVED → CONFIRMED
    OrderService->>OrderService: Order: CONFIRMED → COMPLETED
    OrderCoordinator-->>OrderController: 성공 완료
    OrderController-->>Client: 주문 완료
```

**단계별 상세 설명:**

1. **주문 생성**: 클라이언트가 구매하고 싶은 상품 정보를 담아 주문을 생성합니다. 이때 Order는 `CREATED` 상태가 됩니다.

2. **TRY 단계 (리소스 예약)**:
   - Order를 `RESERVED` 상태로 변경
   - Product 서비스에서 필요한 재고를 임시로 예약 (`reservedQuantity` 증가)
   - Point 서비스에서 결제에 필요한 포인트를 임시로 예약 (`reservedAmount` 증가)
   - 모든 예약이 성공해야 다음 단계로 진행

3. **CONFIRM 단계 (예약 확정)**:
   - Product 서비스에서 예약된 재고를 실제로 차감 (`quantity` 감소, `reservedQuantity` 감소)
   - Point 서비스에서 예약된 포인트를 실제로 차감 (`amount` 감소, `reservedAmount` 감소)  
   - Order를 최종 `COMPLETED` 상태로 변경

### 2. 예외 플로우 (Exception Flows)

분산 시스템에서 네트워크 장애, 서비스 장애, 비즈니스 로직 실패 등으로 인해 발생할 수 있는 예외 상황들입니다.

#### 케이스 1: TRY 단계 실패 (보상 트랜잭션 발동)

```mermaid
sequenceDiagram
    participant Client
    participant OrderCoordinator
    participant OrderService
    participant ProductAPI
    participant PointAPI
    
    Note over Client,PointAPI: TRY 단계에서 실패 발생
    Client->>OrderCoordinator: placeOrder()
    OrderCoordinator->>OrderService: reserve()
    OrderService->>OrderService: Order: CREATED → RESERVED ✓
    
    OrderCoordinator->>ProductAPI: reserve()
    ProductAPI->>ProductAPI: Product: 재고 예약 성공 ✓
    ProductAPI-->>OrderCoordinator: 성공
    
    OrderCoordinator->>PointAPI: reserve()
    PointAPI->>PointAPI: ❌ 포인트 부족! 예약 실패
    PointAPI-->>OrderCoordinator: 실패 응답
    
    Note over Client,PointAPI: 보상 트랜잭션 (Rollback)
    OrderCoordinator->>OrderService: cancel()
    OrderService->>OrderService: Order: RESERVED → CANCELLED
    
    OrderCoordinator->>ProductAPI: cancel()
    ProductAPI->>ProductAPI: Product: RESERVED → CANCELLED
    ProductAPI->>ProductAPI: 예약된 재고 복원
    
    OrderCoordinator->>PointAPI: cancel()
    PointAPI->>PointAPI: Point: 취소 처리 (이미 실패했으므로 idempotent)
    
    OrderCoordinator-->>Client: ❌ 주문 실패
```

**발생 가능한 TRY 단계 실패 원인:**
- **재고 부족**: 동시 주문으로 인한 재고 소진
- **포인트 부족**: 사용자 보유 포인트 < 결제 금액
- **서비스 다운**: Product/Point 서비스 장애
- **네트워크 오류**: API 호출 타임아웃
- **비즈니스 규칙 위반**: 구매 제한 등

**보상 트랜잭션 처리:**
- 이미 성공한 예약들을 역순으로 취소
- 각 서비스의 `cancel()` API는 멱등성을 보장해야 함
- 모든 리소스를 원상태로 복구

#### 케이스 2: CONFIRM 단계 실패 (PENDING 상태)

```mermaid
sequenceDiagram
    participant Client
    participant OrderCoordinator
    participant OrderService
    participant ProductAPI
    participant PointAPI
    
    Note over Client,PointAPI: TRY 단계 모두 성공
    OrderCoordinator->>ProductAPI: reserve() ✓
    OrderCoordinator->>PointAPI: reserve() ✓
    
    Note over Client,PointAPI: CONFIRM 단계에서 실패 발생
    OrderCoordinator->>ProductAPI: confirm()
    ProductAPI->>ProductAPI: Product: RESERVED → CONFIRMED ✓
    ProductAPI-->>OrderCoordinator: 성공
    
    OrderCoordinator->>PointAPI: confirm()
    PointAPI->>PointAPI: ❌ 네트워크 타임아웃!
    PointAPI-->>OrderCoordinator: 실패/타임아웃
    
    Note over Client,PointAPI: 부분 실패 상태 - PENDING
    OrderCoordinator->>OrderService: pending()
    OrderService->>OrderService: Order: RESERVED → PENDING
    
    Note over Client,PointAPI: 현재 상태 (데이터 불일치)
    Note over ProductAPI: Product: CONFIRMED (실제 재고 차감됨)
    Note over PointAPI: Point: RESERVED (포인트는 여전히 예약 상태)
    Note over OrderService: Order: PENDING (수동 처리 필요)
    
    OrderCoordinator-->>Client: ⚠️ 처리 중 오류 발생
```

**CONFIRM 단계 실패의 심각성:**

CONFIRM 단계 실패는 TRY 단계 실패보다 훨씬 심각한 문제입니다. 왜냐하면:

1. **부분 성공 상태**: 일부 서비스는 확정되고, 일부는 여전히 예약 상태
2. **데이터 불일치**: 
   - Product: 재고는 실제로 차감됨 (CONFIRMED)
   - Point: 포인트는 여전히 예약 상태 (RESERVED)
   - Order: 애매한 PENDING 상태
3. **자동 복구 불가**: 어떤 서비스가 성공하고 실패했는지 정확히 파악하기 어려움
4. **리소스 점유**: 예약된 리소스가 계속 점유되어 다른 주문에 영향

**PENDING 상태 해결 방안:**

1. **수동 개입**: 관리자가 직접 상태를 확인하고 처리
2. **재시도 메커니즘**: 주기적으로 PENDING 상태 주문을 재처리
3. **Saga 패턴**: 더 정교한 보상 트랜잭션 로직 구현
4. **모니터링 강화**: PENDING 상태 발생 시 즉시 알림

### 3. 상태 전이도 (State Transition Diagram)

```mermaid
stateDiagram-v2
    [*] --> CREATED: POST /order
    
    CREATED --> RESERVED: TRY 단계 시작
    
    RESERVED --> CONFIRMED: CONFIRM 성공
    RESERVED --> CANCELLED: TRY/CONFIRM 실패
    RESERVED --> PENDING: CONFIRM 부분 실패
    
    CONFIRMED --> COMPLETED: 최종 완료
    
    CANCELLED --> [*]: 주문 종료
    COMPLETED --> [*]: 주문 종료
    
    PENDING --> CONFIRMED: 수동 복구 성공
    PENDING --> CANCELLED: 수동 복구 실패
    
    note right of PENDING
        수동 개입 필요
        시스템 불일치 상태
    end note
```

### 4. PENDING 상태의 세부 케이스 분석

PENDING 상태에서도 각 서비스의 확정 여부에 따라 다양한 경우의 수가 존재합니다. 각 케이스별로 발생 시나리오와 복구 전략이 다릅니다.

#### 케이스 1: Order=PENDING, Product=RESERVED, Point=RESERVED
**"아무것도 확정되지 않은 PENDING"**

```mermaid
sequenceDiagram
    participant OrderCoordinator
    participant ProductAPI
    participant PointAPI
    participant OrderService
    
    Note over OrderCoordinator,OrderService: TRY 단계 모두 성공
    OrderCoordinator->>ProductAPI: reserve() ✓
    ProductAPI-->>OrderCoordinator: RESERVED
    OrderCoordinator->>PointAPI: reserve() ✓  
    PointAPI-->>OrderCoordinator: RESERVED
    
    Note over OrderCoordinator,OrderService: CONFIRM 단계 시작
    OrderCoordinator->>ProductAPI: confirm()
    ProductAPI->>ProductAPI: ❌ DB 장애 발생!
    ProductAPI-->>OrderCoordinator: 500 Internal Error
    
    Note over OrderCoordinator,OrderService: 첫 번째 confirm부터 실패
    OrderCoordinator->>OrderService: pending()
    OrderService->>OrderService: Order: RESERVED → PENDING
```

**발생 시나리오:**
- Product의 confirm() 호출 시점에 즉시 실패
- Product 서비스 DB 장애, 네트워크 단절
- Point confirm()은 아예 시도하지 못함
- **결과**: 모든 리소스가 여전히 예약 상태로 남아있음

#### 케이스 2: Order=PENDING, Product=CONFIRMED, Point=RESERVED
**"Product만 확정된 PENDING (가장 위험한 상태)"**

```mermaid
sequenceDiagram
    participant OrderCoordinator
    participant ProductAPI
    participant PointAPI
    participant OrderService
    
    Note over OrderCoordinator,OrderService: TRY 단계 모두 성공
    OrderCoordinator->>ProductAPI: reserve() ✓
    OrderCoordinator->>PointAPI: reserve() ✓
    
    Note over OrderCoordinator,OrderService: CONFIRM 단계 시작
    OrderCoordinator->>ProductAPI: confirm()
    ProductAPI->>ProductAPI: Product: RESERVED → CONFIRMED ✓
    ProductAPI->>ProductAPI: 실제 재고 차감 완료
    ProductAPI-->>OrderCoordinator: 200 OK
    
    OrderCoordinator->>PointAPI: confirm()
    PointAPI->>PointAPI: ❌ 네트워크 타임아웃!
    PointAPI-->>OrderCoordinator: Timeout Exception
    
    Note over OrderCoordinator,OrderService: 부분 성공 상태
    OrderCoordinator->>OrderService: pending()
    OrderService->>OrderService: Order: RESERVED → PENDING
```

**발생 시나리오:**
- Product confirm() 성공 → 재고는 실제로 차감됨
- Point confirm() 실패 → 포인트는 여전히 예약 상태
- Point 서비스 장애, 네트워크 타임아웃, DB 락 대기 등
- **결과**: Product는 확정, Point는 예약 상태 → **가장 위험한 상태**

#### 케이스 3: Order=PENDING, Product=CONFIRMED, Point=CONFIRMED
**"모든 리소스가 확정된 PENDING"**

```mermaid
sequenceDiagram
    participant OrderCoordinator
    participant ProductAPI
    participant PointAPI
    participant OrderService
    
    Note over OrderCoordinator,OrderService: CONFIRM 단계
    OrderCoordinator->>ProductAPI: confirm()
    ProductAPI->>ProductAPI: Product: RESERVED → CONFIRMED ✓
    ProductAPI-->>OrderCoordinator: 200 OK
    
    OrderCoordinator->>PointAPI: confirm()
    PointAPI->>PointAPI: Point: RESERVED → CONFIRMED ✓
    PointAPI-->>OrderCoordinator: 200 OK
    
    OrderCoordinator->>OrderService: confirm()
    OrderService->>OrderService: ❌ DB 락 획득 실패!
    OrderService-->>OrderCoordinator: Exception
    
    Note over OrderCoordinator,OrderService: Order 확정만 실패
    OrderCoordinator->>OrderService: pending()
    OrderService->>OrderService: Order: RESERVED → PENDING
```

**발생 시나리오:**
- Product, Point confirm() 모두 성공
- Order 자체의 confirm() 실패
- Order DB 장애, 낙관적 락 충돌, 트랜잭션 롤백 등
- **결과**: 비즈니스적으로는 완료되었지만 Order 상태만 잘못됨

#### PENDING 케이스별 복구 전략

| 케이스 | 상태 | 복구 전략 | 위험도 | 설명 |
|-------|------|----------|---------|------|
| **케이스 1** | P:RESERVED, Pt:RESERVED | **CANCEL** 전략 | 🟡 중간 | 모든 예약 취소 후 원상복구 |
| **케이스 2** | P:CONFIRMED, Pt:RESERVED | **FORWARD** 전략 | 🔴 높음 | Point만 재시도 confirm (재고는 이미 차감됨) |
| **케이스 3** | P:CONFIRMED, Pt:CONFIRMED | **FORWARD** 전략 | 🟢 낮음 | Order만 재시도 confirm (실질적으로 완료됨) |


### PENDING 상태 운영 및 복구 전략

PENDING 상태가 발생했을 때의 실제 운영 방안에 대해 설명합니다.

#### PENDING 상태 자동 탐지 및 알림

```mermaid
flowchart LR
    A[Scheduler] -->|주기적 실행| B[DB 조회]
    B -->|PENDING 주문 발견| C[운영자 알림]
    C --> D[Admin 화면]
    D --> E{수동 판단}
    E -->|확정| F[CONFIRM API]
    E -->|취소| G[CANCEL API]
    
    B -.->|쿼리| H["SELECT * FROM orders<br/>WHERE status = 'PENDING'<br/>AND created_at <= ?"]
```

#### 기본 처리 원칙: 수동 개입 방식

**왜 자동화하지 않는가?**

PENDING 상태의 자동 처리는 다음과 같은 위험을 수반합니다:

```mermaid
sequenceDiagram
    participant Customer
    participant System
    participant AutoScheduler
    
    Note over Customer,AutoScheduler: 위험한 시나리오
    Customer->>System: 첫 번째 주문 (실패)
    System->>System: Order: PENDING<br/>Product: RESERVED<br/>Point: RESERVED
    
    Customer->>System: 동일 상품으로 재주문
    System->>System: 정상 완료 ✓
    
    AutoScheduler->>System: 첫 번째 주문 자동 확정
    System->>System: ⚠️ 의도치 않은 중복 주문 발생
```

**수동 처리 프로세스:**

1. **스케줄러 기반 탐지**
   ```sql
   SELECT order_id, created_at, updated_at
   FROM orders 
   WHERE status = 'PENDING' 
   AND updated_at <= NOW() - INTERVAL 30 MINUTE;
   ```

2. **운영자 알림 발송**
   - 슬랙/이메일/SMS 등을 통한 즉시 알림
   - PENDING 주문 ID, 경과 시간, 상세 링크 포함

3. **Admin 화면에서 상태 확인**
   ```json
   {
     "orderId": 12345,
     "status": "PENDING",
     "productStatus": "RESERVED",
     "pointStatus": "RESERVED",
     "createdAt": "2024-10-11T10:00:00Z",
     "pendingSince": "30분 전"
   }
   ```

4. **수동 API 호출**
   ```bash
   # 확정 처리
   POST /admin/orders/12345/force-confirm
   
   # 취소 처리  
   POST /admin/orders/12345/force-cancel
   ```

#### CANCEL 상태 자동 정리 메커니즘

CANCEL 상태는 명확한 기준이 있어 자동 처리가 가능합니다.

```mermaid
sequenceDiagram
    participant ProductService
    participant PointService  
    participant OrderService
    
    Note over ProductService,OrderService: 각 서비스가 자체 정리
    
    ProductService->>ProductService: 오래된 예약 탐색
    ProductService->>OrderService: 주문 상태 조회
    OrderService-->>ProductService: CANCELLED
    ProductService->>ProductService: 예약 자동 취소
    
    PointService->>PointService: 오래된 예약 탐색  
    PointService->>OrderService: 주문 상태 조회
    OrderService-->>PointService: CANCELLED
    PointService->>PointService: 예약 자동 취소
```

#### 장기적 자동화 전략

**패턴 분석 기반 자동화:**

```mermaid
flowchart TD
    A[PENDING 사례 누적] --> B[패턴 분석]
    B --> C{반복 패턴 발견?}
    C -->|Yes| D[자동화 전략 설계]
    C -->|No| E[수동 처리 유지]
    
    D --> F[비즈니스 로직 구현]
    F --> G[A/B 테스트]
    G --> H[점진적 자동화]
```