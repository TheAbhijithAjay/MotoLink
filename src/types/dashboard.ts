export type Availability = 'unavailable' | 'notConnected';

export interface StatusItem { label: string; detail: string; icon: string; availability: Availability; }
export interface TripMetric { label: string; icon: string; value: string; detail: string; }
export interface DashboardState { bluetooth: StatusItem; gps: StatusItem; media: StatusItem; navigation: StatusItem; trip: TripMetric[]; }

export type DashboardTab = 'Home' | 'Map' | 'Music' | 'Calls' | 'Notifications';
export type SpeedUnit = 'km/h' | 'mph';
