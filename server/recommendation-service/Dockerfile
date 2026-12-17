FROM eclipse-temurin:25-jdk AS build

WORKDIR /app

COPY . .

RUN chmod +x gradlew
RUN ./gradlew --no-daemon :recommendation-service:bootJar

FROM eclipse-temurin:25-jre

WORKDIR /app

RUN groupadd --system app && useradd --system --gid app app

COPY --from=build /app/recommendation-service/build/libs/app.jar app.jar

USER app

ENTRYPOINT ["java", "-XX:MaxRAMPercentage=65", "-jar", "app.jar"]
