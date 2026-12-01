import { useEffect, useRef } from 'react';
import { Animated, StyleSheet, Text, View } from 'react-native';
import { colors } from '../../theme/colors';
import { SpeedUnit } from '../../types/dashboard';

interface SpeedometerProps { diameter: number; speed: number | null; status: string; unit: SpeedUnit; }

/** Visual motion is driven only by the supplied speed. A null speed never draws a needle. */
export function Speedometer({ diameter, speed, status, unit }: SpeedometerProps) {
  const entrance = useRef(new Animated.Value(0)).current;
  const needle = useRef(new Animated.Value(speed ?? 0)).current;
  useEffect(() => { Animated.timing(entrance, { toValue: 1, duration: 500, useNativeDriver: true }).start(); }, [entrance]);
  useEffect(() => { if (speed !== null) Animated.spring(needle, { toValue: speed, damping: 16, stiffness: 105, mass: 0.7, useNativeDriver: true }).start(); }, [needle, speed]);
  const scale = diameter / 260;
  const rotation = needle.interpolate({ inputRange: [0, 160], outputRange: ['-128deg', '128deg'], extrapolate: 'clamp' });
  const unavailableLabel = status === 'permissionDenied' ? 'GPS PERMISSION DENIED' : status === 'permissionBlocked' ? 'GPS PERMISSION BLOCKED' : status === 'locationDisabled' ? 'LOCATION DISABLED' : status === 'stale' ? 'GPS SIGNAL STALE' : 'GPS SEARCHING';
  return <Animated.View style={[styles.container, { opacity: entrance, transform: [{ scale: entrance.interpolate({ inputRange: [0, 1], outputRange: [0.94, 1] }) }] }]}><View style={[styles.dial, { borderRadius: diameter / 2, height: diameter, width: diameter }]}><View style={[styles.orangeArc, { borderRadius: diameter / 2, borderWidth: Math.max(7, 9 * scale), height: diameter - 4, width: diameter - 4 }]} /><View style={[styles.markings, { top: diameter * 0.17, width: diameter * 0.75 }]}>{['0', '40', '80', '120', '160'].map(mark => <Text key={mark} style={[styles.mark, { fontSize: Math.max(10, 15 * scale) }]}>{mark}</Text>)}</View>{speed !== null && <Animated.View style={[styles.needle, { height: diameter * 0.37, top: diameter * 0.16, transform: [{ rotate: rotation }] }]}><View style={styles.needleLine} /></Animated.View>}<View style={styles.readout}><Text style={[styles.speed, { fontSize: diameter * 0.31 }]}>{speed === null ? '—' : Math.round(speed)}</Text><Text style={[styles.unit, { fontSize: Math.max(11, 18 * scale) }]}>{speed === null ? unavailableLabel : unit}</Text></View></View></Animated.View>;
}
const styles = StyleSheet.create({ container: { alignItems: 'center', justifyContent: 'center' }, dial: { alignItems: 'center', backgroundColor: '#080C0F', borderColor: '#38434B', borderWidth: 2, justifyContent: 'center', overflow: 'hidden' }, orangeArc: { borderColor: colors.accent, borderBottomColor: 'transparent', borderLeftColor: 'transparent', position: 'absolute', transform: [{ rotate: '-45deg' }] }, markings: { flexDirection: 'row', justifyContent: 'space-between', position: 'absolute' }, mark: { color: colors.text, fontStyle: 'italic', fontWeight: '700' }, needle: { alignItems: 'center', left: '50%', marginLeft: -1, position: 'absolute', transformOrigin: 'bottom' as never, width: 2 }, needleLine: { backgroundColor: colors.accentBright, borderRadius: 2, flex: 1, shadowColor: colors.accent, shadowOpacity: 0.9, shadowRadius: 6, width: 2 }, readout: { alignItems: 'center', marginTop: 18 }, speed: { color: colors.text, fontWeight: '200', letterSpacing: -4 }, unit: { color: colors.textMuted, fontWeight: '700', marginTop: 2 } });
