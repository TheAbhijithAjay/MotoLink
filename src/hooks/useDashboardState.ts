import { useMemo } from 'react';
import { DashboardState } from '../types/dashboard';

/** Phase 1 deliberately supplies only unavailable states; native services replace these later. */
export function useDashboardState(): DashboardState {
  return useMemo(() => ({
    bluetooth: { label: 'Bluetooth', detail: 'Not connected', icon: 'ᛒ', availability: 'notConnected' },
    gps: { label: 'GPS', detail: 'Unavailable', icon: '●', availability: 'unavailable' },
    media: { label: 'Media', detail: 'No media source', icon: '♪', availability: 'notConnected' },
    navigation: { label: 'Navigation', detail: 'Route unavailable', icon: '⌖', availability: 'unavailable' },
    trip: [
      { label: 'Trip distance', icon: '↝', value: '—', detail: 'Start a trip to track' },
      { label: 'Duration', icon: '◷', value: '—', detail: 'No active trip' },
      { label: 'Avg. speed', icon: '◴', value: '—', detail: 'No GPS data' },
      { label: 'Max. speed', icon: '⌁', value: '—', detail: 'No GPS data' },
    ],
  }), []);
}
