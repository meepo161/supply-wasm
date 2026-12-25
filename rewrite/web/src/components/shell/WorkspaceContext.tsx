import {
  createContext,
  useCallback,
  useContext,
  useMemo,
  useState,
  type ReactNode,
} from 'react';

export interface NotificationItem {
  id: string;
  title: string;
  message: string;
  createdAt: string;
  read: boolean;
  targetPath: string;
  category: 'task' | 'wms' | 'approval' | 'system';
}

export interface WorkdayTaskItem {
  id: string;
  code: string;
  title: string;
  status: 'IN_PROGRESS' | 'OVERDUE' | 'ON_REVIEW' | 'ACTION_QUEUE';
  dueDate: string;
  targetPath: string;
}

interface WorkspaceContextValue {
  notifications: NotificationItem[];
  unreadCount: number;
  workdayItems: WorkdayTaskItem[];
  onlineCount: number;
  markNotificationRead: (id: string) => void;
  markAllNotificationsRead: () => void;
  resetWorkspaceData: () => void;
  lastNonNotificationPath: string;
  setLastNonNotificationPath: (path: string) => void;
}

const DEFAULT_NOTIFICATIONS: NotificationItem[] = [];
const DEFAULT_WORKDAY_ITEMS: WorkdayTaskItem[] = [];

const WorkspaceContext = createContext<WorkspaceContextValue | undefined>(undefined);

interface WorkspaceProviderProps {
  children: ReactNode;
  initialNotifications?: NotificationItem[];
  initialWorkdayItems?: WorkdayTaskItem[];
  initialOnlineCount?: number;
}

export function WorkspaceProvider({
  children,
  initialNotifications = DEFAULT_NOTIFICATIONS,
  initialWorkdayItems = DEFAULT_WORKDAY_ITEMS,
  initialOnlineCount = 0,
}: WorkspaceProviderProps) {
  const [notifications, setNotifications] = useState<NotificationItem[]>(initialNotifications);
  const [workdayItems] = useState<WorkdayTaskItem[]>(initialWorkdayItems);
  const [onlineCount] = useState<number>(initialOnlineCount);
  const [lastNonNotificationPath, setLastNonNotificationPath] = useState<string>('/home');

  const unreadCount = useMemo(
    () => notifications.reduce((acc, item) => acc + (item.read ? 0 : 1), 0),
    [notifications],
  );

  const markNotificationRead = useCallback((id: string) => {
    setNotifications((prev) =>
      prev.map((item) => (item.id === id ? { ...item, read: true } : item)),
    );
  }, []);

  const markAllNotificationsRead = useCallback(() => {
    setNotifications((prev) => prev.map((item) => ({ ...item, read: true })));
  }, []);

  const resetWorkspaceData = useCallback(() => {
    setNotifications([]);
    setLastNonNotificationPath('/home');
  }, []);

  const value = useMemo<WorkspaceContextValue>(
    () => ({
      notifications,
      unreadCount,
      workdayItems,
      onlineCount,
      markNotificationRead,
      markAllNotificationsRead,
      resetWorkspaceData,
      lastNonNotificationPath,
      setLastNonNotificationPath,
    }),
    [
      notifications,
      unreadCount,
      workdayItems,
      onlineCount,
      markNotificationRead,
      markAllNotificationsRead,
      resetWorkspaceData,
      lastNonNotificationPath,
    ],
  );

  return <WorkspaceContext.Provider value={value}>{children}</WorkspaceContext.Provider>;
}

export function useWorkspace(): WorkspaceContextValue {
  const ctx = useContext(WorkspaceContext);
  if (!ctx) {
    throw new Error('useWorkspace must be used inside WorkspaceProvider');
  }
  return ctx;
}
