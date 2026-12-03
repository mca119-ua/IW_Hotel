# Imagen de la API del Hotel Imperial para el despliegue (Render). Se construye desde la carpeta backend:
#   docker build -t hotel-api backend
# Ver la seccion «Despliegue» del README.

# ── 1. Compilacion con el Maven Wrapper ──
FROM eclipse-temurin:21-jdk AS compilacion
WORKDIR /app
COPY .mvn/ .mvn/
COPY mvnw pom.xml ./
RUN chmod +x mvnw && ./mvnw -q -B dependency:go-offline
COPY src/ src/
# Las pruebas se pasan antes de fusionar en develop (./mvnw test), no al construir la imagen
RUN ./mvnw -q -B package -DskipTests && cp target/hotel-backend-*.jar app.jar

# ── 2. Imagen final, solo con el JRE ──
FROM eclipse-temurin:21-jre
WORKDIR /app
RUN useradd --system --uid 10001 hotel
COPY --from=compilacion /app/app.jar app.jar
COPY arranque.sh arranque.sh
USER hotel
# El plan gratuito de Render tiene 512 MB: la JVM usa como mucho el 75 %
ENV JAVA_OPTS="-XX:MaxRAMPercentage=75 -XX:+UseSerialGC" \
    TZ=Europe/Madrid \
    SPRING_PROFILES_ACTIVE=prod
EXPOSE 8080
ENTRYPOINT ["sh", "/app/arranque.sh"]
