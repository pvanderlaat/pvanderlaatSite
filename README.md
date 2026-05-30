Mvn commands for testing
- mvn clean install
- mvn spring-boot:run -Dspring-boot.run.arguments="isDev"

Docker commands for testing
- docker build -t my-spring-app .
- docker run -p 8080:8080 -v $(pwd)/../pvandy-test.db:/pvandy-test.db -v $(pwd)/../resume:/resume -v $(pwd)/credentials.json:/credentials.json  my-spring-app isDev

Frontend commands (run from react-app/)
- npx tsc --noEmit          → type-check only, no output files (fast way to catch TS errors)
- npm run build             → full compile + bundle to production JS (outputs to react-app/build/)
- npm start                 → dev server with live reload and on-the-fly type checking
- npm test                  → run Jest tests
