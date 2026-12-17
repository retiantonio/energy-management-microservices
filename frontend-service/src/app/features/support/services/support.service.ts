import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { ApiEndpoints } from '../../../core/constants/api-endpoints';
import { ChatMessage, ConversationSummary } from '../models/support.models';

@Injectable({ providedIn: 'root' })
export class SupportService {
  private readonly apiUrl = ApiEndpoints.support;
  private readonly http = inject(HttpClient);

  // ---- client ----

  getOwnMessages(): Observable<ChatMessage[]> {
    return this.http.get<ChatMessage[]>(`${this.apiUrl}/messages`);
  }

  send(text: string): Observable<ChatMessage[]> {
    return this.http.post<ChatMessage[]>(`${this.apiUrl}/messages`, { text });
  }

  // ---- admin ----

  getConversations(): Observable<ConversationSummary[]> {
    return this.http.get<ConversationSummary[]>(`${this.apiUrl}/conversations`);
  }

  getConversation(userId: string): Observable<ChatMessage[]> {
    return this.http.get<ChatMessage[]>(
      `${this.apiUrl}/conversations/${encodeURIComponent(userId)}/messages`,
    );
  }

  reply(userId: string, text: string): Observable<ChatMessage> {
    return this.http.post<ChatMessage>(
      `${this.apiUrl}/conversations/${encodeURIComponent(userId)}/messages`,
      { text },
    );
  }
}
