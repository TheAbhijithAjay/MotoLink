import { ScrollView, StyleSheet, View } from 'react-native';
import { MusicWidget } from './MusicWidget';
import { NavigationPreview } from './NavigationPreview';
import { Speedometer } from './Speedometer';
import { StatusItem, SpeedUnit } from '../../types/dashboard';
import { MusicTransportState } from '../../hooks/useMusicTransport';

interface CockpitHomeProps { isLandscape: boolean; speed: number | null; gpsStatus: string; speedometerDiameter: number; unit: SpeedUnit; media: StatusItem; navigation: StatusItem; transport: MusicTransportState; onOpenMap: () => void; onOpenMusic: () => void; onMediaUnavailable: (message: string) => void; }

export function CockpitHome(props: CockpitHomeProps) {
  const left = <View style={styles.left}><MusicWidget media={props.media} transport={props.transport} onOpen={props.onOpenMusic} onUnavailable={props.onMediaUnavailable} /></View>;
  const centre = <View style={styles.centre}><Speedometer diameter={props.speedometerDiameter} speed={props.speed} status={props.gpsStatus} unit={props.unit} /></View>;
  const right = <View style={styles.right}><NavigationPreview navigation={props.navigation} onPress={props.onOpenMap} /></View>;
  if (props.isLandscape) return <View style={styles.landscape}>{left}{centre}{right}</View>;
  return <ScrollView contentContainerStyle={styles.portrait} style={styles.portraitScroll}>{centre}{left}{right}</ScrollView>;
}
const styles = StyleSheet.create({ landscape: { flex: 1, flexDirection: 'row', gap: 14, minHeight: 0 }, left: { flex: 0.88, justifyContent: 'center', minHeight: 0 }, centre: { alignItems: 'center', flex: 1.24, justifyContent: 'center', minHeight: 0 }, right: { flex: 0.96, minHeight: 0 }, portraitScroll: { flex: 1 }, portrait: { gap: 14, paddingBottom: 14 }, });
