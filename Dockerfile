# Builds PayForge and runs it as a non-root user.
# Build:  docker build -t payforge .
# The tests are not run here (they need PostgreSQL); GitHub Actions runs them.

FROM eclipse-temurin:21-jdk AS build
WORKDIR /build
COPY .mvn .mvn
COPY mvnw pom.xml ./
RUN chmod +x mvnw && ./mvnw -B -q dependency:go-offline
COPY src src
RUN ./mvnw -B -q package -DskipTests -Djacoco.skip=true

FROM eclipse-temurin:21-jre
RUN useradd --system --uid 10001 --no-create-home payforge
WORKDIR /app
COPY --from=build /build/target/payforge-*.jar app.jar
USER payforge
EXPOSE 8080
# The prod profile has no defaults: the database settings and PAYFORGE_JWT_SECRET must be given.
ENV SPRING_PROFILES_ACTIVE=prod
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
