import { useState } from "react";
import {
  Bluetooth,
  Flashlight,
  Phone,
  PhoneOff,
  Search,
  Sparkles,
  Sun,
  Volume2,
  Wifi,
  ExternalLink,
  MessageSquareText,
  Send,
} from "lucide-react";
import type { AssistantLanguage, DeviceState, SmsItem } from "../types";

interface DeviceHubPanelProps {
  deviceState: DeviceState;
  language: AssistantLanguage;
  onUpdateDevice: (updater: (prev: DeviceState) => DeviceState) => void;
  onQuickActionNotice: (text: string) => void;
  onGenerateAiSmsReply: (sms: SmsItem) => Promise<string>;
}

export function DeviceHubPanel({
  deviceState,
  onUpdateDevice,
  onQuickActionNotice,
  onGenerateAiSmsReply,
}: DeviceHubPanelProps) {
  const [subTab, setSubTab] = useState<"controls" | "calls" | "messages">("controls");
  const [appQuery, setAppQuery] = useState("");
  const [dialInput, setDialInput] = useState("");
  const [draftReplies, setDraftReplies] = useState<Record<string, string>>({});
  const [draftingId, setDraftingId] = useState<string | null>(null);

  const filteredApps = deviceState.installedApps.filter((app) =>
    app.toLowerCase().includes(appQuery.trim().toLowerCase())
  );

  const handleCall = (target: string) => {
    const clean = target.trim();
    if (!clean) return;
    if (!deviceState.permissions.phone) {
      onQuickActionNotice("Phone permission is turned off. Enable it in Settings first.");
      return;
    }
    const match = deviceState.contacts.find(
      (c) =>
        c.name.toLowerCase().includes(clean.toLowerCase()) ||
        c.phoneNumber.replace(/\s+/g, "").includes(clean.replace(/\s+/g, ""))
    );
    const label = match ? `${match.name} (${match.phoneNumber})` : clean;
    onUpdateDevice((prev) => ({ ...prev, activeCall: label }));
    onQuickActionNotice(`Calling ${label}`);
  };

  const handleEndCall = () => {
    if (!deviceState.activeCall) {
      onQuickActionNotice("No active phone call to end.");
      return;
    }
    const ended = deviceState.activeCall;
    onUpdateDevice((prev) => ({ ...prev, activeCall: null }));
    onQuickActionNotice(`Ended call with ${ended}`);
  };

  const handleDraftReply = async (sms: SmsItem) => {
    setDraftingId(sms.id);
    try {
      const reply = await onGenerateAiSmsReply(sms);
      setDraftReplies((prev) => ({ ...prev, [sms.id]: reply }));
    } finally {
      setDraftingId(null);
    }
  };

  const handleSendReply = (sms: SmsItem) => {
    const text = (draftReplies[sms.id] ?? "").trim();
    if (!text) return;
    if (!deviceState.permissions.sms) {
      onQuickActionNotice("SMS permission is turned off. Enable it in Settings first.");
      return;
    }
    setDraftReplies((prev) => {
      const next = { ...prev };
      delete next[sms.id];
      return next;
    });
    onQuickActionNotice(`SMS reply sent to ${sms.displayName}: "${text}"`);
  };

  return (
    <div className="flex flex-col gap-4">
      {/* Active Call Banner */}
      {deviceState.activeCall && (
        <div className="flex items-center justify-between gap-3 rounded-xl border border-[#00e5ff]/50 bg-[#0c4a6e]/40 px-4 py-3">
          <div className="min-w-0">
            <p className="text-xs font-medium text-[#00e5ff]">Active Voice Call</p>
            <p className="truncate text-sm font-semibold text-[#eaf6ff]">
              {deviceState.activeCall}
            </p>
          </div>
          <button
            type="button"
            onClick={handleEndCall}
            className="inline-flex min-h-[40px] shrink-0 items-center gap-2 rounded-lg bg-[#ef4444] px-3.5 py-2 text-xs font-semibold text-white transition-colors hover:bg-[#dc2626] cursor-pointer whitespace-nowrap"
          >
            <PhoneOff size={15} />
            End Call
          </button>
        </div>
      )}

      {/* Segmented Sub-tabs */}
      <div className="grid grid-cols-3 gap-1 rounded-xl border border-[#1e3654] bg-[#081020] p-1">
        {(
          [
            { id: "controls", label: "Controls" },
            { id: "calls", label: "Calls" },
            { id: "messages", label: "Messages" },
          ] as const
        ).map((tab) => {
          const active = subTab === tab.id;
          return (
            <button
              key={tab.id}
              type="button"
              onClick={() => setSubTab(tab.id)}
              className={`min-h-[40px] rounded-lg px-3 py-2 text-xs font-semibold transition-colors cursor-pointer whitespace-nowrap ${
                active
                  ? "bg-[#00e5ff] text-[#040812]"
                  : "text-[#8ca8c4] hover:text-[#eaf6ff]"
              }`}
            >
              {tab.label}
            </button>
          );
        })}
      </div>

      {subTab === "controls" && (
        <div className="flex flex-col gap-4">
          <div className="rounded-2xl border border-[#1e3654] bg-[#0d1829] p-4">
            <h3 className="text-sm font-semibold text-[#eaf6ff]">Quick Device Controls</h3>
            <div className="mt-3 grid grid-cols-3 gap-2.5">
              <button
                type="button"
                onClick={() => {
                  const next = !deviceState.flashlightOn;
                  onUpdateDevice((p) => ({ ...p, flashlightOn: next }));
                  onQuickActionNotice(next ? "Flashlight turned on." : "Flashlight turned off.");
                }}
                className={`flex min-h-[72px] flex-col items-center justify-center gap-1.5 rounded-xl border p-2 text-xs font-medium transition-colors cursor-pointer ${
                  deviceState.flashlightOn
                    ? "border-[#00e5ff] bg-[#00e5ff] text-[#040812]"
                    : "border-[#1e3654] bg-[#132238] text-[#eaf6ff] hover:border-[#00e5ff]/60"
                }`}
              >
                <Flashlight size={18} />
                <span className="whitespace-nowrap">
                  {deviceState.flashlightOn ? "Torch On" : "Torch Off"}
                </span>
              </button>

              <button
                type="button"
                onClick={() => {
                  const next = !deviceState.wifiOn;
                  onUpdateDevice((p) => ({ ...p, wifiOn: next }));
                  onQuickActionNotice(next ? "Wi-Fi enabled." : "Wi-Fi disabled.");
                }}
                className={`flex min-h-[72px] flex-col items-center justify-center gap-1.5 rounded-xl border p-2 text-xs font-medium transition-colors cursor-pointer ${
                  deviceState.wifiOn
                    ? "border-[#00e5ff]/70 bg-[#0c4a6e]/40 text-[#eaf6ff]"
                    : "border-[#1e3654] bg-[#132238] text-[#8ca8c4]"
                }`}
              >
                <Wifi size={18} className={deviceState.wifiOn ? "text-[#00e5ff]" : ""} />
                <span className="whitespace-nowrap">Wi-Fi {deviceState.wifiOn ? "On" : "Off"}</span>
              </button>

              <button
                type="button"
                onClick={() => {
                  const next = !deviceState.bluetoothOn;
                  onUpdateDevice((p) => ({ ...p, bluetoothOn: next }));
                  onQuickActionNotice(next ? "Bluetooth enabled." : "Bluetooth disabled.");
                }}
                className={`flex min-h-[72px] flex-col items-center justify-center gap-1.5 rounded-xl border p-2 text-xs font-medium transition-colors cursor-pointer ${
                  deviceState.bluetoothOn
                    ? "border-[#00e5ff]/70 bg-[#0c4a6e]/40 text-[#eaf6ff]"
                    : "border-[#1e3654] bg-[#132238] text-[#8ca8c4]"
                }`}
              >
                <Bluetooth size={18} className={deviceState.bluetoothOn ? "text-[#00e5ff]" : ""} />
                <span className="whitespace-nowrap">
                  BT {deviceState.bluetoothOn ? "On" : "Off"}
                </span>
              </button>
            </div>

            <div className="mt-4 space-y-3">
              <div>
                <div className="flex items-center justify-between text-xs">
                  <span className="inline-flex items-center gap-1.5 text-[#8ca8c4]">
                    <Volume2 size={14} className="text-[#00e5ff]" />
                    Media Volume
                  </span>
                  <span className="font-mono tabular-nums font-medium text-[#00e5ff]">
                    {deviceState.volumePercent}%
                  </span>
                </div>
                <input
                  type="range"
                  min={0}
                  max={100}
                  value={deviceState.volumePercent}
                  onChange={(e) => {
                    const val = Number(e.target.value);
                    onUpdateDevice((p) => ({ ...p, volumePercent: val }));
                  }}
                  aria-label="Media Volume"
                  className="mt-1.5 w-full accent-[#00e5ff] cursor-pointer"
                />
              </div>

              <div>
                <div className="flex items-center justify-between text-xs">
                  <span className="inline-flex items-center gap-1.5 text-[#8ca8c4]">
                    <Sun size={14} className="text-[#00e5ff]" />
                    Screen Brightness
                  </span>
                  <span className="font-mono tabular-nums font-medium text-[#00e5ff]">
                    {deviceState.brightnessPercent}%
                  </span>
                </div>
                <input
                  type="range"
                  min={5}
                  max={100}
                  value={deviceState.brightnessPercent}
                  onChange={(e) => {
                    const val = Number(e.target.value);
                    onUpdateDevice((p) => ({ ...p, brightnessPercent: val }));
                  }}
                  aria-label="Screen Brightness"
                  className="mt-1.5 w-full accent-[#00e5ff] cursor-pointer"
                />
              </div>
            </div>
          </div>

          <div className="rounded-2xl border border-[#1e3654] bg-[#0d1829] p-4">
            <div className="flex items-center justify-between gap-2">
              <h3 className="text-sm font-semibold text-[#eaf6ff]">App Launcher</h3>
              {deviceState.openedApp && (
                <span className="text-xs text-[#38bdf8]">Last: {deviceState.openedApp}</span>
              )}
            </div>
            <div className="relative mt-2.5">
              <Search
                size={15}
                className="pointer-events-none absolute left-3 top-1/2 -translate-y-1/2 text-[#5d7996]"
              />
              <input
                type="text"
                value={appQuery}
                onChange={(e) => setAppQuery(e.target.value)}
                placeholder="Search installed apps..."
                className="w-full rounded-xl border border-[#1e3654] bg-[#081020] py-2.5 pl-9 pr-3 text-sm text-[#eaf6ff] placeholder:text-[#5d7996] focus:border-[#00e5ff] focus:outline-none"
              />
            </div>
            <div className="mt-3 grid grid-cols-2 gap-2">
              {filteredApps.map((app) => (
                <button
                  key={app}
                  type="button"
                  onClick={() => {
                    onUpdateDevice((p) => ({ ...p, openedApp: app }));
                    onQuickActionNotice(`Opened ${app}.`);
                  }}
                  className="flex min-h-[44px] items-center justify-between rounded-xl border border-[#1e3654] bg-[#132238] px-3 py-2 text-left text-xs font-medium text-[#eaf6ff] transition-colors hover:border-[#00e5ff]/60 cursor-pointer"
                >
                  <span className="truncate">{app}</span>
                  <ExternalLink size={13} className="shrink-0 text-[#00e5ff]" />
                </button>
              ))}
            </div>
          </div>
        </div>
      )}

      {subTab === "calls" && (
        <div className="flex flex-col gap-4">
          <div className="rounded-2xl border border-[#1e3654] bg-[#0d1829] p-4">
            <h3 className="text-sm font-semibold text-[#eaf6ff]">Voice & Quick Dialer</h3>
            <input
              type="text"
              value={dialInput}
              onChange={(e) => setDialInput(e.target.value)}
              placeholder="Contact name or phone number..."
              className="mt-2.5 w-full rounded-xl border border-[#1e3654] bg-[#081020] px-3 py-2.5 text-sm text-[#eaf6ff] placeholder:text-[#5d7996] focus:border-[#00e5ff] focus:outline-none"
            />
            <div className="mt-3 grid grid-cols-2 gap-2.5">
              <button
                type="button"
                onClick={() => handleCall(dialInput)}
                className="inline-flex min-h-[44px] items-center justify-center gap-2 rounded-xl bg-[#00e5ff] px-4 py-2 text-xs font-semibold text-[#040812] transition-colors hover:bg-[#38bdf8] cursor-pointer whitespace-nowrap"
              >
                <Phone size={15} />
                Call
              </button>
              <button
                type="button"
                onClick={handleEndCall}
                className="inline-flex min-h-[44px] items-center justify-center gap-2 rounded-xl border border-[#ef4444]/60 px-4 py-2 text-xs font-semibold text-[#ef4444] transition-colors hover:bg-[#ef4444]/10 cursor-pointer whitespace-nowrap"
              >
                <PhoneOff size={15} />
                End Call
              </button>
            </div>
          </div>

          <div className="rounded-2xl border border-[#1e3654] bg-[#0d1829] p-4">
            <h3 className="text-sm font-semibold text-[#eaf6ff]">
              Contacts ({deviceState.contacts.length})
            </h3>
            <div className="mt-3 flex flex-col gap-2">
              {deviceState.contacts.map((contact) => (
                <div
                  key={contact.phoneNumber}
                  className="flex items-center justify-between rounded-xl border border-[#1e3654] bg-[#132238] px-3.5 py-2.5"
                >
                  <div className="min-w-0">
                    <p className="truncate text-sm font-medium text-[#eaf6ff]">{contact.name}</p>
                    <p className="font-mono text-xs tabular-nums text-[#8ca8c4]">
                      {contact.phoneNumber}
                    </p>
                  </div>
                  <button
                    type="button"
                    onClick={() => handleCall(contact.name)}
                    aria-label={`Call ${contact.name}`}
                    className="inline-flex min-h-[40px] min-w-[40px] items-center justify-center rounded-lg border border-[#1e3654] bg-[#081020] text-[#00e5ff] hover:border-[#00e5ff] cursor-pointer"
                  >
                    <Phone size={15} />
                  </button>
                </div>
              ))}
            </div>
          </div>
        </div>
      )}

      {subTab === "messages" && (
        <div className="flex flex-col gap-3">
          {!deviceState.permissions.sms && (
            <div className="rounded-xl border border-[#ffb300]/50 bg-[#132238] p-3.5 text-xs text-[#eaf6ff]">
              SMS permission is currently off. Enable SMS permission in Settings to read or send
              replies.
            </div>
          )}

          {deviceState.smsInbox.map((sms) => {
            const draft = draftReplies[sms.id];
            const isDrafting = draftingId === sms.id;
            return (
              <div
                key={sms.id}
                className="rounded-2xl border border-[#1e3654] bg-[#0d1829] p-4"
              >
                <div className="flex items-center justify-between gap-2">
                  <span className="inline-flex items-center gap-1.5 text-sm font-semibold text-[#00e5ff]">
                    <MessageSquareText size={14} />
                    {sms.displayName}
                  </span>
                  <span className="font-mono text-xs tabular-nums text-[#5d7996]">
                    {sms.time}
                  </span>
                </div>
                <p className="mt-1.5 text-sm leading-relaxed text-[#eaf6ff]">{sms.body}</p>

                {draft === undefined ? (
                  <button
                    type="button"
                    disabled={isDrafting}
                    onClick={() => handleDraftReply(sms)}
                    className="mt-3 inline-flex min-h-[40px] items-center gap-2 rounded-xl border border-[#00e5ff]/60 px-3.5 py-2 text-xs font-semibold text-[#00e5ff] transition-colors hover:bg-[#00e5ff]/10 disabled:opacity-60 cursor-pointer whitespace-nowrap"
                  >
                    <Sparkles size={14} />
                    {isDrafting ? "Generating AI reply..." : "AI Draft Reply"}
                  </button>
                ) : (
                  <div className="mt-3 flex flex-col gap-2">
                    <textarea
                      rows={2}
                      value={draft}
                      onChange={(e) =>
                        setDraftReplies((prev) => ({ ...prev, [sms.id]: e.target.value }))
                      }
                      className="w-full rounded-xl border border-[#00e5ff]/50 bg-[#081020] p-2.5 text-sm text-[#eaf6ff] focus:border-[#00e5ff] focus:outline-none"
                    />
                    <div className="flex items-center gap-2">
                      <button
                        type="button"
                        onClick={() => handleDraftReply(sms)}
                        className="flex-1 min-h-[40px] rounded-xl border border-[#1e3654] px-3 py-2 text-xs font-medium text-[#eaf6ff] hover:border-[#00e5ff]/50 cursor-pointer"
                      >
                        Regenerate
                      </button>
                      <button
                        type="button"
                        onClick={() => handleSendReply(sms)}
                        className="flex-1 inline-flex min-h-[40px] items-center justify-center gap-1.5 rounded-xl bg-[#00e5ff] px-3 py-2 text-xs font-semibold text-[#040812] hover:bg-[#38bdf8] cursor-pointer"
                      >
                        <Send size={13} />
                        Send Reply
                      </button>
                    </div>
                  </div>
                )}
              </div>
            );
          })}
        </div>
      )}
    </div>
  );
}
