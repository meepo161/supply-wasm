import { alpha, createTheme, type Theme } from '@mui/material/styles';
import { erpColors, erpFontFamily, erpRadii } from './tokens';

export type ColorMode = 'light' | 'dark';
export type UiScale = 90 | 100 | 115 | 130;

export function createErpTheme(mode: ColorMode, scale: UiScale = 100): Theme {
  const isDark = mode === 'dark';
  const factor = scale / 100;
  const px = (basePx: number) => `${Math.round(basePx * factor * 100) / 100}px`;

  const primaryMain = isDark ? erpColors.factoryBlueDark : erpColors.factoryBlue;
  const dangerMain = isDark ? erpColors.dangerRedDark : erpColors.dangerRed;
  const bgDefault = isDark ? erpColors.nightBase : erpColors.canvasMist;
  const bgPaper = isDark ? erpColors.nightSurface : erpColors.surfaceWhite;
  const textPrimary = isDark ? erpColors.nightText : erpColors.ink;
  const textSecondary = isDark ? '#9BA7B8' : erpColors.slate;
  const dividerColor = isDark ? erpColors.nightBorder : erpColors.borderCool;
  const outlineColor = isDark ? erpColors.nightOutline : erpColors.borderOutline;

  return createTheme({
    palette: {
      mode,
      primary: {
        main: primaryMain,
        dark: isDark ? '#6D9AE6' : erpColors.factoryBlueDeep,
        light: erpColors.factoryBlueHover,
        contrastText: isDark ? erpColors.nightBase : erpColors.surfaceWhite,
      },
      secondary: {
        main: isDark ? erpColors.tealProcessDark : erpColors.tealProcess,
      },
      error: {
        main: dangerMain,
      },
      warning: {
        main: erpColors.warningAmber,
      },
      success: {
        main: erpColors.successMint,
      },
      background: {
        default: bgDefault,
        paper: bgPaper,
      },
      text: {
        primary: textPrimary,
        secondary: textSecondary,
      },
      divider: dividerColor,
    },
    shape: {
      borderRadius: erpRadii.sm,
    },
    spacing: 4,
    breakpoints: {
      values: {
        xs: 0,
        sm: 640,
        md: 900,
        lg: 1200,
        xl: 1440,
      },
    },
    typography: {
      fontFamily: erpFontFamily,
      fontSize: Math.round(14 * factor),
      h1: {
        fontSize: px(34),
        fontWeight: 700,
        lineHeight: 1.18,
        letterSpacing: '-0.018em',
      },
      h2: {
        fontSize: px(24),
        fontWeight: 700,
        lineHeight: 1.25,
        letterSpacing: '-0.016em',
      },
      h3: {
        fontSize: px(20),
        fontWeight: 600,
        lineHeight: 1.3,
      },
      subtitle1: {
        fontSize: px(15),
        fontWeight: 600,
        lineHeight: 1.4,
      },
      subtitle2: {
        fontSize: px(13),
        fontWeight: 600,
        lineHeight: 1.38,
      },
      body1: {
        fontSize: px(14),
        lineHeight: 1.48,
      },
      body2: {
        fontSize: px(13),
        lineHeight: 1.45,
      },
      button: {
        fontSize: px(13),
        fontWeight: 500,
        textTransform: 'none',
        letterSpacing: '0.008em',
      },
      caption: {
        fontSize: px(11.5),
        lineHeight: 1.38,
      },
    },
    components: {
      MuiCssBaseline: {
        styleOverrides: {
          body: {
            backgroundColor: bgDefault,
            color: textPrimary,
            margin: 0,
          },
          '.tabular-nums': {
            fontVariantNumeric: 'tabular-nums',
          },
          '*:focus-visible': {
            outline: `2px solid ${primaryMain}`,
            outlineOffset: '1px',
          },
        },
      },
      MuiButton: {
        defaultProps: {
          disableElevation: true,
        },
        styleOverrides: {
          root: {
            borderRadius: erpRadii.sm,
            padding: '8px 16px',
            minHeight: 36,
          },
          containedPrimary: {
            backgroundColor: primaryMain,
            '&:hover': {
              backgroundColor: isDark ? '#A6C5F6' : erpColors.factoryBlueDeep,
            },
          },
          outlinedPrimary: {
            backgroundColor: alpha(primaryMain, 0.08),
            borderColor: alpha(primaryMain, 0.42),
            '&:hover': {
              backgroundColor: alpha(primaryMain, 0.14),
              borderColor: primaryMain,
            },
          },
        },
      },
      MuiPaper: {
        defaultProps: {
          elevation: 0,
        },
        styleOverrides: {
          root: {
            backgroundImage: 'none',
            borderColor: dividerColor,
          },
          outlined: {
            borderRadius: erpRadii.lg,
            border: `1px solid ${dividerColor}`,
          },
        },
      },
      MuiCard: {
        defaultProps: {
          variant: 'outlined',
        },
        styleOverrides: {
          root: {
            borderRadius: erpRadii.lg,
            border: `1px solid ${dividerColor}`,
            backgroundColor: bgPaper,
          },
        },
      },
      MuiDialog: {
        styleOverrides: {
          paper: {
            borderRadius: erpRadii.xl,
            border: `1px solid ${dividerColor}`,
            boxShadow: isDark
              ? '0 16px 40px rgba(0, 0, 0, 0.55)'
              : '0 16px 36px rgba(17, 24, 33, 0.18)',
          },
        },
      },
      MuiOutlinedInput: {
        styleOverrides: {
          root: {
            borderRadius: erpRadii.sm,
            backgroundColor: isDark ? erpColors.nightSurfaceLow : erpColors.fieldFill,
            '& .MuiOutlinedInput-notchedOutline': {
              borderColor: outlineColor,
            },
            '&:hover .MuiOutlinedInput-notchedOutline': {
              borderColor: primaryMain,
            },
            '&.Mui-focused': {
              backgroundColor: isDark ? erpColors.nightSurface : erpColors.surfaceWhite,
            },
            '&.Mui-focused .MuiOutlinedInput-notchedOutline': {
              borderColor: primaryMain,
              borderWidth: 1.5,
            },
          },
        },
      },
      MuiChip: {
        styleOverrides: {
          root: {
            borderRadius: erpRadii.xs,
            fontWeight: 500,
          },
        },
      },
    },
  });
}
