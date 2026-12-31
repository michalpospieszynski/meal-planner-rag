# Obraz aplikacji. Najpierw zbuduj jar: ./mvnw verify
FROM amazoncorretto:25-al2023-headless
LABEL app=meal-planner
WORKDIR /app
COPY target/meal-planner-rag-*.jar app.jar
# Przykładowe przepisy i produkty dla profilu import.
COPY data/*.json data/
# Aplikacja nie działa jako root. Numer zamiast nazwy, bo obraz nie ma programu do zakładania kont.
USER 10001
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=60", "-jar", "app.jar"]
