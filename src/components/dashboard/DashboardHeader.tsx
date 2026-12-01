import { useEffect, useState } from 'react';
import { Pressable, StyleSheet, Text, View } from 'react-native';
import { StatusDot } from '../common/StatusDot';
import { NotificationIndicator } from '../cockpit/NotificationIndicator';
import { colors } from '../../theme/colors';
import { StatusItem } from '../../types/dashboard';

export function DashboardHeader({ bluetooth, gps, onNotifications, onSettings }: { bluetooth: StatusItem; gps: StatusItem; onNotifications: () => void; onSettings: () => void }) {
  const [time, setTime] = useState(() => new Date());
  useEffect(() => { const id = setInterval(() => setTime(new Date()), 1000); return () => clearInterval(id); }, []);
  const formattedTime = time.toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' });
  return <View style={styles.header}><View style={styles.brand}><Text style={styles.mark}>M</Text><Text style={styles.brandText}>MotoLink</Text></View><HeaderStatus item={bluetooth} /><HeaderStatus item={gps} /><View style={styles.clock}><Text style={styles.time}>{formattedTime}</Text><Text style={styles.date}>DASHBOARD</Text></View><NotificationIndicator onPress={onNotifications} /><Pressable accessibilityRole="button" accessibilityLabel="Open settings" onPress={onSettings} style={styles.settings}><Text style={styles.settingsText}>Settings</Text></Pressable></View>;
}
function HeaderStatus({ item }: { item: StatusItem }) { return <View style={styles.status}><Text style={styles.statusIcon}>{item.icon}</Text><View><Text style={styles.statusLabel}>{item.label}</Text><View style={styles.detail}><StatusDot availability={item.availability} /><Text style={styles.statusDetail}>{item.detail}</Text></View></View></View>; }
const styles = StyleSheet.create({
  header: { alignItems: 'center', borderBottomColor: colors.borderSoft, borderBottomWidth: 1, flexDirection: 'row', gap: 14, minHeight: 62, paddingHorizontal: 18 }, brand: { alignItems: 'center', flexDirection: 'row', marginRight: 'auto' }, mark: { color: colors.accent, fontSize: 23, fontWeight: '900', marginRight: 6 }, brandText: { color: colors.text, fontSize: 22, fontWeight: '800', letterSpacing: -1 }, status: { alignItems: 'center', flexDirection: 'row', gap: 7 }, statusIcon: { backgroundColor: colors.surfaceElevated, borderColor: colors.border, borderRadius: 20, borderWidth: 1, color: colors.text, fontSize: 11, fontWeight: '700', height: 40, paddingTop: 13, textAlign: 'center', width: 40 }, statusLabel: { color: colors.text, fontSize: 13, fontWeight: '700' }, detail: { alignItems: 'center', flexDirection: 'row', gap: 5, marginTop: 1 }, statusDetail: { color: colors.textMuted, fontSize: 10 }, clock: { borderLeftColor: colors.borderSoft, borderLeftWidth: 1, marginLeft: 4, paddingLeft: 14 }, time: { color: colors.text, fontSize: 20, fontWeight: '700' }, date: { color: colors.textMuted, fontSize: 9, fontWeight: '700', letterSpacing: 1 }, settings: { alignItems: 'center', backgroundColor: colors.surfaceElevated, borderColor: colors.border, borderRadius: 20, borderWidth: 1, height: 40, justifyContent: 'center', minWidth: 64, paddingHorizontal: 8 }, settingsText: { color: colors.text, fontSize: 10, fontWeight: '700' },
});
