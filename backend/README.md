# AI Chief Assistant — Backend

Spring Boot 3.2 API for the AI Chief of Staff assistant: Exchange/WhatsApp ingestion, Claude analysis, contacts, tasks, reminders, and notifications.

## Requirements

- Java 17+
- MySQL 8+
- Redis 7+ (optional, for message deduplication)

## Local development

```bash
cp src/main/resources/application-local.properties.example src/main/resources/application-local.properties
# Edit application-local.properties with DB credentials and claude.api.key
mvn spring-boot:run
```

API: `http://localhost:8080` · Swagger: `http://localhost:8080/swagger-ui.html`

## Docker

```bash
docker build -t ai-chief-assistant-backend .
docker run -p 8080:8080 --env-file ../.env ai-chief-assistant-backend
```

Use `application-docker.properties` when running in Docker Compose with the mime-go MySQL/Redis stack.
