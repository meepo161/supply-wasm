import { useMemo, useState } from 'react';
import {
  Box,
  Button,
  Card,
  CardActionArea,
  CardContent,
  Divider,
  Grid2 as Grid,
  List,
  ListItem,
  ListItemButton,
  ListItemText,
  Stack,
  Tab,
  Tabs,
  Typography,
} from '@mui/material';
import DoneAllOutlinedIcon from '@mui/icons-material/DoneAllOutlined';
import CheckOutlinedIcon from '@mui/icons-material/CheckOutlined';
import { PageHeader } from '../../components/common/PageHeader';
import { StateBanner } from '../../components/common/StateBanner';
import { StatusBadge } from '../../components/common/StatusBadge';
import { useWorkspace, type WorkdayTaskItem } from '../../components/shell/WorkspaceContext';

type HomeQueueTab = 'action' | 'in_progress' | 'overdue' | 'on_review' | 'notifications';

interface HomeScreenProps {
  onNavigate: (path: string) => void;
}

const STATUS_META: Record<
  WorkdayTaskItem['status'],
  { label: string; tone: 'info' | 'error' | 'warning' | 'neutral' }
> = {
  ACTION_QUEUE: { label: 'Требует действия', tone: 'info' },
  IN_PROGRESS: { label: 'В работе', tone: 'info' },
  OVERDUE: { label: 'Просрочено', tone: 'error' },
  ON_REVIEW: { label: 'На приёмке', tone: 'warning' },
};

/**
 * Экран рабочего дня (U007) по docs/rewrite/08_UI_UX_SPECIFICATION.md:
 * очереди действий, задачи в работе, просроченные, на приёмке и уведомления.
 * Отметка чтения отражается на главной и в счётчике оболочки без ручной перезагрузки.
 */
export function HomeScreen({ onNavigate }: HomeScreenProps) {
  const { workdayItems, notifications, unreadCount, markNotificationRead, markAllNotificationsRead } =
    useWorkspace();
  const [activeTab, setActiveTab] = useState<HomeQueueTab>('action');

  const counts = useMemo(
    () => ({
      action: workdayItems.filter((i) => i.status === 'ACTION_QUEUE').length,
      in_progress: workdayItems.filter((i) => i.status === 'IN_PROGRESS').length,
      overdue: workdayItems.filter((i) => i.status === 'OVERDUE').length,
      on_review: workdayItems.filter((i) => i.status === 'ON_REVIEW').length,
      notifications: unreadCount,
    }),
    [workdayItems, unreadCount],
  );

  const filteredTasks = useMemo(() => {
    switch (activeTab) {
      case 'action':
        return workdayItems.filter((i) => i.status === 'ACTION_QUEUE');
      case 'in_progress':
        return workdayItems.filter((i) => i.status === 'IN_PROGRESS');
      case 'overdue':
        return workdayItems.filter((i) => i.status === 'OVERDUE');
      case 'on_review':
        return workdayItems.filter((i) => i.status === 'ON_REVIEW');
      default:
        return [];
    }
  }, [activeTab, workdayItems]);

  const summaryCards: Array<{ key: HomeQueueTab; label: string; count: number; tone: string }> = [
    { key: 'action', label: 'Очередь действий', count: counts.action, tone: 'primary.main' },
    { key: 'in_progress', label: 'В работе', count: counts.in_progress, tone: 'info.main' },
    { key: 'overdue', label: 'Просроченные', count: counts.overdue, tone: 'error.main' },
    { key: 'on_review', label: 'На приёмке', count: counts.on_review, tone: 'warning.main' },
    { key: 'notifications', label: 'Непрочитанные события', count: counts.notifications, tone: 'secondary.main' },
  ];

  return (
    <Box>
      <PageHeader
        title="Рабочий день"
        subtitle="Очередь действий, текущие задачи и события"
      />

      <Grid container spacing={3} sx={{ mb: 4 }}>
        {summaryCards.map((card) => (
          <Grid key={card.key} size={{ xs: 6, sm: 4, md: 2.4 }}>
            <Card
              variant="outlined"
              sx={{
                borderColor: activeTab === card.key ? 'primary.main' : 'divider',
              }}
            >
              <CardActionArea onClick={() => setActiveTab(card.key)}>
                <CardContent sx={{ p: 3 }}>
                  <Typography
                    variant="h2"
                    className="tabular-nums"
                    sx={{ color: card.count > 0 ? card.tone : 'text.primary' }}
                  >
                    {card.count}
                  </Typography>
                  <Typography variant="caption" color="text.secondary">
                    {card.label}
                  </Typography>
                </CardContent>
              </CardActionArea>
            </Card>
          </Grid>
        ))}
      </Grid>

      <Card variant="outlined">
        <Box sx={{ borderBottom: '1px solid', borderColor: 'divider', px: 2 }}>
          <Tabs
            value={activeTab}
            onChange={(_, val: HomeQueueTab) => setActiveTab(val)}
            variant="scrollable"
            scrollButtons="auto"
          >
            <Tab value="action" label={`Очередь (${counts.action})`} />
            <Tab value="in_progress" label={`В работе (${counts.in_progress})`} />
            <Tab value="overdue" label={`Просроченные (${counts.overdue})`} />
            <Tab value="on_review" label={`На приёмке (${counts.on_review})`} />
            <Tab value="notifications" label={`Уведомления (${counts.notifications})`} />
          </Tabs>
        </Box>

        <CardContent sx={{ p: 3 }}>
          {activeTab === 'notifications' ? (
            notifications.length === 0 ? (
              <StateBanner
                kind="empty"
                title="Событий пока нет"
                description="Новые уведомления о задачах, согласованиях и складе появятся здесь."
              />
            ) : (
              <Stack spacing={2}>
                <Stack direction="row" justifyContent="space-between" alignItems="center">
                  <Typography variant="caption" color="text.secondary" className="tabular-nums">
                    Непрочитанных в загруженном списке: {unreadCount}
                  </Typography>
                  {unreadCount > 0 && (
                    <Button
                      size="small"
                      startIcon={<DoneAllOutlinedIcon fontSize="small" />}
                      onClick={markAllNotificationsRead}
                    >
                      Отметить все прочитанными
                    </Button>
                  )}
                </Stack>
                <Divider />
                <List disablePadding>
                  {notifications.map((note) => (
                    <ListItem
                      key={note.id}
                      disablePadding
                      secondaryAction={
                        !note.read ? (
                          <Button
                            size="small"
                            startIcon={<CheckOutlinedIcon fontSize="small" />}
                            onClick={(e) => {
                              e.stopPropagation();
                              markNotificationRead(note.id);
                            }}
                          >
                            Прочитано
                          </Button>
                        ) : undefined
                      }
                      sx={{
                        borderBottom: '1px solid',
                        borderColor: 'divider',
                        backgroundColor: note.read ? 'transparent' : 'action.hover',
                      }}
                    >
                      <ListItemButton
                        onClick={() => {
                          if (!note.read) {
                            markNotificationRead(note.id);
                          }
                          onNavigate(note.targetPath);
                        }}
                        sx={{ pr: note.read ? 2 : 28 }}
                      >
                        <ListItemText
                          primary={
                            <Stack direction="row" spacing={2} alignItems="center">
                              <Typography
                                variant="body2"
                                fontWeight={note.read ? 400 : 600}
                              >
                                {note.title}
                              </Typography>
                              {!note.read && <StatusBadge label="Новое" tone="info" />}
                            </Stack>
                          }
                          secondary={`${note.message} • ${note.createdAt}`}
                        />
                      </ListItemButton>
                    </ListItem>
                  ))}
                </List>
              </Stack>
            )
          ) : filteredTasks.length === 0 ? (
            <StateBanner
              kind="empty"
              title="Нет задач в этой очереди"
              description="Подключение серверного списка задач выполняется на этапе интеграции домена."
            />
          ) : (
            <List disablePadding>
              {filteredTasks.map((item) => {
                const meta = STATUS_META[item.status];
                return (
                  <ListItem
                    key={item.id}
                    disablePadding
                    sx={{ borderBottom: '1px solid', borderColor: 'divider' }}
                  >
                    <ListItemButton onClick={() => onNavigate(item.targetPath)}>
                      <ListItemText
                        primary={
                          <Stack direction="row" spacing={2} alignItems="center" flexWrap="wrap">
                            <Typography variant="caption" color="text.secondary" className="tabular-nums">
                              {item.code}
                            </Typography>
                            <Typography variant="body2" fontWeight={500}>
                              {item.title}
                            </Typography>
                            <StatusBadge label={meta.label} tone={meta.tone} />
                          </Stack>
                        }
                        secondary={`Срок: ${item.dueDate}`}
                      />
                    </ListItemButton>
                  </ListItem>
                );
              })}
            </List>
          )}
        </CardContent>
      </Card>
    </Box>
  );
}
