FROM node:22-bookworm-slim AS frontend-build
WORKDIR /app/frontend

COPY frontend/package*.json ./
RUN npm ci

COPY frontend/ ./
RUN npm run build


FROM maven:3.9-eclipse-temurin-21 AS backend-build
WORKDIR /app/backend

COPY backend/pom.xml ./
RUN mvn -B dependency:go-offline

COPY backend/ ./
COPY --from=frontend-build /app/frontend/dist/ ./src/main/resources/static/

RUN mvn -B -DskipTests package


FROM eclipse-temurin:21-jre
WORKDIR /app

COPY --from=backend-build /app/backend/target/*.jar app.jar

COPY freedb-ca.pem /tmp/freedb-ca.pem
RUN keytool -importcert -noprompt -trustcacerts -alias freedb-ca -file /tmp/freedb-ca.pem -cacerts -storepass changeit && rm /tmp/freedb-ca.pem

CMD ["java", "-jar", "app.jar"]
