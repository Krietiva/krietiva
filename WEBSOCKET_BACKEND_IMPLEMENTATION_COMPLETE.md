# WebSocket Backend Implementation - Complete Guide

## 🎯 Overview

Your Spring Boot backend was missing WebSocket configuration entirely. This guide covers the complete implementation that has been added.

## 📋 What Was Created

### 1. WebSocket Configuration (`WebSocketConfig.java`)
```java
Location: src/main/java/com/krietiva/backend/config/WebSocketConfig.java
```

**Features:**
- Enables STOMP protocol over WebSocket
- Configures message broker for `/topic` (broadcast) and `/queue` (private)
- Sets application destination prefix `/app`
- Registers `/ws` endpoint with SockJS fallback
- Allows all origins for development

**Key Settings:**
- **Endpoint:** `/ws`
- **Message Broker Prefixes:** `/topic`, `/queue`
- **Application Prefix:** `/app`
- **CORS:** Allowed for all origins (development mode)

### 2. WebSocket Controller (`WebSocketController.java`)
```java
Location: src/main/java/com/krietiva/backend/controller/WebSocketController.java
```

**Features:**
- `@MessageMapping("/chat.send")` - Handles public chat messages
- `@MessageMapping("/chat.private")` - Handles private messages
- `ChatMessage` class with sender, recipient, content, type, timestamp

**Message Flow:**
```
Client sends to: /app/chat.send
Server broadcasts to: /topic/chat
All subscribers receive the message
```

### 3. Event Listener (`WebSocketEventListener.java`)
```java
Location: src/main/java/com/krietiva/backend/listener/WebSocketEventListener.java
```

**Features:**
- Logs connection events
- Tracks session IDs
- Monitors disconnections
- Useful for debugging

### 4. Maven Dependencies (`pom.xml`)
```xml
Location: krietiva-backend/pom.xml
```

**Added Dependencies:**
- `spring-boot-starter-websocket` - Core WebSocket support
- `spring-boot-starter-web` - REST API support
- `spring-boot-starter-security` - Security features
- `spring-boot-starter-data-jpa` - Database access
- `sockjs-client` - SockJS fallback
- `stomp-websocket` - STOMP protocol
- `postgresql` - Database driver

## 🔧 Configuration Details

### WebSocket Endpoints

#### Public Endpoint
```
ws://your-backend-url/ws
```

#### With SockJS Fallback
```
http://your-backend-url/ws
```

### Message Destinations

#### Broadcast (All Subscribers)
```
Destination: /topic/chat
Subscription: stompClient.subscribe("/topic/chat", callback)
```

#### Private Messages
```
Destination: /queue/private
Subscription: stompClient.subscribe("/user/queue/private", callback)
```

#### Send Messages
```
Public: stompClient.send("/app/chat.send", {}, JSON.stringify(message))
Private: stompClient.send("/app/chat.private", {}, JSON.stringify(message))
```

## 📱 Mobile Client Integration

### Your Current Android Implementation

Based on your logs, you're using:
```kotlin
url = "ws://192.168.0.108:8080/ws"
transport = Stomp.ConnectionProvider.OKHTTP
```

### Required Changes

1. **Update Backend URL:**
```kotlin
// Development (local testing)
private const val WS_URL = "ws://192.168.0.108:8080/ws"

// Production (Railway or other host)
private const val WS_URL = "wss://your-backend.railway.app/ws"
```

2. **Connection Code:**
```kotlin
val client = Stomp.over(
    Stomp.ConnectionProvider.OKHTTP,
    WS_URL
)

client.connect()

client.topic("/topic/chat").subscribe { message ->
    val chatMessage = Json.decodeFromString<ChatMessage>(message.payload)
    // Handle received message
}

// Send message
val messageJson = Json.encodeToString(
    ChatMessage(
        sender = "user123",
        content = "Hello",
        type = "CHAT"
    )
)
client.send("/app/chat.send", messageJson).subscribe()
```

## 🚀 Running the Backend

### 1. Build the Project
```bash
cd krietiva-backend
mvn clean install
```

### 2. Run the Application
```bash
mvn spring-boot:run
```

Or if you have an Application class:
```bash
java -jar target/krietiva-backend-1.0.0.jar
```

### 3. Check if Running
```bash
curl http://localhost:8080/actuator/health
```

## 🔍 Testing the WebSocket Connection

### Using Browser Console
```javascript
const socket = new SockJS('http://localhost:8080/ws');
const stompClient = Stomp.over(socket);

stompClient.connect({}, function(frame) {
    console.log('Connected: ' + frame);
    
    stompClient.subscribe('/topic/chat', function(message) {
        console.log('Received:', JSON.parse(message.body));
    });
    
    stompClient.send('/app/chat.send', {}, JSON.stringify({
        sender: 'TestUser',
        content: 'Hello WebSocket!',
        type: 'CHAT'
    }));
});
```

### Using Your Android App
1. Start the backend on your computer
2. Find your computer's IP: `ipconfig` (Windows) or `ifconfig` (Mac/Linux)
3. Update WS_URL in your Android app
4. Run the app and check logcat for connection logs

## 🐛 Debugging Guide

### Backend Logs to Watch
```
INFO  WebSocketEventListener - WebSocket connection initiated
INFO  WebSocketEventListener - WebSocket connection established
INFO  WebSocketController - Message received: {...}
```

### Android Logs to Watch
```
System.out: --> CONNECT
System.out: <-- CONNECTED
```

### Common Issues

#### 1. Connection Refused
- **Cause:** Backend not running
- **Fix:** Start backend with `mvn spring-boot:run`

#### 2. 404 Not Found on /ws
- **Cause:** WebSocket configuration not loaded
- **Fix:** Ensure `@EnableWebSocketMessageBroker` annotation is present

#### 3. CORS Issues
- **Cause:** Cross-origin restrictions
- **Fix:** Already configured with `setAllowedOriginPatterns("*")`

#### 4. Connection Timeout
- **Cause:** Wrong IP or firewall blocking
- **Fix:** Check IP with `ipconfig` and disable firewall temporarily

## 📊 Architecture Diagram

```
┌─────────────────┐
│  Android App    │
│   (Kotlin)      │
└────────┬────────┘
         │ WebSocket /ws
         ↓
┌─────────────────┐
│  Spring Boot    │
│  WebSocket      │
│  Gateway        │
└────────┬────────┘
         │
    ┌────┴────┐
    ↓         ↓
┌────────┐ ┌────────┐
│ /topic │ │ /queue │
│(Public)│ │(Private│
└────────┘ └────────┘
```

## 🔐 Security Considerations

### Current Implementation (Development)
- All origins allowed
- No authentication required
- SockJS fallback enabled

### Production Recommendations
1. **Enable CORS properly:**
```java
registry.addEndpoint("/ws")
    .setAllowedOrigins("https://your-frontend.com")
    .withSockJS();
```

2. **Add authentication:**
```java
@Override
public void configureClientInboundChannel(ChannelRegistration registration) {
    registration.interceptors(new AuthChannelInterceptor());
}
```

3. **Use WSS (Secure WebSocket):**
```
wss://your-backend.com/ws
```

## 📝 Next Steps

1. ✅ **Backend Configuration Created**
   - WebSocketConfig.java
   - WebSocketController.java
   - WebSocketEventListener.java
   - pom.xml with dependencies

2. 🔄 **Build and Run Backend**
   ```bash
   cd krietiva-backend
   mvn clean install
   mvn spring-boot:run
   ```

3. 📱 **Test Android Connection**
   - Update WS_URL to your backend IP
   - Run the app
   - Check logs for successful connection

4. 🧪 **Verify Message Flow**
   - Send a test message from Android
   - Check backend logs
   - Verify message is received

5. 🚀 **Deploy to Production**
   - Deploy backend to Railway/Heroku
   - Update WS_URL to production URL
   - Change to WSS (secure WebSocket)

## 📚 Additional Resources

- [Spring WebSocket Docs](https://docs.spring.io/spring-framework/reference/web/websocket.html)
- [STOMP Protocol](https://stomp.github.io/)
- [SockJS Documentation](https://github.com/sockjs/sockjs-client)

## 🎉 Summary

Your backend now has:
- ✅ Full WebSocket support with STOMP
- ✅ Message routing for public and private messages
- ✅ Event listeners for connection monitoring
- ✅ SockJS fallback for compatibility
- ✅ Maven configuration with all dependencies

The WebSocket connection failure was due to missing backend configuration. Everything is now in place!
