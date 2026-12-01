import { useEffect, useState } from 'react';
import { MusicConnectionState, musicTransportAvailable, requestMusicPermissions, sendMusicTestCommand, startMusicTransport, stopMusicTransport, subscribeToMusicTransport } from '../services/music/MusicTransportNative';
export interface MusicTransportState { available: boolean; state: MusicConnectionState; detail: string | null; lastProtocolJson: string | null; sendCommand: (command: 'playPause' | 'next' | 'previous') => void; }
export function useMusicTransport(): MusicTransportState {
  const [state, setState] = useState<Pick<MusicTransportState, 'state' | 'detail' | 'lastProtocolJson'>>({ detail: null, lastProtocolJson: null, state: musicTransportAvailable() ? 'idle' : 'bluetoothUnavailable' });
  useEffect(() => {
    if (!musicTransportAvailable()) return;
    const subscription = subscribeToMusicTransport(event => event.kind === 'connection' ? setState(current => ({ ...current, detail: event.detail, state: event.state })) : setState(current => ({ ...current, lastProtocolJson: event.json })));
    requestMusicPermissions().then(permission => { if (permission === 'granted') return startMusicTransport(); setState(current => ({ ...current, state: 'permissionRequired' })); }).catch(() => setState(current => ({ ...current, state: 'bluetoothUnavailable' })));
    return () => { subscription?.remove(); stopMusicTransport().catch(() => undefined); };
  }, []);
  return { available: musicTransportAvailable(), ...state, sendCommand: command => { sendMusicTestCommand(command).catch(() => undefined); } };
}
