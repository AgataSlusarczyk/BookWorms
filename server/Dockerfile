# The server as an image: GitHub Actions builds it, the VPS only runs it (see deploy/README.md).
# Two stages, so what runs carries a JRE and the application alone - no Gradle, no sources.

# ---- Build ----
FROM eclipse-temurin:21-jdk AS build
WORKDIR /build

# The wrapper and the build files on their own first: while they don't change, Docker reuses the layer
# with the downloaded Gradle and dependencies instead of fetching them again on every build.
COPY gradlew ./
COPY gradle ./gradle
COPY build.gradle.kts settings.gradle.kts ./
RUN chmod +x gradlew && ./gradlew --no-daemon dependencies

COPY src ./src
RUN ./gradlew --no-daemon bootJar

# The jar is unpacked, so the libraries and our own code become separate layers below:
# a new version of the server then sends only its own few hundred kilobytes to the VPS.
RUN java -Djarmode=tools -jar build/libs/*.jar extract --destination unpacked

# ---- Run ----
FROM eclipse-temurin:21-jre-alpine
# Never as root: a hole in the server is then a hole in one account that can do nothing.
RUN addgroup -S bookworms && adduser -S -G bookworms bookworms
WORKDIR /app

# The libraries change with the dependencies, our code with every commit - hence two COPYs.
COPY --from=build /build/unpacked/lib ./lib
COPY --from=build /build/unpacked/*.jar ./server.jar

# Covers and profile photos: bookworms.covers.dir and bookworms.photos.dir are relative to this folder.
# deploy/compose.yaml mounts a volume here - without it every new version loses the pictures.
# Only this folder is handed over - "chown -R /app" would copy every file above into a new layer
# and double the size of the image. The application only reads the rest.
RUN mkdir -p /app/uploads && chown bookworms:bookworms /app/uploads
USER bookworms

EXPOSE 8080
ENTRYPOINT ["java", "-jar", "server.jar"]
