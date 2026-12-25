import { Chip } from '@mui/material';
import CheckCircleOutlineIcon from '@mui/icons-material/CheckCircleOutline';
import WarningAmberOutlinedIcon from '@mui/icons-material/WarningAmberOutlined';
import ErrorOutlineIcon from '@mui/icons-material/ErrorOutline';
import InfoOutlinedIcon from '@mui/icons-material/InfoOutlined';
import ScheduleOutlinedIcon from '@mui/icons-material/ScheduleOutlined';

export type StatusTone = 'success' | 'warning' | 'error' | 'info' | 'neutral';

interface StatusBadgeProps {
  label: string;
  tone?: StatusTone;
  size?: 'small' | 'medium';
}

/**
 * По правилам 08_UI_UX_SPECIFICATION.md цвет статуса всегда сопровождается названием и пиктограммой.
 */
export function StatusBadge({ label, tone = 'neutral', size = 'small' }: StatusBadgeProps) {
  const icon = (() => {
    switch (tone) {
      case 'success':
        return <CheckCircleOutlineIcon fontSize="small" />;
      case 'warning':
        return <WarningAmberOutlinedIcon fontSize="small" />;
      case 'error':
        return <ErrorOutlineIcon fontSize="small" />;
      case 'info':
        return <ScheduleOutlinedIcon fontSize="small" />;
      default:
        return <InfoOutlinedIcon fontSize="small" />;
    }
  })();

  const color = tone === 'neutral' ? 'default' : tone;

  return <Chip icon={icon} label={label} color={color} size={size} variant="outlined" />;
}
