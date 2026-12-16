# ---------- build
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /app
COPY pom.xml .
RUN mvn -q -B dependency:go-offline
COPY src src
RUN mvn -q -B -DskipTests package

# ---------- run
# Must be a JDK (not a JRE): the judge compiles submissions with the built-in Java compiler.
# Stay on Java 21: the judge sandbox uses the SecurityManager, which JDK 24+ removed.
FROM eclipse-temurin:21-jdk
# Docker CLI: in JUDGE_MODE=docker every run starts its own sandbox container.
COPY --from=docker:27-cli /usr/local/bin/docker /usr/local/bin/docker
RUN useradd --system --uid 1001 skillspike && mkdir -p /tmp/judge && chown skillspike /tmp/judge
WORKDIR /app
COPY --from=build /app/target/SkillSpike-*.jar app.jar
USER skillspike
ENV JUDGE_WORK_DIR=/tmp/judge \
    JAVA_OPTS="-XX:MaxRAMPercentage=40 -XX:+UseG1GC"
EXPOSE 8080
HEALTHCHECK --interval=15s --timeout=3s --start-period=40s CMD curl -fs http://localhost:8080/api/health || exit 1
ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar app.jar"]
