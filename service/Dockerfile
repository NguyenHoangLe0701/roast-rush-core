# ==============================================================================
# RoastRush Core Backend (Multi-stage Maven Reactor -> JRE 17 Alpine)
# ==============================================================================
FROM maven:3.9.9-eclipse-temurin-17-alpine AS builder
ARG MODULE=api-gateway
WORKDIR /workspace

COPY pom.xml .
COPY common-lib/pom.xml common-lib/pom.xml
COPY auth-service/pom.xml auth-service/pom.xml
COPY product-service/pom.xml product-service/pom.xml
COPY order-service/pom.xml order-service/pom.xml
COPY payment-service/pom.xml payment-service/pom.xml
COPY api-gateway/pom.xml api-gateway/pom.xml

RUN mvn -B -pl ${MODULE} -am dependency:go-offline || true

COPY common-lib/src common-lib/src
COPY auth-service/src auth-service/src
COPY product-service/src product-service/src
COPY order-service/src order-service/src
COPY payment-service/src payment-service/src
COPY api-gateway/src api-gateway/src

RUN mvn -B -pl ${MODULE} -am clean package -DskipTests

FROM eclipse-temurin:17-jre-alpine AS runtime
ARG MODULE=api-gateway
WORKDIR /app

RUN apk update && apk upgrade --no-cache && apk add --no-cache wget \
    && addgroup -S roastrush && adduser -S roastrush -G roastrush \
    && mkdir -p /app/uploads/products

COPY --from=builder /workspace/${MODULE}/target/*.jar app.jar

RUN chown -R roastrush:roastrush /app
USER roastrush

EXPOSE 8080
HEALTHCHECK --interval=30s --timeout=5s --start-period=40s --retries=3 \
    CMD wget -qO- http://127.0.0.1:${SERVER_PORT:-8080}/actuator/health/readiness || exit 1

ENTRYPOINT ["sh", "-c", "exec java -XX:+UseContainerSupport -XX:MaxRAMPercentage=75.0 -Djava.security.egd=file:/dev/./urandom -jar app.jar"]

