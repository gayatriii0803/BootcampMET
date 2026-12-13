import { useEffect, useRef } from 'react';

const API_BASE = import.meta.env.VITE_API_BASE_URL || 'http://localhost:8080/api';

/**
 * Subscribes to Server-Sent Events (/api/queue/stream) for real-time queue synchronization
 * across Customer, Provider, and Admin views.
 */
export function useQueueRealtime(onQueueUpdate, enabled = true) {
  const callbackRef = useRef(onQueueUpdate);
  callbackRef.current = onQueueUpdate;

  useEffect(() => {
    if (!enabled) return undefined;
    const token = localStorage.getItem('team9_token');
    if (!token) return undefined;

    const url = `${API_BASE}/queue/stream?token=${encodeURIComponent(token)}`;
    const es = new EventSource(url);

    const handler = (event) => {
      try {
        const data = event.data ? JSON.parse(event.data) : {};
        callbackRef.current?.(data);
      } catch {
        callbackRef.current?.({});
      }
    };

    es.addEventListener('queue-update', handler);
    return () => {
      es.removeEventListener('queue-update', handler);
      es.close();
    };
  }, [enabled]);
}
