# --- build ---
FROM maven:3.9-eclipse-temurin-25 AS build
WORKDIR /src
COPY pom.xml .
RUN mvn -q -B dependency:go-offline
COPY src ./src
RUN mvn -q -B package -DskipTests

# --- runtime ---
FROM eclipse-temurin:25-jre
WORKDIR /app
COPY --from=build /src/target/kppro.jar app.jar
# aplikace nepotřebuje práva roota
RUN useradd --system --no-create-home kppro
USER kppro
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
