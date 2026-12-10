# GameFlix User Service: runtime image.
# The JAR is built first with ./mvnw clean package -DskipTests, then copied in here.
# pom.xml compiles for Java 17, so the runtime must be Java 17 or newer.
# eclipse-temurin:17-jre (Ubuntu-based) is used instead of the -alpine variant because
# it is published for both Apple Silicon (arm64) and Intel (amd64) Macs.
FROM eclipse-temurin:17-jre
WORKDIR /app
COPY target/*.jar app.jar
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]
