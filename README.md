Mvn commands for testing
- mvn clean install
- mvn spring-boot:run -Dspring-boot.run.arguments="isDev"
Docker commands for testing
- docker run -p 8080:8080 -v $(pwd)/../pvandy-test.db:/pvandy.db my-spring-app isDev