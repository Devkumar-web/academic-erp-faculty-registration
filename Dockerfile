FROM node:22-alpine AS ui
WORKDIR /ui
COPY frontend/package*.json ./
RUN npm ci
COPY frontend/ ./
RUN npm test && npm run build

FROM maven:3.9-eclipse-temurin-21 AS api
WORKDIR /src/backend
COPY backend/pom.xml ./
COPY backend/src ./src
COPY --from=ui /ui/dist /src/frontend/dist
RUN mvn -B package

FROM eclipse-temurin:21-jre
WORKDIR /app
RUN useradd --system --uid 10001 --create-home registry && mkdir -p /var/data/photos && chown -R registry /var/data
COPY --from=api /src/backend/target/faculty-registration-1.0.0.jar /app/registry.jar
USER registry
ENV PHOTO_DIRECTORY=/var/data/photos
EXPOSE 8080
ENTRYPOINT ["java","-jar","/app/registry.jar"]
