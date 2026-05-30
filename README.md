Mvn commands for testing
- mvn clean install
- mvn spring-boot:run -Dspring-boot.run.arguments="isDev"

  
Docker commands for testing
- docker build -t my-spring-app .
- docker run -p 8080:8080 -v $(pwd)/../pvandy-test.db:/pvandy-test.db -v $(pwd)/../resume:/resume -v $(pwd)/credentials.json:/credentials.json  my-spring-app isDev
