FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /build
COPY . .
RUN --mount=type=cache,target=/root/.m2 mvn --batch-mode --no-transfer-progress -DskipTests package
FROM eclipse-temurin:17-jre
RUN apt-get update && apt-get install -y --no-install-recommends curl && rm -rf /var/lib/apt/lists/* && useradd --uid 10001 --create-home app
WORKDIR /app
RUN mkdir -p /app/data && chown -R app:app /app
ARG MODULO
ARG VERSAO=1.0.0
COPY --from=build --chown=app:app /build/${MODULO}/target/${MODULO}-${VERSAO}.jar /app/app.jar
USER app
ENTRYPOINT ["java","-XX:MaxRAMPercentage=65","-jar","/app/app.jar"]
