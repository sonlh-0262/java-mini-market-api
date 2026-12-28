FROM eclipse-temurin:21-jre
WORKDIR /app
RUN mkdir logs && chown 1000 logs
COPY target/mini-market-api-*.jar app.jar
ENV SPRING_PROFILES_ACTIVE=prod
USER 1000
ENTRYPOINT ["java", "-jar", "app.jar"]
