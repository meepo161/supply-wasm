import {
  Box,
  Button,
  Card,
  CardContent,
  List,
  ListItem,
  ListItemButton,
  ListItemText,
  Stack,
  Typography,
} from '@mui/material';
import DoneAllOutlinedIcon from '@mui/icons-material/DoneAllOutlined';
import CheckOutlinedIcon from '@mui/icons-material/CheckOutlined';
import { PageHeader } from '../../components/common/PageHeader';
import { StateBanner } from '../../components/common/StateBanner';
import { StatusBadge } from '../../components/common/StatusBadge';
import { useWorkspace } from '../../components/shell/WorkspaceContext';

interface NotificationsScreenProps {
  onNavigate: (path: string) => void;
}

export function NotificationsScreen({ onNavigate }: NotificationsScreenProps) {
  const { notifications, unreadCount, markNotificationRead, markAllNotificationsRead } =
    useWorkspace();

  return (
    <Box>
      <PageHeader
        title="Центр событий"
        subtitle={`Непрочитанных в загруженном списке: ${unreadCount}`}
        actions={
          unreadCount > 0 ? (
            <Button
              variant="outlined"
              startIcon={<DoneAllOutlinedIcon fontSize="small" />}
              onClick={markAllNotificationsRead}
            >
              Отметить все прочитанными
            </Button>
          ) : undefined
        }
      />

      <Card variant="outlined">
        <CardContent sx={{ p: 3 }}>
          {notifications.length === 0 ? (
            <StateBanner
              kind="empty"
              title="Нет новых событий"
              description="Серверный поток событий (WS / уведомления) подключается в рамках U029."
            />
          ) : (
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
                          <Typography variant="body2" fontWeight={note.read ? 400 : 600}>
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
          )}
        </CardContent>
      </Card>
    </Box>
  );
}
