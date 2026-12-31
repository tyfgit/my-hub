import { useCallback, useEffect, useState } from 'react';
import {
  ActivityIndicator,
  Pressable,
  RefreshControl,
  ScrollView,
  StyleSheet,
  Text,
  TextInput,
  View,
} from 'react-native';
import * as Linking from 'expo-linking';
import * as WebBrowser from 'expo-web-browser';
import type { IdentityResponse, ProvidersResponse, UserResponse } from '@my-hub/api-client';
import { describeAuthError } from '@/lib/errors';
import { api } from '@/lib/session';
import { colorsOf, mobileRadius, typography, useAppColorScheme } from '@/lib/theme';

const PROVIDER_LABEL: Record<string, string> = {
  password: '账号密码',
  email: '邮箱',
  phone: '手机号',
  wechat: '微信',
  qq: 'QQ',
};

interface AccountScreenProps {
  user: UserResponse | null;
  onLogout: () => void;
}

export function AccountScreen({ user, onLogout }: AccountScreenProps) {
  const scheme = useAppColorScheme();
  const c = colorsOf(scheme);
  const [identities, setIdentities] = useState<IdentityResponse[]>([]);
  const [providers, setProviders] = useState<ProvidersResponse | null>(null);
  const [loading, setLoading] = useState(true);
  const [refreshing, setRefreshing] = useState(false);
  const [loadError, setLoadError] = useState<string | null>(null);

  const [bindChannel, setBindChannel] = useState<'email' | 'sms'>('email');
  const [bindTarget, setBindTarget] = useState('');
  const [bindCode, setBindCode] = useState('');
  const [bindError, setBindError] = useState<string | null>(null);
  const [bindHint, setBindHint] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);
  const [bindCountdown, setBindCountdown] = useState(0);

  const [unbinding, setUnbinding] = useState<IdentityResponse | null>(null);
  const [unbindTarget, setUnbindTarget] = useState('');
  const [unbindCode, setUnbindCode] = useState('');
  const [unbindError, setUnbindError] = useState<string | null>(null);
  const [unbindCountdown, setUnbindCountdown] = useState(0);

  const load = useCallback(async () => {
    setLoadError(null);
    try {
      const [identityList, providerList] = await Promise.all([
        api.me.listIdentities(),
        api.auth.getProviders(),
      ]);
      setIdentities(identityList ?? []);
      setProviders(providerList ?? null);
    } catch (error) {
      setLoadError(describeAuthError(error));
    } finally {
      setLoading(false);
      setRefreshing(false);
    }
  }, []);

  useEffect(() => {
    void load();
  }, [load]);

  useEffect(() => {
    if (bindCountdown <= 0) return;
    const timer = setTimeout(() => setBindCountdown((v) => v - 1), 1000);
    return () => clearTimeout(timer);
  }, [bindCountdown]);

  useEffect(() => {
    if (unbindCountdown <= 0) return;
    const timer = setTimeout(() => setUnbindCountdown((v) => v - 1), 1000);
    return () => clearTimeout(timer);
  }, [unbindCountdown]);

  const isEnabled = (codeName: string) =>
    providers?.providers?.some((p) => p.code === codeName && p.enabled === true) ?? false;
  const emailEnabled = isEnabled('email-code');
  const smsEnabled = isEnabled('sms-code');
  const wechatEnabled = isEnabled('wechat');
  const qqEnabled = isEnabled('qq');
  const bindChannels: ('email' | 'sms')[] = [
    ...(emailEnabled ? (['email'] as const) : []),
    ...(smsEnabled ? (['sms'] as const) : []),
  ];
  const activeBindChannel = bindChannels.includes(bindChannel) ? bindChannel : (bindChannels[0] ?? 'email');

  const sendBindCode = async () => {
    setBindError(null);
    setBindHint(null);
    if (!bindTarget.trim()) {
      setBindError(activeBindChannel === 'sms' ? '请输入手机号' : '请输入邮箱');
      return;
    }
    setBusy(true);
    try {
      await api.auth.sendCode({ channel: activeBindChannel, target: bindTarget.trim(), scene: 'bind' });
      setBindHint('验证码已发送，5 分钟内有效');
      setBindCountdown(60);
    } catch (error) {
      setBindError(describeAuthError(error));
    } finally {
      setBusy(false);
    }
  };

  const submitBind = async () => {
    setBindError(null);
    setBindHint(null);
    if (!bindTarget.trim() || !bindCode.trim()) {
      setBindError(!bindTarget.trim() ? (activeBindChannel === 'sms' ? '请输入手机号' : '请输入邮箱') : '请输入验证码');
      return;
    }
    setBusy(true);
    try {
      await api.me.bindIdentity({
        channel: activeBindChannel,
        target: bindTarget.trim(),
        code: bindCode.trim(),
      });
      setBindHint('绑定成功');
      setBindTarget('');
      setBindCode('');
      await load();
    } catch (error) {
      setBindError(describeAuthError(error));
    } finally {
      setBusy(false);
    }
  };

  const sendUnbindCode = async () => {
    if (!unbinding) return;
    setUnbindError(null);
    if (!unbindTarget.trim()) {
      setUnbindError(unbinding.provider === 'phone' ? '请输入原手机号' : '请输入原邮箱');
      return;
    }
    setBusy(true);
    try {
      await api.auth.sendCode({
        channel: unbinding.provider === 'phone' ? 'sms' : 'email',
        target: unbindTarget.trim(),
        scene: 'unbind',
      });
      setUnbindCountdown(60);
    } catch (error) {
      setUnbindError(describeAuthError(error));
    } finally {
      setBusy(false);
    }
  };

  const submitUnbind = async () => {
    if (!unbinding) return;
    setUnbindError(null);
    const needsCode = unbinding.provider === 'email' || unbinding.provider === 'phone';
    if (needsCode && !unbindCode.trim()) {
      setUnbindError('请输入验证码');
      return;
    }
    setBusy(true);
    try {
      await api.me.unbindIdentity(
        unbinding.id ?? '',
        needsCode
          ? { channel: unbinding.provider === 'phone' ? 'sms' : 'email', code: unbindCode.trim() }
          : undefined,
      );
      setUnbinding(null);
      setBindHint(null);
      await load();
    } catch (error) {
      setUnbindError(describeAuthError(error));
    } finally {
      setBusy(false);
    }
  };

  const bindOAuth = async (provider: string) => {
    setBindError(null);
    setBindHint(null);
    setBusy(true);
    try {
      const redirectUri = Linking.createURL('oauth/callback');
      const authorize = await api.me.oauthBindAuthorizeUrl(provider, { redirectUri });
      if (!authorize?.url || !authorize.state) throw new Error('无法获取授权地址');
      const result = await WebBrowser.openAuthSessionAsync(authorize.url, redirectUri);
      if (result.type !== 'success') return;
      const parsed = Linking.parse(result.url);
      const returnedCode = parsed.queryParams?.code;
      const returnedState = parsed.queryParams?.state;
      if (typeof returnedCode !== 'string' || typeof returnedState !== 'string') {
        throw new Error('授权回调缺少参数');
      }
      if (returnedState !== authorize.state) {
        throw new Error('授权请求已失效，请重新发起');
      }
      await api.me.bindOAuth(provider, { code: returnedCode, state: returnedState });
      setBindHint('绑定成功');
      await load();
    } catch (error) {
      setBindError(error instanceof Error && !('code' in error) ? error.message : describeAuthError(error));
    } finally {
      setBusy(false);
    }
  };

  const inputStyle = [styles.input, { color: c.text.primary, backgroundColor: c.surface.default, borderColor: c.border.strong }];

  return (
    <ScrollView
      style={{ flex: 1, backgroundColor: c.bg.default }}
      contentContainerStyle={styles.container}
      refreshControl={<RefreshControl refreshing={refreshing} onRefresh={() => { setRefreshing(true); void load(); }} />}
      keyboardShouldPersistTaps="handled">
      <View style={styles.headerRow}>
        <View style={{ flex: 1 }}>
          <Text style={[styles.brand, { color: c.text.primary }]}>my-hub</Text>
          <Text style={[styles.title, { color: c.text.primary }]}>{user?.nickname || user?.username || '账号设置'}</Text>
          {user?.username ? <Text style={{ color: c.text.muted, fontSize: 13 }}>@{user.username}</Text> : null}
        </View>
        <Pressable
          accessibilityRole="button"
          disabled={busy}
          style={[styles.secondaryButton, { borderColor: c.border.strong }]}
          onPress={onLogout}>
          <Text style={{ color: c.text.primary, fontWeight: '600', fontSize: 14 }}>退出登录</Text>
        </Pressable>
      </View>

      {loading ? (
        <View style={styles.loading}>
          <ActivityIndicator color={c.accent.default} />
          <Text style={{ color: c.text.muted }}>正在加载…</Text>
        </View>
      ) : loadError ? (
        <Text style={[styles.error, { color: c.status.danger }]}>{loadError}</Text>
      ) : (
        <>
          <Text style={[styles.sectionTitle, { color: c.text.primary }]}>已绑定的登录方式</Text>
          <Text style={[styles.sectionDesc, { color: c.text.secondary }]}>
            至少保留一种登录方式；邮箱与手机号需发送原渠道验证码后才能解绑。
          </Text>

          {identities.length === 0 ? (
            <Text style={{ color: c.text.muted, marginBottom: 16 }}>暂未绑定任何登录方式</Text>
          ) : (
            identities.map((identity) => (
              <View
                key={identity.id ?? identity.provider}
                style={[styles.card, { backgroundColor: c.surface.raised, borderColor: c.border.default }]}>
                <View style={{ flex: 1 }}>
                  <Text style={{ color: c.text.primary, fontSize: 15, fontWeight: '600' }}>
                    {PROVIDER_LABEL[identity.provider ?? ''] ?? identity.provider}
                    {identity.provider === 'password' ? ' · 主账号' : ''}
                  </Text>
                  <Text style={{ color: c.text.muted, fontSize: 13, marginTop: 2 }}>
                    {identity.displayValue || '—'}
                  </Text>
                </View>
                <Pressable
                  accessibilityRole="button"
                  style={[styles.secondaryButton, { borderColor: c.border.strong }]}
                  onPress={() => {
                    setUnbinding(identity);
                    setUnbindTarget('');
                    setUnbindCode('');
                    setUnbindError(null);
                    setUnbindCountdown(0);
                  }}>
                  <Text style={{ color: c.text.primary, fontWeight: '600', fontSize: 14 }}>解绑</Text>
                </Pressable>
              </View>
            ))
          )}

          {unbinding ? (
            <View style={[styles.box, { borderColor: c.border.default, backgroundColor: c.bg.subtle }]}>
              <View style={styles.boxHeader}>
                <Text style={{ color: c.text.primary, fontWeight: '700', fontSize: 15 }}>
                  解绑{PROVIDER_LABEL[unbinding.provider ?? ''] ?? unbinding.provider}
                </Text>
                <Pressable accessibilityRole="button" onPress={() => setUnbinding(null)}>
                  <Text style={{ color: c.text.muted, fontSize: 14 }}>取消</Text>
                </Pressable>
              </View>
              {unbinding.provider === 'email' || unbinding.provider === 'phone' ? (
                <>
                  <TextInput
                    style={inputStyle}
                    placeholder={unbinding.provider === 'phone' ? '原手机号' : '原邮箱'}
                    placeholderTextColor={c.text.muted}
                    autoCapitalize="none"
                    value={unbindTarget}
                    onChangeText={setUnbindTarget}
                  />
                  <View style={styles.codeRow}>
                    <TextInput
                      style={[...inputStyle, { flex: 1 }]}
                      placeholder="6 位验证码"
                      placeholderTextColor={c.text.muted}
                      keyboardType="number-pad"
                      maxLength={6}
                      value={unbindCode}
                      onChangeText={(v) => setUnbindCode(v.replace(/\D/g, ''))}
                    />
                    <Pressable
                      accessibilityRole="button"
                      disabled={busy || unbindCountdown > 0 || unbindTarget.trim().length === 0}
                      style={[
                        styles.secondaryButton,
                        { borderColor: c.border.strong, opacity: unbindCountdown > 0 || unbindTarget.trim().length === 0 ? 0.5 : 1 },
                      ]}
                      onPress={() => void sendUnbindCode()}>
                      <Text style={{ color: c.text.primary, fontWeight: '600', fontSize: 13 }}>
                        {unbindCountdown > 0 ? `${unbindCountdown}s` : '发送验证码'}
                      </Text>
                    </Pressable>
                  </View>
                </>
              ) : (
                <Text style={{ color: c.text.muted, fontSize: 13 }}>解绑后将无法使用该方式登录同一个账号。</Text>
              )}
              {unbindError ? <Text style={[styles.error, { color: c.status.danger }]}>{unbindError}</Text> : null}
              <Pressable
                accessibilityRole="button"
                disabled={busy}
                style={[styles.primaryButton, { backgroundColor: c.accent.default, opacity: busy ? 0.6 : 1 }]}
                onPress={() => void submitUnbind()}>
                <Text style={styles.primaryButtonText}>确认解绑</Text>
              </Pressable>
            </View>
          ) : null}

          <Text style={[styles.sectionTitle, { color: c.text.primary, marginTop: 24 }]}>绑定新的登录方式</Text>
          <Text style={[styles.sectionDesc, { color: c.text.secondary }]}>
            {bindChannels.length === 0 && !wechatEnabled && !qqEnabled
              ? '管理员尚未启用邮箱 / 手机验证码或第三方登录，暂不可绑定。'
              : '通过验证后，可将新的登录方式绑定到当前账号。'}
          </Text>

          {bindChannels.length > 0 ? (
            <View style={[styles.box, { borderColor: c.border.default, backgroundColor: c.bg.subtle }]}>
              {bindChannels.length > 1 ? (
                <View style={styles.channels}>
                  {bindChannels.map((channel) => {
                    const active = activeBindChannel === channel;
                    return (
                      <Pressable
                        key={channel}
                        accessibilityRole="button"
                        style={[styles.channelButton, { borderColor: active ? c.accent.default : c.border.default }]}
                        onPress={() => {
                          setBindChannel(channel);
                          setBindTarget('');
                          setBindCode('');
                          setBindError(null);
                          setBindHint(null);
                        }}>
                        <Text style={{ color: active ? c.text.primary : c.text.muted, fontWeight: active ? '600' : '400', fontSize: 14 }}>
                          {channel === 'sms' ? '手机号' : '邮箱'}
                        </Text>
                      </Pressable>
                    );
                  })}
                </View>
              ) : null}
              <TextInput
                style={inputStyle}
                placeholder={activeBindChannel === 'sms' ? '11 位手机号' : 'name@example.com'}
                placeholderTextColor={c.text.muted}
                autoCapitalize="none"
                keyboardType={activeBindChannel === 'sms' ? 'phone-pad' : 'email-address'}
                value={bindTarget}
                onChangeText={setBindTarget}
              />
              <View style={styles.codeRow}>
                <TextInput
                  style={[...inputStyle, { flex: 1 }]}
                  placeholder="6 位验证码"
                  placeholderTextColor={c.text.muted}
                  keyboardType="number-pad"
                  maxLength={6}
                  value={bindCode}
                  onChangeText={(v) => setBindCode(v.replace(/\D/g, ''))}
                />
                <Pressable
                  accessibilityRole="button"
                  disabled={busy || bindCountdown > 0 || bindTarget.trim().length === 0}
                  style={[
                    styles.secondaryButton,
                    { borderColor: c.border.strong, opacity: bindCountdown > 0 || bindTarget.trim().length === 0 ? 0.5 : 1 },
                  ]}
                  onPress={() => void sendBindCode()}>
                  <Text style={{ color: c.text.primary, fontWeight: '600', fontSize: 13 }}>
                    {bindCountdown > 0 ? `${bindCountdown}s` : '发送验证码'}
                  </Text>
                </Pressable>
              </View>
              {bindError ? <Text style={[styles.error, { color: c.status.danger }]}>{bindError}</Text> : null}
              {bindHint ? <Text style={{ color: c.status.success, fontSize: 13 }}>{bindHint}</Text> : null}
              <Pressable
                accessibilityRole="button"
                disabled={busy}
                style={[styles.primaryButton, { backgroundColor: c.accent.default, opacity: busy ? 0.6 : 1 }]}
                onPress={() => void submitBind()}>
                <Text style={styles.primaryButtonText}>{busy ? '处理中…' : '绑定'}</Text>
              </Pressable>
            </View>
          ) : null}

          {wechatEnabled || qqEnabled ? (
            <View style={{ gap: 8 }}>
              {wechatEnabled ? (
                <Pressable
                  accessibilityRole="button"
                  disabled={busy}
                  style={[styles.secondaryButton, { borderColor: c.border.strong }]}
                  onPress={() => void bindOAuth('wechat')}>
                  <Text style={{ color: c.text.primary, fontWeight: '600' }}>绑定微信</Text>
                </Pressable>
              ) : null}
              {qqEnabled ? (
                <Pressable
                  accessibilityRole="button"
                  disabled={busy}
                  style={[styles.secondaryButton, { borderColor: c.border.strong }]}
                  onPress={() => void bindOAuth('qq')}>
                  <Text style={{ color: c.text.primary, fontWeight: '600' }}>绑定 QQ</Text>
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
    paddingTop: 32,
    paddingBottom: 48,
    maxWidth: 520,
    width: '100%',
    alignSelf: 'center',
  },
  headerRow: {
    flexDirection: 'row',
    alignItems: 'flex-start',
    gap: 12,
    marginBottom: 24,
  },
  brand: {
    fontSize: 14,
    fontWeight: '700',
    marginBottom: 6,
  },
  title: {
    fontSize: Number.parseFloat(typography.scale.xl),
    lineHeight: 28,
    fontWeight: '700',
  },
  loading: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: 8,
    paddingVertical: 24,
  },
  sectionTitle: {
    fontSize: 16,
    fontWeight: '700',
    marginBottom: 4,
  },
  sectionDesc: {
    fontSize: 13,
    lineHeight: 20,
    marginBottom: 12,
  },
  card: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: 12,
    borderWidth: 1,
    borderRadius: Number.parseFloat(mobileRadius.md),
    padding: 14,
    marginBottom: 10,
  },
  box: {
    borderWidth: 1,
    borderRadius: Number.parseFloat(mobileRadius.lg),
    padding: 16,
    gap: 10,
    marginBottom: 12,
  },
  boxHeader: {
    flexDirection: 'row',
    justifyContent: 'space-between',
    alignItems: 'center',
  },
  channels: {
    flexDirection: 'row',
    gap: 8,
  },
  channelButton: {
    minHeight: 44,
    paddingHorizontal: 16,
    borderWidth: 1,
    borderRadius: 999,
    alignItems: 'center',
    justifyContent: 'center',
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
  error: {
    fontSize: 13,
    lineHeight: 20,
  },
  primaryButton: {
    minHeight: 48,
    borderRadius: Number.parseFloat(mobileRadius.md),
    alignItems: 'center',
    justifyContent: 'center',
    marginTop: 4,
  },
  primaryButtonText: {
    color: '#ffffff',
    fontSize: 15,
    fontWeight: '600',
  },
  secondaryButton: {
    minHeight: 44,
    borderWidth: 1,
    borderRadius: Number.parseFloat(mobileRadius.md),
    alignItems: 'center',
    justifyContent: 'center',
    paddingHorizontal: 16,
  },
});