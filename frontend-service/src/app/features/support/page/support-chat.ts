import { DatePipe } from '@angular/common';
import { Component, DestroyRef, ElementRef, OnInit, computed, inject, signal, viewChild } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { FormsModule } from '@angular/forms';
import { Observable, map } from 'rxjs';
import { HttpErrorNotice } from '../../../core/components/http-error-notice/http-error-notice';
import { RealtimeService } from '../../../core/realtime/realtime.service';
import { SessionStore } from '../../../core/session/session.store';
import { HttpErrorDetails, getHttpErrorDetails } from '../../../core/utils/http-error-message';
import { UserService } from '../../users/services/user.service';
import { ChatMessage, ConversationSummary } from '../models/support.models';
import { SupportService } from '../services/support.service';

@Component({
  imports: [DatePipe, FormsModule, HttpErrorNotice],
  selector: 'app-support-chat-page',
  styleUrl: './support-chat.scss',
  templateUrl: './support-chat.html',
})
export class SupportChatPage implements OnInit {
  private readonly supportService = inject(SupportService);
  private readonly userService = inject(UserService);
  private readonly realtime = inject(RealtimeService);
  private readonly session = inject(SessionStore).session;
  private readonly destroyRef = inject(DestroyRef);
  private readonly messageList = viewChild<ElementRef<HTMLElement>>('messageList');

  protected readonly isAdmin = computed(() => this.session()?.role === 'ADMIN');
  protected readonly connected = this.realtime.connected;
  protected readonly messages = signal<ChatMessage[]>([]);
  protected readonly conversations = signal<ConversationSummary[]>([]);
  protected readonly userNames = signal<Record<string, string>>({});
  protected readonly selectedUserId = signal<string | null>(null);
  protected readonly draft = signal('');
  protected readonly isSending = signal(false);
  protected readonly error = signal<HttpErrorDetails | null>(null);

  ngOnInit(): void {
    this.realtime.chatMessages$
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe((message) => this.onLiveMessage(message));

    if (this.isAdmin()) {
      this.loadConversations();
      this.userService
        .list()
        .pipe(takeUntilDestroyed(this.destroyRef))
        .subscribe((users) =>
          this.userNames.set(Object.fromEntries(users.map((user) => [user.uuid, user.name]))),
        );
    } else {
      this.supportService
        .getOwnMessages()
        .pipe(takeUntilDestroyed(this.destroyRef))
        .subscribe({
          next: (messages) => this.showMessages(messages),
          error: (error: unknown) =>
            this.error.set(getHttpErrorDetails(error, 'Could not load your conversation.')),
        });
    }
  }

  protected nameOf(userId: string): string {
    return this.userNames()[userId] ?? `User ${userId.slice(0, 8)}`;
  }

  protected senderLabel(message: ChatMessage): string {
    switch (message.senderRole) {
      case 'BOT':
        return 'Assistant';
      case 'ADMIN':
        return 'Administrator';
      default:
        return this.isAdmin() ? this.nameOf(message.conversationUserId) : 'You';
    }
  }

  protected isOwn(message: ChatMessage): boolean {
    return this.isAdmin() ? message.senderRole === 'ADMIN' : message.senderRole === 'CLIENT';
  }

  protected selectConversation(userId: string): void {
    this.selectedUserId.set(userId);
    this.messages.set([]);
    this.supportService
      .getConversation(userId)
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: (messages) => this.showMessages(messages),
        error: (error: unknown) =>
          this.error.set(getHttpErrorDetails(error, 'Could not load the conversation.')),
      });
  }

  protected send(): void {
    const text = this.draft().trim();
    const userId = this.selectedUserId();
    if (!text || this.isSending() || (this.isAdmin() && !userId)) {
      return;
    }

    this.isSending.set(true);
    this.error.set(null);
    const request: Observable<ChatMessage[]> = this.isAdmin()
      ? this.supportService.reply(userId!, text).pipe(map((message) => [message]))
      : this.supportService.send(text);

    request.pipe(takeUntilDestroyed(this.destroyRef)).subscribe({
      next: (sent) => {
        this.addMessages(sent);
        this.draft.set('');
        this.isSending.set(false);
      },
      error: (error: unknown) => {
        this.error.set(getHttpErrorDetails(error, 'Could not send your message.'));
        this.isSending.set(false);
      },
    });
  }

  private loadConversations(): void {
    this.supportService
      .getConversations()
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: (conversations) => this.conversations.set(conversations),
        error: (error: unknown) =>
          this.error.set(getHttpErrorDetails(error, 'Could not load the conversations.')),
      });
  }

  private onLiveMessage(message: ChatMessage): void {
    if (this.isAdmin()) {
      this.loadConversations();
      if (message.conversationUserId === this.selectedUserId()) {
        this.addMessages([message]);
      }
    } else if (message.conversationUserId === this.session()?.userId) {
      this.addMessages([message]);
    }
  }

  private showMessages(messages: ChatMessage[]): void {
    this.messages.set(messages);
    this.scrollToBottom();
  }

  // The sender gets its own messages twice (HTTP answer + WebSocket), so they are added by id.
  private addMessages(newMessages: ChatMessage[]): void {
    this.messages.update((messages) => {
      const known = new Set(messages.map((message) => message.id));
      return [...messages, ...newMessages.filter((message) => !known.has(message.id))];
    });
    this.scrollToBottom();
  }

  private scrollToBottom(): void {
    setTimeout(() => {
      const list = this.messageList()?.nativeElement;
      if (list) {
        list.scrollTop = list.scrollHeight;
      }
    });
  }
}
