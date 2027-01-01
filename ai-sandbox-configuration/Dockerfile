# syntax=docker/dockerfile:1.29
# folding-stats' layer of the sandbox image: JDK 27 and Maven, on top of the shared base (Debian 13, nested Docker, Node, git, gh, jq,
# python3 - see ai-sandbox/image/base/Dockerfile). Claude Code and the sandbox scripts are added above this layer. Built by
# ai-sandbox/sandbox.sh with this directory as the build context.
#
# The versions are moved by .github/scripts/update_dependency_versions.sh.

# Always passed by sandbox.sh; the default only keeps Docker from warning that there is none.
ARG BASE_IMAGE=ai-sandbox-base:unset

# ── Toolchain source stages ───────────────────────────────────────────────────
# Each is only used for its self-contained directory; none of their base OS reaches the image.
FROM eclipse-temurin:27.0.1.1_4-jdk AS jdk
FROM maven:3.10.3-eclipse-temurin-27 AS maven

# ── Runtime: the shared base + this project's toolchains ──────────────────────
FROM ${BASE_IMAGE}
SHELL ["/bin/bash", "-o", "pipefail", "-c"]

COPY --from=jdk   /opt/java/openjdk /opt/java/openjdk
COPY --from=maven /usr/share/maven  /opt/maven

ENV JAVA_HOME=/opt/java/openjdk \
    MAVEN_HOME=/opt/maven \
    PATH=/opt/java/openjdk/bin:/opt/maven/bin:${PATH}
