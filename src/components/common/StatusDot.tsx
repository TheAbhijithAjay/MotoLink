import { StyleSheet, View } from 'react-native';
import { colors } from '../../theme/colors';
import { Availability } from '../../types/dashboard';

export function StatusDot({ availability }: { availability: Availability }) { return <View style={[styles.dot, availability === 'unavailable' && styles.muted]} />; }
const styles = StyleSheet.create({ dot: { backgroundColor: colors.success, borderRadius: 4, height: 8, width: 8 }, muted: { backgroundColor: colors.unavailable } });
