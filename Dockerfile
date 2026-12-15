FROM eclipse-temurin:21-jdk AS maven
ENV MAVEN_USER_HOME=/opt/maven
WORKDIR /src
COPY .mvn .mvn
COPY mvnw ./
RUN sh mvnw -B --version

FROM maven AS build
ARG SERVICE
COPY pom.xml ./
COPY libs libs
COPY services services
RUN --mount=type=cache,target=/root/.m2,sharing=locked \
    sh mvnw -B -q -pl services/${SERVICE} -am package -DskipTests

FROM eclipse-temurin:21-jre
ARG SERVICE
ENV TZ=UTC
RUN groupadd --system app && useradd --system --gid app app
WORKDIR /app
COPY --from=build /src/services/${SERVICE}/target/${SERVICE}.jar app.jar
USER app
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-jar", "/app/app.jar"]
