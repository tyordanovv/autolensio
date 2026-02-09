# Base image with Java runtime
FROM eclipse-temurin:25-jre-alpine

# Set working directory
WORKDIR /app

# Copy Maven build artifacts (assumes you build JAR locally)
COPY target/*.jar app.jar

# Expose the port your Spring Boot app listens on
EXPOSE 8081

# Set environment variables for DB (optional defaults)
ENV DB_HOST=db \
    DB_PORT=5432 \
    DB_NAME=car_scraper \
    DB_USERNAME=postgres \
    DB_PASSWORD=postgres

# Run the application with memory limits
# These are FALLBACKS if JAVA_TOOL_OPTIONS is not set in docker-compose
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75.0", "-XX:InitialRAMPercentage=50.0", "-XX:+UseG1GC", "-XX:+UseStringDeduplication", "-jar", "app.jar"]