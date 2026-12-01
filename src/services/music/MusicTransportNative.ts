import { EmitterSubscription, NativeEventEmitter, NativeModules } from 'react-native';

export type MusicConnectionState = 'idle' | 'bluetoothUnavailable' | 'permissionRequired' | 'scanning' | 'connecting' | 'connected' | 'reconnecting' | 'disconnected' | 'protocolError';
export interface MusicConnectionEvent { kind: 'connection'; state: MusicConnectionState; detail: string | null; }
export interface MusicProtocolEvent { kind: 'protocol'; json: string; }
export type MusicTransportEvent = MusicConnectionEvent | MusicProtocolEvent;
interface NativeMusic { requestPermissions(): Promise<'granted' | 'denied'>; start(): Promise<boolean>; stop(): Promise<void>; sendTestCommand(command: 'playPause' | 'next' | 'previous'): Promise<void>; addListener(eventName: string): void; removeListeners(count: number): void; }
const module = NativeModules.MotoLinkMusic as NativeMusic | undefined;
const emitter = module ? new NativeEventEmitter(module) : null;
export const musicTransportAvailable = () => module !== undefined;
export const requestMusicPermissions = () => module?.requestPermissions() ?? Promise.resolve('denied' as const);
export const startMusicTransport = () => module?.start() ?? Promise.resolve(false);
export const stopMusicTransport = () => module?.stop() ?? Promise.resolve();
export const sendMusicTestCommand = (command: 'playPause' | 'next' | 'previous') => module?.sendTestCommand(command) ?? Promise.resolve();
export const subscribeToMusicTransport = (listener: (event: MusicTransportEvent) => void): EmitterSubscription | undefined => emitter?.addListener('MotoLinkMusicTransport', value => listener(value as unknown as MusicTransportEvent));
