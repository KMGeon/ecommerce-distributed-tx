# 2PC(Two-Phase Commit) 프로토콜 정리

## 1. 2PC 개요

최근 마이크로서비스 아키텍처가 보편화되면서 하나의 비즈니스 로직이 여러 서비스에 걸쳐 실행되는 경우가 많아졌습니다. 이때 가장 골치 아픈 문제 중 하나가 바로 분산 트랜잭션입니다.

### 왜 2PC가 필요할까?

일반적인 단일 데이터베이스 환경에서는 트랜잭션의 ACID 속성이 자동으로 보장됩니다. 하지만 여러 데이터베이스나 시스템에 걸쳐 작업을 수행할 때는 상황이 복잡해집니다.

**실제 온라인 쇼핑몰 주문 처리 과정:**
1. 주문 정보를 주문 DB에 저장
2. 재고를 재고 DB에서 차감  
3. 결제를 결제 시스템에서 처리
4. 포인트를 회원 DB에서 적립

만약 3번 결제 처리에서 실패한다면? 1, 2번은 이미 완료되었지만 4번은 실행되지 않는 부분 실패 상황이 발생합니다. 고객은 돈만 빠져나가고 상품은 받지 못하는 최악의 시나리오입니다.

2PC는 이런 상황에서 "전부 성공하거나, 전부 실패하거나" 둘 중 하나만 일어나도록 보장하는 프로토콜입니다.

### 핵심 구조
- **Prepare 단계**: 모든 참여자가 커밋 가능한지 확인
- **Commit 단계**: 모든 참여자가 준비되면 실제 커밋 실행

## 2. 2PC 프로세스

### Phase 1: Prepare (준비 단계)
- 트랜잭션 매니저(Coordinator)가 모든 참여자(Participant)에게 PREPARE 메시지를 전송
- 각 참여자는 실제 작업을 수행하지만 커밋하지는 않음
- 참여자는 작업이 성공적으로 준비되면 YES 응답을, 실패하면 NO 응답을 전송
- 이 단계에서 참여자는 트랜잭션 로그를 기록하여 장애 복구에 대비

```java
// 실제 주문 시스템에서 재고 차감 준비 과정
public int prepare(Xid xid) throws XAException {
    try {
        // 재고 차감 작업을 수행하지만 아직 커밋하지 않음
        connection.setAutoCommit(false);
        
        PreparedStatement checkStmt = connection.prepareStatement(
            "SELECT quantity FROM inventory WHERE product_id = ? FOR UPDATE");
        checkStmt.setLong(1, productId);
        ResultSet rs = checkStmt.executeQuery();
        
        if (rs.next() && rs.getInt("quantity") >= orderQuantity) {
            PreparedStatement updateStmt = connection.prepareStatement(
                "UPDATE inventory SET quantity = quantity - ? WHERE product_id = ?");
            updateStmt.setInt(1, orderQuantity);
            updateStmt.setLong(2, productId);
            updateStmt.executeUpdate();
            
            return XA_OK; // 재고 차감 준비 완료
        } else {
            return XA_RBROLLBACK; // 재고 부족으로 실패
        }
    } catch (SQLException e) {
        log.error("재고 차감 준비 중 오류 발생", e);
        return XA_RBROLLBACK;
    }
}
```

### Phase 2: Commit/Abort (실행 단계)
- 트랜잭션 매니저가 모든 참여자로부터 YES 응답을 받으면 COMMIT 메시지를 전송
- 하나라도 NO 응답을 받거나 타임아웃이 발생하면 ABORT 메시지를 전송
- 참여자들은 해당 명령에 따라 실제 커밋 또는 롤백을 수행

```java
// 재고 차감 최종 확정 단계
public void commit(Xid xid, boolean onePhase) throws XAException {
    try {
        connection.commit(); // Prepare 단계에서 수행한 재고 차감을 확정
        log.info("상품 ID {}의 재고 {}개 차감 완료", productId, orderQuantity);
        
        // 트랜잭션 로그 정리
        clearTransactionLog(xid);
    } catch (SQLException e) {
        log.error("재고 차감 커밋 실패: 상품 ID {}", productId, e);
        throw new XAException("재고 차감 커밋 실패");
    }
}

public void rollback(Xid xid) throws XAException {
    try {
        connection.rollback(); // Prepare 단계에서 수행한 작업을 모두 취소
        log.info("상품 ID {}의 재고 차감 롤백 완료", productId);
    } catch (SQLException e) {
        log.error("재고 차감 롤백 실패: 상품 ID {}", productId, e);
        throw new XAException("재고 차감 롤백 실패");
    }
}
```

![2pc.png](../img/2pc.png)

## 3. MySQL XA 트랜잭션 실습 요약

```sql
-- 터미널 1: Product 업데이트
XA START 'product1';
UPDATE product SET quantity = quantity - 1 WHERE id = 1;
XA END 'product1';
XA PREPARE 'product1';

-- 터미널 2: Point 업데이트  
XA START 'point1';
INSERT INTO point_history VALUES (1, -1000);
XA END 'point1';
XA PREPARE 'point1';

-- 모든 Prepare 성공 후
XA COMMIT 'product1';
XA COMMIT 'point1';
```

실습에서 확인할 수 있는 점:
- XA 트랜잭션이 진행 중일 때 해당 데이터에 락이 걸림
- 다른 세션에서 같은 데이터 접근 시 대기 상태
- 커밋 완료 후 락 해제되어 대기 중인 쿼리 실행

## 4. 2PC의 한계점과 데드락 문제

### 주요 한계점
- **성능 오버헤드**: 모든 참여자가 응답할 때까지 대기해야 하므로 지연시간이 증가
- **단일 장애점**: 트랜잭션 매니저에 장애가 발생하면 전체 시스템이 블록될 수 있음
- **네트워크 분할**: 네트워크 문제로 일부 참여자와 통신이 불가능한 경우 처리가 복잡해짐
- **장기간 락 점유로 인한 데드락 위험**: 2PC는 여러 데이터베이스 리소스를 장시간 잠그고 있어 데드락 발생 가능성이 높음

### 데드락 발생 시나리오

2PC 환경에서는 트랜잭션이 여러 데이터베이스의 리소스를 동시에 점유하고, Prepare 단계에서 Commit까지 오랜 시간 락을 유지하기 때문에 데드락이 발생하기 쉽습니다.

**실제 상황 예시:**
- 트랜잭션 A: 주문 생성 (주문 DB → 재고 DB 순서로 접근)
- 트랜잭션 B: 재고 조정 (재고 DB → 주문 DB 순서로 접근)

```java
// 실제 운영 환경에서 자주 마주치는 데드락 시나리오
@Transactional("jtaTransactionManager") 
public void cancelOrder(Long orderId) {
    // A 트랜잭션: 주문 취소 (주문 → 재고 순서)
    Order order = orderRepository.findById(orderId);
    order.cancel(); // 주문 테이블 락 획득
    
    stockRepository.restoreStock(order.getProductId(), order.getQuantity()); // 재고 테이블 락 획득
}

@Transactional("jtaTransactionManager")
public void adjustInventory(Long productId, int newQuantity) {
    // B 트랜잭션: 재고 조정 (재고 → 주문 순서) 
    stockRepository.updateQuantity(productId, newQuantity); // 재고 테이블 락 획득
    
    // 해당 상품의 대기 중인 주문들 처리
    List<Order> pendingOrders = orderRepository.findPendingByProductId(productId); // 주문 테이블 락 요청
    // ... 처리 로직
}

// A와 B가 동시에 실행되면?
// A: 주문 테이블 락 → 재고 테이블 락 요청 (B가 점유중이라 대기)
// B: 재고 테이블 락 → 주문 테이블 락 요청 (A가 점유중이라 대기)
// 결과: 데드락!
```

### 2PC에서 데드락이 더 위험한 이유

**1. 긴 락 점유 시간**

```java
// 단일 DB 트랜잭션: 빠른 처리
@Transactional
public void updateStock(Long productId, int quantity) {
    stockRepository.updateQuantity(productId, quantity);
    // 락 점유 시간: 보통 10-50ms
}

// 2PC 분산 트랜잭션: 오랜 락 점유
@Transactional("jtaTransactionManager")  
public void processOrderWithDistributedTx(Order order) {
    // 1. 주문 DB에서 락 획득
    orderRepository.save(order);
    
    // 2. 재고 DB에서 락 획득 (주문 DB 락 유지한 채)
    stockRepository.decreaseStock(order.getProductId(), order.getQuantity());
    
    // 3. 결제 시스템 호출 (모든 락 유지한 채 네트워크 통신 대기)
    paymentService.charge(order.getPaymentInfo());
    
    // 락 점유 시간: 수 초에서 수십 초 (네트워크 지연 + 다른 시스템 응답 시간)
}
```

이러한 이유로 2PC는 강한 일관성이 반드시 필요한 경우가 아니라면 Saga 패턴이나 이벤트 기반 아키텍처 같은 대안을 고려하는 것이 좋습니다.

## 5. Atomikos - Java JTA 구현체

Atomikos는 Java 환경에서 분산 트랜잭션을 구현할 수 있게 해주는 오픈소스 JTA(Java Transaction API) 구현체입니다. 복잡한 XA 트랜잭션 관리를 간단하게 만들어주는 역할을 합니다.

### Atomikos의 주요 특징

**1. 경량화된 트랜잭션 매니저**
- 기존의 무거운 애플리케이션 서버 없이도 분산 트랜잭션을 사용할 수 있음
- Spring Boot와 같은 임베디드 환경에서도 쉽게 통합 가능

**2. 자동 복구 기능**
- 시스템 장애 발생 시 미완료 트랜잭션을 자동으로 감지하고 복구
- 트랜잭션 로그를 통해 장애 발생 전 상태를 파악하고 적절한 복구 작업을 수행

**3. 다양한 리소스 지원**
- 데이터베이스 (MySQL, PostgreSQL, Oracle 등)
- 메시지 큐 (ActiveMQ, RabbitMQ 등)
- 파일 시스템

### Spring Boot에서 Atomikos 사용하기

```gradle
implementation group: 'com.atomikos', name: 'transactions-spring-boot3-starter', version: '6.0.0'
implementation group: 'jakarta.transaction', name: 'jakarta.transaction-api', version: '2.0.1'
```

```java
@Configuration
@EnableTransactionManagement
public class JtaDataSourceConfig {

    @Value("${server.port}")
    private String serverPort;

    @Bean(initMethod = "init", destroyMethod = "close")
    public UserTransactionManager userTransactionManager() {
        System.setProperty("com.atomikos.icatch.log_base_name", "tmlog-" + serverPort);
        System.setProperty("com.atomikos.icatch.tm_unique_name", "name-" + serverPort + "-tm");
        UserTransactionManager userTransactionManager = new UserTransactionManager();
        userTransactionManager.setForceShutdown(false);
        return userTransactionManager;
    }

    @Bean("primaryDataSource")
    @Primary
    public DataSource primaryDataSource() {
        AtomikosDataSourceBean dataSourceBean = new AtomikosDataSourceBean();
        dataSourceBean.setUniqueResourceName("primary-db");
        dataSourceBean.setXaDataSourceClassName("com.mysql.cj.jdbc.MysqlXADataSource");

        Properties props = new Properties();
        props.put("url", "jdbc:mysql://localhost:3306/primary_db");
        props.put("user", "root");
        props.put("password", "password");
        dataSourceBean.setXaProperties(props);

        dataSourceBean.setMaxPoolSize(10);
        dataSourceBean.setMinPoolSize(5);
        return dataSourceBean;
    }

    @Bean("secondaryDataSource")
    public DataSource secondaryDataSource() {
        AtomikosDataSourceBean dataSourceBean = new AtomikosDataSourceBean();
        dataSourceBean.setUniqueResourceName("secondary-db");
        dataSourceBean.setXaDataSourceClassName("com.mysql.cj.jdbc.MysqlXADataSource");

        Properties props = new Properties();
        props.put("url", "jdbc:mysql://localhost:3306/secondary_db");
        props.put("user", "root");
        props.put("password", "password");
        dataSourceBean.setXaProperties(props);

        dataSourceBean.setMaxPoolSize(10);
        dataSourceBean.setMinPoolSize(5);
        return dataSourceBean;
    }
}
```

**실제 사용 예시:**

```java
@Service
public class OrderService {
    @Transactional(transactionManager = "transactionManager")
    public void processOrder(OrderRequest request) {
        // 주문 DB에 저장
        orderRepository.save(new Order(request));
        
        // 재고 DB에서 차감
        stockRepository.decreaseStock(request.getProductId(), request.getQuantity());
        
        // 어느 하나라도 실패하면 Atomikos가 2PC 프로토콜을 통해 모든 변경사항을 롤백
    }
}
```

### Atomikos 트랜잭션 로그 파일 관리

Atomikos를 사용하면 트랜잭션 복구를 위한 로그 파일들이 생성됩니다:

**생성되는 파일들:**
```
프로젝트 루트/
├── tmlog.lck     # 트랜잭션 매니저 락 파일 (동시 실행 방지)
└── tmlog.log     # 트랜잭션 복구용 로그 파일
```

**Blue-Green 배포 시 파일 락 이슈:**

Blue-Green 배포나 무중단 배포 환경에서는 같은 서버에 두 개의 애플리케이션 인스턴스가 동시에 실행될 수 있습니다. 이때 Atomikos의 tmlog.lck 파일로 인해 문제가 발생할 수 있습니다:

```
서버:
├── Blue 버전 (8080 포트) - 기존 실행 중
└── Green 버전 (8081 포트) - 새로 배포

두 애플리케이션이 동일한 tmlog.lck 파일에 접근
→ Green 버전 시작 실패: "Lock file is already in use"
```

**해결방법: 포트 기반 파일 분할**

```java
@Bean(initMethod = "init", destroyMethod = "close")
public UserTransactionManager userTransactionManager() {
    // 서버 포트를 이용한 고유 파일명 생성
    System.setProperty("com.atomikos.icatch.log_base_name", "tmlog-" + serverPort);
    System.setProperty("com.atomikos.icatch.tm_unique_name", "tm-" + serverPort);
    
    UserTransactionManager userTransactionManager = new UserTransactionManager();
    userTransactionManager.setForceShutdown(false);
    return userTransactionManager;
}
```

**해결된 파일 구조:**
```
프로젝트 루트/
├── tmlog-8080.lck    # Blue 버전용 락 파일
├── tmlog-8080.log    # Blue 버전용 로그 파일
├── tmlog-8081.lck    # Green 버전용 락 파일
└── tmlog-8081.log    # Green 버전용 로그 파일
```

## 6. 실무 고려사항

분산 트랜잭션이 항상 최선의 해결책은 아닙니다. 성능과 복잡성을 고려했을 때 다음과 같은 대안도 검토해볼 만합니다:

- **Saga 패턴**: 각 단계별로 보상 트랜잭션을 정의하여 실패 시 이전 단계를 취소
- **Event Sourcing**: 이벤트 기반으로 최종 일관성을 보장
- **Outbox 패턴**: 로컬 트랜잭션과 메시지 발행을 하나의 트랜잭션으로 처리
- **TCC (Try-Confirm-Cancel)**: 비즈니스 로직 레벨에서 보상 처리

하지만 강한 일관성이 반드시 필요한 비즈니스 요구사항이 있다면, Atomikos와 2PC는 여전히 유효한 선택지입니다. 특히 MSA 환경에서는 높은 가용성과 성능이 우선시되어 2PC보다는 최종 일관성을 허용하는 패턴들이 널리 사용되고 있습니다.