FROM maven:3.9.16-eclipse-temurin-21 AS builder
WORKDIR /workspace
COPY pom.xml .
RUN mvn -B -ntp dependency:go-offline
COPY src ./src
RUN mvn -B -ntp clean package -DskipTests

FROM litestream/litestream:0.3.13 AS litestream-fetcher

FROM eclipse-temurin:21-jre-jammy AS runtime
ENV TZ=America/Sao_Paulo \
    JAVA_OPTS="-XX:+UseContainerSupport -XX:MaxRAMPercentage=75.0 -Duser.timezone=America/Sao_Paulo"
RUN apt-get update \
    && apt-get install -y --no-install-recommends curl ca-certificates tzdata sqlite3 \
    && rm -rf /var/lib/apt/lists/* \
    && groupadd --gid 1001 cuiudo \
    && useradd --uid 1001 --gid 1001 --home-dir /app --shell /usr/sbin/nologin cuiudo \
    && mkdir -p /data /app/logs /app/tmp \
    && chown -R cuiudo:cuiudo /data /app
COPY --from=builder /workspace/target/desafio-cuiudo-backend.jar /app/app.jar
COPY --from=litestream-fetcher /usr/local/bin/litestream /usr/local/bin/litestream
# The build context is codebase/backend; these support files mirror the canonical files under /infra.
COPY .docker/litestream.yml /app/litestream.yml
COPY .docker/entrypoint-backend.sh /app/entrypoint-backend.sh
RUN chmod 0755 /app/entrypoint-backend.sh && chown cuiudo:cuiudo /app/app.jar /app/litestream.yml /app/entrypoint-backend.sh
USER cuiudo
EXPOSE 8080
HEALTHCHECK --interval=30s --timeout=5s --start-period=25s --retries=3 \
    CMD curl -fsS http://127.0.0.1:8080/api/v1/health || exit 1
ENTRYPOINT ["/app/entrypoint-backend.sh"]
