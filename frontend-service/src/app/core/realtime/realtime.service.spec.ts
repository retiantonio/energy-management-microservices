import { TestBed } from '@angular/core/testing';
import { firstValueFrom } from 'rxjs';
import { RealtimeService } from './realtime.service';

class FakeWebSocket {
  static instances: FakeWebSocket[] = [];
  sent: string[] = [];
  onopen: (() => void) | null = null;
  onmessage: ((event: { data: string }) => void) | null = null;
  onclose: (() => void) | null = null;

  constructor(readonly url: string) {
    FakeWebSocket.instances.push(this);
  }

  send(data: string): void {
    this.sent.push(data);
  }

  close(): void {
    this.onclose?.();
  }

  receive(event: object): void {
    this.onmessage?.({ data: JSON.stringify(event) });
  }
}

describe('RealtimeService', () => {
  let service: RealtimeService;

  beforeEach(() => {
    FakeWebSocket.instances = [];
    vi.stubGlobal('WebSocket', FakeWebSocket);
    service = TestBed.inject(RealtimeService);
  });

  afterEach(() => {
    service.disconnect();
    vi.unstubAllGlobals();
  });

  it('sends the token as the first message and becomes live after "ready"', () => {
    service.connect('jwt-token');
    const socket = FakeWebSocket.instances[0];
    expect(socket.url.endsWith('/ws')).toBe(true);

    socket.onopen?.();
    expect(JSON.parse(socket.sent[0])).toEqual({ type: 'auth', token: 'jwt-token' });

    socket.receive({ type: 'ready' });
    expect(service.connected()).toBe(true);
  });

  it('keeps overconsumption alerts and passes chat messages on', async () => {
    service.connect('jwt-token');
    const socket = FakeWebSocket.instances[0];
    const chat = firstValueFrom(service.chatMessages$);

    socket.receive({
      type: 'overconsumption',
      data: { deviceId: 'd1', deviceName: 'Heater', consumptionKwh: 2.3, maxEnergyConsumption: 2 },
    });
    socket.receive({ type: 'chat', data: { id: 'm1', text: 'Hi' } });

    expect(service.alerts()[0].deviceName).toBe('Heater');
    expect((await chat).id).toBe('m1');
  });

  it('closes the socket and forgets alerts on disconnect', () => {
    service.connect('jwt-token');
    FakeWebSocket.instances[0].receive({ type: 'overconsumption', data: { deviceName: 'Heater' } });

    service.disconnect();

    expect(service.connected()).toBe(false);
    expect(service.alerts()).toEqual([]);
  });
});
