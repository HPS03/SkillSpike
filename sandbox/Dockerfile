# Image used for every sandboxed run (JUDGE_DOCKER_IMAGE). Contains only language runtimes:
# Java 21 (for the Java runner), GCC/G++, Python 3 and Node.js. The harness and the user's code are
# mounted read-only at run time, so this image never changes per submission.
FROM eclipse-temurin:21-jre
RUN apt-get update \
 && apt-get install -y --no-install-recommends g++ gcc libc6-dev python3 nodejs \
 && rm -rf /var/lib/apt/lists/*
# Warm-up check that every toolchain works
RUN java -version && g++ --version && python3 --version && node --version
