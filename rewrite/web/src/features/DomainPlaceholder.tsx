import { Box, Card, CardContent, Typography } from '@mui/material';
import { PageHeader } from '../components/common/PageHeader';
import { StatusBadge } from '../components/common/StatusBadge';

interface DomainPlaceholderProps {
  title: string;
  subtitle: string;
  scopeNote: string;
  entityId?: string;
  subResource?: string;
}

/**
 * Каркас доменного экрана для последующей интеграции в src/features/<domain>/.
 */
export function DomainPlaceholder({
  title,
  subtitle,
  scopeNote,
  entityId,
  subResource,
}: DomainPlaceholderProps) {
  return (
    <Box>
      <PageHeader
        title={title}
        subtitle={subtitle}
        actions={<StatusBadge label="Каркас экрана" tone="info" />}
      />
      <Card variant="outlined">
        <CardContent sx={{ p: 4 }}>
          <Typography variant="body1" sx={{ mb: 2 }}>
            {scopeNote}
          </Typography>
          {entityId && (
            <Typography variant="body2" color="text.secondary" className="tabular-nums">
              Открыта карточка{subResource ? ` (${subResource})` : ''}: ID {entityId}
            </Typography>
          )}
        </CardContent>
      </Card>
    </Box>
  );
}
