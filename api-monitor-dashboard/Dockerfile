# syntax=docker/dockerfile:1

# --- Build stage -------------------------------------------------------------
# Built from the repo ROOT (see docker-compose.yml's build.context), not from
# inside api-monitor-dashboard/, because Maven needs to see and build the
# parent POM plus api-monitor-core and api-monitor-starter first --
# api-monitor-dashboard depends on both as reactor modules, not as artifacts
# already sitting in a remote repository.
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /build

COPY pom.xml .
COPY api-monitor-core/pom.xml api-monitor-core/pom.xml
COPY api-monitor-starter/pom.xml api-monitor-starter/pom.xml
COPY api-monitor-dashboard/pom.xml api-monitor-dashboard/pom.xml
COPY demo-user-service/pom.xml demo-user-service/pom.xml

# Resolve dependencies for the whole reactor first, in its own layer, so that
# editing only source files (the common case during development) doesn't
# invalidate this potentially slow dependency-download layer on rebuild.
RUN mvn -q -B dependency:go-offline -pl api-monitor-dashboard -am || true

COPY api-monitor-core/src api-monitor-core/src
COPY api-monitor-starter/src api-monitor-starter/src
COPY api-monitor-dashboard/src api-monitor-dashboard/src

# -pl api-monitor-dashboard -am: build the dashboard module AND everything it
# depends on within this reactor (core, starter), skipping demo-user-service
# entirely since this image doesn't need it.
RUN mvn -q -B clean package -pl api-monitor-dashboard -am -DskipTests

# --- Runtime stage ------------------------------------------------------------
FROM eclipse-temurin:21-jre-alpine AS runtime
WORKDIR /app

# Runs as a non-root user -- a default Docker setup most demo projects skip,
# but a one-line difference between "looks like a tutorial" and "looks like
# something that's been through a security review."
RUN addgroup -S apimonitor && adduser -S apimonitor -G apimonitor

COPY --from=build /build/api-monitor-dashboard/target/*.jar app.jar

USER apimonitor
EXPOSE 8080

HEALTHCHECK --interval=15s --timeout=5s --start-period=30s --retries=5 \
    CMD wget --no-verbose --tries=1 --spider http://localhost:8080/actuator/health || exit 1

ENTRYPOINT ["java", "-jar", "/app/app.jar"]
