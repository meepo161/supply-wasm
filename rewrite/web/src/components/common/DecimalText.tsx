import { Typography, type TypographyProps } from '@mui/material';

interface DecimalTextProps extends Omit<TypographyProps, 'children'> {
  value: string | number | null | undefined;
  unit?: string;
}

/**
 * Отображение точных чисел и количеств без потери знаков и с табличными цифрами (tabular-nums).
 */
export function DecimalText({ value, unit, sx, ...rest }: DecimalTextProps) {
  const display =
    value === null || value === undefined || value === ''
      ? '—'
      : unit
        ? `${value} ${unit}`
        : String(value);

  return (
    <Typography
      component="span"
      sx={{
        fontVariantNumeric: 'tabular-nums',
        whiteSpace: 'nowrap',
        ...sx,
      }}
      {...rest}
    >
      {display}
    </Typography>
  );
}
