import type { ReactNode } from 'react';
import { Box, Breadcrumbs, Link, Stack, Typography } from '@mui/material';

export interface BreadcrumbItem {
  label: string;
  onClick?: () => void;
}

interface PageHeaderProps {
  title: string;
  subtitle?: string;
  breadcrumbs?: BreadcrumbItem[];
  actions?: ReactNode;
}

export function PageHeader({ title, subtitle, breadcrumbs, actions }: PageHeaderProps) {
  return (
    <Box
      sx={{
        display: 'flex',
        flexWrap: 'wrap',
        alignItems: 'center',
        justifyContent: 'space-between',
        gap: 3,
        mb: 4,
      }}
    >
      <Box sx={{ minWidth: 0 }}>
        {breadcrumbs && breadcrumbs.length > 0 && (
          <Breadcrumbs sx={{ mb: 1 }} aria-label="Путь">
            {breadcrumbs.map((crumb, idx) =>
              crumb.onClick ? (
                <Link
                  key={`${crumb.label}-${idx}`}
                  component="button"
                  type="button"
                  underline="hover"
                  color="text.secondary"
                  variant="caption"
                  onClick={crumb.onClick}
                >
                  {crumb.label}
                </Link>
              ) : (
                <Typography key={`${crumb.label}-${idx}`} variant="caption" color="text.primary">
                  {crumb.label}
                </Typography>
              ),
            )}
          </Breadcrumbs>
        )}
        <Typography variant="h2" component="h1">
          {title}
        </Typography>
        {subtitle && (
          <Typography variant="body2" color="text.secondary" sx={{ mt: 1 }}>
            {subtitle}
          </Typography>
        )}
      </Box>
      {actions && (
        <Stack direction="row" spacing={2} alignItems="center" flexWrap="wrap">
          {actions}
        </Stack>
      )}
    </Box>
  );
}
