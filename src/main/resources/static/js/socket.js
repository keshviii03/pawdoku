// Receives real-time game events pushed by the Spring Boot WebSocket endpoint.
export class GameSocket {
  constructor(gameId, onEvent) {
    this.gameId = gameId;
    this.onEvent = onEvent;
    this.retries = 0;
    this.closed = false;
    this.connect();
  }

  connect() {
    if (this.closed) return;
    const scheme = location.protocol === 'https:' ? 'wss' : 'ws';
    this.ws = new WebSocket(`${scheme}://${location.host}/ws/game?gameId=${encodeURIComponent(this.gameId)}`);
    this.ws.onopen = () => {
      this.retries = 0;
      clearInterval(this.ping);
      // Periodic "sync" keeps the client clock aligned with the server clock.
      this.ping = setInterval(() => this.send('sync'), 20000);
    };
    this.ws.onmessage = (msg) => {
      try { this.onEvent(JSON.parse(msg.data)); } catch { /* ignore malformed frames */ }
    };
    this.ws.onclose = () => {
      clearInterval(this.ping);
      if (this.closed) return;
      const delay = Math.min(1000 * 2 ** this.retries++, 10000);
      this.timer = setTimeout(() => this.connect(), delay);
    };
  }

  send(text) {
    if (this.ws && this.ws.readyState === WebSocket.OPEN) this.ws.send(text);
  }

  close() {
    this.closed = true;
    clearInterval(this.ping);
    clearTimeout(this.timer);
    if (this.ws) this.ws.close();
  }
}
