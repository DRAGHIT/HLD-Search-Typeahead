package com.example.typeahead;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

/*
PURPOSE:
Main entry point for the Spring Boot application.
Bootstraps the backend services including REST controllers, scheduled tasks, and data access.

WHY THIS EXISTS:
Required by the Spring Boot framework to initialize the application context,
auto-configure components (JPA, Redis, Web MVC), and start the embedded Tomcat server.

ALTERNATIVES CONSIDERED:
1. Using Node.js + Express: Lighter weight and faster startup, but Spring Boot provides
   better enterprise-grade abstractions for JPA and Redis which accelerates development
   for this specific assignment.
2. Using Python + FastAPI: Excellent for prototyping, but the assignment requires Java 21.
3. Using Quarkus or Micronaut: Faster startup than Spring Boot, but less community support
   and documentation for a university student to reference.

TRADEOFFS:
Spring Boot applications have a higher memory footprint (~256MB) and slower startup time
(~3-5 seconds) compared to Go or Node.js (~50MB, ~100ms). However, developer productivity
and built-in features (auto-configuration, dependency injection, JPA) outweigh these costs
for this project scope.

@EnableScheduling:
Activates Spring's scheduled task executor, which runs:
  - BatchWriterTask.flushBufferToDb() every 30 seconds
  - TrendingService.computeTrendingScores() every 60 seconds
*/
@SpringBootApplication
@EnableScheduling
public class TypeaheadApplication {

	public static void main(String[] args) {
		SpringApplication.run(TypeaheadApplication.class, args);
	}

}
