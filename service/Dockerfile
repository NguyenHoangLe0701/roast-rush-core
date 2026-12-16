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

RUN addgroup -S roastrush && adduser -S roastrush -G roastrush
COPY --from=builder /workspace/${MODULE}/target/*.jar app.jar

RUN chown roastrush:roastrush app.jar
USER roastrush

EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]

