/**
 * @format
 */

import { AppRegistry } from 'react-native';
import App from './App';
import { name as appName } from './app.json';
import { DiPlayMapTestScreen } from './src/screens/DiPlayMapTestScreen';

AppRegistry.registerComponent(appName, () => App);
AppRegistry.registerComponent('MotoLinkMapTest', () => DiPlayMapTestScreen);
