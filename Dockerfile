# Builds PayForge and runs it as a non-root user.
# Build:  docker build -t payforge .
# The tests are not run here (they need PostgreSQL); GitHub Actions runs them.

FROM eclipse-temurin:21-jdk AS build
WORKDIR /build
COPY .mvn .mvn
COPY mvnw pom.xml ./
RUN chmod +x mvnw && ./mvnw -B -q dependency:go-offline
COPY src src
RUN ./mvnw -B -q package -DskipTests -Djacoco.skip=true \
 && java -Djarmode=tools -jar target/payforge-*.jar extract --destination /build/extracted \
 && mv /build/extracted/payforge-*.jar /build/extracted/app.jar

FROM eclipse-temurin:21-jre
RUN useradd --system --uid 10001 --no-create-home payforge
WORKDIR /app
COPY --from=build /build/extracted ./
# Start the app once without a database and record the classes it loads, so real starts are faster
# (class data sharing). This matters on small hosts.
RUN java -XX:ArchiveClassesAtExit=app.jsa -Dspring.context.exit=onRefresh \
      -Dspring.flyway.enabled=false -Dspring.jpa.hibernate.ddl-auto=none \
      -Dspring.jpa.database-platform=org.hibernate.dialect.PostgreSQLDialect \
      -Dspring.jpa.properties.hibernate.boot.allow_jdbc_metadata_access=false \
      -jar app.jar > /tmp/training.log 2>&1 || { cat /tmp/training.log; exit 1; }
USER payforge
EXPOSE 8080
# The prod profile has no defaults: the database settings and PAYFORGE_JWT_SECRET must be given.
ENV SPRING_PROFILES_ACTIVE=prod
ENTRYPOINT ["java", "-XX:SharedArchiveFile=/app/app.jsa", "-jar", "/app/app.jar"]