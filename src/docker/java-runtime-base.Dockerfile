# Pitstop Java runtime base image: pitstop-java-runtime-base:1.0
#
# One runtime image for both workers and web apps (the embedded web server is part of the
# application jar). Every service Dockerfile
# uses this image as its final stage and runs its jar with `java -jar`.
#
# Build context: src/ (see scripts/rebuild-all-docker-images.sh):
#   docker build -t pitstop-java-runtime-base:1.0 -f docker/java-runtime-base.Dockerfile .

FROM eclipse-temurin:25-jre

# curl is needed for the Docker HEALTHCHECK of the HTTP services (`curl -f .../hc`). The
# eclipse-temurin JRE image does not ship curl or wget.
RUN apt-get update \
    && apt-get install -y --no-install-recommends curl \
    && rm -rf /var/lib/apt/lists/*

# Run as a non-root user: cheap hardening. The user owns /app (the working directory) and
# /var/log/pitstop (e.g. the AuditlogService log files), so the services can write there
# without root. A service Dockerfile that needs root for a RUN step can switch with
# `USER root` and switch back with `USER pitstop` afterwards.
RUN useradd --system --uid 10001 --user-group --no-create-home pitstop \
    && mkdir -p /app /var/log/pitstop \
    && chown pitstop:pitstop /app /var/log/pitstop

# Let the JVM size its heap relative to the container memory limit instead of the host's.
ENV JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=75"

WORKDIR /app
USER pitstop
