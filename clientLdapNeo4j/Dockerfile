# Client Java autonome, compilé avec la MÊME version de driver que l'application.
FROM maven:3.9-eclipse-temurin-21 AS build
ARG DRIVER_VERSION=6.1.0
WORKDIR /src
COPY pom.xml .
RUN mvn -q -B -Dneo4j.driver.version=${DRIVER_VERSION} dependency:go-offline
COPY src ./src
RUN mvn -q -B -Dneo4j.driver.version=${DRIVER_VERSION} package \
        dependency:copy-dependencies -DincludeScope=runtime -DoutputDirectory=target/lib \
 && mvn -B -Dneo4j.driver.version=${DRIVER_VERSION} dependency:tree \
        -Dincludes=org.neo4j.driver,org.neo4j.bolt

FROM eclipse-temurin:21-jre
WORKDIR /app
COPY --from=build /src/target/auth-expired-client.jar /app/
COPY --from=build /src/target/lib /app/lib
COPY logging.properties /app/
RUN mkdir /logs
ENTRYPOINT ["java", "-Djava.util.logging.config.file=/app/logging.properties", \
            "-cp", "/app/auth-expired-client.jar:/app/lib/*", "test.AuthExpiredClient"]
