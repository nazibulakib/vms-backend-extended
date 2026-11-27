FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /workspace
COPY pom.xml .
RUN mkdir -p /root/.m2 && printf '%s\n' \
    '<settings><mirrors><mirror>' \
    '<id>google-maven-central</id>' \
    '<name>Google Maven Central Mirror</name>' \
    '<url>https://maven-central.storage-download.googleapis.com/maven2/</url>' \
    '<mirrorOf>central</mirrorOf>' \
    '</mirror></mirrors></settings>' > /root/.m2/settings.xml \
    && (mvn --batch-mode --no-transfer-progress dependency:go-offline \
        || (rm -f /root/.m2/settings.xml && sleep 3 && mvn --batch-mode --no-transfer-progress -Daether.connector.basic.threads=1 -Daether.connector.http.retryHandler.count=5 dependency:go-offline))
COPY src ./src
RUN MAVEN_OPTS="-Xmx384m" mvn --batch-mode --no-transfer-progress -Daether.connector.basic.threads=1 verify

FROM eclipse-temurin:17-jre
WORKDIR /app
COPY --from=build /workspace/target/vms-backend-0.1.0-SNAPSHOT.jar app.jar
EXPOSE 10000
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75.0", "-jar", "/app/app.jar"]
