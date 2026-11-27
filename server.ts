import "dotenv/config";
import express from "express";
import fs from "fs";
import path from "path";
import { createServer as createViteServer } from "vite";
import {
  GoogleGenAI,
  Type,
  type Content,
  type FunctionDeclaration,
  type Part,
} from "@google/genai";

const PORT = 3000;

interface DeviceStatePayload {
  flashlightOn: boolean;
  volumePercent: number;
  brightnessPercent: number;
  wifiOn: boolean;
  bluetoothOn: boolean;
  activeCall: string | null;
  openedApp: string | null;
  contacts: Array<{ name: string; phoneNumber: string }>;
  smsInbox: Array<{ id: string; sender: string; displayName: string; body: string; time: string }>;
  installedApps: string[];
  permissions: {
    microphone: boolean;
    phone: boolean;
    sms: boolean;
    contacts: boolean;
    notifications: boolean;
  };
}

interface ChatRequestPayload {
  message?: string;
  history?: Array<{ role: "user" | "assistant"; content: string }>;
  language?: "auto" | "en" | "hi" | "sbp";
  confirmBeforeSendingSms?: boolean;
  deviceState?: DeviceStatePayload;
}

const getAiClient = (): GoogleGenAI | null => {
  const key = process.env.GEMINI_API_KEY?.trim();
  if (!key || key === "MY_GEMINI_API_KEY") {
    return null;
  }
  return new GoogleGenAI({
    apiKey: key,
    httpOptions: {
      headers: {
        "User-Agent": "aistudio-build",
      },
    },
  });
};

const deviceFunctionDeclarations: FunctionDeclaration[] = [
  {
    name: "make_phone_call",
    description: "Place a phone call to a contact name or phone number.",
    parameters: {
      type: Type.OBJECT,
      properties: {
        contact_or_number: {
          type: Type.STRING,
          description: "Contact name or phone number to call.",
        },
      },
      required: ["contact_or_number"],
    },
  },
  {
    name: "end_phone_call",
    description: "End the currently active phone call.",
    parameters: {
      type: Type.OBJECT,
      properties: {
        reason: {
          type: Type.STRING,
          description: "Optional brief note.",
        },
      },
    },
  },
  {
    name: "read_sms_messages",
    description: "Read recent incoming SMS messages from the phone inbox.",
    parameters: {
      type: Type.OBJECT,
      properties: {
        limit: {
          type: Type.INTEGER,
          description: "Number of recent SMS messages to read (1-10).",
        },
      },
    },
  },
  {
    name: "draft_or_send_sms",
    description: "Prepare an SMS draft or send an SMS reply to a contact or phone number.",
    parameters: {
      type: Type.OBJECT,
      properties: {
        recipient: {
          type: Type.STRING,
          description: "Recipient contact name or phone number.",
        },
        message: {
          type: Type.STRING,
          description: "Text message body.",
        },
        send_immediately: {
          type: Type.BOOLEAN,
          description: "True when the user explicitly requests sending immediately.",
        },
      },
      required: ["recipient", "message"],
    },
  },
  {
    name: "open_app",
    description: "Open an installed Android app by name (YouTube, WhatsApp, Camera, Chrome, etc.).",
    parameters: {
      type: Type.OBJECT,
      properties: {
        app_name: {
          type: Type.STRING,
          description: "Name of the app to launch.",
        },
      },
      required: ["app_name"],
    },
  },
  {
    name: "control_device_setting",
    description:
      "Adjust smartphone settings like flashlight, volume, brightness, Wi-Fi, Bluetooth, or system settings.",
    parameters: {
      type: Type.OBJECT,
      properties: {
        action: {
          type: Type.STRING,
          description:
            "One of: flashlight_on, flashlight_off, volume_up, volume_down, volume_mute, set_volume, set_brightness, wifi_on, wifi_off, bluetooth_on, bluetooth_off, open_settings",
        },
        value: {
          type: Type.INTEGER,
          description: "Numeric percentage (0-100) for volume or brightness.",
        },
      },
      required: ["action"],
    },
  },
  {
    name: "set_alarm_or_timer",
    description: "Set an alarm at a given hour/minute or a countdown timer in seconds.",
    parameters: {
      type: Type.OBJECT,
      properties: {
        kind: { type: Type.STRING, description: "Either 'alarm' or 'timer'." },
        hour: { type: Type.INTEGER, description: "Hour 0-23 for alarm." },
        minute: { type: Type.INTEGER, description: "Minute 0-59 for alarm." },
        seconds: { type: Type.INTEGER, description: "Duration in seconds for timer." },
        label: { type: Type.STRING, description: "Optional label." },
      },
      required: ["kind"],
    },
  },
];

function buildSystemInstruction(language: string): string {
  const now = new Date().toLocaleString("en-IN", { dateStyle: "full", timeStyle: "short" });
  const langRule =
    language === "hi"
      ? "Always respond in natural conversational Hindi (Devanagari, or Hinglish if the user uses Roman Hindi)."
      : language === "sbp"
        ? 'Always respond in authentic Sambalpuri (Kosli, Western Odisha dialect) using natural phrases like "Johar!", "Kaena helaa?", "Bhal achhe", "Muinn Baby AI aen", "Kari deuchhen". Keep it warm and easy to speak aloud.'
        : language === "en"
          ? "Always respond in crisp, natural English."
          : 'Automatically match the user language (English, Hindi, or Sambalpuri/Kosli). If the user writes or speaks Sambalpuri (like "Johar", "kaena karuchha", "kenta achha"), reply authentically in Sambalpuri.';

  return [
    "You are Baby AI, an intelligent Iron Man J.A.R.V.I.S.-inspired personal Android voice assistant.",
    `Current local date and time: ${now}.`,
    "Keep replies crisp, warm, and voice-friendly (2-4 concise sentences unless detailed depth is requested).",
    "Use Google Search whenever asked about current news, weather, live events, prices, or real-time facts.",
    "Use your Android device tools when asked to call, end a call, read/reply to SMS, open an app, toggle flashlight/Wi-Fi/Bluetooth, adjust volume/brightness, or set an alarm/timer.",
    "Respect Android permissions: if the required permission in deviceState.permissions is false, politely tell the user to allow it in Settings.",
    langRule,
  ].join("\n");
}

function executeDeviceTool(
  name: string,
  args: Record<string, unknown>,
  state: DeviceStatePayload,
  confirmBeforeSendingSms: boolean
): {
  payload: Record<string, unknown>;
  actionLabel?: string;
  pendingSms?: { recipient: string; message: string };
} {
  if (name === "make_phone_call") {
    const target = String(args.contact_or_number ?? "").trim();
    if (!state.permissions.phone) {
      return {
        payload: {
          success: false,
          message: "Phone call permission is not granted yet. Ask the user to enable Phone permission.",
        },
      };
    }
    const match = state.contacts.find(
      (c) =>
        c.name.toLowerCase().includes(target.toLowerCase()) ||
        c.phoneNumber.replace(/\s+/g, "").includes(target.replace(/\s+/g, ""))
    );
    const label = match ? `${match.name} (${match.phoneNumber})` : target;
    state.activeCall = label;
    return {
      payload: { success: true, message: `Calling ${label}.` },
      actionLabel: `Calling ${label}`,
    };
  }

  if (name === "end_phone_call") {
    if (!state.activeCall) {
      return { payload: { success: false, message: "No active phone call to end." } };
    }
    const prev = state.activeCall;
    state.activeCall = null;
    return {
      payload: { success: true, message: `Ended call with ${prev}.` },
      actionLabel: `Ended call (${prev})`,
    };
  }

  if (name === "read_sms_messages") {
    if (!state.permissions.sms) {
      return {
        payload: {
          count: 0,
          message: "SMS permission is not granted yet. Ask the user to enable SMS permission.",
        },
      };
    }
    const limit = Math.min(10, Math.max(1, Number(args.limit) || 5));
    const msgs = state.smsInbox.slice(0, limit);
    return {
      payload: { count: msgs.length, messages: msgs },
      actionLabel: `Read ${msgs.length} SMS messages`,
    };
  }

  if (name === "draft_or_send_sms") {
    const recipient = String(args.recipient ?? "").trim();
    const msg = String(args.message ?? "").trim();
    const sendNow = Boolean(args.send_immediately);
    if (!state.permissions.sms) {
      return {
        payload: {
          success: false,
          message: "SMS permission is not granted yet. Ask the user to enable SMS permission.",
        },
      };
    }
    if (sendNow && !confirmBeforeSendingSms) {
      return {
        payload: { success: true, message: `SMS sent to ${recipient}.` },
        actionLabel: `Sent SMS to ${recipient}`,
      };
    }
    return {
      payload: {
        status: "pending_confirmation",
        recipient,
        drafted_message: msg,
        note: "SMS draft prepared for user confirmation in the UI.",
      },
      actionLabel: `SMS draft for ${recipient}`,
      pendingSms: { recipient, message: msg },
    };
  }

  if (name === "open_app") {
    const appName = String(args.app_name ?? "").trim();
    const matched =
      state.installedApps.find((a) => a.toLowerCase() === appName.toLowerCase()) ??
      state.installedApps.find((a) => a.toLowerCase().includes(appName.toLowerCase())) ??
      appName;
    state.openedApp = matched;
    return {
      payload: { success: true, message: `Opened ${matched}.` },
      actionLabel: `Opened ${matched}`,
    };
  }

  if (name === "control_device_setting") {
    const action = String(args.action ?? "").toLowerCase();
    const value = Number(args.value ?? 50);
    let summary = "Updated device setting.";
    if (action === "flashlight_on") {
      state.flashlightOn = true;
      summary = "Flashlight turned on.";
    } else if (action === "flashlight_off") {
      state.flashlightOn = false;
      summary = "Flashlight turned off.";
    } else if (action === "volume_up") {
      state.volumePercent = Math.min(100, state.volumePercent + 15);
      summary = `Media volume increased to ${state.volumePercent}%.`;
    } else if (action === "volume_down") {
      state.volumePercent = Math.max(0, state.volumePercent - 15);
      summary = `Media volume decreased to ${state.volumePercent}%.`;
    } else if (action === "volume_mute") {
      state.volumePercent = 0;
      summary = "Media audio muted.";
    } else if (action === "set_volume") {
      state.volumePercent = Math.min(100, Math.max(0, value));
      summary = `Media volume set to ${state.volumePercent}%.`;
    } else if (action === "set_brightness") {
      state.brightnessPercent = Math.min(100, Math.max(5, value));
      summary = `Screen brightness set to ${state.brightnessPercent}%.`;
    } else if (action === "wifi_on") {
      state.wifiOn = true;
      summary = "Wi-Fi enabled.";
    } else if (action === "wifi_off") {
      state.wifiOn = false;
      summary = "Wi-Fi disabled.";
    } else if (action === "bluetooth_on") {
      state.bluetoothOn = true;
      summary = "Bluetooth enabled.";
    } else if (action === "bluetooth_off") {
      state.bluetoothOn = false;
      summary = "Bluetooth disabled.";
    } else {
      summary = `Opened ${action.replaceAll("_", " ")}.`;
    }
    return { payload: { success: true, message: summary }, actionLabel: summary };
  }

  if (name === "set_alarm_or_timer") {
    const kind = String(args.kind ?? "alarm").toLowerCase();
    const label = args.label ? ` (${String(args.label)})` : "";
    if (kind === "timer") {
      const secs = Math.max(1, Number(args.seconds) || 60);
      const summary = `Timer set for ${secs}s${label}.`;
      return { payload: { success: true, message: summary }, actionLabel: summary };
    }
    const hour = Math.min(23, Math.max(0, Number(args.hour) || 7));
    const minute = Math.min(59, Math.max(0, Number(args.minute) || 0));
    const formatted = `${String(hour).padStart(2, "0")}:${String(minute).padStart(2, "0")}`;
    const summary = `Alarm set for ${formatted}${label}.`;
    return { payload: { success: true, message: summary }, actionLabel: summary };
  }

  return { payload: { success: false, message: `Unknown tool: ${name}` } };
}

async function startServer() {
  const app = express();
  app.use(express.json({ limit: "1mb" }));

  app.get("/api/health", (_req, res) => {
    res.json({ ok: true, hasApiKey: Boolean(getAiClient()) });
  });

  app.post("/api/chat", async (req, res) => {
    const ai = getAiClient();
    if (!ai) {
      res.status(503).json({
        error:
          "GEMINI_API_KEY is not configured yet. Add GEMINI_API_KEY in AI Studio Settings > Secrets.",
      });
      return;
    }

    const body = (req.body ?? {}) as ChatRequestPayload;
    const message = (body.message ?? "").trim();
    if (!message) {
      res.status(400).json({ error: "Message is required." });
      return;
    }

    const language = body.language ?? "auto";
    const confirmBeforeSendingSms = body.confirmBeforeSendingSms ?? true;
    const deviceState: DeviceStatePayload = body.deviceState ?? {
      flashlightOn: false,
      volumePercent: 65,
      brightnessPercent: 75,
      wifiOn: true,
      bluetoothOn: true,
      activeCall: null,
      openedApp: null,
      contacts: [],
      smsInbox: [],
      installedApps: [],
      permissions: {
        microphone: true,
        phone: true,
        sms: true,
        contacts: true,
        notifications: true,
      },
    };

    const contents: Content[] = [
      ...(body.history ?? []).slice(-12).map((item) => ({
        role: item.role === "user" ? "user" : "model",
        parts: [{ text: item.content }],
      })),
      { role: "user", parts: [{ text: message }] },
    ];

    const executedActions: string[] = [];
    const collectedSources = new Map<string, { title: string; url: string }>();
    let pendingSms: { recipient: string; message: string } | undefined;

    try {
      const systemInstruction = buildSystemInstruction(language);
      let useHybrid = true;

      for (let step = 0; step < 4; step++) {
        let response;
        try {
          response = await ai.models.generateContent({
            model: "gemini-4-hydrogen",
            contents,
            config: {
              systemInstruction,
              tools: useHybrid
                ? [{ googleSearch: {} }, { functionDeclarations: deviceFunctionDeclarations }]
                : [{ functionDeclarations: deviceFunctionDeclarations }],
              ...(useHybrid ? { toolConfig: { includeServerSideToolInvocations: true } } : {}),
            },
          });
        } catch (err) {
          if (useHybrid) {
            useHybrid = false;
            response = await ai.models.generateContent({
              model: "gemini-4-hydrogen",
              contents,
              config: {
                systemInstruction,
                tools: [{ googleSearch: {} }],
              },
            });
          } else {
            throw err;
          }
        }

        const candidate = response.candidates?.[0];
        const chunks = candidate?.groundingMetadata?.groundingChunks;
        if (chunks) {
          for (const chunk of chunks) {
            const uri = chunk.web?.uri;
            if (uri) {
              collectedSources.set(uri, {
                title: chunk.web?.title || uri,
                url: uri,
              });
            }
          }
        }

        const calls = response.functionCalls;
        if (!calls || calls.length === 0) {
          const replyText =
            response.text?.trim() ||
            (executedActions.length > 0 ? executedActions.join(". ") : "Done.");
          res.json({
            replyText,
            sources: Array.from(collectedSources.values()),
            executedActions,
            pendingSms: pendingSms ?? null,
            deviceState,
          });
          return;
        }

        if (candidate?.content) {
          contents.push(candidate.content);
        }

        const responseParts: Part[] = [];
        for (const call of calls) {
          const outcome = executeDeviceTool(
            call.name ?? "",
            (call.args as Record<string, unknown>) ?? {},
            deviceState,
            confirmBeforeSendingSms
          );
          if (outcome.actionLabel) {
            executedActions.push(outcome.actionLabel);
          }
          if (outcome.pendingSms) {
            pendingSms = outcome.pendingSms;
          }
          responseParts.push({
            functionResponse: {
              id: call.id,
              name: call.name ?? "",
              response: outcome.payload,
            },
          });
        }
        contents.push({ role: "user", parts: responseParts });
      }

      res.json({
        replyText: executedActions.join(". ") || "Action completed.",
        sources: Array.from(collectedSources.values()),
        executedActions,
        pendingSms: pendingSms ?? null,
        deviceState,
      });
    } catch (error) {
      const msg = error instanceof Error ? error.message : "Failed to reach Gemini API.";
      res.status(500).json({ error: msg });
    }
  });

  app.post("/api/sms-reply", async (req, res) => {
    const ai = getAiClient();
    if (!ai) {
      res.status(503).json({
        error: "GEMINI_API_KEY is not configured yet. Set it in AI Studio Settings > Secrets.",
      });
      return;
    }

    const { senderName, incomingBody, language } = (req.body ?? {}) as {
      senderName?: string;
      incomingBody?: string;
      language?: string;
    };

    const langRule =
      language === "hi"
        ? "Reply naturally in Hindi."
        : language === "sbp"
          ? "Reply naturally in Sambalpuri (Kosli)."
          : language === "en"
            ? "Reply naturally in English."
            : "Match the language of the incoming message (English, Hindi, or Sambalpuri).";

    try {
      const response = await ai.models.generateContent({
        model: "gemini-4-hydrogen",
        contents: [
          `Draft a concise, polite 1-2 sentence SMS reply (plain text only, no quotes).`,
          `Sender: ${senderName ?? "Contact"}`,
          `Incoming message: "${incomingBody ?? ""}"`,
          langRule,
        ].join("\n"),
      });
      res.json({ reply: response.text?.trim() || "Got it, thanks!" });
    } catch (error) {
      const msg = error instanceof Error ? error.message : "Could not generate SMS reply.";
      res.status(500).json({ error: msg });
    }
  });

  app.get("/api/apk-files", (_req, res) => {
    const fileList = [
      "BUILD_APK.md",
      "app/src/main/AndroidManifest.xml",
      "app/src/main/java/com/example/MainActivity.kt",
      "app/src/main/java/com/example/BabyAiViewModel.kt",
      "app/src/main/java/com/example/data/remote/GeminiRepository.kt",
      "app/src/main/java/com/example/device/DeviceControlManager.kt",
      "app/src/main/java/com/example/device/VoiceAssistantManager.kt",
      "app/src/main/java/com/example/service/BabyAiForegroundService.kt",
      "app/src/main/java/com/example/ui/components/ArcReactorOrb.kt",
    ];
    const files = fileList
      .map((rel) => {
        const abs = path.resolve(process.cwd(), rel);
        if (!fs.existsSync(abs)) return null;
        return { path: rel, content: fs.readFileSync(abs, "utf-8") };
      })
      .filter((item): item is { path: string; content: string } => item !== null);
    res.json({ files });
  });

  if (process.env.NODE_ENV !== "production") {
    const vite = await createViteServer({
      server: { middlewareMode: true },
      appType: "spa",
    });
    app.use(vite.middlewares);
  } else {
    const distDir = path.resolve(process.cwd(), "dist");
    app.use(express.static(distDir));
    app.get("*", (_req, res) => {
      res.sendFile(path.join(distDir, "index.html"));
    });
  }

  app.listen(PORT, "0.0.0.0", () => {
    console.log(`Baby AI server listening on http://0.0.0.0:${PORT}`);
  });
}

startServer();
