import { useEffect, useMemo, useState } from 'react';
import { StyleSheet, Text, View, useWindowDimensions } from 'react-native';
import { useSafeAreaInsets } from 'react-native-safe-area-context';
import { CockpitHome } from '../components/cockpit/CockpitHome';
import { BottomNavigation } from '../components/dashboard/BottomNavigation';
import { DashboardHeader } from '../components/dashboard/DashboardHeader';
import { FeatureScreen } from '../components/dashboard/FeatureScreen';
import { SettingsScreen } from '../components/dashboard/SettingsScreen';
import { useDashboardState } from '../hooks/useDashboardState';
import { useDiPlayConnection } from '../hooks/useDiPlayConnection';
import { useGps } from '../hooks/useGps';
import { useMusicTransport } from '../hooks/useMusicTransport';
import { colors } from '../theme/colors';
import { DashboardTab, SpeedUnit } from '../types/dashboard';

export function DashboardScreen() {
  const state = useDashboardState();
  useDiPlayConnection();
  const gps = useGps();
  const musicTransport = useMusicTransport();
  const insets = useSafeAreaInsets();
  const { width, height } = useWindowDimensions();
  const isLandscape = width >= height;
  const [activeTab, setActiveTab] = useState<DashboardTab>('Home');
  const [unit, setUnit] = useState<SpeedUnit>('km/h');
  const [settingsOpen, setSettingsOpen] = useState(false);
  const [tripActive, setTripActive] = useState(false);
  const [message, setMessage] = useState<string | null>(null);
  const compact = height < 500 || width < 760;
  const speedometerDiameter = useMemo(() => Math.round(Math.max(150, Math.min(isLandscape ? height * (compact ? 0.48 : 0.63) : width * 0.72, width * 0.36, 340))), [compact, height, isLandscape, width]);
  useEffect(() => { if (!message) return; const id = setTimeout(() => setMessage(null), 4200); return () => clearTimeout(id); }, [message]);

  const gpsSpeed = gps.speedAvailable && gps.speedMps !== null ? (gps.speedMps < 0.5 ? 0 : gps.speedMps * (unit === 'km/h' ? 3.6 : 2.236936)) : null;
  const gpsDetail = gps.status === 'ready' ? 'GPS ready' : gps.status === 'searching' ? 'Searching' : gps.status === 'permissionDenied' ? 'Permission denied' : gps.status === 'permissionBlocked' ? 'Permission blocked' : gps.status === 'locationDisabled' ? 'Location disabled' : gps.status === 'stale' ? 'Signal stale' : 'Unavailable';
  const headerGps = { ...state.gps, availability: gps.status === 'ready' ? 'notConnected' as const : 'unavailable' as const, detail: gpsDetail };
  const content = settingsOpen ? <SettingsScreen unit={unit} onUnitChange={setUnit} onClose={() => setSettingsOpen(false)} tripActive={tripActive} onToggleTrip={() => setTripActive(value => !value)} /> : activeTab === 'Home' ? <CockpitHome gpsStatus={gps.status} isLandscape={isLandscape} media={state.media} navigation={state.navigation} speed={gpsSpeed} speedometerDiameter={speedometerDiameter} transport={musicTransport} unit={unit} onMediaUnavailable={setMessage} onOpenMap={() => setActiveTab('Map')} onOpenMusic={() => setActiveTab('Music')} /> : <FeatureScreen tab={activeTab} onChooseDestination={() => setMessage('Destination selection will be available after navigation and GPS integrations are connected.')} />;
  return <View style={[styles.screen, { paddingBottom: Math.max(insets.bottom, 6), paddingTop: insets.top }]}><DashboardHeader bluetooth={state.bluetooth} gps={headerGps} onNotifications={() => setActiveTab('Notifications')} onSettings={() => setSettingsOpen(true)} /><View style={styles.workspace}>{content}{message && <Text accessibilityLiveRegion="polite" style={styles.message}>{message}</Text>}</View><BottomNavigation activeTab={activeTab} onSelect={setActiveTab} /></View>;
}
const styles = StyleSheet.create({ screen: { backgroundColor: colors.background, flex: 1 }, workspace: { flex: 1, minHeight: 0, paddingHorizontal: 18, paddingTop: 10 }, message: { alignSelf: 'center', backgroundColor: colors.surfaceElevated, borderColor: colors.border, borderRadius: 12, borderWidth: 1, bottom: 8, color: colors.text, fontSize: 12, maxWidth: 620, padding: 10, position: 'absolute', textAlign: 'center', width: '92%' } });
