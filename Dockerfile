# =============================================================================
#  TaskFlow API - production image (backend, optionally with the UI bundled)
# =============================================================================
#  Multi-stage build:
#    stage 1 "build"   : full JDK + Maven, compiles and tests the code
#    stage 2 "runtime" : small JRE image that only contains the jar
#
#  Why two stages? The build needs ~600 MB of tooling; the runtime needs ~180 MB.
#  Shipping the builder would multiply the image size, the pull time and the
#  attack surface. Only the artifact crosses the stage boundary.
#
#  Build:
#    docker build -t taskflow-api:1.0.0 .
#    docker build -t taskflow-api:1.0.0 --build-arg WITH_UI=false .   # API only
#
#  Run:
#    docker run -p 8080:8080 taskflow-api:1.0.0
# =============================================================================

# -----------------------------------------------------------------------------
#  STAGE 1 - BUILD
# -----------------------------------------------------------------------------
#  maven:3.10.0-eclipse-temurin-27 ships Maven 3.10 and JDK 27, so no separate
#  Maven install is needed. The project still targets Java 17 (see
#  <java.version> and <release> in pom.xml), so the bytecode is the same as a
#  JDK 17 build; a newer JDK only changes the compiler that produces it.
# -----------------------------------------------------------------------------
FROM maven:3.10.0-eclipse-temurin-27 AS build

WORKDIR /workspace

# Copy the POM first and resolve dependencies in a separate layer.
# Docker caches layers by content, so as long as pom.xml does not change, the
# (slow) dependency download is reused even when all the Java sources change.
# This single trick typically cuts CI build time by several minutes.
COPY pom.xml ./
RUN mvn -B -ntp dependency:go-offline

# Now copy the sources. Any change here invalidates only the layers below.
COPY src ./src
COPY ui ./ui

# Build switch: WITH_UI=false produces a backend-only jar (no static/ folder),
# which is what you want when the UI is deployed separately in nginx.
ARG WITH_UI=true

# -DskipTests: tests already ran in CI (see .github/workflows/ci.yml). Running
# them twice would double the pipeline time for no extra signal. Remove this
# flag if you prefer the image build to be self-verifying.
RUN if [ "$WITH_UI" = "false" ]; then \
        mvn -B -ntp clean package -DskipTests -DskipUi=true; \
    else \
        mvn -B -ntp clean package -DskipTests; \
    fi

# The repackage goal leaves TWO jars in target/: the executable one and
# "*.jar.original" (the pre-repackage jar). A wildcard COPY would match both and
# fail with "destination is not a directory", so we pick the right one here and
# give it a stable name that does not contain the project version.
RUN JAR=$(find target -maxdepth 1 -name 'taskflow-api-*.jar' ! -name '*.original' | head -1) \
    && test -n "$JAR" \
    && cp "$JAR" /workspace/app.jar \
    && echo "Packaged $JAR"

# -----------------------------------------------------------------------------
#  STAGE 2 - RUNTIME
# -----------------------------------------------------------------------------
#  eclipse-temurin:25-jre-alpine = JRE 25 (LTS) only, on Alpine (~190 MB).
#  A JRE (not JDK) is enough to run the app and cannot compile code, which
#  removes a whole class of "attacker uploads a .java file" scenarios.
#  A Java 17 class file runs unchanged on this JRE.
# -----------------------------------------------------------------------------
FROM eclipse-temurin:25-jre-alpine AS runtime

# Metadata: these labels are what `docker inspect` and registries show.
LABEL org.opencontainers.image.title="TaskFlow API" \
      org.opencontainers.image.description="Spring Boot task management REST API with bundled UI" \
      org.opencontainers.image.version="1.0.0" \
      org.opencontainers.image.licenses="MIT"

# Create an unprivileged user. Containers run as root by default; if the
# process is ever compromised, root inside the container is far more dangerous
# (it can, for example, mount host paths). Always drop privileges.
RUN addgroup -S app && adduser -S -G app app

WORKDIR /app

# Copy only the executable jar and hand ownership to the unprivileged user.
# --chown avoids a later `chown -R` layer, which would duplicate the file.
COPY --from=build --chown=app:app /workspace/app.jar /app/app.jar

# Everything from here on runs as "app".
USER app

# Documented port (does not actually publish it; that is -p / compose).
EXPOSE 8080

# JVM flags for containers:
#   MaxRAMPercentage   : use up to 75% of the container memory limit for the heap
#                        (the JVM would otherwise assume the host's RAM).
#   UseContainerSupport: enabled by default since JDK 11, kept explicit here
#                        because it is the reason the percentage works.
#   file.encoding      : guarantee UTF-8 regardless of the host locale.
ENV JAVA_OPTS="-XX:MaxRAMPercentage=75 -XX:+UseContainerSupport -Dfile.encoding=UTF-8"

# Health check: Docker (and compose `depends_on: service_healthy`) calls this
# every 30s. start-period gives Spring Boot time to boot before failures count.
# busybox wget is part of alpine, so no extra package is needed.
HEALTHCHECK --interval=30s --timeout=5s --start-period=40s --retries=3 \
    CMD wget -q -O - http://127.0.0.1:8080/actuator/health | grep -q '"status":"UP"' || exit 1

# Use sh -c so $JAVA_OPTS is expanded at runtime (exec form would not expand it).
# `exec` replaces the shell with the JVM so it becomes PID 1 and receives
# SIGTERM directly -> graceful shutdown works (see server.shutdown in application.yml).
ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar /app/app.jar"]
