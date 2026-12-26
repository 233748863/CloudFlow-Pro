import React, { createContext, useContext, useEffect, useMemo, useState } from 'react';

export type ThemeMode = 'light' | 'dark' | 'system';
export type ResolvedTheme = 'light' | 'dark';
export type AccentTheme = 'neutral' | 'cobalt' | 'emerald' | 'violet';

const STORAGE_KEY = 'unity2-theme';
const LEGACY_STORAGE_KEY = 'cf-theme';
const ACCENT_STORAGE_KEY = 'cf-aui-accent';

export const ACCENT_THEME_OPTIONS: Array<{ id: AccentTheme; label: string; swatch: string }> = [
  { id: 'neutral', label: '极简炭黑', swatch: '#171717' },
  { id: 'cobalt', label: '商务钴蓝', swatch: '#2456D6' },
  { id: 'emerald', label: '沉稳松绿', swatch: '#147D50' },
  { id: 'violet', label: '静谧靛紫', swatch: '#6D3CD6' },
];

interface ThemeContextValue {
  themeMode: ThemeMode;
  resolvedTheme: ResolvedTheme;
  accentTheme: AccentTheme;
  setThemeMode: (mode: ThemeMode) => void;
  setAccentTheme: (accent: AccentTheme) => void;
}

const ThemeContext = createContext<ThemeContextValue | undefined>(undefined);

function isThemeMode(value: string | null): value is ThemeMode {
  return value === 'light' || value === 'dark' || value === 'system';
}

function isAccentTheme(value: string | null): value is AccentTheme {
  return value === 'neutral' || value === 'cobalt' || value === 'emerald' || value === 'violet';
}

function getStoredThemeMode(): ThemeMode {
  if (typeof window === 'undefined') return 'system';
  const storedValue = window.localStorage.getItem(STORAGE_KEY) ?? window.localStorage.getItem(LEGACY_STORAGE_KEY);
  return isThemeMode(storedValue) ? storedValue : 'system';
}

function getStoredAccentTheme(): AccentTheme {
  if (typeof window === 'undefined') return 'neutral';
  const stored = window.localStorage.getItem(ACCENT_STORAGE_KEY);
  return isAccentTheme(stored) ? stored : 'neutral';
}

function getSystemTheme(): ResolvedTheme {
  if (typeof window === 'undefined') return 'light';
  return window.matchMedia('(prefers-color-scheme: dark)').matches ? 'dark' : 'light';
}

function resolveTheme(mode: ThemeMode): ResolvedTheme {
  return mode === 'system' ? getSystemTheme() : mode;
}

function applyResolvedTheme(resolvedTheme: ResolvedTheme) {
  if (typeof document === 'undefined') return;
  const root = document.documentElement;
  root.classList.toggle('dark', resolvedTheme === 'dark');
  root.dataset.theme = resolvedTheme;
  root.style.colorScheme = resolvedTheme;
}

function applyAccentTheme(accent: AccentTheme) {
  if (typeof document === 'undefined') return;
  const root = document.documentElement;
  if (accent === 'neutral') {
    delete root.dataset.accent;
  } else {
    root.dataset.accent = accent;
  }
}

export function initializeTheme() {
  applyResolvedTheme(resolveTheme(getStoredThemeMode()));
  applyAccentTheme(getStoredAccentTheme());
}

export const ThemeProvider: React.FC<{ children: React.ReactNode }> = ({ children }) => {
  const [themeMode, setThemeMode] = useState<ThemeMode>(() => getStoredThemeMode());
  const [systemTheme, setSystemTheme] = useState<ResolvedTheme>(() => getSystemTheme());
  const [accentTheme, setAccentTheme] = useState<AccentTheme>(() => getStoredAccentTheme());

  useEffect(() => {
    if (typeof window === 'undefined') return;
    const mediaQuery = window.matchMedia('(prefers-color-scheme: dark)');
    const handleChange = () => setSystemTheme(mediaQuery.matches ? 'dark' : 'light');
    handleChange();
    mediaQuery.addEventListener('change', handleChange);
    return () => mediaQuery.removeEventListener('change', handleChange);
  }, []);

  useEffect(() => {
    window.localStorage.setItem(STORAGE_KEY, themeMode);
    window.localStorage.removeItem(LEGACY_STORAGE_KEY);
    applyResolvedTheme(themeMode === 'system' ? systemTheme : themeMode);
  }, [systemTheme, themeMode]);

  useEffect(() => {
    window.localStorage.setItem(ACCENT_STORAGE_KEY, accentTheme);
    applyAccentTheme(accentTheme);
  }, [accentTheme]);

  const value = useMemo<ThemeContextValue>(
    () => ({
      themeMode,
      resolvedTheme: themeMode === 'system' ? systemTheme : themeMode,
      accentTheme,
      setThemeMode,
      setAccentTheme,
    }),
    [systemTheme, themeMode, accentTheme],
  );

  return <ThemeContext.Provider value={value}>{children}</ThemeContext.Provider>;
};

export function useTheme() {
  const context = useContext(ThemeContext);
  if (!context) {
    throw new Error('useTheme must be used within a ThemeProvider');
  }
  return context;
}
