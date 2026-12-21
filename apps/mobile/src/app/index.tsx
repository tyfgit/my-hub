import { useState } from 'react';
import { StatusBar } from 'expo-status-bar';
import type { AuthResponse, UserResponse } from '@my-hub/api-client';
import { AccountScreen } from '@/screens/AccountScreen';
import { LoginScreen } from '@/screens/LoginScreen';
import { api, session } from '@/lib/session';

export default function HomeScreen() {
  const [user, setUser] = useState<UserResponse | null>(null);
  const [authenticated, setAuthenticated] = useState(false);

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

  return (
    <>
      <StatusBar style="auto" />
      {authenticated ? (
        <AccountScreen user={user} onLogout={() => void handleLogout()} />
      ) : (
        <LoginScreen onAuthed={handleAuthed} />
      )}
    </>
  );
}