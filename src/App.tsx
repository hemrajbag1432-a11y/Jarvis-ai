import { useCallback, useEffect, useRef, useState } from "react";
import {
  AudioWaveform,
  ExternalLink,
  Mic,
  Send,
  Settings,
  Smartphone,
  Sparkles,
  Square,
  Trash2,
  X,
} from "lucide-react";
import { ArcReactorOrb } from "./components/ArcReactorOrb";
import { DeviceHubPanel } from "./components/DeviceHubPanel";
import { SettingsAndApkPanel } from "./components/SettingsAndApkPanel";
import type {
  AssistantLanguage,
  ChatMessage,
  DevicePermissionsState,
  DeviceState,
  OrbState,
  PendingSms,
  SmsItem,
} from "./types";

interface SpeechRecognitionAlternativeLike {
  transcript: string;
}

interface SpeechRecognitionResultLike {
  isFinal: boolean;
  0: SpeechRecognitionAlternativeLike;
}

interface SpeechRecognitionEventLike {
  results: ArrayLike<SpeechRecognitionResultLike>;
}

interface SpeechRecognitionInstance {
  lang: string;
  interimResults: boolean;
  continuous: boolean;
  onresult: ((event: SpeechRecognitionEventLike) => void) | null;
  onerror: ((event: { error?: string }) => void) | null;
  onend: (() => void) | null;
  start: () => void;
  stop: () => void;
  abort: () => void;
}

type SpeechRecognitionCtor = new () => SpeechRecognitionInstance;

declare global {
  interface Window {
    SpeechRecognition?: SpeechRecognitionCtor;
    webkitSpeechRecognition?: SpeechRecognitionCtor;
  }
}

const INITIAL_DEVICE_STATE: DeviceState = {
  flashlightOn: false,
  volumePercent: 68,
  brightnessPercent: 80,
  wifiOn: true,
  bluetoothOn: true,
  activeCall: null,
  openedApp: null,
  contacts: [
    { name: "Mom", phoneNumber: "+91 98765 43210" },
    { name: "Rahul", phoneNumber: "+91 98201 11223" },
    { name: "Priya", phoneNumber: "+91 99110 44556" },
    { name: "Office Desk", phoneNumber: "+91 80 4123 9000" },
  ],
  smsInbox: [
    {
      id: "sms-1",
      sender: "+91 98765 43210",
      displayName: "Mom",
      body: "Dinner is ready at 8 PM. Call me when you leave.",
      time: "7:42 PM",
    },
    {
      id: "sms-2",
      sender: "+91 98201 11223",
      displayName: "Rahul",
      body: "Bhai, meeting shifted to 10:30 AM tomorrow. Confirm kar de.",
      time: "6:15 PM",
    },
    {
      id: "sms-3",
      sender: "+91 99110 44556",
      displayName: "Priya",
      body: "Johar! Aji Sambalpur re mausam kenta achhe?",
      time: "5:04 PM",
    },
  ],
  installedApps: [
    "YouTube",
    "WhatsApp",
    "Camera",
    "Chrome",
    "Maps",
    "Phone",
    "Messages",
    "Clock",
    "Spotify",
    "Settings",
  ],
  permissions: {
    microphone: true,
    phone: true,
    sms: true,
    contacts: true,
    notifications: true,
  },
};

const QUICK_PROMPTS: Record<AssistantLanguage, string[]> = {
  auto: [
    "Latest tech & India news today",
    "Read my recent SMS messages",
    "Turn on flashlight",
    "Johar! Sambalpuri re kaha, aji kenta achha?",
  ],
  en: [
    "Latest world news today",
    "Read my recent SMS messages",
    "Turn on flashlight",
    "Open YouTube",
  ],
  hi: [
    "आज के ताज़ा समाचार बताओ",
    "मेरे आखिरी मैसेज पढ़ो",
    "फ्लैशलाइट चालू करो",
    "यूट्यूब खोलो",
  ],
  sbp: [
    "Johar! Aji ra khabar kaha",
    "Mor last SMS padhi suna",
    "Torch jalaa",
    "YouTube khola",
  ],
};

function getSpeechLocale(language: AssistantLanguage): string {
  if (language === "hi") return "hi-IN";
  if (language === "sbp") return "hi-IN";
  return "en-IN";
}

function formatNow(): string {
  return new Date().toLocaleTimeString([], { hour: "2-digit", minute: "2-digit" });
}

export default function App() {
  const [mobileTab, setMobileTab] = useState<"assistant" | "device" | "settings">("assistant");
  const [desktopSideTab, setDesktopSideTab] = useState<"device" | "settings">("device");

  const [language, setLanguage] = useState<AssistantLanguage>("auto");
  const [wakeWordEnabled, setWakeWordEnabled] = useState(false);
  const [backgroundServiceEnabled, setBackgroundServiceEnabled] = useState(false);
  const [autoSpeakEnabled, setAutoSpeakEnabled] = useState(true);
  const [speechRate, setSpeechRate] = useState(1.0);
  const [speechPitch, setSpeechPitch] = useState(1.0);
  const [confirmBeforeSendingSms, setConfirmBeforeSendingSms] = useState(true);

  const [deviceState, setDeviceState] = useState<DeviceState>(INITIAL_DEVICE_STATE);
  const [messages, setMessages] = useState<ChatMessage[]>([]);
  const [inputText, setInputText] = useState("");
  const [isThinking, setIsThinking] = useState(false);
  const [isListening, setIsListening] = useState(false);
  const [isSpeaking, setIsSpeaking] = useState(false);
  const [audioLevel, setAudioLevel] = useState(0);
  const [partialTranscript, setPartialTranscript] = useState("");
  const [statusBanner, setStatusBanner] = useState<string | null>(null);
  const [pendingSms, setPendingSms] = useState<PendingSms | null>(null);

  const chatEndRef = useRef<HTMLDivElement | null>(null);
  const recognitionRef = useRef<SpeechRecognitionInstance | null>(null);
  const wakeRecognitionRef = useRef<SpeechRecognitionInstance | null>(null);
  const sendMessageRef = useRef<(text: string) => void>(() => {});

  useEffect(() => {
    chatEndRef.current?.scrollIntoView({ behavior: "smooth" });
  }, [messages.length, isThinking]);

  const speakText = useCallback(
    (text: string) => {
      if (typeof window === "undefined" || !("speechSynthesis" in window)) return;
      const clean = text.replace(/[*_`#]/g, "").replace(/https?:\/\/\S+/g, "").trim();
      if (!clean) return;

      window.speechSynthesis.cancel();
      const utterance = new SpeechSynthesisUtterance(clean);
      utterance.rate = speechRate;
      utterance.pitch = speechPitch;

      const hasDevanagari = /[\u0900-\u097F]/.test(clean);
      const hasOdia = /[\u0B00-\u0B7F]/.test(clean);
      utterance.lang =
        language === "hi" || hasDevanagari
          ? "hi-IN"
          : language === "sbp" || hasOdia
            ? "or-IN"
            : "en-IN";

      utterance.onstart = () => setIsSpeaking(true);
      utterance.onend = () => setIsSpeaking(false);
      utterance.onerror = () => setIsSpeaking(false);

      window.speechSynthesis.speak(utterance);
    },
    [language, speechPitch, speechRate]
  );

  const stopSpeaking = useCallback(() => {
    if (typeof window !== "undefined" && "speechSynthesis" in window) {
      window.speechSynthesis.cancel();
    }
    setIsSpeaking(false);
  }, []);

  const handleSendMessage = useCallback(
    async (rawText: string) => {
      const text = rawText.trim();
      if (!text || isThinking) return;

      const userMsg: ChatMessage = {
        id: `u-${Date.now()}`,
        role: "user",
        content: text,
        timestamp: formatNow(),
      };

      setMessages((prev) => [...prev, userMsg]);
      setIsThinking(true);
      setStatusBanner(null);

      try {
        const res = await fetch("/api/chat", {
          method: "POST",
          headers: { "Content-Type": "application/json" },
          body: JSON.stringify({
            message: text,
            history: messages.slice(-12).map((m) => ({ role: m.role, content: m.content })),
            language,
            confirmBeforeSendingSms,
            deviceState,
          }),
        });

        const data = (await res.json()) as {
          replyText?: string;
          sources?: Array<{ title: string; url: string }>;
          executedActions?: string[];
          pendingSms?: PendingSms | null;
          deviceState?: DeviceState;
          error?: string;
        };

        if (!res.ok) {
          throw new Error(data.error || `Request failed (${res.status})`);
        }

        if (data.deviceState) {
          setDeviceState(data.deviceState);
        }
        if (data.pendingSms) {
          setPendingSms(data.pendingSms);
        }

        const replyText = data.replyText || "Done.";
        const assistantMsg: ChatMessage = {
          id: `a-${Date.now()}`,
          role: "assistant",
          content: replyText,
          timestamp: formatNow(),
          sources: data.sources,
          executedActions: data.executedActions,
        };
        setMessages((prev) => [...prev, assistantMsg]);

        if (autoSpeakEnabled) {
          speakText(replyText);
        }
      } catch (err) {
        const errText = err instanceof Error ? err.message : "Unable to reach Baby AI.";
        setMessages((prev) => [
          ...prev,
          {
            id: `e-${Date.now()}`,
            role: "assistant",
            content: errText,
            timestamp: formatNow(),
            isError: true,
          },
        ]);
      } finally {
        setIsThinking(false);
      }
    },
    [
      autoSpeakEnabled,
      confirmBeforeSendingSms,
      deviceState,
      isThinking,
      language,
      messages,
      speakText,
    ]
  );

  useEffect(() => {
    sendMessageRef.current = (text: string) => {
      void handleSendMessage(text);
    };
  }, [handleSendMessage]);

  const stopDirectListening = useCallback(() => {
    try {
      recognitionRef.current?.stop();
    } catch {}
    recognitionRef.current = null;
    setIsListening(false);
    setAudioLevel(0);
    setPartialTranscript("");
  }, []);

  const startDirectListening = useCallback(() => {
    if (!deviceState.permissions.microphone) {
      setStatusBanner("Microphone permission is disabled. Enable it in Settings.");
      return;
    }
    const SpeechRec = window.SpeechRecognition || window.webkitSpeechRecognition;
    if (!SpeechRec) {
      setStatusBanner("Browser speech recognition is unavailable here. Type your command below.");
      return;
    }

    stopSpeaking();
    try {
      wakeRecognitionRef.current?.abort();
    } catch {}

    const rec = new SpeechRec();
    rec.lang = getSpeechLocale(language);
    rec.interimResults = true;
    rec.continuous = false;

    rec.onresult = (event) => {
      const results = event.results;
      const last = results[results.length - 1];
      const transcript = last?.[0]?.transcript?.trim() ?? "";
      setAudioLevel(0.65);
      if (last?.isFinal && transcript) {
        setPartialTranscript("");
        setIsListening(false);
        setAudioLevel(0);
        sendMessageRef.current(transcript);
      } else if (transcript) {
        setPartialTranscript(transcript);
      }
    };

    rec.onerror = (ev) => {
      setIsListening(false);
      setAudioLevel(0);
      setPartialTranscript("");
      if (ev.error && ev.error !== "aborted" && ev.error !== "no-speech") {
        setStatusBanner(`Voice input error: ${ev.error}`);
      }
    };

    rec.onend = () => {
      setIsListening(false);
      setAudioLevel(0);
    };

    recognitionRef.current = rec;
    setIsListening(true);
    setPartialTranscript("");
    setAudioLevel(0.35);
    rec.start();
  }, [deviceState.permissions.microphone, language, stopSpeaking]);

  // Continuous "Hey Baby" Wake Word Listener when enabled
  useEffect(() => {
    if (!wakeWordEnabled || isListening || isSpeaking || !deviceState.permissions.microphone) {
      try {
        wakeRecognitionRef.current?.abort();
      } catch {}
      wakeRecognitionRef.current = null;
      return;
    }

    const SpeechRec = window.SpeechRecognition || window.webkitSpeechRecognition;
    if (!SpeechRec) return;

    let cancelled = false;
    const startWake = () => {
      if (cancelled) return;
      const rec = new SpeechRec();
      rec.lang = getSpeechLocale(language);
      rec.interimResults = true;
      rec.continuous = true;

      rec.onresult = (event) => {
        const last = event.results[event.results.length - 1];
        const transcript = last?.[0]?.transcript?.trim() ?? "";
        const lower = transcript.toLowerCase();
        if (
          lower.includes("hey baby") ||
          lower.includes("ok baby") ||
          lower.includes("hi baby") ||
          lower.includes("हे बेबी")
        ) {
          const remainder = transcript
            .replace(/^(hey|hi|ok|okay)\s+baby\s*[,:-]?\s*/i, "")
            .replace(/^हे\s*बेबी\s*[,:-]?\s*/, "")
            .trim();
          setStatusBanner('Wake word "Hey Baby" detected');
          try {
            rec.stop();
          } catch {}
          if (remainder && last?.isFinal) {
            sendMessageRef.current(remainder);
          } else if (last?.isFinal) {
            startDirectListening();
          }
        }
      };

      rec.onend = () => {
        if (!cancelled) {
          setTimeout(startWake, 400);
        }
      };

      wakeRecognitionRef.current = rec;
      try {
        rec.start();
      } catch {}
    };

    startWake();
    return () => {
      cancelled = true;
      try {
        wakeRecognitionRef.current?.abort();
      } catch {}
      wakeRecognitionRef.current = null;
    };
  }, [
    deviceState.permissions.microphone,
    isListening,
    isSpeaking,
    language,
    startDirectListening,
    wakeWordEnabled,
  ]);

  const handleOrbClick = () => {
    if (isListening) {
      stopDirectListening();
    } else if (isSpeaking) {
      stopSpeaking();
    } else {
      startDirectListening();
    }
  };

  const orbState: OrbState = isThinking
    ? "thinking"
    : isListening
      ? "listening"
      : isSpeaking
        ? "speaking"
        : wakeWordEnabled
          ? "wake_standby"
          : "idle";

  const handleGenerateAiSmsReply = async (sms: SmsItem): Promise<string> => {
    const res = await fetch("/api/sms-reply", {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({
        senderName: sms.displayName,
        incomingBody: sms.body,
        language,
      }),
    });
    const data = (await res.json()) as { reply?: string; error?: string };
    if (!res.ok) {
      setStatusBanner(data.error || "Could not generate SMS reply.");
      return "Got it, thanks!";
    }
    return data.reply || "Got it, thanks!";
  };

  const handleTogglePermission = (key: keyof DevicePermissionsState) => {
    setDeviceState((prev) => ({
      ...prev,
      permissions: { ...prev.permissions, [key]: !prev.permissions[key] },
    }));
  };

  const handleTestVoice = () => {
    const sample =
      language === "hi"
        ? "नमस्ते, मैं बेबी एआई हूँ। बताइए, मैं आपकी क्या मदद कर सकती हूँ?"
        : language === "sbp"
          ? "Johar! Muinn Baby AI aen. Kaha, muinn tumar kaena sahajya kari parbi?"
          : "Hello! I am Baby AI, ready to assist with calls, messages, web search, and device control.";
    speakText(sample);
  };

  const navClick = (target: "assistant" | "device" | "settings") => {
    setMobileTab(target);
    if (target === "device") setDesktopSideTab("device");
    if (target === "settings") setDesktopSideTab("settings");
  };

  return (
    <div className="flex min-h-screen flex-col bg-[#040812] text-[#eaf6ff]">
      {/* 3-Zone Top Bar */}
      <header className="sticky top-0 z-30 border-b border-[#1e3654] bg-[#081020]/95 backdrop-blur-md">
        <div className="mx-auto flex max-w-7xl items-center justify-between gap-8 px-4 py-3 sm:px-6">
          <a
            href="#top"
            className="font-display text-lg font-bold tracking-tight text-[#eaf6ff] whitespace-nowrap shrink-0"
          >
            Baby AI
          </a>

          <nav className="hidden md:flex items-center gap-6 text-sm font-medium">
            <button
              type="button"
              onClick={() => navClick("assistant")}
              className={`whitespace-nowrap shrink-0 cursor-pointer transition-colors ${
                mobileTab === "assistant"
                  ? "text-[#00e5ff] underline underline-offset-8 decoration-2"
                  : "text-[#8ca8c4] hover:text-[#eaf6ff]"
              }`}
            >
              Assistant
            </button>
            <button
              type="button"
              onClick={() => navClick("device")}
              className={`whitespace-nowrap shrink-0 cursor-pointer transition-colors ${
                desktopSideTab === "device"
                  ? "text-[#00e5ff] underline underline-offset-8 decoration-2"
                  : "text-[#8ca8c4] hover:text-[#eaf6ff]"
              }`}
            >
              Device Hub
            </button>
            <button
              type="button"
              onClick={() => navClick("settings")}
              className={`whitespace-nowrap shrink-0 cursor-pointer transition-colors ${
                desktopSideTab === "settings"
                  ? "text-[#00e5ff] underline underline-offset-8 decoration-2"
                  : "text-[#8ca8c4] hover:text-[#eaf6ff]"
              }`}
            >
              Settings & APK
            </button>
          </nav>

          <button
            type="button"
            onClick={handleOrbClick}
            className={`inline-flex min-h-[40px] shrink-0 items-center gap-2 rounded-xl px-4 py-2 text-xs font-semibold transition-colors cursor-pointer whitespace-nowrap ${
              isListening
                ? "bg-[#ef4444] text-white"
                : isSpeaking
                  ? "bg-[#ffb300] text-[#040812]"
                  : "bg-[#00e5ff] text-[#040812] hover:bg-[#38bdf8]"
            }`}
          >
            {isListening ? (
              <>
                <AudioWaveform size={15} />
                Stop Listening
              </>
            ) : isSpeaking ? (
              <>
                <Square size={13} fill="currentColor" />
                Stop Speaking
              </>
            ) : (
              <>
                <Mic size={15} />
                Voice Command
              </>
            )}
          </button>
        </div>
      </header>

      {/* Main Responsive Workspace */}
      <main className="mx-auto grid w-full max-w-7xl flex-1 grid-cols-1 gap-6 px-4 py-5 pb-24 sm:px-6 lg:grid-cols-12 lg:pb-6">
        {/* Left / Primary Column: Jarvis Arc-Reactor HUD + Chat */}
        <section
          className={`flex flex-col rounded-2xl border border-[#1e3654] bg-[#081020] overflow-hidden lg:col-span-7 lg:h-[calc(100vh-112px)] ${
            mobileTab === "assistant" ? "flex" : "hidden lg:flex"
          }`}
        >
          {/* Sub-header */}
          <div className="flex items-center justify-between gap-4 border-b border-[#1e3654] px-4 py-3">
            <div className="flex items-center gap-2 text-xs text-[#8ca8c4]">
              <span className="font-medium text-[#eaf6ff]">Voice & AI Chat</span>
              <span aria-hidden="true">·</span>
              <span>
                {orbState === "listening"
                  ? "Listening"
                  : orbState === "thinking"
                    ? "Thinking"
                    : orbState === "speaking"
                      ? "Speaking"
                      : wakeWordEnabled
                        ? 'Wake word "Hey Baby" on'
                        : "Ready"}
              </span>
            </div>

            <div className="flex items-center gap-2">
              <select
                value={language}
                onChange={(e) => setLanguage(e.target.value as AssistantLanguage)}
                aria-label="Assistant language"
                className="rounded-lg border border-[#1e3654] bg-[#0d1829] px-2.5 py-1.5 text-xs font-medium text-[#eaf6ff] focus:border-[#00e5ff] focus:outline-none"
              >
                <option value="auto">Auto (EN / HI / SBP)</option>
                <option value="en">English</option>
                <option value="hi">हिन्दी (Hindi)</option>
                <option value="sbp">ସମ୍ବଲପୁରୀ (Sambalpuri)</option>
              </select>

              {messages.length > 0 && (
                <button
                  type="button"
                  onClick={() => setMessages([])}
                  aria-label="Clear chat"
                  className="inline-flex min-h-[34px] min-w-[34px] items-center justify-center rounded-lg border border-[#1e3654] text-[#8ca8c4] hover:text-[#eaf6ff] cursor-pointer"
                >
                  <Trash2 size={14} />
                </button>
              )}
            </div>
          </div>

          {statusBanner && (
            <div className="mx-4 mt-3 flex items-center justify-between gap-2 rounded-xl border border-[#1e3654] bg-[#132238] px-3.5 py-2 text-xs text-[#eaf6ff]">
              <span>{statusBanner}</span>
              <button
                type="button"
                onClick={() => setStatusBanner(null)}
                aria-label="Dismiss alert"
                className="text-[#8ca8c4] hover:text-[#eaf6ff] cursor-pointer"
              >
                <X size={14} />
              </button>
            </div>
          )}

          {/* Orb + Conversation Area */}
          {messages.length === 0 ? (
            <div className="flex flex-1 flex-col items-center justify-center px-5 py-8 text-center">
              <ArcReactorOrb
                orbState={orbState}
                audioLevel={audioLevel}
                size={196}
                onClick={handleOrbClick}
              />
              <h1 className="mt-5 font-display text-2xl font-semibold text-[#eaf6ff] text-balance">
                {partialTranscript
                  ? `"${partialTranscript}"`
                  : orbState === "listening"
                    ? "Listening... speak your command"
                    : orbState === "thinking"
                      ? "Processing with Baby AI..."
                      : wakeWordEnabled
                        ? 'Say "Hey Baby" or tap the orb'
                        : "Tap the orb or ask anything"}
              </h1>
              <p className="mt-1.5 text-sm text-[#8ca8c4]">
                English · हिन्दी · ସମ୍ବଲପୁରୀ · Calls, SMS, Device Control & Google Search
              </p>

              <div className="mt-6 grid w-full max-w-xl grid-cols-1 gap-2 sm:grid-cols-2">
                {QUICK_PROMPTS[language].map((prompt) => (
                  <button
                    key={prompt}
                    type="button"
                    onClick={() => void handleSendMessage(prompt)}
                    className="min-h-[44px] rounded-xl border border-[#1e3654] bg-[#0d1829] px-3.5 py-2.5 text-left text-xs font-medium text-[#eaf6ff] transition-colors hover:border-[#00e5ff]/70 cursor-pointer"
                  >
                    {prompt}
                  </button>
                ))}
              </div>
            </div>
          ) : (
            <div className="flex flex-1 flex-col overflow-hidden">
              {/* Compact Active Arc Reactor Header Strip */}
              <div className="mx-4 mt-3 flex items-center gap-3.5 rounded-xl border border-[#1e3654] bg-[#0d1829] px-3.5 py-2">
                <ArcReactorOrb
                  orbState={orbState}
                  audioLevel={audioLevel}
                  size={60}
                  onClick={handleOrbClick}
                />
                <div className="min-w-0 flex-1">
                  <p className="truncate text-sm font-medium text-[#eaf6ff]">
                    {partialTranscript
                      ? `"${partialTranscript}"`
                      : orbState === "listening"
                        ? "Listening now..."
                        : orbState === "thinking"
                          ? "Baby AI is thinking..."
                          : orbState === "speaking"
                            ? "Speaking reply..."
                            : wakeWordEnabled
                              ? 'Listening for "Hey Baby"'
                              : "Tap the orb to speak"}
                  </p>
                  <p className="truncate text-xs text-[#8ca8c4]">
                    Calls, SMS, Device Controls & Live Google Search
                  </p>
                </div>
              </div>

              {/* Scrollable Chat History */}
              <div className="flex-1 space-y-3 overflow-y-auto px-4 py-4">
                {messages.map((msg) => {
                  const isUser = msg.role === "user";
                  return (
                    <div
                      key={msg.id}
                      className={`flex ${isUser ? "justify-end" : "justify-start"}`}
                    >
                      <div
                        className={`max-w-[85%] rounded-2xl border px-3.5 py-2.5 text-sm ${
                          msg.isError
                            ? "border-[#ef4444] bg-[#ef4444]/15 text-[#eaf6ff]"
                            : isUser
                              ? "border-[#38bdf8]/40 bg-[#0c4a6e] text-[#eaf6ff]"
                              : "border-[#1e3654] bg-[#0d1829] text-[#eaf6ff]"
                        }`}
                      >
                        {msg.executedActions && msg.executedActions.length > 0 && (
                          <p className="mb-1 text-xs font-medium text-[#00e5ff]">
                            {msg.executedActions.join(" · ")}
                          </p>
                        )}

                        <p className="whitespace-pre-wrap leading-relaxed">{msg.content}</p>

                        {msg.sources && msg.sources.length > 0 && (
                          <div className="mt-2.5 border-t border-[#1e3654] pt-2">
                            <p className="text-[11px] font-medium text-[#38bdf8]">Web Sources</p>
                            <div className="mt-1 flex flex-col gap-1">
                              {msg.sources.slice(0, 4).map((src) => (
                                <a
                                  key={src.url}
                                  href={src.url}
                                  target="_blank"
                                  rel="noreferrer"
                                  className="inline-flex items-center gap-1.5 text-xs text-[#8ca8c4] hover:text-[#00e5ff] truncate"
                                >
                                  <ExternalLink size={12} className="shrink-0 text-[#00e5ff]" />
                                  <span className="truncate">{src.title}</span>
                                </a>
                              ))}
                            </div>
                          </div>
                        )}

                        <p className="mt-1.5 font-mono text-[10px] tabular-nums text-[#5d7996]">
                          {msg.timestamp}
                        </p>
                      </div>
                    </div>
                  );
                })}
                <div ref={chatEndRef} />
              </div>
            </div>
          )}

          {/* Pending SMS Confirmation */}
          {pendingSms && (
            <div className="mx-4 mb-2 rounded-xl border border-[#00e5ff] bg-[#132238] p-3">
              <p className="text-xs font-semibold text-[#00e5ff]">
                Confirm SMS to {pendingSms.recipient}
              </p>
              <textarea
                rows={2}
                value={pendingSms.message}
                onChange={(e) =>
                  setPendingSms((prev) => (prev ? { ...prev, message: e.target.value } : null))
                }
                className="mt-2 w-full rounded-lg border border-[#1e3654] bg-[#081020] p-2 text-xs text-[#eaf6ff] focus:border-[#00e5ff] focus:outline-none"
              />
              <div className="mt-2 flex justify-end gap-2">
                <button
                  type="button"
                  onClick={() => setPendingSms(null)}
                  className="rounded-lg px-3 py-1.5 text-xs text-[#8ca8c4] hover:text-[#eaf6ff] cursor-pointer"
                >
                  Cancel
                </button>
                <button
                  type="button"
                  onClick={() => {
                    const msg = pendingSms;
                    setPendingSms(null);
                    setStatusBanner(`SMS sent to ${msg.recipient}: "${msg.message}"`);
                  }}
                  className="rounded-lg bg-[#00e5ff] px-3.5 py-1.5 text-xs font-semibold text-[#040812] hover:bg-[#38bdf8] cursor-pointer"
                >
                  Send SMS
                </button>
              </div>
            </div>
          )}

          {/* Input Dock */}
          <form
            onSubmit={(e) => {
              e.preventDefault();
              const val = inputText;
              setInputText("");
              void handleSendMessage(val);
            }}
            className="flex items-center gap-2 border-t border-[#1e3654] bg-[#081020] p-3"
          >
            <input
              type="text"
              value={inputText}
              onChange={(e) => setInputText(e.target.value)}
              placeholder={
                language === "hi"
                  ? "बेबी एआई से पूछें..."
                  : language === "sbp"
                    ? "Baby AI ke puchha..."
                    : "Ask Baby AI or give a phone command..."
              }
              className="min-h-[46px] flex-1 rounded-xl border border-[#1e3654] bg-[#0d1829] px-3.5 text-sm text-[#eaf6ff] placeholder:text-[#5d7996] focus:border-[#00e5ff] focus:outline-none"
            />
            {inputText.trim() && (
              <button
                type="submit"
                disabled={isThinking}
                aria-label="Send message"
                className="inline-flex h-[46px] w-[46px] shrink-0 items-center justify-center rounded-xl bg-[#00e5ff] text-[#040812] transition-colors hover:bg-[#38bdf8] disabled:opacity-50 cursor-pointer"
              >
                <Send size={17} />
              </button>
            )}
            <button
              type="button"
              onClick={handleOrbClick}
              aria-label="Microphone"
              className={`inline-flex h-[46px] w-[46px] shrink-0 items-center justify-center rounded-full border transition-colors cursor-pointer ${
                isListening
                  ? "border-[#00e5ff] bg-[#00e5ff] text-[#040812]"
                  : isSpeaking
                    ? "border-[#ffb300] bg-[#ffb300] text-[#040812]"
                    : "border-[#00e5ff]/70 bg-[#132238] text-[#00e5ff] hover:bg-[#00e5ff]/15"
              }`}
            >
              {isListening ? (
                <AudioWaveform size={18} />
              ) : isSpeaking ? (
                <Square size={15} fill="currentColor" />
              ) : (
                <Mic size={18} />
              )}
            </button>
          </form>
        </section>

        {/* Right Column: Device Hub & Settings / Android APK Source */}
        <aside
          className={`flex flex-col gap-4 lg:col-span-5 lg:h-[calc(100vh-112px)] lg:overflow-y-auto ${
            mobileTab === "device" || mobileTab === "settings" ? "flex" : "hidden lg:flex"
          }`}
        >
          {/* Desktop side switcher */}
          <div className="hidden lg:grid grid-cols-2 gap-1 rounded-xl border border-[#1e3654] bg-[#081020] p-1">
            <button
              type="button"
              onClick={() => setDesktopSideTab("device")}
              className={`min-h-[40px] rounded-lg px-3 py-2 text-xs font-semibold transition-colors cursor-pointer ${
                desktopSideTab === "device"
                  ? "bg-[#132238] text-[#00e5ff]"
                  : "text-[#8ca8c4] hover:text-[#eaf6ff]"
              }`}
            >
              Device Hub
            </button>
            <button
              type="button"
              onClick={() => setDesktopSideTab("settings")}
              className={`min-h-[40px] rounded-lg px-3 py-2 text-xs font-semibold transition-colors cursor-pointer ${
                desktopSideTab === "settings"
                  ? "bg-[#132238] text-[#00e5ff]"
                  : "text-[#8ca8c4] hover:text-[#eaf6ff]"
              }`}
            >
              Settings & APK Source
            </button>
          </div>

          {(mobileTab === "device" || (mobileTab === "assistant" && desktopSideTab === "device")) && (
            <DeviceHubPanel
              deviceState={deviceState}
              language={language}
              onUpdateDevice={setDeviceState}
              onQuickActionNotice={(txt) => setStatusBanner(txt)}
              onGenerateAiSmsReply={handleGenerateAiSmsReply}
            />
          )}

          {(mobileTab === "settings" ||
            (mobileTab === "assistant" && desktopSideTab === "settings")) && (
            <SettingsAndApkPanel
              language={language}
              wakeWordEnabled={wakeWordEnabled}
              backgroundServiceEnabled={backgroundServiceEnabled}
              autoSpeakEnabled={autoSpeakEnabled}
              speechRate={speechRate}
              speechPitch={speechPitch}
              confirmBeforeSendingSms={confirmBeforeSendingSms}
              permissions={deviceState.permissions}
              onLanguageChange={setLanguage}
              onToggleWakeWord={setWakeWordEnabled}
              onToggleBackgroundService={setBackgroundServiceEnabled}
              onToggleAutoSpeak={setAutoSpeakEnabled}
              onSpeechRateChange={setSpeechRate}
              onSpeechPitchChange={setSpeechPitch}
              onToggleConfirmSms={setConfirmBeforeSendingSms}
              onTogglePermission={handleTogglePermission}
              onTestVoice={handleTestVoice}
            />
          )}
        </aside>
      </main>

      {/* Mobile Bottom Thumb Navigation */}
      <nav className="fixed bottom-0 left-0 right-0 z-40 grid h-16 grid-cols-3 border-t border-[#1e3654] bg-[#081020]/95 backdrop-blur-md md:hidden">
        <button
          type="button"
          onClick={() => navClick("assistant")}
          className={`flex flex-col items-center justify-center gap-1 text-[11px] font-medium cursor-pointer ${
            mobileTab === "assistant" ? "text-[#00e5ff]" : "text-[#8ca8c4]"
          }`}
        >
          <Sparkles size={19} />
          <span>Assistant</span>
        </button>
        <button
          type="button"
          onClick={() => navClick("device")}
          className={`flex flex-col items-center justify-center gap-1 text-[11px] font-medium cursor-pointer ${
            mobileTab === "device" ? "text-[#00e5ff]" : "text-[#8ca8c4]"
          }`}
        >
          <Smartphone size={19} />
          <span>Device Hub</span>
        </button>
        <button
          type="button"
          onClick={() => navClick("settings")}
          className={`flex flex-col items-center justify-center gap-1 text-[11px] font-medium cursor-pointer ${
            mobileTab === "settings" ? "text-[#00e5ff]" : "text-[#8ca8c4]"
          }`}
        >
          <Settings size={19} />
          <span>Settings</span>
        </button>
      </nav>
    </div>
  );
}
