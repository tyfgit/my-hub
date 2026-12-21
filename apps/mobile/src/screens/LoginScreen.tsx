import { useEffect, useState } from 'react';
import {
  ActivityIndicator,
  Pressable,
  ScrollView,
  StyleSheet,
  Text,
  TextInput,
  View,
} from 'react-native';
import * as Linking from 'expo-linking';
import * as WebBrowser from 'expo-web-browser';
import type { AuthResponse, ProvidersResponse } from '@my-hub/api-client';
import { describeAuthError } from '@/lib/errors';
import { api } from '@/lib/session';
import { colorsOf, mobileRadius, typography, useAppColorScheme } from '@/lib/theme';

type LoginMode = 'password' | 'email-code' | 'sms-code';

const MODE_LABEL: Record<LoginMode, string> = {
  password: '账号密码',
  'email-code': '邮箱验证码',
  'sms-code': '手机验证码',
};

interface LoginScreenProps {
  onAuthed: (result: AuthResponse) => void;
}

export function LoginScreen({ onAuthed }: LoginScreenProps) {
  const scheme = useAppColorScheme();
  const c = colorsOf(scheme);
  const [providers, setProviders] = useState<ProvidersResponse | null>(null);
  const [providersError, setProvidersError] = useState<string | null>(null);
  const [mode, setMode] = useState<LoginMode>('password');
  const [username, setUsername] = useState('');
  const [password, setPassword] = useState('');
  const [target, setTarget] = useState('');
  const [code, setCode] = useState('');
  const [formError, setFormError] = useState<string | null>(null);
  const [sendHint, setSendHint] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);
  const [countdown, setCountdown] = useState(0);

  useEffect(() => {
    let active = true;
    void (async () => {
      try {
        const result = await api.auth.getProviders();
        if (active) setProviders(result);
      } catch (error) {
        if (active) setProvidersError(describeAuthError(error));
      }
    })();
    return () => {
      active = false;
    };
  }, []);

  useEffect(() => {
    if (countdown <= 0) return;
    const timer = setTimeout(() => setCountdown((v) => v - 1), 1000);
    return () => clearTimeout(timer);
  }, [countdown]);

  const isEnabled = (codeName: string) =>
    providers?.providers?.some((p) => p.code === codeName && p.enabled === true) ?? false;
  const passwordEnabled = isEnabled('password');
  const emailEnabled = isEnabled('email-code');
  const smsEnabled = isEnabled('sms-code');
  const wechatEnabled = isEnabled('wechat');
  const qqEnabled = isEnabled('qq');

  const modes: LoginMode[] = [
    ...(passwordEnabled ? (['password'] as LoginMode[]) : []),
    ...(emailEnabled ? (['email-code'] as LoginMode[]) : []),
    ...(smsEnabled ? (['sms-code'] as LoginMode[]) : []),
  ];
  const activeMode: LoginMode = modes.includes(mode) ? mode : (modes[0] ?? 'password');
  const canOAuth = wechatEnabled || qqEnabled;

  const submitPassword = async () => {
    setFormError(null);
    if (!username.trim() || !password) {
      setFormError('请输入用户名和密码');
      return;
    }
    setBusy(true);
    try {
      const result = await api.auth.loginPassword({
        username: username.trim().toLowerCase(),
        password,
        clientType: 'MOBILE',
      });
      if (result) onAuthed(result);
    } catch (error) {
      setFormError(describeAuthError(error));
    } finally {
      setBusy(false);
    }
  };

  const sendCode = async () => {
    setFormError(null);
    setSendHint(null);
    if (!target.trim()) {
      setFormError(activeMode === 'sms-code' ? '请输入手机号' : '请输入邮箱');
      return;
    }
    setBusy(true);
    try {
      await api.auth.sendCode({
        channel: activeMode === 'sms-code' ? 'sms' : 'email',
        target: target.trim(),
        scene: 'login',
      });
      setSendHint('验证码已发送，5 分钟内有效');
      setCountdown(60);
    } catch (error) {
      setFormError(describeAuthError(error));
    } finally {
      setBusy(false);
    }
  };

  const submitCode = async () => {
    setFormError(null);
    if (!target.trim() || !code.trim()) {
      setFormError(!target.trim() ? (activeMode === 'sms-code' ? '请输入手机号' : '请输入邮箱') : '请输入验证码');
      return;
    }
    setBusy(true);
    try {
      const result = await api.auth.loginCode({
        channel: activeMode === 'sms-code' ? 'sms' : 'email',
        target: target.trim(),
        code: code.trim(),
        clientType: 'MOBILE',
      });
      if (result) onAuthed(result);
    } catch (error) {
      setFormError(describeAuthError(error));
    } finally {
      setBusy(false);
    }
  };

  const handleOAuth = async (provider: string) => {
    setFormError(null);
    setBusy(true);
    try {
      const redirectUri = Linking.createURL('oauth/callback');
      const authorize = await api.auth.oauthAuthorizeUrl(provider, { clientType: 'MOBILE', redirectUri });
      if (!authorize?.url || !authorize.state) throw new Error('无法获取授权地址');
      const result = await WebBrowser.openAuthSessionAsync(authorize.url, redirectUri);
      if (result.type !== 'success') {
        setBusy(false);
        return;
      }
      const parsed = Linking.parse(result.url);
      const returnedCode = parsed.queryParams?.code;
      const returnedState = parsed.queryParams?.state;
      if (typeof returnedCode !== 'string' || typeof returnedState !== 'string') {
        throw new Error('授权回调缺少参数');
      }
      if (returnedState !== authorize.state) {
        throw new Error('授权请求已失效，请重新发起登录');
      }
      const auth = await api.auth.loginOAuth(provider, {
        code: returnedCode,
        state: returnedState,
        clientType: 'MOBILE',
      });
      if (auth) onAuthed(auth);
    } catch (error) {
      setFormError(typeof error === 'object' && error && 'code' in error ? describeAuthError(error) : (error as Error).message || '登录失败');
    } finally {
      setBusy(false);
    }
  };

  const labelStyle = [styles.label, { color: c.text.secondary }];
  const inputStyle = [styles.input, { color: c.text.primary, backgroundColor: c.surface.default, borderColor: c.border.strong }];

  return (
    <ScrollView
      style={{ flex: 1, backgroundColor: c.bg.default }}
      contentContainerStyle={styles.container}
      keyboardShouldPersistTaps="handled">
      <Text style={[styles.brand, { color: c.text.primary }]}>my-hub</Text>
      <Text style={[styles.title, { color: c.text.primary }]}>登录账号中心</Text>
      <Text style={[styles.subtitle, { color: c.text.secondary }]}>支持账号密码与已启用的验证方式登录</Text>

      {!providers && !providersError ? (
        <View style={styles.loading}>
          <ActivityIndicator color={c.accent.default} />
          <Text style={{ color: c.text.muted }}>正在加载登录方式…</Text>
        </View>
      ) : providersError ? (
        <Text style={[styles.error, { color: c.status.danger }]}>{providersError}</Text>
      ) : modes.length === 0 ? (
        <Text style={[styles.error, { color: c.status.danger }]}>当前未启用任何登录方式，请联系管理员。</Text>
      ) : (
        <>
          {formError ? <Text style={[styles.error, { color: c.status.danger }]}>{formError}</Text> : null}

          {modes.length > 1 ? (
            <View style={[styles.modes, { borderColor: c.border.default }]}>
              {modes.map((item) => {
                const active = activeMode === item;
                return (
                  <Pressable
                    key={item}
                    accessibilityRole="tab"
                    accessibilityState={{ selected: active }}
                    style={[styles.modeButton, active && { borderBottomColor: c.accent.default }]}
                    onPress={() => {
                      setMode(item);
                      setFormError(null);
                      setSendHint(null);
                    }}>
                    <Text style={{ color: active ? c.text.primary : c.text.muted, fontWeight: active ? '600' : '400', fontSize: 14 }}>
                      {MODE_LABEL[item]}
                    </Text>
                  </Pressable>
                );
              })}
            </View>
          ) : null}

          {activeMode === 'password' ? (
            <View style={styles.form}>
              <Text style={labelStyle}>用户名</Text>
              <TextInput
                style={inputStyle}
                placeholder="请输入用户名"
                placeholderTextColor={c.text.muted}
                autoCapitalize="none"
                autoCorrect={false}
                autoComplete="username"
                value={username}
                onChangeText={setUsername}
              />
              <Text style={labelStyle}>密码</Text>
              <TextInput
                style={inputStyle}
                placeholder="请输入密码"
                placeholderTextColor={c.text.muted}
                secureTextEntry
                autoComplete="current-password"
                value={password}
                onChangeText={setPassword}
              />
              <Pressable
                accessibilityRole="button"
                disabled={busy}
                style={[styles.primaryButton, { backgroundColor: c.accent.default, opacity: busy ? 0.6 : 1 }]}
                onPress={() => void submitPassword()}>
                <Text style={styles.primaryButtonText}>{busy ? '登录中…' : '登录'}</Text>
              </Pressable>
            </View>
          ) : (
            <View style={styles.form}>
              <Text style={labelStyle}>{activeMode === 'sms-code' ? '手机号' : '邮箱'}</Text>
              <TextInput
                style={inputStyle}
                placeholder={activeMode === 'sms-code' ? '11 位手机号' : 'name@example.com'}
                placeholderTextColor={c.text.muted}
                autoCapitalize="none"
                autoCorrect={false}
                keyboardType={activeMode === 'sms-code' ? 'phone-pad' : 'email-address'}
                autoComplete={activeMode === 'sms-code' ? 'tel' : 'email'}
                value={target}
                onChangeText={setTarget}
              />
              <Text style={labelStyle}>验证码</Text>
              <View style={styles.codeRow}>
                <TextInput
                  style={[...inputStyle, styles.codeInput]}
                  placeholder="6 位验证码"
                  placeholderTextColor={c.text.muted}
                  keyboardType="number-pad"
                  maxLength={6}
                  value={code}
                  onChangeText={(v) => setCode(v.replace(/\D/g, ''))}
                />
                <Pressable
                  accessibilityRole="button"
                  disabled={busy || countdown > 0 || target.trim().length === 0}
                  style={[
                    styles.secondaryButton,
                    {
                      borderColor: c.border.strong,
                      opacity: busy || countdown > 0 || target.trim().length === 0 ? 0.5 : 1,
                    },
                  ]}
                  onPress={() => void sendCode()}>
                  <Text style={{ color: c.text.primary, fontWeight: '600', fontSize: 14 }}>
                    {countdown > 0 ? `${countdown}s` : '发送验证码'}
                  </Text>
                </Pressable>
              </View>
              {sendHint ? <Text style={{ color: c.text.muted, fontSize: 12 }}>{sendHint}</Text> : null}
              <Pressable
                accessibilityRole="button"
                disabled={busy}
                style={[styles.primaryButton, { backgroundColor: c.accent.default, opacity: busy ? 0.6 : 1 }]}
                onPress={() => void submitCode()}>
                <Text style={styles.primaryButtonText}>{busy ? '登录中…' : '登录'}</Text>
              </Pressable>
            </View>
          )}

          {canOAuth ? (
            <View style={styles.form}>
              <View style={styles.divider}>
                <View style={[styles.dividerLine, { backgroundColor: c.border.default }]} />
                <Text style={{ color: c.text.muted, fontSize: 12 }}>第三方登录</Text>
                <View style={[styles.dividerLine, { backgroundColor: c.border.default }]} />
              </View>
              {wechatEnabled ? (
                <Pressable
                  accessibilityRole="button"
                  style={[styles.secondaryButton, { borderColor: c.border.strong }]}
                  onPress={() => void handleOAuth('wechat')}>
                  <Text style={{ color: c.text.primary, fontWeight: '600' }}>使用微信登录</Text>
                </Pressable>
              ) : null}
              {qqEnabled ? (
                <Pressable
                  accessibilityRole="button"
                  style={[styles.secondaryButton, { borderColor: c.border.strong }]}
                  onPress={() => void handleOAuth('qq')}>
                  <Text style={{ color: c.text.primary, fontWeight: '600' }}>使用 QQ 登录</Text>
                </Pressable>
              ) : null}
            </View>
          ) : null}
        </>
      )}
    </ScrollView>
  );
}

const styles = StyleSheet.create({
  container: {
    paddingHorizontal: 24,
    paddingTop: 48,
    paddingBottom: 48,
    maxWidth: 480,
    width: '100%',
    alignSelf: 'center',
  },
  brand: {
    fontSize: 16,
    fontWeight: '700',
    marginBottom: 28,
    letterSpacing: -0.2,
  },
  title: {
    fontSize: Number.parseFloat(typography.scale['2xl']),
    lineHeight: 34,
    fontWeight: '700',
    marginBottom: 6,
  },
  subtitle: {
    fontSize: 14,
    lineHeight: 22,
    marginBottom: 24,
  },
  loading: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: 8,
    paddingVertical: 24,
  },
  error: {
    fontSize: 13,
    lineHeight: 20,
    marginBottom: 16,
  },
  modes: {
    flexDirection: 'row',
    borderBottomWidth: 1,
    marginBottom: 16,
  },
  modeButton: {
    minHeight: 48,
    justifyContent: 'center',
    paddingHorizontal: 14,
    borderBottomWidth: 2,
    borderBottomColor: 'transparent',
  },
  form: {
    gap: 10,
    marginBottom: 18,
  },
  label: {
    fontSize: 13,
    fontWeight: '500',
  },
  input: {
    minHeight: 48,
    borderWidth: 1,
    borderRadius: Number.parseFloat(mobileRadius.md),
    paddingHorizontal: 14,
    fontSize: 16,
  },
  codeRow: {
    flexDirection: 'row',
    gap: 8,
  },
  codeInput: {
    flex: 1,
  },
  primaryButton: {
    minHeight: 48,
    borderRadius: Number.parseFloat(mobileRadius.md),
    alignItems: 'center',
    justifyContent: 'center',
    marginTop: 6,
  },
  primaryButtonText: {
    color: '#ffffff',
    fontSize: 16,
    fontWeight: '600',
  },
  secondaryButton: {
    minHeight: 48,
    borderWidth: 1,
    borderRadius: Number.parseFloat(mobileRadius.md),
    alignItems: 'center',
    justifyContent: 'center',
    paddingHorizontal: 16,
  },
  divider: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: 10,
    marginVertical: 8,
  },
  dividerLine: {
    flex: 1,
    height: 1,
  },
});