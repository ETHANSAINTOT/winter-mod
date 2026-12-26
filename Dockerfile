FROM eclipse-temurin:25-jdk
WORKDIR /project
COPY gradle gradle
COPY gradlew settings.gradle build.gradle ./
RUN chmod +x gradlew
CMD ["sh","-ec","./gradlew --no-daemon --max-workers=4 -Dorg.gradle.jvmargs=-Xmx3G build && chown --reference=out out/mountain-*-5.1.0.*"]
