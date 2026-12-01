import { useState } from 'react';
import { SafeAreaView, StyleSheet, Text } from 'react-native';
import { DiPlayMapView } from '../components/DiPlayMapView';
import type { MapStatusEvent } from '../native/DiPlayMapNativeComponent';

export function DiPlayMapTestScreen() {
  const [state, setState] = useState<MapStatusEvent | null>(null);
  return <SafeAreaView style={styles.root}>
    <Text style={styles.status}>{state ? `${state.status}: ${state.detail} | surface ${state.surfaceAttached ? 'attached' : 'waiting'} | stream ${state.streamActive ? 'active' : 'waiting'}` : 'Waiting for DiPlay…'}</Text>
    <DiPlayMapView style={styles.map} onStatus={setState} />
  </SafeAreaView>;
}

const styles = StyleSheet.create({ root: { flex: 1, backgroundColor: '#000' }, status: { color: '#fff', padding: 12 }, map: { flex: 1 } });
