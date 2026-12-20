# Vehicle Showroom Management System - Mini Project (Software Engineering 2026/2027)
Instructor: Dr Boussalem Mohamed

## Content
- `Part1_UML_Design/Part1_Design_Report_Vehicle_Showroom.pdf` : design report (requirements, use case, class, 5 sequence,
  object, activity, state, component, deployment and ER diagrams, design decisions, tests). PNG + PlantUML sources included.
- `Part2_Java_Implementation/` : Maven project (Java 17, JPA/Hibernate 6, MySQL), tests.

## Run
1. Install JDK 17+, Maven 3.9+, MySQL 8 (or XAMPP). Start MySQL.
2. Edit user/password in `src/main/resources/META-INF/persistence.xml` (default: root / empty).
3. `cd Part2_Java_Implementation`
4. `mvn compile exec:java`  -> runs every use case + business-rule error case, prints [OK] lines.
5. `mvn test`              -> 20 JUnit integration tests on in-memory H2 (no MySQL needed).

## Architecture
model (JPA entities) / service (business logic, 1 transaction per use case) / util (JpaUtil, PasswordUtil, Money) / app (Main).
Vehicle hierarchy = JOINED inheritance; Sale composes Installment and Payment; @Version + pessimistic lock prevent double sale.
