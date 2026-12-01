import {
  EmitterSubscription,
  NativeEventEmitter,
  NativeModules,
} from 'react-native';

export type GpsStatus =
  | 'permissionGranted'
  | 'permissionDenied'
  | 'permissionBlocked'
  | 'locationDisabled'
  | 'searching'
  | 'ready'
  | 'stale'
  | 'unavailable';
export interface GpsUpdate {
  status: GpsStatus;
  latitude: number | null;
  longitude: number | null;
  speedMps: number | null;
  accuracy: number | null;
  timestamp: number;
  speedAvailable: boolean;
}
interface GpsNativeModule {
  requestPermission(): Promise<
    'granted' | 'permissionDenied' | 'permissionBlocked' | 'locationDisabled'
  >;
  getStatus(): Promise<GpsStatus>;
  startUpdates(options?: Record<string, never>): Promise<boolean>;
  stopUpdates(): Promise<void>;
  addListener(eventName: string): void;
  removeListeners(count: number): void;
}
const nativeModule = NativeModules.MotoLinkGps as GpsNativeModule | undefined;
const eventEmitter = nativeModule ? new NativeEventEmitter(nativeModule) : null;
export const GPS_UPDATE_EVENT = 'MotoLinkGpsUpdate';
export function gpsModuleAvailable() {
  return nativeModule !== undefined;
}
export async function requestGpsPermission() {
  return nativeModule?.requestPermission() ?? 'unavailable';
}
export async function startGpsUpdates() {
  return nativeModule?.startUpdates({}) ?? false;
}
export async function stopGpsUpdates() {
  await nativeModule?.stopUpdates();
}
export function subscribeToGpsUpdates(
  listener: (update: GpsUpdate) => void,
): EmitterSubscription | undefined {
  console.debug('[MotoLinkGps] Registering JavaScript listener', {
    event: GPS_UPDATE_EVENT,
    nativeModuleAvailable: nativeModule !== undefined,
  });
  return eventEmitter?.addListener(GPS_UPDATE_EVENT, value => {
    const update = value as GpsUpdate;
    console.debug('[MotoLinkGps] Native event received', update);
    listener(update);
  });
}
