# Krietiva WebSocket Backend

## Quick Start

```bash
# Build
mvn clean install

# Run
mvn spring-boot:run
```

Server will start on `http://localhost:8080`

## WebSocket Endpoint

```
ws://localhost:8080/ws
```

## Destinations

- **Public Chat:** `/topic/chat` (subscribe) | `/app/chat.send` (send)
- **Private Message:** `/queue/private` (subscribe) | `/app/chat.private` (send)

## Message Format

```json
{
  "sender": "username",
  "recipient": "username", 
  "content": "message text",
  "type": "CHAT",
  "timestamp": 1234567890
}
```

## Production Deployment

Update `application.yml` for production:
```yaml
server:
  port: ${PORT:8080}
```

Use secure WebSocket: `wss://your-domain.com/ws`
