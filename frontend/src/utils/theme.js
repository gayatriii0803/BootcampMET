const THEME_KEY = 'queueflow_theme';

export const getInitialTheme = () => {
  try {
    const saved = localStorage.getItem(THEME_KEY);
    return saved === 'dark' ? 'dark' : 'light';
  } catch {
    return 'light';
  }
};

export const applyTheme = (theme) => {
  const mode = theme === 'dark' ? 'dark' : 'light';
  try {
    localStorage.setItem(THEME_KEY, mode);
    if (typeof document !== 'undefined' && document.documentElement) {
      document.documentElement.dataset.theme = mode;
    }
  } catch {
    // Ignore storage/DOM unavailability in SSR tests
  }
  return mode;
};
