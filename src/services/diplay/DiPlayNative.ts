import { EmitterSubscription, NativeEventEmitter, NativeModules } from 'react-native';

export type DiPlayConnectionStatus =
  | 'idle'
  | 'unavailable'
  | 'binding'
  | 'bound'
  | 'reconnecting'
  | 'disconnected'
  | 'bindFailed'
  | 'error'
  | 'surfacePackageReady';

export interface DiPlayConnectionState {
  status: DiPlayConnectionStatus;
  detail: string;
  streamActive: boolean;
}

interface DiPlayNativeModule {
  startConnection(): Promise<boolean>;
  stopConnection(): Promise<void>;
  getStatus(): Promise<DiPlayConnectionState>;
  addListener(eventName: string): void;
  removeListeners(count: number): void;
}

const nativeModule = NativeModules.MotoLinkDiPlay as DiPlayNativeModule | undefined;
const eventEmitter = nativeModule ? new NativeEventEmitter(nativeModule) : null;
const STATUS_EVENT = 'MotoLinkDiPlayStatus';

export function diPlayModuleAvailable(): boolean {
  return nativeModule !== undefined;
}

export async function startDiPlayConnection(): Promise<boolean> {
  return nativeModule?.startConnection() ?? false;
}

export async function stopDiPlayConnection(): Promise<void> {
  await nativeModule?.stopConnection();
}

export function subscribeToDiPlayStatus(
  listener: (state: DiPlayConnectionState) => void,
): EmitterSubscription | undefined {
  return eventEmitter?.addListener(STATUS_EVENT, value => listener(value as DiPlayConnectionState));
}
