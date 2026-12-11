FROM maven:3.9.9-eclipse-temurin-21-alpine AS build
WORKDIR /workspace
COPY pom.xml .
COPY shared-domain/pom.xml shared-domain/pom.xml
COPY head-office/pom.xml head-office/pom.xml
COPY branch-pos/pom.xml branch-pos/pom.xml
COPY shared-domain/src shared-domain/src
COPY branch-pos/src branch-pos/src
RUN mvn -B -pl branch-pos -am clean package -DskipTests

FROM eclipse-temurin:21-jre-alpine
WORKDIR /app
RUN addgroup -S appgroup && adduser -S appuser -G appgroup \
    && mkdir -p /data && chown -R appuser:appgroup /data
COPY --from=build /workspace/branch-pos/target/branch-pos-*.jar app.jar
USER appuser
EXPOSE 8081
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75.0", "-jar", "/app/app.jar"]
