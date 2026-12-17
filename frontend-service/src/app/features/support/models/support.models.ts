export type SenderRole = 'CLIENT' | 'ADMIN' | 'BOT';

export interface ChatMessage {
  id: string;
  conversationUserId: string;
  senderRole: SenderRole;
  senderId: string | null;
  text: string;
  sentAt: string;
}

export interface ConversationSummary {
  userId: string;
  lastMessage: ChatMessage;
  messageCount: number;
  waitingForAdmin: boolean;
}
