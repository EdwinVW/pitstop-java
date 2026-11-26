# Pitstop Java SDK base image: pitstop-java-sdk-base:1.0
#
# Every service Dockerfile uses this
# image as its build stage. It contains JDK 25 + Maven 3.9 and has the shared messaging
# library (nl.pitstop:pitstop-infrastructure-messaging) installed in its local Maven
# repository (/root/.m2), so service builds resolve the library without a remote repository.
#
# Build context: src/ (see scripts/rebuild-all-docker-images.sh):
#   docker build -t pitstop-java-sdk-base:1.0 -f docker/java-sdk-base.Dockerfile .
#
# Rebuild this image whenever infrastructure-messaging changes, then rebuild the services.

FROM maven:3.9-eclipse-temurin-25

WORKDIR /build/infrastructure-messaging

# Resolve dependencies and plugins first, in their own layer, so changing only the library
# sources does not download the internet again.
COPY infrastructure-messaging/pom.xml ./
RUN mvn -B -q dependency:go-offline

# Build and install the library into /root/.m2. Tests are skipped here: they run in the
# local development flow (scripts/install-messaging-lib.sh) and in CI, not in image builds.
COPY infrastructure-messaging/ ./
RUN mvn -B install -DskipTests

# Leave a neutral working directory for the service builds that use this image.
WORKDIR /build
