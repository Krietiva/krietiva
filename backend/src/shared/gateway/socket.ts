import { Server as SocketServer } from 'socket.io';
import { createAdapter } from '@socket.io/redis-adapter';
import { pubClient, subClient } from './redis.js';
import { Server as HttpServer } from 'http';
import { env } from '../../config/env.js';

import { jwtSecretManager } from '../../utils/jwtRotation.js';

export let io: SocketServer;

export function initializeGateway(httpServer: HttpServer) {
  io = new SocketServer(httpServer, {
    cors: {
      origin: env.CORS_ORIGIN,
      methods: ['GET', 'POST'],
    },
  });

  // Attach Redis Adapter for horizontal clustered scaling
  io.adapter(createAdapter(pubClient, subClient));

  io.on('connection', (socket) => {
    // Join secure room authenticated mapping
    socket.on('authenticate', (data) => {
      if (!data) return;

      let userId: string | null = null;

      if (data.user_id) {
        userId = data.user_id;
      } else if (data.userId) {
        userId = data.userId;
      } else if (data.token) {
        try {
          const decoded = jwtSecretManager.verifyToken(data.token) as any;
          if (decoded && decoded.user_id) {
            userId = decoded.user_id;
          }
        } catch (_e) {
          // Ignore token error
        }
      }

      if (userId) {
        socket.join(`user:${userId}`);
        socket.emit('authenticated', { userId });
      }
    });

    socket.on('disconnect', () => {
    });
  });

  return io;
}
