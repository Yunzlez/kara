# 1.4.0
- Added github link to home page
- Added version to home page
- Fixed UI for headers
- Removed non-functioning cookie system
- Cleaned up empty projects
- Cleaned up dependencies
- Upgraded spring boot to 2.3.x
- Migrated to MySQL 8 
- Migrated to Java 11
- Migrated to InnoDB

# 1.4.1
- Updated Log4j to 2.15.0 to fix CVE-2021-44228

# 1.4.2
- Updated Log4j to 2.16.0 to fix CVE-2021-45046
- Updated Spring boot to 2.6.1
- Updated Spring to 5.3.13
- Updated SLF4J to 1.7.32
- Updated jackson to 2.13.0
- Updated guava to 31.0.1
- Updated MySQL connector to 8.0.25
- Updated Flyway to 8.1.0
- Updated jakarta XML to 2.3.3
- Cleaned up POM file

# 1.4.3
- Updated Log4j to 2.17.0 to fix CVE-2021-45105
- Updated Lang3 to 3.12.0

# 1.4.4
- Stage 1 of the upgrade: dependency and Java upgrades only, no functional changes
- Java 11 -> 17 (build target and Docker image)
- Spring Boot 2.7.18, Spring 5.3.39, Spring Integration 5.5.20, Hibernate 5.6.15, Thymeleaf 3.0.15
- Imported Spring Boot/Framework BOMs; pinned Tomcat 9.0.124 and snakeyaml 1.33
- Updated Log4j 2.25.6, slf4j 1.7.36, Jackson 2.13.5, Flyway 8.5.13, Guava 33.4.8, Lang3 3.20.0
- MySQL connector moved to com.mysql:mysql-connector-j 8.4.0
- Fixed compilation against Boot 2.5+ (removed @Override on ErrorController.getErrorPath)
- Fixed Dockerfile (Java 17 JRE, correct jar name)
