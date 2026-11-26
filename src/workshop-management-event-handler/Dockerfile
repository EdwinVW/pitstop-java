# WorkshopManagementEventHandler image: pitstop-java/workshopmanagementeventhandler:1.0
# Build context: this folder (workshop-management-event-handler/). The base images come from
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
COPY --from=build /build/app/target/*.jar app.jar
# A worker: no EXPOSE and no HEALTHCHECK.
ENTRYPOINT ["java", "-jar", "app.jar"]
