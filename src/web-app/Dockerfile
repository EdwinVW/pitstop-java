# WebApp image: pitstop-java/webapp:1.0
# Build context: this folder (web-app/). The base images come from scripts/rebuild-all-docker-images.sh
# (docker/*.Dockerfile).
#
# Three stages: (1) Node + pnpm build the Vite assets, (2) Maven packages the jar with those assets in it,
# (3) the runtime image. The Maven build itself does not run pnpm; locally you run
# `pnpm install && pnpm build` before `mvn spring-boot:run` (see vite.config.js).

# Stage 1: front-end assets. Node 26 and pnpm 12. Node 25+ no longer ships Corepack, so pnpm is installed
# with the npm that comes with Node; that is the only npm call, everything else uses pnpm.
FROM node:26-slim AS assets
RUN npm install -g pnpm@12
WORKDIR /build
# Dependencies first, in their own layer. --frozen-lockfile: install exactly what pnpm-lock.yaml pins.
COPY package.json pnpm-lock.yaml ./
RUN pnpm install --frozen-lockfile
COPY vite.config.js ./
COPY Assets ./Assets
# Writes src/main/resources/static/dist/{js/main.min.js,css/main.min.css} (see vite.config.js).
RUN pnpm build

# Stage 2: JDK 25 + Maven, with the messaging library in the local Maven repository.
FROM pitstop-java-sdk-base:1.0 AS build
WORKDIR /build/app
# Dependencies first, in their own layer: changing only the sources does not download them again.
COPY pom.xml .
RUN mvn -B -q dependency:go-offline
COPY src ./src
COPY --from=assets /build/src/main/resources/static/dist ./src/main/resources/static/dist
# Tests run in the development flow (mvn test), not in the image build.
RUN mvn -B package -DskipTests

# Stage 3: JRE 25 + curl, non-root user "pitstop", WORKDIR /app,
# JAVA_TOOL_OPTIONS=-XX:MaxRAMPercentage=75 (see docker/java-runtime-base.Dockerfile).
FROM pitstop-java-runtime-base:1.0
COPY --from=build /build/app/target/*.jar app.jar
# Exposed port and health check (curl is in the runtime base image).
EXPOSE 7005
HEALTHCHECK --interval=30s --timeout=3s --retries=1 CMD curl --silent --fail http://localhost:7005/hc || exit 1
ENTRYPOINT ["java", "-jar", "app.jar"]
