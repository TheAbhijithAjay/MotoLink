import { useEffect, useState } from 'react';
import { GpsUpdate, gpsModuleAvailable, requestGpsPermission, startGpsUpdates, stopGpsUpdates, subscribeToGpsUpdates } from '../services/gps/GpsNative';

export interface GpsState extends GpsUpdate { moduleAvailable: boolean; }
const initialState: GpsState = { accuracy: null, latitude: null, longitude: null, moduleAvailable: gpsModuleAvailable(), speedAvailable: false, speedMps: null, status: gpsModuleAvailable() ? 'searching' : 'unavailable', timestamp: 0 };

export function useGps(): GpsState {
  const [state, setState] = useState<GpsState>(initialState);
  useEffect(() => {
    const moduleAvailable = gpsModuleAvailable();
    console.debug('[MotoLinkGps] useGps effect started', { moduleAvailable });
    if (!moduleAvailable) return;
    const subscription = subscribeToGpsUpdates(update => setState(current => {
      const next = { ...update, moduleAvailable: true };
      console.debug('[MotoLinkGps] React state transition from native event', { previous: current, next });
      return next;
    }));
    const begin = async () => {
      const permission = await requestGpsPermission();
      console.debug('[MotoLinkGps] Permission result', { permission });
      if (permission === 'granted' || permission === 'locationDisabled') {
        const started = await startGpsUpdates();
        console.debug('[MotoLinkGps] Start updates result', { started });
      } else setState(current => {
        const next: GpsState = { ...current, status: permission, speedAvailable: false, speedMps: null };
        console.debug('[MotoLinkGps] React state transition from permission result', { previous: current, next });
        return next;
      });
    };
    begin().catch(error => setState(current => {
      const next = { ...current, speedAvailable: false, speedMps: null, status: 'unavailable' as const };
      console.warn('[MotoLinkGps] GPS startup failed', { error, previous: current, next });
      return next;
    }));
    return () => {
      console.debug('[MotoLinkGps] useGps effect cleanup');
      subscription?.remove();
      stopGpsUpdates().catch(error => console.warn('[MotoLinkGps] Stop updates failed', { error }));
    };
  }, []);
  return state;
}
