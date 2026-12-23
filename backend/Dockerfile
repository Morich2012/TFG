# Imagen del backend para producción (bloque 9). Se construye desde la carpeta backend/:
#   docker build -t tfg-backend .
# Dos etapas: la primera compila con el JDK; la segunda solo lleva el JRE y el .jar (imagen pequeña).

FROM eclipse-temurin:21-jdk AS compilacion
WORKDIR /src
# Primero solo lo que define las dependencias, para que Docker las guarde en caché entre compilaciones.
COPY .mvn/ .mvn/
COPY mvnw pom.xml ./
RUN chmod +x mvnw && ./mvnw -B -q dependency:go-offline
COPY src/ src/
# Las pruebas ya pasan en la CI (necesitan Docker para Testcontainers): aquí no se repiten.
RUN ./mvnw -B -q package -DskipTests && cp target/backend-*.jar app.jar

FROM eclipse-temurin:21-jre-alpine
WORKDIR /app
# Sin permisos de administrador dentro del contenedor.
RUN addgroup -S tfg && adduser -S tfg -G tfg
COPY --from=compilacion /src/app.jar app.jar
USER tfg
ENV SPRING_PROFILES_ACTIVE=prod \
    JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=60 -XX:+ExitOnOutOfMemoryError"
EXPOSE 8080
HEALTHCHECK --interval=30s --timeout=5s --start-period=60s --retries=3 \
    CMD wget -qO- http://localhost:8080/actuator/health | grep -q '"UP"' || exit 1
ENTRYPOINT ["java", "-jar", "app.jar"]
