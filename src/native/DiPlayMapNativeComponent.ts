import { codegenNativeComponent } from 'react-native';
import type { CodegenTypes, HostComponent, ViewProps } from 'react-native';

export interface MapStatusEvent {
  status: string;
  detail: string;
  streamActive: boolean;
  surfaceAttached: boolean;
}

interface NativeProps extends ViewProps {
  active?: boolean;
  onMapStatus?: CodegenTypes.DirectEventHandler<MapStatusEvent>;
}

export default codegenNativeComponent<NativeProps>('DiPlayMap') as HostComponent<NativeProps>;
