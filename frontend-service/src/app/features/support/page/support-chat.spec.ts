import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { Subject } from 'rxjs';
import { RealtimeService } from '../../../core/realtime/realtime.service';
import { SessionStore } from '../../../core/session/session.store';
import { ChatMessage } from '../models/support.models';
import { SupportChatPage } from './support-chat';

describe('SupportChatPage', () => {
  const clientId = '00000000-0000-0000-0000-000000000001';
  const liveMessages = new Subject<ChatMessage>();
  let httpTesting: HttpTestingController;

  function message(id: string, senderRole: ChatMessage['senderRole'], text: string): ChatMessage {
    return { id, conversationUserId: clientId, senderRole, senderId: null, text, sentAt: '2026-12-16T10:00:00Z' };
  }

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [SupportChatPage],
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        {
          provide: RealtimeService,
          useValue: { connected: signal(true), chatMessages$: liveMessages.asObservable() },
        },
      ],
    }).compileComponents();
    httpTesting = TestBed.inject(HttpTestingController);
    TestBed.inject(SessionStore).session.set({
      token: 't',
      username: 'alice',
      userId: clientId,
      role: 'CLIENT',
      expiresInSeconds: 3600,
    });
  });

  afterEach(() => httpTesting.verify());

  it('shows the conversation, sends a message and adds live admin answers once', async () => {
    const fixture = TestBed.createComponent(SupportChatPage);
    fixture.detectChanges();
    httpTesting.expectOne('/api/support/messages').flush([message('m1', 'BOT', 'Hello!')]);
    fixture.detectChanges();
    await fixture.whenStable();
    const page = fixture.nativeElement as HTMLElement;
    expect(page.textContent).toContain('Hello!');

    const input = page.querySelector('input') as HTMLInputElement;
    input.value = 'Why is the sky blue?';
    input.dispatchEvent(new Event('input'));
    (page.querySelector('form') as HTMLFormElement).dispatchEvent(new Event('submit'));
    const post = httpTesting.expectOne({ method: 'POST', url: '/api/support/messages' });
    expect(post.request.body).toEqual({ text: 'Why is the sky blue?' });
    const sent = [message('m2', 'CLIENT', 'Why is the sky blue?'), message('m3', 'BOT', 'Forwarded.')];
    post.flush(sent);

    liveMessages.next(sent[0]);
    liveMessages.next(message('m4', 'ADMIN', 'Rayleigh scattering'));
    fixture.detectChanges();

    expect(page.querySelectorAll('.messages li').length).toBe(4);
    expect(page.textContent).toContain('Administrator');
  });
});
