# syntax = docker/dockerfile:1.2
############################
# Stage 1: Maven binary
############################
FROM maven:3.10.3-eclipse-temurin-27 AS maven_builder

############################
# Stage 2: Build application
############################
FROM eclipse-temurin:27.0.1.1_4-jdk AS application_builder

COPY --from=maven_builder /usr/share/maven/ /usr/share/maven/
ENV MAVEN_HOME="/usr/share/maven/"
ENV PATH="${PATH}:${MAVEN_HOME}/bin/"

RUN mkdir --parents /folding-stats-spring-boot
WORKDIR /folding-stats-spring-boot

# Root pom
COPY ./pom.xml ./pom.xml
# Only the root, as none of the modules have been copied yet
RUN --mount=type=cache,target=/root/.m2 mvn install --non-recursive

# API module
COPY ./folding-stats-api/pom.xml ./folding-stats-api/
COPY ./folding-stats-api/src/main ./folding-stats-api/src/main
WORKDIR /folding-stats-spring-boot/folding-stats-api
RUN --mount=type=cache,target=/root/.m2 mvn install

# JAR module
WORKDIR /folding-stats-spring-boot
COPY ./folding-stats-jar/pom.xml ./folding-stats-jar/
COPY ./folding-stats-jar/src/main ./folding-stats-jar/src/main
WORKDIR /folding-stats-spring-boot/folding-stats-jar
RUN --mount=type=cache,target=/root/.m2 mvn install

# Client library, which the tests of the REST module use
WORKDIR /folding-stats-spring-boot
COPY ./folding-stats-client-library-java/pom.xml ./folding-stats-client-library-java/
COPY ./folding-stats-client-library-java/src/main ./folding-stats-client-library-java/src/main
WORKDIR /folding-stats-spring-boot/folding-stats-client-library-java
RUN --mount=type=cache,target=/root/.m2 mvn install

# REST module
WORKDIR /folding-stats-spring-boot
COPY ./folding-stats-rest/pom.xml ./folding-stats-rest/pom.xml
COPY ./folding-stats-rest/src/main ./folding-stats-rest/src/main
WORKDIR /folding-stats-spring-boot/folding-stats-rest
RUN --mount=type=cache,target=/root/.m2 mvn verify -Dlogging-config-location="/var/backend/log4j2.xml" && \
    mv ./target/folding-stats-rest*.jar /folding-stats.jar

############################
# Stage 3: Custom JDK via jlink
############################
FROM eclipse-temurin:27.0.1.1_4-jdk AS jdk_builder

RUN apt-get update && apt-get install -yqq --no-install-recommends binutils && \
        jlink --compress=zip-9 \
        --no-header-files \
        --no-man-pages \
        --strip-debug \
        --add-modules java.base,java.sql,java.desktop,java.instrument,java.management,java.naming,java.net.http,java.security.jgss,java.security.sasl,jdk.crypto.cryptoki,jdk.management,jdk.unsupported \
        --output "/opt/jdk" && \
    strip -p --strip-unneeded "/opt/jdk/lib/server/libjvm.so"

############################
# Stage 4: Prep scripts
#############################
FROM debian:13.8-slim AS prep_scripts
COPY ./docker/backend/scripts/startup.sh /startup.sh
RUN chmod +x /startup.sh

############################
# Stage 5: Install busybox
#############################
FROM busybox:1.38.0-musl AS shell_builder

############################
# Stage 6: Distroless runtime
############################
FROM gcr.io/distroless/base-debian13:nonroot AS runtime

# Copy custom JDK and app
COPY --from=jdk_builder /opt/jdk /opt/jdk
COPY --from=application_builder /folding-stats.jar /folding-stats.jar
# Config and startup script
COPY ./docker/backend/config/log4j2.xml /var/backend/log4j2.xml
COPY --from=prep_scripts /startup.sh /startup.sh
COPY --from=shell_builder /bin/busybox /bin/wget
COPY --from=shell_builder /bin/busybox /bin/sh

# Env
ENV JAVA_HOME="/opt/jdk"
ENV PATH="${JAVA_HOME}/bin:${PATH}"

WORKDIR /var/backend/logs

# Set up the healthcheck
HEALTHCHECK --interval=30s \
            --timeout=5s \
            --start-period=10s \
            --retries=3 \
            CMD [ "/bin/wget", "--quiet", "--tries=1", "--spider", "http://127.0.0.1:8080/folding/actuator/health" ]
EXPOSE 8080

ENTRYPOINT [ "/startup.sh" ]
