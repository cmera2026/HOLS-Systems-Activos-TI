# --- 1) Compilar: mvn clean package dentro del contenedor ---
FROM eclipse-temurin:21-jdk AS build
WORKDIR /app
COPY .mvn .mvn
COPY mvnw pom.xml ./
RUN chmod +x mvnw && ./mvnw -q -B dependency:go-offline
COPY src src
RUN ./mvnw -q -B clean package -DskipTests

# --- 2) Ejecutar: solo el JRE y el .jar, con un usuario sin privilegios ---
FROM eclipse-temurin:21-jre
WORKDIR /app
RUN useradd --system --create-home hols && mkdir -p /app/almacenamiento && chown hols /app/almacenamiento
COPY --from=build /app/target/*.jar app.jar
USER hols

ENV SPRING_PROFILES_ACTIVE=prod \
    JAVA_OPTS="-XX:MaxRAMPercentage=75 -XX:+ExitOnOutOfMemoryError"
EXPOSE 8080
# El chequeo de salud lo hace Render contra /actuator/health (ver render.yaml)
ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar app.jar"]
