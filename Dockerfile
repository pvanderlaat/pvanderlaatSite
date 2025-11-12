# docker build -t japp . && docker run japp

FROM eclipse-temurin:21-jdk

WORKDIR /app

# Copy the Java source into the image
COPY app/Main.java /app/app/

# Compile the Java source
RUN javac /app/app/Main.java

# Run the compiled class
CMD ["java", "app.Main"]