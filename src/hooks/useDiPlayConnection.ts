import { useEffect, useState } from 'react';
import {
  DiPlayConnectionState,
  diPlayModuleAvailable,
  startDiPlayConnection,
  stopDiPlayConnection,
  subscribeToDiPlayStatus,
} from '../services/diplay/DiPlayNative';

const unavailable: DiPlayConnectionState = {
  status: 'unavailable',
  detail: 'MotoLink DiPlay bridge is unavailable.',
  streamActive: false,
};

/** Starts only the DiPlay service binding; no map surface is created in Milestone 1. */
export function useDiPlayConnection(): DiPlayConnectionState {
  const [state, setState] = useState<DiPlayConnectionState>(unavailable);

  useEffect(() => {
    if (!diPlayModuleAvailable()) return;
    const subscription = subscribeToDiPlayStatus(setState);
    startDiPlayConnection().catch(() => setState({
      status: 'error',
      detail: 'MotoLink could not start the DiPlay connection.',
      streamActive: false,
    }));
    return () => {
      subscription?.remove();
      stopDiPlayConnection().catch(() => undefined);
    };
  }, []);

  return state;
}
