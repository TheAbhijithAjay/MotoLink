import { Pressable, StyleSheet, Text } from 'react-native';
import { colors } from '../../theme/colors';
export function NotificationIndicator({ onPress }: { onPress: () => void }) { return <Pressable accessibilityRole="button" accessibilityLabel="Open notifications" onPress={onPress} style={styles.button}><Text style={styles.text}>Alerts 0</Text></Pressable>; }
const styles = StyleSheet.create({ button: { borderColor: colors.border, borderRadius: 14, borderWidth: 1, minHeight: 34, paddingHorizontal: 10, justifyContent: 'center' }, text: { color: colors.textMuted, fontSize: 10, fontWeight: '800' } });
