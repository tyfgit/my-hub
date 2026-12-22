import { useEffect, useState } from 'react';
import { ActivityIndicator, StyleSheet, View } from 'react-native';
import type { AuthResponse, UserResponse } from '@my-hub/api-client';
import { AccountScreen } from '@/screens/AccountScreen';
import { LoginScreen } from '@/screens/LoginScreen';
import { api, restoreSession, session } from '@/lib/session';
import { colorsOf, useAppColorScheme } from '@/lib/theme';

export default function HomeScreen() {
  const scheme = useAppColorScheme();
  const c = colorsOf(scheme);
  const [user, setUser] = useState<UserResponse | null>(null);
  const [authenticated, setAuthenticated] = useState(false);
  const [restoring, setRestoring] = useState(true);

  useEffect(() => {
    let active = true;
    void (async () => {
      const restored = await restoreSession();
      if (!active) return;
      if (restored?.user) {
        setUser(restored.user);
        setAuthenticated(true);
      }
      setRestoring(false);
    })();
    return () => {
      active = false;
    };
  }, []);

  const handleAuthed = (result: AuthResponse) => {
    session.setTokens({
      accessToken: result.tokens?.accessToken,
      refreshToken: result.tokens?.refreshToken,
    });
    setUser(result.user ?? null);
    setAuthenticated(true);
  };

  const handleLogout = async () => {
    try {
      await api.auth.logout();
    } catch {
      // 忽略退出请求失败：本地会话仍需清理
    }
    session.clear();
    setUser(null);
    setAuthenticated(false);
  };

  if (restoring) {
    return (
      <View style={[styles.restoring, { backgroundColor: c.bg.default }]}>
        <ActivityIndicator color={c.accent.default} />
      </View>
    );
  }

  return authenticated ? (
    <AccountScreen user={user} onLogout={() => void handleLogout()} />
  ) : (
    <LoginScreen onAuthed={handleAuthed} />
  );
}

const styles = StyleSheet.create({
  restoring: {
    flex: 1,
    alignItems: 'center',
    justifyContent: 'center',
  },
});