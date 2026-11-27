export type AssistantLanguage = "auto" | "en" | "hi" | "sbp";

export type OrbState = "idle" | "wake_standby" | "listening" | "thinking" | "speaking";

export interface GroundingSource {
  title: string;
  url: string;
}

export interface ChatMessage {
  id: string;
  role: "user" | "assistant";
  content: string;
  timestamp: string;
  sources?: GroundingSource[];
  executedActions?: string[];
  isError?: boolean;
}

export interface ContactItem {
  name: string;
  phoneNumber: string;
}

export interface SmsItem {
  id: string;
  sender: string;
  displayName: string;
  body: string;
  time: string;
}

export interface DevicePermissionsState {
  microphone: boolean;
  phone: boolean;
  sms: boolean;
  contacts: boolean;
  notifications: boolean;
}

export interface DeviceState {
  flashlightOn: boolean;
  volumePercent: number;
  brightnessPercent: number;
  wifiOn: boolean;
  bluetoothOn: boolean;
  activeCall: string | null;
  openedApp: string | null;
  contacts: ContactItem[];
  smsInbox: SmsItem[];
  installedApps: string[];
  permissions: DevicePermissionsState;
}

export interface PendingSms {
  recipient: string;
  message: string;
}

export interface ApkSourceFile {
  path: string;
  content: string;
}
