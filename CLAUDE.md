# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Project Overview

This is a Spring Boot application demonstrating distributed transaction patterns for e-commerce scenarios. The project uses:
- Spring Boot 3.5.6 with Java 17
- Spring Data JPA for database operations
- MySQL as the database
- Lombok for reducing boilerplate code
- JUnit 5 for testing

## Build and Development Commands

### Core Gradle Commands
- `./gradlew build` - Build the project (includes compilation, tests, and packaging)
- `./gradlew test` - Run all tests
- `./gradlew bootRun` - Start the Spring Boot application
- `./gradlew clean` - Clean build artifacts

### Testing
- `./gradlew test` - Run all unit and integration tests
- `./gradlew test --tests "ClassName"` - Run specific test class
- `./gradlew test --tests "ClassName.methodName"` - Run specific test method

## Project Structure

The codebase follows standard Spring Boot conventions:
- `src/main/java/me/geon/tx/` - Main application source code
- `src/main/resources/` - Configuration files and static resources
- `src/test/java/me/geon/tx/` - Test classes
- `build.gradle.kts` - Gradle build configuration using Kotlin DSL

## Architecture Notes

This is currently a minimal Spring Boot starter project with:
- Main application class: `EcommerceDistributedTxApplication`
- Basic Spring Boot configuration
- MySQL database connectivity configured
- JPA/Hibernate integration ready

The project appears to be set up as a foundation for implementing distributed transaction patterns in an e-commerce context, but the specific business logic and transaction handling components are not yet implemented.

## Database Configuration

The application is configured to work with MySQL. Database connection properties should be configured in `src/main/resources/application.properties`.