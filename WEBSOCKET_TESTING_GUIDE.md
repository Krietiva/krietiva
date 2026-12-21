# WebSocket Testing Guide

## 🎯 Quick Start Testing

### Step 1: Start the Backend

```bash
cd krietiva-backend
start-backend.bat
```

Or manually:
```bash
mvn spring-boot:run
```

**Expected Output:**
```
========================================
Starting Krietiva Backend Server...
========================================
Server started successfully!
WebSocket endpoint: ws://localhost:8080/ws
========================================
```

### Step 2: Verify Backend is Running

Open browser and visit:
```
http://localhost:8080/health
```

**Expected Response:**
```json
{
  "status": "UP",
  "websocket": "enabled",
  "timestamp": 1703123456789
}
```

### Step 3: Get WebSocket Info

Visit:
```
http://localhost:8080/ws-info
```

**Expected Response:**
```json
{
  "endpoint": "/ws",
  "protocol": "STOMP over WebSocket",
  "sockjs": "enabled",
  "destinations": {
    "public_chat": "/topic/chat",
    "private_message": "/queue/private",
    "send_public": "/app/chat.send",
    "send_private": "/app/chat.private"
  }
}
```

## 🧪 Test WebSocket Connection

### Method 1: Browser Console Test

1. Open browser console (F12)
2. Load SockJS and STOMP libraries:

```html
<!-- Create a test HTML file: test-websocket.html -->
<!DOCTYPE html>
<html>
<head>
    <title>WebSocket Test</title>
    <script src="https://cdn.jsdelivr.net/npm/sockjs-client@1/dist/sockjs.min.js"></script>
    <script src="https://cdn.jsdelivr.net/npm/stompjs@2.3.3/lib/stomp.min.js"></script>
</head>
<body>
    <h1>WebSocket Test</h1>
    <div id="status">Status: Disconnected</div>
    <div>
        <input id="messageInput" type="text" placeholder="Type a message...">
        <button onclick="sendMessage()">Send</button>
    </div>
    <div id="messages"></div>

    <script>
        let stompClient = null;
        const statusDiv = document.getElementById('status');
        const messagesDiv = document.getElementById('messages');

        function connect() {
            const socket = new SockJS('http://localhost:8080/ws');
            stompClient = Stomp.over(socket);
            
            stompClient.connect({}, function(frame) {
                console.log('Connected: ' + frame);
                statusDiv.textContent = 'Status: Connected';
                statusDiv.style.color = 'green';
                
                // Subscribe to public chat
                stompClient.subscribe('/topic/chat', function(message) {
                    const msg = JSON.parse(message.body);
                    showMessage(msg);
                });
            }, function(error) {
                console.error('Connection error:', error);
                statusDiv.textContent = 'Status: Error - ' + error;
                statusDiv.style.color = 'red';
            });
        }

        function sendMessage() {
            const input = document.getElementById('messageInput');
            const content = input.value;
            
            if (content && stompClient) {
                const message = {
                    sender: 'TestUser',
                    content: content,
                    type: 'CHAT',
                    timestamp: Date.now()
                };
                
                stompClient.send('/app/chat.send', {}, JSON.stringify(message));
                input.value = '';
            }
        }

        function showMessage(message) {
            const div = document.createElement('div');
            div.textContent = `[${new Date(message.timestamp).toLocaleTimeString()}] ${message.sender}: ${message.content}`;
            messagesDiv.appendChild(div);
        }

        function disconnect() {
            if (stompClient !== null) {
                stompClient.disconnect();
            }
            statusDiv.textContent = 'Status: Disconnected';
            statusDiv.style.color = 'gray';
        }

        // Auto-connect on page load
        window.onload = connect;
        window.onbeforeunload = disconnect;
    </script>
</body>
</html>
```

### Method 2: Android App Test

1. **Find Your Computer's IP:**
```bash
ipconfig
```
Look for "IPv4 Address" (e.g., 192.168.0.108)

2. **Update Android WebSocket URL:**
```kotlin
// In your WebSocket manager or configuration
private const val WS_URL = "ws://192.168.0.108:8080/ws"
```

3. **Run Your App and Check Logs:**
```bash
adb logcat | findstr "System.out"
```

**Expected Logs:**
```
--> CONNECT
<-- CONNECTED
version:1.2
```

### Method 3: Command Line Test (using wscat)

Install wscat:
```bash
npm install -g wscat
```

Connect:
```bash
wscat -c ws://localhost:8080/ws
```

## 🔍 Troubleshooting

### Issue 1: "Connection Refused"

**Symptoms:**
```
System.out: java.net.ConnectException: Failed to connect
```

**Solutions:**
1. Check if backend is running:
   ```bash
   curl http://localhost:8080/health
   ```

2. Start backend if not running:
   ```bash
   cd krietiva-backend
   mvn spring-boot:run
   ```

3. Check if port 8080 is in use:
   ```bash
   netstat -ano | findstr :8080
   ```

### Issue 2: "404 Not Found on /ws"

**Symptoms:**
```
HTTP/1.1 404 Not Found
```

**Solutions:**
1. Verify WebSocketConfig is loaded:
   - Check backend logs for: `Mapped "{[/ws]}"` or similar

2. Ensure `@EnableWebSocketMessageBroker` annotation is present

3. Restart backend with clean build:
   ```bash
   mvn clean install
   mvn spring-boot:run
   ```

### Issue 3: "No Response After Connection"

**Symptoms:**
- Connection succeeds but messages don't arrive

**Solutions:**
1. Check message destinations:
   - Sending to: `/app/chat.send`
   - Subscribing to: `/topic/chat`

2. Verify message format:
   ```json
   {
     "sender": "user123",
     "content": "Hello",
     "type": "CHAT"
   }
   ```

3. Check backend logs for message processing

### Issue 4: CORS Errors

**Symptoms:**
```
Access to XMLHttpRequest has been blocked by CORS policy
```

**Solutions:**
- Already configured in `WebSocketConfig.java`:
  ```java
  .setAllowedOriginPatterns("*")
  ```

- If still occurring, add to `application.properties`:
  ```properties
  spring.web.cors.allowed-origins=*
  ```

### Issue 5: Android App Can't Connect to Computer

**Symptoms:**
```
java.net.ConnectException: Failed to connect to /192.168.0.108:8080
```

**Solutions:**
1. Ensure phone and computer are on same WiFi network

2. Check Windows Firewall:
   - Open Windows Defender Firewall
   - Allow Java through firewall
   - Or temporarily disable firewall for testing

3. Verify IP address:
   ```bash
   ipconfig
   ```
   Use the IPv4 address from your active network adapter

4. Test connection from phone browser:
   ```
   http://192.168.0.108:8080/health
   ```

## 📊 Backend Log Monitoring

### Enable Debug Logging

Add to `application.properties`:
```properties
logging.level.org.springframework.web.socket=DEBUG
logging.level.org.springframework.messaging=DEBUG
logging.level.com.krietiva.backend=DEBUG
```

### Key Log Messages to Watch

**Connection Established:**
```
WebSocketEventListener - WebSocket connection initiated. Session ID: abc123
WebSocketEventListener - WebSocket connection established. Session ID: abc123
```

**Message Received:**
```
WebSocketController - Message received from user123: Hello
```

**Disconnection:**
```
WebSocketEventListener - User disconnected: user123, Session ID: abc123
```

## 🧰 Testing Checklist

- [ ] Backend starts without errors
- [ ] Health endpoint responds: `http://localhost:8080/health`
- [ ] WebSocket info endpoint works: `http://localhost:8080/ws-info`
- [ ] Browser test HTML connects successfully
- [ ] Can send and receive messages in browser
- [ ] Android app connects to `ws://[YOUR_IP]:8080/ws`
- [ ] Android app receives messages
- [ ] Backend logs show connection events
- [ ] Multiple clients can connect simultaneously

## 🎓 Understanding the Flow

```
┌─────────────────────────────────────────────────────────┐
│                   WebSocket Flow                        │
└─────────────────────────────────────────────────────────┘

1. CLIENT CONNECTS
   Android App → ws://192.168.0.108:8080/ws
   
2. HANDSHAKE
   Client: CONNECT frame
   Server: CONNECTED frame
   
3. SUBSCRIBE
   Client subscribes to: /topic/chat
   
4. SEND MESSAGE
   Client sends to: /app/chat.send
   Server receives at: @MessageMapping("/chat.send")
   
5. BROADCAST
   Server broadcasts to: /topic/chat
   All subscribers receive the message
   
6. DISCONNECT
   Client: DISCONNECT frame
   Server logs disconnection
```

## 📱 Android Integration Code

```kotlin
class WebSocketManager(private val serverUrl: String) {
    private var stompClient: StompClient? = null
    
    fun connect(onConnected: () -> Unit, onError: (String) -> Unit) {
        stompClient = Stomp.over(
            Stomp.ConnectionProvider.OKHTTP,
            serverUrl
        )
        
        stompClient?.connect()
        
        stompClient?.lifecycle()?.subscribe { lifecycleEvent ->
            when (lifecycleEvent.type) {
                LifecycleEvent.Type.OPENED -> {
                    Log.d("WebSocket", "Connection established")
                    onConnected()
                }
                LifecycleEvent.Type.ERROR -> {
                    Log.e("WebSocket", "Connection error", lifecycleEvent.exception)
                    onError(lifecycleEvent.exception?.message ?: "Unknown error")
                }
                LifecycleEvent.Type.CLOSED -> {
                    Log.d("WebSocket", "Connection closed")
                }
            }
        }
    }
    
    fun subscribe(destination: String, onMessage: (ChatMessage) -> Unit) {
        stompClient?.topic(destination)?.subscribe { message ->
            try {
                val chatMessage = Json.decodeFromString<ChatMessage>(message.payload)
                onMessage(chatMessage)
            } catch (e: Exception) {
                Log.e("WebSocket", "Failed to parse message", e)
            }
        }
    }
    
    fun sendMessage(destination: String, message: ChatMessage) {
        val json = Json.encodeToString(message)
        stompClient?.send(destination, json)?.subscribe()
    }
    
    fun disconnect() {
        stompClient?.disconnect()
    }
}

// Usage
val wsManager = WebSocketManager("ws://192.168.0.108:8080/ws")

wsManager.connect(
    onConnected = {
        wsManager.subscribe("/topic/chat") { message ->
            println("Received: ${message.content}")
        }
    },
    onError = { error ->
        println("Connection failed: $error")
    }
)

// Send message
wsManager.sendMessage("/app/chat.send", ChatMessage(
    sender = "user123",
    content = "Hello!",
    type = "CHAT"
))
```

## 🚀 Production Deployment

### Railway Deployment

1. **Update `application.properties` for production:**
```properties
server.port=${PORT:8080}
spring.websocket.servlet.path=/ws
```

2. **Update Android app for production:**
```kotlin
private const val WS_URL = "wss://krietiva-backend.railway.app/ws"
```

3. **Railway environment variables:**
```
PORT=8080
SPRING_PROFILES_ACTIVE=production
```

### Environment-Specific Configuration

```kotlin
object Config {
    private const val IS_PRODUCTION = true // Set based on build variant
    
    val WS_URL = if (IS_PRODUCTION) {
        "wss://krietiva-backend.railway.app/ws"
    } else {
        "ws://192.168.0.108:8080/ws"
    }
}
```

## 📚 Summary

✅ **Backend is configured with:**
- WebSocket endpoint at `/ws`
- STOMP protocol support
- SockJS fallback
- Public and private messaging
- Event logging

✅ **Testing tools available:**
- Browser-based HTML test
- Android app integration
- Command-line testing with wscat
- Health check endpoints

✅ **Ready for:**
- Local development testing
- Multi-device testing on same network
- Production deployment to Railway
- Secure WSS connections

**Next Step:** Run `start-backend.bat` and test with the HTML file!
