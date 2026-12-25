export type ChatMessageType = 'USER' | 'SYSTEM';
export type ConversationKind = 'DIRECT' | 'GROUP' | 'PROJECT';
export type ConversationParticipantRole = 'OWNER' | 'ADMIN' | 'MEMBER';
export type PresenceStatus = 'ONLINE' | 'AWAY' | 'DND' | 'OFFLINE';
export type ChatWorkspaceKind = 'TASK' | 'CONVERSATION';
export type ChatWorkspaceFilter = 'ALL' | 'UNREAD' | 'PINNED' | 'MENTIONED' | 'ARCHIVED';

export interface ChatAttachmentDto {
  id: string;
  fileName: string;
  mimeType: string | null;
  sizeBytes: string;
  uploadedBy: string;
  uploadedAt: string;
}

export interface ReactionSummaryDto {
  emoji: string;
  count: number;
  reactedByMe: boolean;
  userIds: string[];
}

export interface ChatMessageDto {
  id: string;
  taskId: string;
  authorId: string | null;
  authorName: string | null;
  type: ChatMessageType;
  content: string;
  createdAt: string;
  editedAt?: string | null;
  revokedAt?: string | null;
  revokedBy?: string | null;
  replyToMessageId?: string | null;
  forwardedFromTaskId?: string | null;
  forwardedFromMessageId?: string | null;
  mentionedUserIds: string[];
  reactions: ReactionSummaryDto[];
  attachments: ChatAttachmentDto[];
  version: string;
}

export interface ChatMessagePageDto {
  items: ChatMessageDto[];
  nextCursor: string | null;
  hasMore: boolean;
}

export interface ChatSearchResultDto {
  message: ChatMessageDto;
  snippet: string;
}

export interface PollOptionDto {
  id: string;
  label: string;
  sortOrder: number;
  voteCount: number;
  votedByMe: boolean;
  voterUserIds: string[];
}

export interface PollDto {
  id: string;
  question: string;
  isAnonymous: boolean;
  isMultiple: boolean;
  totalVotes: number;
  options: PollOptionDto[];
}

export interface ConversationParticipantDto {
  userId: string;
  fullName: string;
  login: string;
  role: ConversationParticipantRole;
  joinedAt: string;
}

export interface ConversationDto {
  id: string;
  kind: ConversationKind;
  title: string | null;
  projectId: string | null;
  isSavedMessages: boolean;
  createdBy: string;
  createdAt: string;
  participants: ConversationParticipantDto[];
  unreadCount: number;
  pinned: boolean;
  muted: boolean;
  archived: boolean;
  lastMessagePreview: string | null;
  lastMessageAt: string | null;
  version: string;
}

export interface ConversationMessageDto {
  id: string;
  conversationId: string;
  authorId: string | null;
  authorName: string | null;
  content: string;
  createdAt: string;
  editedAt?: string | null;
  revokedAt?: string | null;
  revokedBy?: string | null;
  replyToMessageId?: string | null;
  forwardedFromConversationId?: string | null;
  forwardedFromMessageId?: string | null;
  threadRootId?: string | null;
  threadReplyCount: number;
  isSilent: boolean;
  scheduledFor?: string | null;
  deliveredAt?: string | null;
  mentionedUserIds: string[];
  reactions: ReactionSummaryDto[];
  attachments: ChatAttachmentDto[];
  poll?: PollDto | null;
  version: string;
}

export interface ConversationMessagePageDto {
  items: ConversationMessageDto[];
  nextCursor: string | null;
  hasMore: boolean;
}

export interface PinnedMessageDto {
  id: string;
  conversationId: string;
  messageId: string;
  pinnedBy: string;
  pinnedAt: string;
  contentPreview: string;
  authorName: string | null;
}

export interface ConversationAiSummaryDto {
  conversationId: string;
  messageCount: number;
  summary: string;
  keyPoints: string[];
  generatedAt: string;
}

export interface UserPresenceDto {
  userId: string;
  fullName: string;
  login: string;
  status: PresenceStatus;
  lastSeenAt: string | null;
}

export interface ConversationListItemDto {
  kind: ChatWorkspaceKind;
  id: string;
  title: string;
  subtitle: string | null;
  unreadCount: number;
  mentionCount: number;
  pinned: boolean;
  muted: boolean;
  archived: boolean;
  lastMessageId: string | null;
  lastMessagePreview: string | null;
  lastMessageAt: string | null;
}

export interface ConversationListPageDto {
  items: ConversationListItemDto[];
  nextCursor: string | null;
}

export interface NotificationDto {
  id: string;
  userId: string;
  type: string;
  entityType: string;
  entityId: string;
  title: string;
  isRead: boolean;
  createdAt: string;
}

export interface NotificationPageDto {
  items: NotificationDto[];
  unreadCount: number;
  nextCursor: string | null;
  hasMore: boolean;
}

export interface PushPublicKeyResponse {
  enabled: boolean;
  publicKey: string | null;
}
