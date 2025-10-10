# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Project Overview

This is a multi-module Spring Boot application demonstrating distributed transaction patterns for e-commerce scenarios. The project uses:
- Spring Boot 3.5.6 with Java 17
- Spring Data JPA for database operations
- Spring Data Redis for distributed locking
- MySQL as the database
- Redis for distributed coordination
- Lombok for reducing boilerplate code
- JUnit 5 for testing

## Multi-Module Architecture

The project is structured as a multi-module Gradle build:
- **Root Module**: Contains shared configuration and infrastructure (docker-compose, docs)
- **Monolithic Module** (`/monolithic/`): Main e-commerce application with all business logic
- **Order Module** (`/order/`): Microservice module for order processing
- **Documentation** (`/docs/`): Contains distributed transaction theory (2PC.md)

## Build and Development Commands

### Root Level Commands
- `./gradlew build` - Build all modules
- `./gradlew test` - Run tests across all modules
- `./gradlew clean` - Clean all build artifacts

### Module-Specific Commands
- `./gradlew :monolithic:bootRun` - Start the monolithic application
- `./gradlew :order:bootRun` - Start the order microservice
- `./gradlew :monolithic:test` - Run monolithic module tests
- `./gradlew :order:test` - Run order module tests

### Infrastructure
- `docker-compose up -d` - Start MySQL and Redis services
- `docker-compose down` - Stop infrastructure services

## Project Structure

### Monolithic Module (`/monolithic/`)
The main application follows Domain-Driven Design (DDD) with Hexagonal Architecture:

**Domain Contexts:**
- `me.geon.tx.order` - Order management (Order, OrderItem entities)
- `me.geon.tx.products` - Product catalog and inventory
- `me.geon.tx.point` - User point/balance management
- `me.geon.tx.support` - Test data and utilities

**Layer Structure per Domain:**
- `domain/` - Core business entities and logic
- `application/` - Business services and DTOs
- `infrastructure/` - Data access repositories
- `interfaces/` - REST controllers and external DTOs

### Key Files
- `monolithic/src/main/java/me/geon/tx/EcommerceDistributedTxApplication.java` - Main application
- `monolithic/src/main/resources/application.yml` - Configuration
- `docker-compose.yml` - Infrastructure services
- `settings.gradle.kts` - Multi-module configuration

## Distributed Transaction Patterns

### Current Implementation
The application demonstrates several distributed transaction concepts:

**Redis-Based Distributed Locking:**
- `RedisLockService` provides distributed coordination
- Lock pattern: `order:monolithic:{orderId}`
- Used to prevent concurrent order processing

**Transaction Flow:**
1. Create order with order items (`POST /order/create`)
2. Place order with distributed lock (`POST /order/place`)
3. Deduct product inventory via `ProductService.buy()`
4. Consume user points via `PointService.use()`
5. Complete order and release lock

**Key Classes:**
- `OrderService` - Transaction orchestration
- `RedisLockService` - Distributed locking mechanism
- `TestDataCreator` - Initializes test data (user with 10,000 points, 2 products)

### API Endpoints
- `POST /order/create` - Create new order with items
- `POST /order/place` - Process order payment and complete transaction

## Database and Infrastructure Configuration

### Docker Services
- **MySQL 8.0.22** on port 3306 (database: KMG, user: root, password: 1234)
- **Redis 7.0-alpine** on port 6379

### Application Configuration (`monolithic/src/main/resources/application.yml`)
- Hibernate DDL: `create` (recreates schema on startup)
- SQL logging enabled for development
- Hikari connection pool (max 30 connections)

### Test Data
Automatically populated via `TestDataCreator`:
- User with ID 1 and 10,000 points
- Product 1: quantity 100, price 100
- Product 2: quantity 100, price 200

## Development Notes

### Transaction Management
- Uses `@Transactional` for local transaction boundaries
- Implements distributed locking for cross-service coordination
- No compensation or rollback mechanisms currently implemented

### Testing Strategy
- Basic Spring Boot context loading tests
- HTTP test files in `test.http` for manual API testing
- Integration tests should use `@SpringBootTest`

### Future Patterns
The codebase is structured to support advanced distributed transaction patterns:
- 2PC (Two-Phase Commit) - theoretical documentation in `/docs/2PC.md`
- Saga pattern implementation
- Event sourcing and CQRS
- TCC (Try-Confirm-Cancel) pattern