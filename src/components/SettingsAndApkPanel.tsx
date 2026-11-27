import { useEffect, useState } from "react";
import { Check, Copy, Volume2, ShieldCheck, FileCode2 } from "lucide-react";
import type { ApkSourceFile, AssistantLanguage, DevicePermissionsState } from "../types";

interface SettingsAndApkPanelProps {
  language: AssistantLanguage;
  wakeWordEnabled: boolean;
  backgroundServiceEnabled: boolean;
  autoSpeakEnabled: boolean;
  speechRate: number;
  speechPitch: number;
  confirmBeforeSendingSms: boolean;
  permissions: DevicePermissionsState;
  onLanguageChange: (lang: AssistantLanguage) => void;
  onToggleWakeWord: (enabled: boolean) => void;
  onToggleBackgroundService: (enabled: boolean) => void;
  onToggleAutoSpeak: (enabled: boolean) => void;
  onSpeechRateChange: (rate: number) => void;
  onSpeechPitchChange: (pitch: number) => void;
  onToggleConfirmSms: (confirm: boolean) => void;
  onTogglePermission: (key: keyof DevicePermissionsState) => void;
  onTestVoice: () => void;
}

const LANGUAGES: Array<{ id: AssistantLanguage; label: string; detail: string }> = [
  { id: "auto", label: "Auto-Detect", detail: "Matches English, Hindi, or Sambalpuri" },
  { id: "en", label: "English", detail: "Clear natural English" },
  { id: "hi", label: "Hindi (हिन्दी)", detail: "Devanagari & Hinglish" },
  { id: "sbp", label: "Sambalpuri (ସମ୍ବଲପୁରୀ)", detail: "Western Odisha Kosli dialect" },
];

export function SettingsAndApkPanel({
  language,
  wakeWordEnabled,
  backgroundServiceEnabled,
  autoSpeakEnabled,
  speechRate,
  speechPitch,
  confirmBeforeSendingSms,
  permissions,
  onLanguageChange,
  onToggleWakeWord,
  onToggleBackgroundService,
  onToggleAutoSpeak,
  onSpeechRateChange,
  onSpeechPitchChange,
  onToggleConfirmSms,
  onTogglePermission,
  onTestVoice,
}: SettingsAndApkPanelProps) {
  const [apkFiles, setApkFiles] = useState<ApkSourceFile[]>([]);
  const [selectedFilePath, setSelectedFilePath] = useState<string>("BUILD_APK.md");
  const [copied, setCopied] = useState(false);

  useEffect(() => {
    let active = true;
    fetch("/api/apk-files")
      .then((r) => r.json())
      .then((data: { files?: ApkSourceFile[] }) => {
        if (active && data.files && data.files.length > 0) {
          setApkFiles(data.files);
          setSelectedFilePath(data.files[0].path);
        }
      })
      .catch(() => {});
    return () => {
      active = false;
    };
  }, []);

  const currentFile = apkFiles.find((f) => f.path === selectedFilePath);

  const handleCopy = async () => {
    if (!currentFile) return;
    try {
      await navigator.clipboard.writeText(currentFile.content);
      setCopied(true);
      setTimeout(() => setCopied(false), 1800);
    } catch {}
  };

  return (
    <div className="flex flex-col gap-4">
      {/* Language Settings */}
      <div className="rounded-2xl border border-[#1e3654] bg-[#0d1829] p-4">
        <h3 className="text-sm font-semibold text-[#00e5ff]">Language Support</h3>
        <div className="mt-3 grid grid-cols-1 gap-2 sm:grid-cols-2">
          {LANGUAGES.map((lang) => {
            const active = language === lang.id;
            return (
              <button
                key={lang.id}
                type="button"
                onClick={() => onLanguageChange(lang.id)}
                className={`flex min-h-[54px] flex-col items-start justify-center rounded-xl border px-3.5 py-2 text-left transition-colors cursor-pointer ${
                  active
                    ? "border-[#00e5ff] bg-[#0c4a6e]/40 text-[#eaf6ff]"
                    : "border-[#1e3654] bg-[#132238] text-[#8ca8c4] hover:text-[#eaf6ff]"
                }`}
              >
                <span className="text-xs font-semibold text-[#eaf6ff]">{lang.label}</span>
                <span className="text-[11px] text-[#8ca8c4]">{lang.detail}</span>
              </button>
            );
          })}
        </div>
      </div>

      {/* Voice, Wake Word & Background Service */}
      <div className="rounded-2xl border border-[#1e3654] bg-[#0d1829] p-4">
        <h3 className="text-sm font-semibold text-[#00e5ff]">Voice, Wake Word & Service</h3>
        <div className="mt-3 space-y-3">
          <ToggleRow
            title='"Hey Baby" Wake Word'
            description='Listen continuously for "Hey Baby" in the browser or Android app.'
            checked={wakeWordEnabled}
            onChange={onToggleWakeWord}
          />
          <ToggleRow
            title="Auto-Speak Replies"
            description="Read Baby AI replies aloud using natural speech synthesis."
            checked={autoSpeakEnabled}
            onChange={onToggleAutoSpeak}
          />
          <ToggleRow
            title="Background Service Mode"
            description="Android ForegroundService keeps Baby AI accessible when minimized."
            checked={backgroundServiceEnabled}
            onChange={onToggleBackgroundService}
          />
          <ToggleRow
            title="Confirm Before Sending SMS"
            description="Require user confirmation before dispatching outgoing SMS replies."
            checked={confirmBeforeSendingSms}
            onChange={onToggleConfirmSms}
          />
        </div>

        <div className="mt-4 space-y-3">
          <div>
            <div className="flex justify-between text-xs">
              <span className="text-[#8ca8c4]">Speech Speed</span>
              <span className="font-mono tabular-nums text-[#00e5ff]">
                {speechRate.toFixed(2)}x
              </span>
            </div>
            <input
              type="range"
              min={0.7}
              max={1.4}
              step={0.05}
              value={speechRate}
              onChange={(e) => onSpeechRateChange(Number(e.target.value))}
              aria-label="Speech Speed"
              className="mt-1 w-full accent-[#00e5ff] cursor-pointer"
            />
          </div>
          <div>
            <div className="flex justify-between text-xs">
              <span className="text-[#8ca8c4]">Voice Pitch</span>
              <span className="font-mono tabular-nums text-[#00e5ff]">
                {speechPitch.toFixed(2)}x
              </span>
            </div>
            <input
              type="range"
              min={0.75}
              max={1.3}
              step={0.05}
              value={speechPitch}
              onChange={(e) => onSpeechPitchChange(Number(e.target.value))}
              aria-label="Voice Pitch"
              className="mt-1 w-full accent-[#00e5ff] cursor-pointer"
            />
          </div>
          <button
            type="button"
            onClick={onTestVoice}
            className="inline-flex min-h-[42px] w-full items-center justify-center gap-2 rounded-xl border border-[#00e5ff]/60 px-4 py-2 text-xs font-semibold text-[#00e5ff] hover:bg-[#00e5ff]/10 cursor-pointer"
          >
            <Volume2 size={15} />
            Test Voice Response
          </button>
        </div>
      </div>

      {/* Android Permissions */}
      <div className="rounded-2xl border border-[#1e3654] bg-[#0d1829] p-4">
        <div className="flex items-center gap-2">
          <ShieldCheck size={16} className="text-[#00e5ff]" />
          <h3 className="text-sm font-semibold text-[#00e5ff]">Android Permissions</h3>
        </div>
        <div className="mt-3 space-y-2">
          {(
            [
              { key: "microphone", label: "Microphone & Wake Word" },
              { key: "phone", label: "Phone Calling & End Call" },
              { key: "contacts", label: "Contacts Lookup" },
              { key: "sms", label: "SMS Read, Receive & Send" },
              { key: "notifications", label: "Foreground Service Notifications" },
            ] as const
          ).map((item) => (
            <ToggleRow
              key={item.key}
              title={item.label}
              checked={permissions[item.key]}
              onChange={() => onTogglePermission(item.key)}
            />
          ))}
        </div>
      </div>

      {/* Android Kotlin Source & APK Build Guide */}
      <div className="rounded-2xl border border-[#1e3654] bg-[#0d1829] p-4">
        <div className="flex items-center justify-between gap-2">
          <div className="flex items-center gap-2">
            <FileCode2 size={16} className="text-[#00e5ff]" />
            <h3 className="text-sm font-semibold text-[#00e5ff]">
              Android Kotlin Source & APK Guide
            </h3>
          </div>
          {currentFile && (
            <button
              type="button"
              onClick={handleCopy}
              className="inline-flex min-h-[34px] items-center gap-1.5 rounded-lg border border-[#1e3654] bg-[#132238] px-2.5 py-1 text-xs text-[#eaf6ff] hover:border-[#00e5ff]/60 cursor-pointer"
            >
              {copied ? <Check size={13} className="text-[#22c55e]" /> : <Copy size={13} />}
              {copied ? "Copied" : "Copy"}
            </button>
          )}
        </div>

        {apkFiles.length > 0 && (
          <>
            <select
              value={selectedFilePath}
              onChange={(e) => setSelectedFilePath(e.target.value)}
              aria-label="Select Android source file"
              className="mt-3 w-full rounded-xl border border-[#1e3654] bg-[#081020] px-3 py-2 text-xs font-mono text-[#eaf6ff] focus:border-[#00e5ff] focus:outline-none"
            >
              {apkFiles.map((f) => (
                <option key={f.path} value={f.path}>
                  {f.path}
                </option>
              ))}
            </select>
            <pre className="mt-3 max-h-64 overflow-auto rounded-xl border border-[#1e3654] bg-[#040812] p-3 font-mono text-[11px] leading-relaxed text-[#8ca8c4]">
              {currentFile?.content}
            </pre>
          </>
        )}
      </div>
    </div>
  );
}

function ToggleRow({
  title,
  description,
  checked,
  onChange,
}: {
  title: string;
  description?: string;
  checked: boolean;
  onChange: (next: boolean) => void;
}) {
  return (
    <div className="flex items-center justify-between gap-3 rounded-xl border border-[#1e3654] bg-[#132238] px-3.5 py-2.5">
      <div className="min-w-0">
        <p className="text-xs font-medium text-[#eaf6ff]">{title}</p>
        {description && <p className="text-[11px] text-[#8ca8c4]">{description}</p>}
      </div>
      <button
        type="button"
        role="switch"
        aria-checked={checked}
        aria-label={title}
        onClick={() => onChange(!checked)}
        className={`relative inline-flex h-6 w-11 shrink-0 items-center rounded-full transition-colors cursor-pointer ${
          checked ? "bg-[#00e5ff]" : "bg-[#1e3654]"
        }`}
      >
        <span
          className={`inline-block h-4 w-4 transform rounded-full bg-[#040812] transition-transform ${
            checked ? "translate-x-6" : "translate-x-1"
          }`}
        />
      </button>
    </div>
  );
}
