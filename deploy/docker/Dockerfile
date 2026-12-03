# syntax=docker/dockerfile:1
FROM maven:3.9.12-eclipse-temurin-21 AS build
WORKDIR /src
COPY . .
RUN --mount=type=cache,target=/root/.m2 mvn -B -ntp -pl standalone -am -Dmaven.test.skip=true package

FROM eclipse-temurin:21-jre-noble
RUN apt-get update && apt-get install -y --no-install-recommends curl fonts-dejavu-core \
    && rm -rf /var/lib/apt/lists/* \
    && mkdir -p /app/data/uploads /app/data/chunks \
    && chown -R 10001:10001 /app/data
WORKDIR /app
COPY --from=build /src/standalone/target/standalone-1.0-SNAPSHOT.jar /app/miosen.jar
COPY deploy/docker/core-container.yml /app/core-container.yml
ENV SPRING_CONFIG_ADDITIONAL_LOCATION=file:/app/core-container.yml
USER 10001:10001
EXPOSE 18091
ENTRYPOINT ["java", "-Xmx512m", "-jar", "/app/miosen.jar"]
