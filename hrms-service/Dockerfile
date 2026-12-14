# Build Stage
FROM maven:3.9.9-eclipse-temurin-21 AS builder

WORKDIR /app

COPY . .

RUN printf '%s\n' \
    '<settings><mirrors><mirror>' \
    '<id>google-maven-central</id>' \
    '<name>Google Maven Central Mirror</name>' \
    '<url>https://maven-central.storage-download.googleapis.com/maven2</url>' \
    '<mirrorOf>central</mirrorOf>' \
    '</mirror></mirrors></settings>' > /tmp/maven-settings.xml

RUN --mount=type=cache,target=/root/.m2 mvn -B -ntp -s /tmp/maven-settings.xml -Dmaven.wagon.http.retryHandler.count=5 -Daether.connector.http.retryHandler.count=5 clean package -DskipTests

# Runtime Stage
FROM eclipse-temurin:21-jre

WORKDIR /app

COPY --from=builder /app/target/*.jar app.jar

EXPOSE 8087

ENTRYPOINT ["java", "-jar", "app.jar"]
