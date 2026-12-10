import { useEffect, useRef, useState } from "react";
import {
  ArrowDown,
  ArrowRight,
  ArrowUpRight,
  CalendarDays,
  ChevronDown,
  CircleHelp,
  Command,
  FileText,
  Flag,
  LockKeyhole,
  LogOut,
  Menu,
  MessageSquareText,
  Plus,
  Send,
  ShieldCheck,
  Sparkles,
  Target,
  X,
} from "lucide-react";

const API_BASE_URL = import.meta.env.VITE_API_BASE_URL || "";

const suggestions = [
  {
    icon: Target,
    label: "Help me prioritize",
    prompt: "What should I prioritize this week?",
    tone: "violet",
  },
  {
    icon: CalendarDays,
    label: "Upcoming deadlines",
    prompt: "Summarize my upcoming deadlines",
    tone: "blue",
  },
  {
    icon: Flag,
    label: "Find blockers",
    prompt: "Analyze my current blockers",
    tone: "orange",
  },
];

function formatTime(date) {
  return new Intl.DateTimeFormat("en", {
    hour: "numeric",
    minute: "2-digit",
  }).format(date);
}

async function readError(response) {
  try {
    const body = await response.json();
    return body.message || body.detail || `Request failed (${response.status}).`;
  } catch {
    return `Request failed (${response.status}).`;
  }
}

function BrandMark({ compact = false }) {
  return (
    <div className="flex items-center gap-3">
      <div className="grid h-10 w-10 place-items-center rounded-[14px] bg-brand-600 text-white shadow-lg shadow-brand-600/20">
        <Sparkles size={20} strokeWidth={2.2} />
      </div>
      {!compact && (
        <div>
          <div className="text-[15px] font-bold tracking-[-0.03em] text-white">
            taskflow<span className="text-indigo-300">.</span>
          </div>
          <div className="mt-0.5 text-[10px] font-semibold uppercase tracking-[0.16em] text-slate-400">
            AI workspace
          </div>
        </div>
      )}
    </div>
  );
}

function LoginScreen({ onLogin, busy, error }) {
  const [userId, setUserId] = useState("1001");

  function submit(event) {
    event.preventDefault();
    onLogin(userId);
  }

  return (
    <main className="min-h-screen bg-[#f7f8fc]">
      <div className="grid min-h-screen lg:grid-cols-[1.05fr_0.95fr]">
        <section className="relative hidden overflow-hidden bg-[#151b2d] px-12 py-10 lg:flex lg:flex-col lg:justify-between xl:px-20">
          <div className="absolute -right-36 -top-32 h-[440px] w-[440px] rounded-full border border-white/[0.06]" />
          <div className="absolute -right-20 -top-16 h-[310px] w-[310px] rounded-full border border-white/[0.08]" />
          <div className="absolute -bottom-48 -left-24 h-[460px] w-[460px] rounded-full border border-white/[0.06]" />
          <div className="absolute inset-0 opacity-[0.13] [background:radial-gradient(circle_at_78%_22%,#6878f5,transparent_34%)]" />

          <BrandMark />

          <div className="relative z-10 max-w-xl pb-10">
            <div className="mb-6 inline-flex items-center gap-2 rounded-full border border-indigo-300/20 bg-indigo-300/[0.08] px-3 py-1.5 text-xs font-medium text-indigo-200">
              <span className="h-1.5 w-1.5 rounded-full bg-emerald-400" />
              Your work, with a little more clarity
            </div>
            <h1 className="text-5xl font-semibold leading-[1.12] tracking-[-0.045em] text-white xl:text-[60px]">
              Make space for
              <span className="block bg-gradient-to-r from-indigo-300 to-sky-200 bg-clip-text text-transparent">
                meaningful work.
              </span>
            </h1>
            <p className="mt-6 max-w-md text-[16px] leading-7 text-slate-400">
              Get a clearer view of your tasks, uncover what’s holding work
              back, and decide what deserves your focus next.
            </p>

            <div className="mt-10 flex items-center gap-4 rounded-2xl border border-white/[0.08] bg-white/[0.04] p-4">
              <div className="grid h-11 w-11 shrink-0 place-items-center rounded-xl bg-indigo-400/15 text-indigo-200">
                <ShieldCheck size={20} />
              </div>
              <div>
                <p className="text-sm font-semibold text-slate-100">
                  Private by design
                </p>
                <p className="mt-1 text-xs leading-5 text-slate-400">
                  Your chats are tied to your account and protected by secure
                  authentication.
                </p>
              </div>
            </div>
          </div>

          <p className="relative z-10 text-xs text-slate-500">
            Thoughtful planning starts with a good question.
          </p>
        </section>

        <section className="flex items-center justify-center px-6 py-12 sm:px-10">
          <div className="w-full max-w-[410px]">
            <div className="mb-12 flex items-center gap-3 lg:hidden">
              <div className="grid h-10 w-10 place-items-center rounded-[14px] bg-brand-600 text-white">
                <Sparkles size={20} />
              </div>
              <span className="text-lg font-bold tracking-tight">
                taskflow<span className="text-brand-600">.</span>
              </span>
            </div>

            <div className="mb-8">
              <div className="mb-5 grid h-12 w-12 place-items-center rounded-2xl bg-brand-50 text-brand-600">
                <LockKeyhole size={21} />
              </div>
              <p className="text-sm font-semibold text-brand-600">
                Welcome to taskflow AI
              </p>
              <h2 className="mt-2 text-[32px] font-semibold tracking-[-0.04em] text-ink">
                Sign in to your workspace
              </h2>
              <p className="mt-2 text-sm leading-6 text-muted">
                Use a development user ID to get a signed access token and
                start chatting.
              </p>
            </div>

            <form onSubmit={submit} className="space-y-5">
              <label className="block">
                <span className="mb-2 block text-sm font-semibold text-slate-700">
                  User ID
                </span>
                <input
                  type="number"
                  min="1"
                  step="1"
                  required
                  value={userId}
                  onChange={(event) => setUserId(event.target.value)}
                  className="h-12 w-full rounded-xl border border-slate-200 bg-white px-4 text-sm text-ink shadow-sm transition placeholder:text-slate-400 hover:border-slate-300 focus:border-brand-500 focus:outline-none focus:ring-4 focus:ring-brand-500/10"
                  placeholder="For example, 1001"
                />
              </label>

              {error && (
                <div
                  role="alert"
                  className="rounded-xl border border-rose-200 bg-rose-50 px-4 py-3 text-sm leading-5 text-rose-700"
                >
                  {error}
                </div>
              )}

              <button
                type="submit"
                disabled={busy || !userId}
                className="flex h-12 w-full items-center justify-center gap-2 rounded-xl bg-brand-600 px-4 text-sm font-semibold text-white shadow-lg shadow-brand-600/20 transition hover:bg-brand-700 disabled:cursor-not-allowed disabled:opacity-60"
              >
                {busy ? "Signing in..." : "Continue to workspace"}
                {!busy && <ArrowRight size={17} />}
              </button>
            </form>

            <div className="mt-7 flex items-start gap-3 rounded-xl bg-slate-100/80 p-4">
              <CircleHelp size={17} className="mt-0.5 shrink-0 text-slate-500" />
              <p className="text-xs leading-5 text-slate-500">
                This demo uses the development-only mock login endpoint. The
                backend must be running with{" "}
                <code className="rounded bg-white px-1 py-0.5 text-[11px] text-slate-700">
                  MOCK_LOGIN_ENABLED=true
                </code>
                .
              </p>
            </div>
            <p className="mt-8 text-center text-xs text-slate-400">
              Secure GenAI task assistant · JWT protected
            </p>
          </div>
        </section>
      </div>
    </main>
  );
}

function Sidebar({ userId, onNewChat, onLogout, open, onClose }) {
  return (
    <>
      {open && (
        <button
          type="button"
          aria-label="Close navigation"
          onClick={onClose}
          className="fixed inset-0 z-30 bg-slate-950/40 lg:hidden"
        />
      )}
      <aside
        className={`fixed inset-y-0 left-0 z-40 flex w-[264px] shrink-0 flex-col bg-[#151b2d] px-5 py-5 text-slate-300 transition-transform duration-200 lg:static lg:z-auto lg:translate-x-0 ${
          open ? "translate-x-0" : "-translate-x-full"
        }`}
      >
        <div className="flex items-center justify-between">
          <BrandMark />
          <button
            type="button"
            onClick={onClose}
            className="rounded-lg p-2 text-slate-400 hover:bg-white/10 hover:text-white lg:hidden"
            aria-label="Close menu"
          >
            <X size={18} />
          </button>
        </div>

        <button
          type="button"
          onClick={onNewChat}
          className="mt-10 flex h-11 items-center justify-center gap-2 rounded-xl bg-brand-600 text-sm font-semibold text-white shadow-lg shadow-brand-600/20 transition hover:bg-brand-500"
        >
          <Plus size={17} />
          New conversation
        </button>

        <div className="mt-9">
          <p className="mb-3 px-2 text-[10px] font-bold uppercase tracking-[0.16em] text-slate-500">
            Workspace
          </p>
          <div className="flex items-center gap-3 rounded-xl bg-white/[0.08] px-3 py-3 text-sm font-medium text-white">
            <MessageSquareText size={17} className="text-indigo-300" />
            AI assistant
            <span className="ml-auto h-1.5 w-1.5 rounded-full bg-emerald-400" />
          </div>
        </div>

        <div className="mt-9 flex items-center justify-between px-2">
          <p className="text-[10px] font-bold uppercase tracking-[0.16em] text-slate-500">
            Recent
          </p>
          <ChevronDown size={14} className="text-slate-500" />
        </div>
        <div className="mt-3 rounded-xl border border-dashed border-white/10 px-3 py-4 text-xs leading-5 text-slate-500">
          Your conversation will appear here while you’re chatting.
        </div>

        <div className="mt-auto">
          <div className="mb-4 flex items-center gap-3 rounded-xl border border-white/[0.08] bg-white/[0.04] p-3">
            <div className="grid h-9 w-9 place-items-center rounded-full bg-gradient-to-br from-indigo-400 to-sky-300 text-xs font-bold text-white">
              {String(userId).slice(0, 2)}
            </div>
            <div className="min-w-0 flex-1">
              <p className="truncate text-sm font-semibold text-white">
                User {userId}
              </p>
              <p className="mt-0.5 text-[11px] text-slate-500">
                Signed in · Demo account
              </p>
            </div>
            <button
              type="button"
              onClick={onLogout}
              aria-label="Sign out"
              title="Sign out"
              className="rounded-lg p-2 text-slate-400 transition hover:bg-white/10 hover:text-white"
            >
              <LogOut size={16} />
            </button>
          </div>
          <div className="flex items-center gap-2 px-2 text-[11px] text-slate-500">
            <ShieldCheck size={14} />
            End-to-end authenticated
          </div>
        </div>
      </aside>
    </>
  );
}

function WelcomePanel({ onSuggestion }) {
  return (
    <div className="mx-auto flex w-full max-w-[790px] flex-col items-center px-5 pb-10 pt-10 text-center sm:px-8 sm:pt-14">
      <div className="relative mb-7">
        <div className="absolute inset-0 scale-150 rounded-full bg-brand-100/70 blur-2xl" />
        <div className="relative grid h-[68px] w-[68px] place-items-center rounded-[22px] bg-gradient-to-br from-brand-600 to-[#8794ff] text-white shadow-xl shadow-brand-600/25">
          <Sparkles size={28} />
        </div>
      </div>
      <p className="text-xs font-bold uppercase tracking-[0.18em] text-brand-600">
        Your planning companion
      </p>
      <h1 className="mt-3 text-3xl font-semibold tracking-[-0.045em] text-ink sm:text-[40px]">
        What’s on your mind?
      </h1>
      <p className="mt-3 max-w-lg text-sm leading-6 text-muted sm:text-[15px]">
        Ask about priorities, deadlines, or blockers. I’ll help you turn the
        moving pieces into a clear next step.
      </p>

      <div className="mt-9 grid w-full gap-3 sm:grid-cols-3">
        {suggestions.map((item) => {
          const Icon = item.icon;
          const colorClasses = {
            violet: "bg-violet-50 text-violet-600",
            blue: "bg-sky-50 text-sky-600",
            orange: "bg-orange-50 text-orange-600",
          };
          return (
            <button
              key={item.label}
              type="button"
              onClick={() => onSuggestion(item.prompt)}
              className="group rounded-2xl border border-slate-200/80 bg-white p-4 text-left shadow-sm transition hover:-translate-y-0.5 hover:border-brand-100 hover:shadow-soft"
            >
              <div
                className={`mb-4 grid h-9 w-9 place-items-center rounded-xl ${colorClasses[item.tone]}`}
              >
                <Icon size={17} />
              </div>
              <div className="flex items-center justify-between gap-2">
                <span className="text-xs font-semibold text-slate-700">
                  {item.label}
                </span>
                <ArrowUpRight
                  size={15}
                  className="text-slate-300 transition group-hover:text-brand-600"
                />
              </div>
            </button>
          );
        })}
      </div>

      <div className="mt-8 flex items-center gap-2 text-[11px] text-slate-400">
        <Command size={13} />
        Your conversations are private to your account
      </div>
    </div>
  );
}

function MessageBubble({ message }) {
  const isUser = message.role === "user";
  return (
    <article
      className={`flex gap-3 sm:gap-4 ${isUser ? "flex-row-reverse" : ""} animate-rise-in`}
    >
      <div
        className={`mt-0.5 grid h-9 w-9 shrink-0 place-items-center rounded-xl ${
          isUser
            ? "bg-slate-200 text-slate-600"
            : "bg-brand-600 text-white shadow-md shadow-brand-600/15"
        }`}
      >
        {isUser ? <span className="text-[11px] font-bold">You</span> : <Sparkles size={17} />}
      </div>
      <div className={`max-w-[min(82%,640px)] ${isUser ? "text-right" : ""}`}>
        <div
          className={`mb-1.5 flex items-center gap-2 text-[11px] font-semibold text-slate-500 ${
            isUser ? "justify-end" : ""
          }`}
        >
          {isUser ? "You" : "Taskflow AI"}
          <span className="font-normal text-slate-400">{message.time}</span>
        </div>
        <div
          className={`inline-block rounded-2xl px-4 py-3 text-left text-sm leading-6 ${
            isUser
              ? "rounded-tr-md bg-brand-600 text-white shadow-md shadow-brand-600/10"
              : "rounded-tl-md border border-slate-200/80 bg-white text-slate-700 shadow-sm"
          }`}
        >
          <p className="whitespace-pre-wrap">{message.content}</p>
          {!isUser && message.citations?.length > 0 && (
            <div className="mt-4 border-t border-slate-100 pt-3">
              <p className="mb-2 flex items-center gap-1.5 text-[10px] font-bold uppercase tracking-[0.12em] text-slate-400">
                <FileText size={12} />
                Sources
              </p>
              <div className="space-y-2">
                {message.citations.map((citation, index) => (
                  <div
                    key={`${citation.source}-${index}`}
                    className="rounded-lg bg-slate-50 px-3 py-2"
                  >
                    <p className="text-[11px] font-semibold text-brand-700">
                      {citation.source}
                    </p>
                    <p className="mt-0.5 text-xs leading-5 text-slate-500">
                      {citation.snippet}
                    </p>
                  </div>
                ))}
              </div>
            </div>
          )}
          {!isUser && Number.isInteger(message.tokensUsed) && (
            <p className="mt-3 text-[10px] text-slate-400">
              {message.tokensUsed} tokens
            </p>
          )}
        </div>
      </div>
    </article>
  );
}

function ChatPanel({
  token,
  sessionId,
  setSessionId,
  onLogout,
  userId,
}) {
  const [messages, setMessages] = useState([]);
  const [query, setQuery] = useState("");
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState("");
  const [menuOpen, setMenuOpen] = useState(false);
  const [showScrollButton, setShowScrollButton] = useState(false);
  const listRef = useRef(null);
  const bottomRef = useRef(null);
  const textareaRef = useRef(null);

  useEffect(() => {
    bottomRef.current?.scrollIntoView({ behavior: "smooth", block: "end" });
  }, [messages, busy]);

  useEffect(() => {
    const list = listRef.current;
    if (!list) return undefined;
    const updateScrollButton = () => {
      setShowScrollButton(
        list.scrollHeight - list.scrollTop - list.clientHeight > 160,
      );
    };
    list.addEventListener("scroll", updateScrollButton);
    return () => list.removeEventListener("scroll", updateScrollButton);
  }, []);

  function newChat() {
    if (busy) return;
    setMessages([]);
    setSessionId("");
    setQuery("");
    setError("");
    setMenuOpen(false);
    textareaRef.current?.focus();
  }

  async function sendMessage(value = query) {
    const trimmed = value.trim();
    if (!trimmed || busy) return;

    const userMessage = {
      id: `${Date.now()}-user`,
      role: "user",
      content: trimmed,
      time: formatTime(new Date()),
    };
    setMessages((current) => [...current, userMessage]);
    setQuery("");
    setError("");
    setBusy(true);

    try {
      const response = await fetch(`${API_BASE_URL}/api/ai/chat`, {
        method: "POST",
        headers: {
          Authorization: `Bearer ${token}`,
          "Content-Type": "application/json",
        },
        body: JSON.stringify({
          sessionId: sessionId || null,
          query: trimmed,
        }),
      });

      if (!response.ok) {
        throw new Error(await readError(response));
      }

      const data = await response.json();
      setSessionId(data.sessionId);
      setMessages((current) => [
        ...current,
        {
          id: `${Date.now()}-assistant`,
          role: "assistant",
          content: data.answer,
          citations: data.citations || [],
          tokensUsed: data.tokensUsed,
          time: formatTime(new Date()),
        },
      ]);
    } catch (requestError) {
      setError(
        requestError.message ||
          "Could not reach the assistant. Check that the backend and GenAI service are running.",
      );
    } finally {
      setBusy(false);
      textareaRef.current?.focus();
    }
  }

  function onComposerKeyDown(event) {
    if (event.key === "Enter" && !event.shiftKey) {
      event.preventDefault();
      sendMessage();
    }
  }

  return (
    <div className="flex min-h-screen min-w-0 flex-1 overflow-hidden">
      <Sidebar
        userId={userId}
        onNewChat={newChat}
        onLogout={onLogout}
        open={menuOpen}
        onClose={() => setMenuOpen(false)}
      />
      <div className="flex min-w-0 flex-1 flex-col overflow-hidden">
        <header className="flex h-[72px] shrink-0 items-center justify-between border-b border-slate-200/80 bg-white/90 px-4 backdrop-blur sm:px-7">
        <div className="flex items-center gap-3">
          <button
            type="button"
            onClick={() => setMenuOpen(true)}
            className="rounded-lg p-2 text-slate-500 hover:bg-slate-100 lg:hidden"
            aria-label="Open navigation"
          >
            <Menu size={19} />
          </button>
          <div>
            <div className="flex items-center gap-2">
              <h1 className="text-sm font-bold text-ink">AI assistant</h1>
              {sessionId && (
                <span className="hidden rounded-md bg-slate-100 px-2 py-1 font-mono text-[10px] text-slate-500 sm:inline">
                  {sessionId.slice(0, 8)}
                </span>
              )}
            </div>
            <p className="mt-1 flex items-center gap-1.5 text-[11px] text-slate-400">
              <span className="h-1.5 w-1.5 rounded-full bg-emerald-500" />
              Connected to your workspace
            </p>
          </div>
        </div>

        <div className="flex items-center gap-2 sm:gap-4">
          <div className="hidden items-center gap-1.5 rounded-full border border-emerald-100 bg-emerald-50 px-3 py-1.5 text-[11px] font-semibold text-emerald-700 sm:flex">
            <ShieldCheck size={13} />
            Secure session
          </div>
          <button
            type="button"
            onClick={onLogout}
            className="flex items-center gap-2 rounded-lg px-2.5 py-2 text-xs font-semibold text-slate-500 transition hover:bg-slate-100 hover:text-slate-800"
          >
            <span className="grid h-7 w-7 place-items-center rounded-full bg-brand-50 text-[10px] font-bold text-brand-700">
              {String(userId).slice(0, 2)}
            </span>
            <span className="hidden sm:inline">User {userId}</span>
            <LogOut size={15} />
          </button>
        </div>
        </header>

        <div
          className="dot-grid relative flex min-h-0 flex-1 flex-col"
          style={{ backgroundColor: "#f7f8fc" }}
        >
        <div
          ref={listRef}
          className="chat-scroll min-h-0 flex-1 overflow-y-auto"
          aria-live="polite"
          aria-relevant="additions text"
        >
          {messages.length === 0 ? (
            <WelcomePanel onSuggestion={(prompt) => sendMessage(prompt)} />
          ) : (
            <div className="mx-auto flex w-full max-w-[800px] flex-col gap-7 px-5 py-8 sm:px-8 sm:py-10">
              {messages.map((message) => (
                <MessageBubble key={message.id} message={message} />
              ))}
              {busy && (
                <div className="flex items-start gap-3 sm:gap-4 animate-rise-in">
                  <div className="grid h-9 w-9 shrink-0 place-items-center rounded-xl bg-brand-600 text-white">
                    <Sparkles size={17} />
                  </div>
                  <div>
                    <p className="mb-2 text-[11px] font-semibold text-slate-500">
                      Taskflow AI is thinking
                    </p>
                    <div className="flex h-11 items-center gap-1.5 rounded-2xl rounded-tl-md border border-slate-200/80 bg-white px-4 shadow-sm">
                      <span className="h-1.5 w-1.5 animate-bounce rounded-full bg-brand-500 [animation-delay:-0.2s]" />
                      <span className="h-1.5 w-1.5 animate-bounce rounded-full bg-brand-500 [animation-delay:-0.1s]" />
                      <span className="h-1.5 w-1.5 animate-bounce rounded-full bg-brand-500" />
                    </div>
                  </div>
                </div>
              )}
              {error && (
                <div
                  role="alert"
                  className="ml-12 max-w-[640px] rounded-xl border border-rose-200 bg-rose-50 px-4 py-3 text-sm leading-5 text-rose-700"
                >
                  {error}
                </div>
              )}
              <div ref={bottomRef} />
            </div>
          )}
        </div>

        {showScrollButton && (
          <button
            type="button"
            onClick={() =>
              bottomRef.current?.scrollIntoView({
                behavior: "smooth",
                block: "end",
              })
            }
            className="absolute bottom-28 left-1/2 z-10 grid h-9 w-9 -translate-x-1/2 place-items-center rounded-full border border-slate-200 bg-white text-slate-600 shadow-soft hover:text-brand-600"
            aria-label="Scroll to latest message"
          >
            <ArrowDown size={16} />
          </button>
        )}

        <div className="shrink-0 border-t border-slate-200/70 bg-white/80 px-4 pb-4 pt-4 backdrop-blur sm:px-7 sm:pb-5">
          <div className="mx-auto max-w-[800px]">
            {error && messages.length === 0 && (
              <div
                role="alert"
                className="mb-3 rounded-xl border border-rose-200 bg-rose-50 px-4 py-3 text-sm text-rose-700"
              >
                {error}
              </div>
            )}
            <form
              onSubmit={(event) => {
                event.preventDefault();
                sendMessage();
              }}
              className="rounded-2xl border border-slate-200 bg-white p-2 shadow-panel transition focus-within:border-brand-300 focus-within:ring-4 focus-within:ring-brand-500/[0.06]"
            >
              <textarea
                ref={textareaRef}
                value={query}
                onChange={(event) => setQuery(event.target.value)}
                onKeyDown={onComposerKeyDown}
                rows={1}
                maxLength={10000}
                disabled={busy}
                placeholder="Ask about your tasks, deadlines, or blockers..."
                aria-label="Message the AI assistant"
                className="max-h-36 min-h-[48px] w-full resize-y bg-transparent px-3 py-3 text-sm leading-6 text-ink placeholder:text-slate-400 focus:outline-none disabled:opacity-60"
              />
              <div className="flex items-center justify-between px-2 pb-1">
                <p className="flex items-center gap-1.5 text-[10px] text-slate-400">
                  <span className="hidden sm:inline">Shift + Enter for a new line</span>
                  <span className="sm:hidden">AI responses may be imperfect</span>
                  <span className="hidden h-1 w-1 rounded-full bg-slate-300 sm:inline" />
                  <span className="hidden sm:inline">AI can make mistakes</span>
                </p>
                <button
                  type="submit"
                  disabled={!query.trim() || busy}
                  className="grid h-9 w-9 place-items-center rounded-xl bg-brand-600 text-white shadow-md shadow-brand-600/15 transition hover:bg-brand-700 disabled:cursor-not-allowed disabled:bg-slate-200 disabled:text-slate-400 disabled:shadow-none"
                  aria-label="Send message"
                >
                  <Send size={16} />
                </button>
              </div>
            </form>
            <p className="mt-2.5 text-center text-[10px] text-slate-400">
              Your request is sent securely to the task assistant.
            </p>
          </div>
        </div>
        </div>
      </div>
    </div>
  );
}

export default function App() {
  const [auth, setAuth] = useState(null);
  const [authBusy, setAuthBusy] = useState(false);
  const [authError, setAuthError] = useState("");
  const [sessionId, setSessionId] = useState("");

  async function login(userId) {
    setAuthBusy(true);
    setAuthError("");
    try {
      const response = await fetch(`${API_BASE_URL}/api/auth/token`, {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({ userId: Number(userId) }),
      });
      if (!response.ok) {
        throw new Error(await readError(response));
      }
      const data = await response.json();
      setAuth({ token: data.accessToken, userId: String(userId) });
      setSessionId("");
    } catch (requestError) {
      setAuthError(
        requestError.message ||
          "Could not sign in. Make sure the backend is running and mock login is enabled.",
      );
    } finally {
      setAuthBusy(false);
    }
  }

  function logout() {
    setAuth(null);
    setSessionId("");
    setAuthError("");
  }

  if (!auth) {
    return <LoginScreen onLogin={login} busy={authBusy} error={authError} />;
  }

  return (
    <div className="flex min-h-screen bg-[#f7f8fc]">
      <ChatPanel
        key={auth.userId}
        token={auth.token}
        userId={auth.userId}
        sessionId={sessionId}
        setSessionId={setSessionId}
        onLogout={logout}
      />
    </div>
  );
}
