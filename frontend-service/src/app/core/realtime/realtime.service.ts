import { Injectable, signal } from '@angular/core';
import { Observable, Subject } from 'rxjs';
import { ApiEndpoints } from '../constants/api-endpoints';
import { ChatMessage } from '../../features/support/models/support.models';

export interface OverconsumptionAlert {
  userId: string;
  deviceId: string;
  deviceName: string;
  hourStart: string;
  consumptionKwh: number;
  maxEnergyConsumption: number;
}

type RealtimeEvent =
  | { type: 'ready' }
  | { type: 'overconsumption'; data: OverconsumptionAlert }
  | { type: 'chat'; data: ChatMessage };

const MAX_ALERTS = 5;
const MAX_RETRY_DELAY_MS = 30_000;

/**
 * One WebSocket to the websocket-service while a user is logged in.
 * The JWT is sent as the first message (browsers can't add an Authorization header to a WebSocket).
 */
@Injectable({ providedIn: 'root' })
export class RealtimeService {
  private socket: WebSocket | null = null;
  private token: string | null = null;
  private retryTimer: ReturnType<typeof setTimeout> | undefined;
  private retryDelayMs = 1_000;
  private readonly chatEvents = new Subject<ChatMessage>();

  readonly connected = signal(false);
  readonly alerts = signal<OverconsumptionAlert[]>([]);
  readonly chatMessages$: Observable<ChatMessage> = this.chatEvents.asObservable();

  connect(token: string): void {
    if (this.token === token && this.socket) {
      return;
    }
    this.disconnect();
    this.token = token;
    this.open();
  }

  disconnect(): void {
    this.token = null;
    clearTimeout(this.retryTimer);
    const socket = this.socket;
    this.socket = null;
    socket?.close();
    this.connected.set(false);
    this.alerts.set([]);
  }

  dismissAlert(alert: OverconsumptionAlert): void {
    this.alerts.update((alerts) => alerts.filter((item) => item !== alert));
  }

  private open(): void {
    const protocol = globalThis.location?.protocol === 'https:' ? 'wss' : 'ws';
    const socket = new WebSocket(`${protocol}://${globalThis.location?.host}${ApiEndpoints.websocket}`);
    this.socket = socket;

    socket.onopen = () => socket.send(JSON.stringify({ type: 'auth', token: this.token }));
    socket.onmessage = (event: MessageEvent) => this.handle(event.data);
    socket.onclose = () => {
      if (this.socket === socket) {
        this.socket = null;
        this.connected.set(false);
        this.scheduleReconnect();
      }
    };
  }

  private handle(raw: unknown): void {
    let event: RealtimeEvent;
    try {
      event = JSON.parse(String(raw)) as RealtimeEvent;
    } catch {
      return;
    }

    switch (event.type) {
      case 'ready':
        this.connected.set(true);
        this.retryDelayMs = 1_000;
        break;
      case 'overconsumption':
        this.alerts.update((alerts) => [event.data, ...alerts].slice(0, MAX_ALERTS));
        break;
      case 'chat':
        this.chatEvents.next(event.data);
        break;
    }
  }

  private scheduleReconnect(): void {
    if (!this.token) {
      return;
    }
    this.retryTimer = setTimeout(() => {
      if (this.token && !this.socket) {
        this.open();
      }
    }, this.retryDelayMs);
    this.retryDelayMs = Math.min(this.retryDelayMs * 2, MAX_RETRY_DELAY_MS);
  }
}
