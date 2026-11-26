# AuditlogService image: pitstop-java/auditlogservice:1.0
# Build context: this folder (auditlog-service/). The base images come from
# scripts/rebuild-all-docker-images.sh (docker/*.Dockerfile).

# Build stage: JDK 25 + Maven, with the messaging library in the local Maven repository.
FROM pitstop-java-sdk-base:1.0 AS build
WORKDIR /build/app
# Dependencies first, in their own layer: changing only the sources does not download them again.
COPY pom.xml .
RUN mvn -B -q dependency:go-offline
COPY src ./src
# Tests run in the development flow (mvn test), not in the image build.
RUN mvn -B package -DskipTests

# Runtime stage: JRE 25 + curl, non-root user "pitstop", WORKDIR /app,
# JAVA_TOOL_OPTIONS=-XX:MaxRAMPercentage=75 (see docker/java-runtime-base.Dockerfile).
FROM pitstop-java-runtime-base:1.0
# The audit-log directory (application-prod.yml). Created here, as the pitstop user, so a named volume
# mounted on it inherits the pitstop ownership and the service can write to it.
RUN mkdir -p /var/log/pitstop/auditlog
COPY --from=build /build/app/target/*.jar app.jar
# A worker: no EXPOSE and no HEALTHCHECK.
ENTRYPOINT ["java", "-jar", "app.jar"]
