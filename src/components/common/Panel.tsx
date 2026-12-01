import { PropsWithChildren } from 'react';
import { StyleProp, StyleSheet, View, ViewStyle } from 'react-native';
import { colors } from '../../theme/colors';

export function Panel({ children, style }: PropsWithChildren<{ style?: StyleProp<ViewStyle> }>) {
  return <View style={[styles.panel, style]}>{children}</View>;
}
const styles = StyleSheet.create({ panel: { backgroundColor: colors.surface, borderColor: colors.border, borderRadius: 24, borderWidth: 1 } });
