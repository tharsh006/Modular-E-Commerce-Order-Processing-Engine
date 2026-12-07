FROM eclipse-temurin:17-jdk-alpine AS build
WORKDIR /app
COPY src ./src
RUN mkdir -p bin && javac -d bin src/models/*.java src/services/*.java src/controllers/*.java src/Main.java

FROM eclipse-temurin:17-jre-alpine
WORKDIR /app
COPY --from=build /app/bin ./bin
EXPOSE 8080
CMD ["java", "-cp", "bin", "Main"]
