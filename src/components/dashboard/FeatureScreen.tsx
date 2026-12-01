import { Pressable, StyleSheet, Text, View } from 'react-native';
import { NotificationsPanel } from './NotificationsPanel';
import { Panel } from '../common/Panel';
import { colors } from '../../theme/colors';
import { DashboardTab } from '../../types/dashboard';

export function FeatureScreen({ tab, onChooseDestination }: { tab: Exclude<DashboardTab, 'Home'>; onChooseDestination: () => void }) {
  if (tab === 'Notifications') return <View style={styles.container}><NotificationsPanel expanded /></View>;
  const messages = { Map: ['Navigation unavailable', 'A destination cannot be selected until a navigation provider and GPS access are connected.'], Music: ['Media unavailable', 'Connect a compatible media session to browse and control playback.'], Calls: ['Calls unavailable', 'Connect Bluetooth and phone call permissions to use calling controls.'] } as const;
  const [title, detail] = messages[tab];
  return <View style={styles.container}><Panel style={styles.card}><Text style={styles.eyebrow}>{tab.toUpperCase()}</Text><Text style={styles.title}>{title}</Text><Text style={styles.detail}>{detail}</Text>{tab === 'Map' && <Pressable accessibilityRole="button" onPress={onChooseDestination} style={styles.action}><Text style={styles.actionText}>Choose destination</Text></Pressable>}</Panel></View>;
}
const styles = StyleSheet.create({ container: { alignItems: 'center', flex: 1, justifyContent: 'center', paddingVertical: 20 }, card: { alignItems: 'center', maxWidth: 580, padding: 32, width: '100%' }, eyebrow: { color: colors.accentBright, fontSize: 12, fontWeight: '800', letterSpacing: 1 }, title: { color: colors.text, fontSize: 28, fontWeight: '800', marginTop: 14 }, detail: { color: colors.textMuted, fontSize: 16, lineHeight: 23, marginTop: 10, textAlign: 'center' }, action: { backgroundColor: colors.accentSoft, borderColor: colors.accent, borderRadius: 16, borderWidth: 1, marginTop: 26, minHeight: 54, paddingHorizontal: 18, paddingVertical: 17 }, actionText: { color: colors.accentBright, fontSize: 14, fontWeight: '800' } });
