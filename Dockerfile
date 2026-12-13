# --- Build Stage (Stage 1) ---
# Use an official Maven image with OpenJDK 17 to build the application
# We name this stage 'build'
FROM maven:3.9.6-eclipse-temurin-17 AS build

# Install Node.js and npm (needed for React build)
RUN apt-get clean && rm -rf /var/lib/apt/lists/* && \
    apt-get update && \
    apt-get install -y nodejs npm && \
    rm -rf /var/lib/apt/lists/*

# Set the working directory inside the container
WORKDIR /app

# Copy the pom.xml first to leverage Docker layer caching
# If pom.xml doesn't change, Docker won't re-download dependencies
COPY pom.xml .

# Download all dependencies
RUN mvn dependency:go-offline

# Copy the rest of the source code
COPY src ./src

# Copy the React app
COPY react-app ./react-app

# Package the application, skipping the tests
RUN mvn package -DskipTests

# --- Run Stage (Stage 2) ---
# Use a minimal JRE image (Eclipse Temurin) based on Alpine Linux
# This makes our final image much smaller
FROM amazoncorretto:17-alpine-jdk

# Set the working directory
WORKDIR /app

# Copy *only* the built JAR file from the 'build' stage
COPY --from=build /app/target/*.jar app.jar

ENV DB_PATH=/pvandy-test.db

# Commit being deployed, passed by scripts/deploy.sh (--build-arg GIT_SHA=...)
ARG GIT_SHA=unknown
ENV GIT_SHA=$GIT_SHA

# Expose the port that Spring Boot runs on by default
EXPOSE 8080

# The command to run the application when the container starts
ENTRYPOINT ["java", "-jar", "app.jar"]

# docker build -t pvandy-site . && docker run -p 127.0.0.1:8080:8080 pvandy-site isDev