FROM eclipse-temurin:21-jdk AS build
ARG SERVICE
WORKDIR /src
COPY .mvn .mvn
COPY mvnw pom.xml ./
COPY libs libs
COPY services services
RUN --mount=type=cache,target=/root/.m2 \
    sh mvnw -B -q -pl services/${SERVICE} -am package -DskipTests

FROM eclipse-temurin:21-jre
ARG SERVICE
ENV TZ=UTC
RUN groupadd --system app && useradd --system --gid app app
WORKDIR /app
COPY --from=build /src/services/${SERVICE}/target/${SERVICE}.jar app.jar
USER app
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-jar", "/app/app.jar"]
