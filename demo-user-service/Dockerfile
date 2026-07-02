# syntax=docker/dockerfile:1

FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /build

COPY pom.xml .
COPY api-monitor-core/pom.xml api-monitor-core/pom.xml
COPY api-monitor-starter/pom.xml api-monitor-starter/pom.xml
COPY api-monitor-dashboard/pom.xml api-monitor-dashboard/pom.xml
COPY demo-user-service/pom.xml demo-user-service/pom.xml

RUN mvn -q -B dependency:go-offline -pl demo-user-service -am || true

COPY api-monitor-core/src api-monitor-core/src
COPY api-monitor-starter/src api-monitor-starter/src
COPY demo-user-service/src demo-user-service/src

# demo-user-service only needs core + starter as reactor dependencies, never
# the dashboard module -- this is what proves, at the build-graph level and
# not just by convention, that the monitored application has zero compile-time
# dependency on persistence/dashboard concerns.
RUN mvn -q -B clean package -pl demo-user-service -am -DskipTests

FROM eclipse-temurin:21-jre-alpine AS runtime
WORKDIR /app

RUN addgroup -S apimonitor && adduser -S apimonitor -G apimonitor

COPY --from=build /build/demo-user-service/target/*.jar app.jar

USER apimonitor
EXPOSE 8081

HEALTHCHECK --interval=15s --timeout=5s --start-period=20s --retries=5 \
    CMD wget --no-verbose --tries=1 --spider http://localhost:8081/users || exit 1

ENTRYPOINT ["java", "-jar", "/app/app.jar"]
