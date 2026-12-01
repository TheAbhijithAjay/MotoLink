import type { StyleProp, ViewStyle } from 'react-native';
import DiPlayMapNativeComponent, { MapStatusEvent } from '../native/DiPlayMapNativeComponent';

type Props = {
  active?: boolean;
  style?: StyleProp<ViewStyle>;
  onStatus?: (status: MapStatusEvent) => void;
};

export function DiPlayMapView({ active = true, style, onStatus }: Props) {
  return <DiPlayMapNativeComponent active={active} style={style} onMapStatus={event => onStatus?.(event.nativeEvent)} />;
}
