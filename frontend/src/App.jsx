import { useCallback, useEffect, useRef, useState } from "react";
import { EditorContent, useEditor, useEditorState } from "@tiptap/react";
import StarterKit from "@tiptap/starter-kit";
import { Markdown } from "@tiptap/markdown";
import { Table, TableCell, TableHeader, TableRow } from "@tiptap/extension-table";
import Placeholder from "@tiptap/extension-placeholder";
import {
  ArrowLeft,
  ArrowDown,
  ArrowRight,
  CalendarDays,
  Check,
  CircleAlert,
  CircleHelp,
  FileText,
  Flag,
  LockKeyhole,
  ListTodo,
  LogOut,
  Menu,
  NotebookPen,
  Pencil,
  Plus,
  Send,
  Target,
  Trash2,
  X,
} from "lucide-react";
import ReactMarkdown from "react-markdown";
import remarkGfm from "remark-gfm";
import { useAppState } from "./state/AppState.jsx";

const API_BASE_URL = import.meta.env.VITE_API_BASE_URL || "";

const suggestions = [
  {
    icon: Target,
    label: "Plan my week",
    description: "Shape a realistic plan around your commitments.",
    prompt: "Help me plan my week. Ask for the commitments and constraints you need.",
  },
  {
    icon: CalendarDays,
    label: "Break down a project",
    description: "Turn a broad goal into manageable steps.",
    prompt: "Help me break down a project into manageable steps.",
  },
  {
    icon: Flag,
    label: "Choose a next step",
    description: "Find a useful way forward when work feels complex.",
    prompt: "How can I choose the next useful step on a complex task?",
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

async function apiRequest(path, token, options = {}) {
  const headers = {
    "Content-Type": "application/json",
    ...(token ? { Authorization: `Bearer ${token}` } : {}),
    ...options.headers,
  };
  const response = await fetch(`${API_BASE_URL}${path}`, { ...options, headers });
  if (!response.ok) {
    const error = new Error(await readError(response));
    error.status = response.status;
    throw error;
  }
  if (response.status === 204) return null;
  return response.json();
}

function BrandMark({ compact = false }) {
  return (
    <div className="flex items-center gap-3">
      <div className="grid h-10 w-10 place-items-center rounded-xl bg-brand-600 text-white shadow-md shadow-black/20">
        <ListTodo size={21} strokeWidth={2} />
      </div>
      {!compact && (
        <div>
          <div className="text-[15px] font-bold tracking-[-0.03em] text-white">
            taskflow<span className="text-accent">.</span>
          </div>
          <div className="mt-0.5 text-[10px] font-semibold uppercase tracking-[0.16em] text-[#c7bba7]">
            Task planning desk
          </div>
        </div>
      )}
    </div>
  );
}

function LoginScreen({ onLogin, busy, error }) {
  const [mode, setMode] = useState("login");
  const [email, setEmail] = useState("");
  const [password, setPassword] = useState("");

  function submit(event) {
    event.preventDefault();
    onLogin({ email, password }, mode);
  }

  return (
    <main className="min-h-screen bg-paper">
      <div className="grid min-h-screen lg:grid-cols-[1.05fr_0.95fr]">
        <section className="auth-hero relative hidden px-12 py-10 lg:flex lg:flex-col lg:justify-between xl:px-20">
          <BrandMark />

          <div className="relative z-10 max-w-xl pb-10">
            <h1 className="max-w-lg font-display text-5xl font-medium leading-[1.04] tracking-[-0.035em] text-white xl:text-[58px]">
              Put the right
              <span className="block italic text-accent">work in motion.</span>
            </h1>
            <p className="mt-4 max-w-md text-[15px] leading-7 text-[#d6cbb8]">
              Get general planning guidance now. Your task workspace isn’t
              connected, so the assistant won’t automatically know your tasks.
            </p>

            <div className="mt-7 max-w-md rounded-2xl border border-white/10 bg-white/[0.06] p-5">
              <p className="text-[10px] font-bold uppercase tracking-[0.16em] text-accent">
                Your workspace
              </p>
              <p className="mt-2 text-base font-semibold text-white">
                Build your own task list
              </p>
              <p className="mt-2 text-sm leading-6 text-[#d6cbb8]">
                Add your tasks after signing in. The assistant can then use them
                to answer questions about your work.
              </p>
            </div>
          </div>

          <p className="relative z-10 text-[10px] font-semibold uppercase tracking-[0.16em] text-[#b8ac96]">
            Private, account-owned tasks
          </p>
        </section>

        <section className="flex items-center justify-center px-6 py-12 sm:px-10">
          <div className="w-full max-w-[410px]">
            <div className="mb-12 flex items-center gap-3 lg:hidden">
              <div className="grid h-10 w-10 place-items-center rounded-xl bg-brand-600 text-white shadow-sm shadow-black/20">
                <ListTodo size={21} />
              </div>
              <span className="text-lg font-bold tracking-tight">
                taskflow<span className="text-brand-600">.</span>
              </span>
            </div>

            <div className="mb-8">
              <div className="mb-5 grid h-11 w-11 place-items-center rounded-2xl bg-brand-100 text-brand-600">
                <LockKeyhole size={19} />
              </div>
              <h2 className="mt-2 font-display text-[36px] font-medium leading-tight tracking-[-0.035em] text-ink">
                {mode === "login" ? "Welcome back." : "Create your account."}
              </h2>
              <p className="mt-2 text-sm leading-6 text-muted">
                Your account and conversations stay with your workspace.
              </p>
            </div>

            <form onSubmit={submit} className="space-y-5">
              <label className="block">
                <span className="mb-2 block text-sm font-semibold text-slate-700">Email address</span>
                <input
                  type="email"
                  autoComplete="email"
                  required
                  maxLength={254}
                  value={email}
                  onChange={(event) => setEmail(event.target.value)}
                  className="h-12 w-full rounded-xl border border-[#e2d9cb] bg-white px-4 text-sm text-ink shadow-sm transition placeholder:text-[#776f63] hover:border-brand-400 focus:border-brand-500 focus:outline-none focus:ring-4 focus:ring-brand-500/10"
                  placeholder="you@example.com"
                />
              </label>

              <label className="block">
                <span className="mb-2 block text-sm font-semibold text-slate-700">Password</span>
                <input
                  type="password"
                  autoComplete={mode === "login" ? "current-password" : "new-password"}
                  required
                  minLength={mode === "register" ? 12 : undefined}
                  maxLength={72}
                  value={password}
                  onChange={(event) => setPassword(event.target.value)}
                  className="h-12 w-full rounded-xl border border-[#e2d9cb] bg-white px-4 text-sm text-ink shadow-sm transition placeholder:text-[#776f63] hover:border-brand-400 focus:border-brand-500 focus:outline-none focus:ring-4 focus:ring-brand-500/10"
                  placeholder={mode === "register" ? "At least 12 characters" : "Your password"}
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
                disabled={busy || !email || !password}
                className="flex h-12 w-full items-center justify-center gap-2 rounded-xl bg-brand-600 px-4 text-sm font-semibold text-white shadow-md shadow-black/20 transition hover:bg-brand-700 disabled:cursor-not-allowed disabled:opacity-60"
              >
                {busy
                  ? mode === "login" ? "Signing in..." : "Creating account..."
                  : mode === "login" ? "Sign in" : "Create account"}
                {!busy && <ArrowRight size={17} />}
              </button>
            </form>

            <p className="mt-6 text-center text-sm text-[#6d665c]">
              {mode === "login" ? "New here?" : "Already have an account?"}{" "}
              <button
                type="button"
                onClick={() => {
                  setMode(mode === "login" ? "register" : "login");
                  setPassword("");
                }}
                className="font-semibold text-brand-700 underline decoration-brand-300 underline-offset-4 hover:text-brand-600"
              >
                {mode === "login" ? "Create an account" : "Sign in"}
              </button>
            </p>

            <div className="mt-7 flex items-start gap-3 rounded-xl border border-brand-100 bg-brand-50 p-4">
              <CircleHelp size={17} className="mt-0.5 shrink-0 text-slate-500" />
              <p className="text-xs leading-5 text-slate-500">
                Passwords are stored as BCrypt hashes. Use a unique password;
                account recovery is not available yet.
              </p>
            </div>
            <p className="mt-8 text-center text-xs text-[#6d665c]">
              Secure GenAI task assistant · authenticated with JWT
            </p>
          </div>
        </section>
      </div>
    </main>
  );
}

const TASK_COLUMNS = [
  { id: "TODO", title: "To do", dot: "bg-[#b78b3c]" },
  { id: "IN_PROGRESS", title: "In progress", dot: "bg-[#a34b35]" },
  { id: "DONE", title: "Done", dot: "bg-[#68785d]" },
];

const PRIORITY_STYLES = {
  HIGH: "bg-[#f3e2dd] text-[#803526]",
  MEDIUM: "bg-[#f2ead8] text-[#715520]",
  LOW: "bg-[#e7ebe3] text-[#4c5d43]",
};

function NotesBoard({ onUnauthorized, notesError, tasksError, projectsError }) {
  const { state, dispatch } = useAppState();
  const { auth, notes, notesLoaded, tasks, projects } = state;
  const [activeNoteId, setActiveNoteId] = useState("");
  const [draft, setDraft] = useState({
    title: "",
    content: "",
    taskId: "",
    projectId: "",
  });
  const [filter, setFilter] = useState("all");
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState("");
  const lastValidMarkdownRef = useRef("");

  const editor = useEditor({
    extensions: [
      StarterKit.configure({ link: { openOnClick: false } }),
      Table,
      TableRow,
      TableHeader,
      TableCell,
      Placeholder.configure({ placeholder: "Start writing…" }),
      Markdown.configure({ markedOptions: { gfm: true } }),
    ],
    content: draft.content,
    contentType: "markdown",
    editorProps: {
      attributes: {
        "aria-label": "Note content",
        "data-placeholder": "Start writing…",
        class: "note-editor-surface",
      },
    },
    onUpdate: ({ editor: currentEditor }) => {
      const content = currentEditor.getMarkdown();
      if (content.length > 100000) {
        setError("Notes are limited to 100,000 characters.");
        currentEditor.commands.setContent(lastValidMarkdownRef.current, {
          contentType: "markdown",
          emitUpdate: false,
        });
        return;
      }
      lastValidMarkdownRef.current = content;
      setError("");
    },
  });
  const editorFormatting = useEditorState({
    editor,
    selector: ({ editor: currentEditor }) => ({
      bold: currentEditor.isActive("bold"),
      italic: currentEditor.isActive("italic"),
      heading: currentEditor.isActive("heading", { level: 2 }),
      bulletList: currentEditor.isActive("bulletList"),
      blockquote: currentEditor.isActive("blockquote"),
      codeBlock: currentEditor.isActive("codeBlock"),
    }),
  });

  useEffect(() => {
    if (!editor || editor.getMarkdown() === draft.content) return;
    lastValidMarkdownRef.current = draft.content;
    editor.commands.setContent(draft.content, {
      contentType: "markdown",
      emitUpdate: false,
    });
  }, [editor, activeNoteId, draft.content]);

  const projectNames = new Map(projects.map((project) => [project.id, project.name]));
  const taskNames = new Map(tasks.map((task) => [task.id, task.title]));

  const filteredNotes = notes.filter((note) => {
    if (filter === "unassigned") return !note.taskId && !note.projectId;
    if (filter === "tasks") return Boolean(note.taskId);
    if (filter === "projects") return Boolean(note.projectId);
    return true;
  });

  function startNewNote() {
    setActiveNoteId("");
    setDraft({ title: "", content: "", taskId: "", projectId: "" });
    setError("");
  }

  function openNote(note) {
    setActiveNoteId(note.id);
    setDraft({
      title: note.title,
      content: note.content || "",
      taskId: note.taskId || "",
      projectId: note.projectId || "",
    });
    setError("");
  }

  async function saveNote(event) {
    event?.preventDefault();
    if (!draft.title.trim() || busy) return;
    setBusy(true);
    setError("");
    try {
      const note = await apiRequest(
        activeNoteId
          ? `/api/notes/${encodeURIComponent(activeNoteId)}`
          : "/api/notes",
        auth.token,
        {
          method: activeNoteId ? "PUT" : "POST",
          body: JSON.stringify({
            title: draft.title.trim(),
            content: editor?.getMarkdown() ?? draft.content,
            taskId: draft.taskId || null,
            projectId: draft.projectId || null,
          }),
        },
      );
      dispatch({ type: "NOTE_SAVED", userId: auth.userId, note });
      setActiveNoteId(note.id);
      setDraft({
        title: note.title,
        content: note.content || "",
        taskId: note.taskId || "",
        projectId: note.projectId || "",
      });
      lastValidMarkdownRef.current = note.content || "";
    } catch (requestError) {
      if (requestError.status === 401) {
        onUnauthorized();
        return;
      }
      setError(requestError.message || "Could not save this note.");
    } finally {
      setBusy(false);
    }
  }

  async function deleteNote(note) {
    if (busy || !window.confirm(`Delete “${note.title}”? This cannot be undone.`)) return;
    setBusy(true);
    setError("");
    try {
      await apiRequest(`/api/notes/${encodeURIComponent(note.id)}`, auth.token, {
        method: "DELETE",
      });
      dispatch({ type: "NOTE_REMOVED", userId: auth.userId, noteId: note.id });
      if (activeNoteId === note.id) startNewNote();
    } catch (requestError) {
      if (requestError.status === 401) {
        onUnauthorized();
        return;
      }
      setError(requestError.message || "Could not delete this note.");
    } finally {
      setBusy(false);
    }
  }

  return (
    <div className="chat-scroll min-h-0 flex-1 overflow-hidden">
      <div className="mx-auto h-full w-full max-w-[1380px]">
        <div className="grid h-full min-h-0 grid-cols-1 lg:grid-cols-[280px_minmax(0,1fr)]">
          <aside className="border-b border-[#e2d9cb] bg-[#f2ede4] p-4 lg:border-b-0 lg:border-r">
            <div className="flex items-center justify-between gap-3">
              <h2 className="font-display text-2xl font-medium tracking-[-0.03em] text-ink">Notes</h2>
              <button
                type="button"
                onClick={startNewNote}
                className="grid h-9 w-9 place-items-center rounded-lg bg-brand-600 text-white transition hover:bg-brand-700"
                aria-label="Create note"
              >
                <Plus size={16} />
              </button>
            </div>
            <div className="mt-4 grid grid-cols-4 gap-1 rounded-lg bg-[#e8e0d2] p-1 lg:grid-cols-2">
              {[
                ["all", "All"],
                ["unassigned", "Loose"],
                ["tasks", "Tasks"],
                ["projects", "Projects"],
              ].map(([id, label]) => (
                <button
                  key={id}
                  type="button"
                  onClick={() => setFilter(id)}
                  className={`rounded-md px-2 py-1.5 text-[11px] font-semibold transition ${
                    filter === id ? "bg-white text-ink shadow-sm" : "text-[#6d665c] hover:text-ink"
                  }`}
                >
                  {label}
                </button>
              ))}
            </div>

            <div className="mt-4 max-h-[calc(100%-100px)] space-y-1 overflow-y-auto">
              {!notesLoaded ? (
                <p className="px-2 py-3 text-xs text-[#6d665c]" role="status">Loading notes…</p>
              ) : filteredNotes.length === 0 ? (
                <p className="rounded-lg border border-dashed border-[#d6cbbb] px-3 py-4 text-xs leading-5 text-[#6d665c]">
                  No notes here yet.
                </p>
              ) : (
                filteredNotes.map((note) => (
                  <button
                    key={note.id}
                    type="button"
                    onClick={() => openNote(note)}
                    className={`w-full rounded-lg px-3 py-3 text-left transition ${
                      activeNoteId === note.id
                        ? "bg-white shadow-sm ring-1 ring-[#dccfb9]"
                        : "hover:bg-white/70"
                    }`}
                  >
                    <span className="block truncate text-sm font-semibold text-ink">{note.title}</span>
                    <span className="mt-1 block truncate text-[11px] text-[#7a7266]">
                      {note.projectId
                        ? projectNames.get(note.projectId) || "Project"
                        : note.taskId
                          ? taskNames.get(note.taskId) || "Task"
                          : "Unassigned"}
                    </span>
                  </button>
                ))
              )}
            </div>
          </aside>

          <section className="flex min-h-0 flex-col bg-white">
            <div className="flex flex-wrap items-center justify-between gap-3 border-b border-[#e2d9cb] px-5 py-3 sm:px-8">
              <div className="flex min-w-0 flex-wrap items-center gap-2" role="toolbar" aria-label="Note formatting">
                <button
                  type="button"
                  onMouseDown={(event) => event.preventDefault()}
                  onClick={() => editor?.chain().focus().toggleBold().run()}
                  aria-pressed={editorFormatting?.bold ?? false}
                  className="rounded px-2 py-1.5 text-xs font-bold text-[#625b50] hover:bg-brand-50"
                  aria-label="Bold"
                >B</button>
                <button
                  type="button"
                  onMouseDown={(event) => event.preventDefault()}
                  onClick={() => editor?.chain().focus().toggleItalic().run()}
                  aria-pressed={editorFormatting?.italic ?? false}
                  className="rounded px-2 py-1.5 font-serif text-sm italic text-[#625b50] hover:bg-brand-50"
                  aria-label="Italic"
                >I</button>
                <button
                  type="button"
                  onMouseDown={(event) => event.preventDefault()}
                  onClick={() => editor?.chain().focus().toggleHeading({ level: 2 }).run()}
                  aria-pressed={editorFormatting?.heading ?? false}
                  className="rounded px-2 py-1.5 text-xs font-semibold text-[#625b50] hover:bg-brand-50"
                  aria-label="Heading"
                >H2</button>
                <button
                  type="button"
                  onMouseDown={(event) => event.preventDefault()}
                  onClick={() => editor?.chain().focus().toggleBulletList().run()}
                  aria-pressed={editorFormatting?.bulletList ?? false}
                  className="rounded px-2 py-1.5 text-xs text-[#625b50] hover:bg-brand-50"
                  aria-label="Bulleted list"
                >List</button>
                <button
                  type="button"
                  onMouseDown={(event) => event.preventDefault()}
                  onClick={() => editor?.chain().focus().toggleBlockquote().run()}
                  aria-pressed={editorFormatting?.blockquote ?? false}
                  className="rounded px-2 py-1.5 text-xs text-[#625b50] hover:bg-brand-50"
                  aria-label="Quote"
                >Quote</button>
                <button
                  type="button"
                  onMouseDown={(event) => event.preventDefault()}
                  onClick={() => editor?.chain().focus().toggleCodeBlock().run()}
                  aria-pressed={editorFormatting?.codeBlock ?? false}
                  className="rounded px-2 py-1.5 text-xs text-[#625b50] hover:bg-brand-50"
                  aria-label="Code block"
                >Code</button>
                <button
                  type="button"
                  onMouseDown={(event) => event.preventDefault()}
                  onClick={() =>
                    editor?.chain().focus().insertTable({ rows: 2, cols: 2, withHeaderRow: true }).run()
                  }
                  className="rounded px-2 py-1.5 text-xs text-[#625b50] hover:bg-brand-50"
                  aria-label="Insert table"
                >Table</button>
              </div>
              <div className="flex items-center gap-2">
                {activeNoteId && (
                  <button
                    type="button"
                    onClick={() => deleteNote(notes.find((note) => note.id === activeNoteId))}
                    disabled={busy}
                    className="grid h-9 w-9 place-items-center rounded-lg text-rose-700 hover:bg-rose-50"
                    aria-label="Delete note"
                  >
                    <Trash2 size={15} />
                  </button>
                )}
                <button
                  type="button"
                  onClick={saveNote}
                  disabled={busy || !draft.title.trim()}
                  className="h-9 rounded-lg bg-brand-600 px-4 text-xs font-semibold text-white hover:bg-brand-700 disabled:opacity-50"
                >
                  {busy ? "Saving…" : "Save"}
                </button>
              </div>
            </div>

            <form onSubmit={saveNote} className="flex min-h-0 flex-1 flex-col overflow-y-auto px-5 py-6 sm:px-10 sm:py-8">
              {(error || notesError || tasksError || projectsError) && (
                <p role="alert" className="mb-4 rounded-lg border border-rose-200 bg-rose-50 px-3 py-2 text-sm text-rose-700">
                  {error || notesError || tasksError || projectsError}
                </p>
              )}
              <input
                value={draft.title}
                onChange={(event) => setDraft({ ...draft, title: event.target.value })}
                maxLength={255}
                required
                placeholder="Untitled"
                aria-label="Note title"
                className="w-full bg-transparent font-display text-4xl font-medium leading-tight tracking-[-0.03em] text-ink placeholder:text-[#b4aa9b] focus:outline-none"
              />
              <div className="mt-4 flex flex-wrap gap-2 border-b border-[#eee7dc] pb-5">
                <label className="flex items-center gap-2 text-xs font-semibold text-[#625b50]">
                  Link
                  <select
                    value={draft.taskId ? `task:${draft.taskId}` : draft.projectId ? `project:${draft.projectId}` : ""}
                    onChange={(event) => {
                      const value = event.target.value;
                      if (!value) setDraft({ ...draft, taskId: "", projectId: "" });
                      else if (value.startsWith("task:")) {
                        setDraft({ ...draft, taskId: value.slice(5), projectId: "" });
                      } else {
                        setDraft({ ...draft, taskId: "", projectId: value.slice(8) });
                      }
                    }}
                    className="h-8 max-w-[220px] rounded-md border border-[#dfd4c3] bg-white px-2 text-xs text-ink"
                  >
                    <option value="">Unassigned</option>
                    {tasks.map((task) => (
                      <option key={task.id} value={`task:${task.id}`}>Task · {task.title}</option>
                    ))}
                    {projects.map((project) => (
                      <option key={project.id} value={`project:${project.id}`}>Project · {project.name}</option>
                    ))}
                  </select>
                </label>
              </div>
              <EditorContent
                editor={editor}
                className="note-markdown note-editor-content min-h-[360px] max-w-[75ch] flex-1 py-6 text-[15px] leading-7 text-[#4e473f]"
              />
            </form>
          </section>
        </div>
      </div>
    </div>
  );
}

function formatTaskDate(value) {
  return new Intl.DateTimeFormat("en", {
    month: "short",
    day: "numeric",
  }).format(new Date(`${value}T00:00:00`));
}

function formatTaskTimestamp(value) {
  if (!value) return "Not available";
  const date = new Date(value);
  if (Number.isNaN(date.getTime())) return "Not available";
  return new Intl.DateTimeFormat("en", {
    dateStyle: "medium",
    timeStyle: "short",
  }).format(date);
}

function TaskDetailsPage({
  task,
  project,
  projectsLoaded,
  notes,
  notesLoaded,
  notesError,
  tasksError,
  error,
  busy,
  onBack,
  onEdit,
  onDelete,
}) {
  if (!task) {
    return (
      <main className="chat-scroll min-h-0 flex-1 overflow-y-auto">
        <div className="mx-auto w-full max-w-[960px] px-5 py-7 sm:px-8 sm:py-9">
          <button
            type="button"
            onClick={onBack}
            className="inline-flex items-center gap-2 rounded-md text-sm font-semibold text-[#625b50] transition hover:text-ink focus-visible:outline focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-brand-600"
          >
            <ArrowLeft size={16} />
            Back to task board
          </button>
          <p className="mt-8 text-sm text-[#6d665c]" role="status">
            {tasksError || "This task could not be found. It may have been deleted."}
          </p>
        </div>
      </main>
    );
  }

  const taskNotes = notes.filter(
    (note) => note.taskId === task.id || (task.projectId && note.projectId === task.projectId),
  );
  const statusLabel = TASK_COLUMNS.find((column) => column.id === task.status)?.title || task.status;

  return (
    <main className="chat-scroll min-h-0 flex-1 overflow-y-auto">
      <div className="mx-auto w-full max-w-[960px] px-5 py-7 sm:px-8 sm:py-9">
        <button
          type="button"
          onClick={onBack}
          className="inline-flex items-center gap-2 rounded-md text-sm font-semibold text-[#625b50] transition hover:text-ink focus-visible:outline focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-brand-600"
        >
          <ArrowLeft size={16} />
          Back to task board
        </button>

        {(error || tasksError) && (
          <p role="alert" className="mt-5 rounded-lg border border-rose-200 bg-rose-50 px-3 py-2 text-sm text-rose-700">
            {error || tasksError}
          </p>
        )}

        <div className="mt-7 flex flex-wrap items-start justify-between gap-4 border-b border-[#e2d9cb] pb-6">
          <h2 className={`min-w-0 flex-1 break-words font-display text-4xl font-medium leading-tight tracking-[-0.03em] text-ink ${
            task.status === "DONE" ? "text-[#716b61]" : ""
          }`}>
            {task.title}
          </h2>
          <div className="flex shrink-0 items-center gap-2">
            <button
              type="button"
              onClick={onEdit}
              disabled={busy}
              className="inline-flex h-9 items-center gap-2 rounded-lg border border-[#dfd4c3] px-3 text-xs font-semibold text-[#625b50] transition hover:bg-[#f8f5ef] disabled:opacity-50"
            >
              <Pencil size={14} />
              Edit
            </button>
            <button
              type="button"
              onClick={onDelete}
              disabled={busy}
              className="grid h-9 w-9 place-items-center rounded-lg text-rose-700 transition hover:bg-rose-50 disabled:opacity-50"
              aria-label={`Delete ${task.title}`}
            >
              <Trash2 size={15} />
            </button>
          </div>
        </div>

        <dl className="grid grid-cols-2 gap-x-6 gap-y-5 border-b border-[#e2d9cb] py-6 sm:grid-cols-4">
          <div>
            <dt className="text-xs font-semibold text-[#6d665c]">Status</dt>
            <dd className="mt-1.5 text-sm font-semibold text-ink">{statusLabel}</dd>
          </div>
          <div>
            <dt className="text-xs font-semibold text-[#6d665c]">Priority</dt>
            <dd className="mt-1.5 text-sm font-semibold text-ink">{task.priority || "Medium"}</dd>
          </div>
          <div>
            <dt className="text-xs font-semibold text-[#6d665c]">Due date</dt>
            <dd className="mt-1.5 text-sm font-semibold text-ink">
              {task.dueDate ? formatTaskDate(task.dueDate) : "Not set"}
            </dd>
          </div>
          <div>
            <dt className="text-xs font-semibold text-[#6d665c]">Project</dt>
            <dd className="mt-1.5 break-words text-sm font-semibold text-ink">
              {project?.name ||
                (task.projectId ? (projectsLoaded ? "Project unavailable" : "Loading project…") : "Unassigned")}
            </dd>
          </div>
          <div>
            <dt className="text-xs font-semibold text-[#6d665c]">Created</dt>
            <dd className="mt-1.5 text-sm font-medium text-[#4e473f]">
              {formatTaskTimestamp(task.createdAt)}
            </dd>
          </div>
          <div>
            <dt className="text-xs font-semibold text-[#6d665c]">Last updated</dt>
            <dd className="mt-1.5 text-sm font-medium text-[#4e473f]">
              {formatTaskTimestamp(task.updatedAt)}
            </dd>
          </div>
        </dl>

        <section className="border-b border-[#e2d9cb] py-6" aria-labelledby="task-description-heading">
          <h3 id="task-description-heading" className="text-sm font-semibold text-ink">Description</h3>
          <p className="mt-3 whitespace-pre-wrap break-words text-sm leading-6 text-[#4e473f]">
            {task.description?.trim() || "No description provided."}
          </p>
        </section>

        <section className="py-6" aria-labelledby="task-notes-heading">
          <div className="flex items-baseline justify-between gap-3">
            <h3 id="task-notes-heading" className="font-display text-2xl font-medium tracking-[-0.02em] text-ink">
              Notes
            </h3>
            {notesLoaded && (
              <span className="text-xs tabular-nums text-[#6d665c]">
                {taskNotes.length} {taskNotes.length === 1 ? "note" : "notes"}
              </span>
            )}
          </div>
          {notesError ? (
            <p role="alert" className="mt-4 rounded-lg border border-rose-200 bg-rose-50 px-3 py-2 text-sm text-rose-700">
              {notesError}
            </p>
          ) : !notesLoaded ? (
            <p className="mt-4 text-sm text-[#6d665c]" role="status">Loading linked notes…</p>
          ) : taskNotes.length === 0 ? (
            <p className="mt-4 border-t border-[#e2d9cb] py-5 text-sm leading-6 text-[#6d665c]">
              No notes are linked to this task yet.
            </p>
          ) : (
            <div className="mt-2">
              {taskNotes.map((note) => (
                <article key={note.id} className="border-t border-[#e2d9cb] py-5">
                  <div className="flex flex-wrap items-baseline justify-between gap-2">
                    <h4 className="break-words text-base font-semibold text-ink">{note.title}</h4>
                    <span className="text-[11px] font-medium text-[#6d665c]">
                      {note.taskId === task.id ? "Task note" : "Project note"}
                    </span>
                  </div>
                  {note.content?.trim() ? (
                    <div className="note-markdown markdown-content mt-3 max-w-[75ch] text-sm leading-6 text-[#4e473f]">
                      <ReactMarkdown remarkPlugins={[remarkGfm]}>{note.content || ""}</ReactMarkdown>
                    </div>
                  ) : (
                    <p className="mt-3 text-sm text-[#6d665c]">This note is empty.</p>
                  )}
                </article>
              ))}
            </div>
          )}
        </section>
      </div>
    </main>
  );
}

function TaskBoard({
  onUnauthorized,
  tasksError,
  projectsError,
  activeTaskId,
  onOpenTask,
  onCloseTask,
  notes,
  notesLoaded,
  notesError,
}) {
  const { state, dispatch } = useAppState();
  const { auth, tasks, tasksLoaded, projects, projectsLoaded } = state;
  const [formOpen, setFormOpen] = useState(false);
  const [draft, setDraft] = useState({
    title: "",
    description: "",
    status: "TODO",
    priority: "MEDIUM",
    dueDate: "",
    projectId: "",
  });
  const [projectDraft, setProjectDraft] = useState({ name: "", description: "" });
  const [editingId, setEditingId] = useState("");
  const [editingProjectId, setEditingProjectId] = useState("");
  const [projectFormOpen, setProjectFormOpen] = useState(false);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState("");
  const [projectFormError, setProjectFormError] = useState("");
  const [draggedTaskId, setDraggedTaskId] = useState("");
  const [announcement, setAnnouncement] = useState("");
  const moveFocusTaskId = useRef("");

  useEffect(() => {
    if (busy || !moveFocusTaskId.current) return;
    document.getElementById(`move-${moveFocusTaskId.current}`)?.focus();
    moveFocusTaskId.current = "";
  }, [busy, tasks]);

  function resetForm() {
    setEditingId("");
    setFormOpen(false);
    setError("");
    setDraft({
      title: "",
      description: "",
      status: "TODO",
      priority: "MEDIUM",
      dueDate: "",
      projectId: "",
    });
  }

  function resetProjectForm() {
    setEditingProjectId("");
    setProjectFormOpen(false);
    setProjectFormError("");
    setProjectDraft({ name: "", description: "" });
  }

  function startNewTask() {
    resetForm();
    setFormOpen(true);
  }

  function editTask(task) {
    setEditingId(task.id);
    setFormOpen(true);
    setDraft({
      title: task.title,
      description: task.description || "",
      status: task.status,
      priority: task.priority,
      dueDate: task.dueDate || "",
      projectId: task.projectId || "",
    });
    setError("");
  }

  function editProject(project) {
    setEditingProjectId(project.id);
    setProjectFormOpen(true);
    setProjectDraft({
      name: project.name,
      description: project.description || "",
    });
    setProjectFormError("");
  }

  function startNewProject() {
    resetProjectForm();
    setProjectFormOpen(true);
  }

  async function saveTask(event) {
    event.preventDefault();
    if (!draft.title.trim() || busy) return;
    setBusy(true);
    setError("");
    const body = {
      ...draft,
      title: draft.title.trim(),
      description: draft.description.trim(),
      dueDate: draft.dueDate || null,
      projectId: draft.projectId || null,
    };

    try {
      const task = await apiRequest(
        editingId ? `/api/tasks/${encodeURIComponent(editingId)}` : "/api/tasks",
        auth.token,
        {
          method: editingId ? "PUT" : "POST",
          body: JSON.stringify(body),
        },
      );
      dispatch({ type: "TASK_SAVED", userId: auth.userId, task });
      resetForm();
    } catch (requestError) {
      if (requestError.status === 401) {
        onUnauthorized();
        return;
      }
      setError(requestError.message || "Could not save this task.");
    } finally {
      setBusy(false);
    }
  }

  async function moveTask(task, status, restoreFocus = false) {
    if (busy || task.status === status) return;
    if (restoreFocus) moveFocusTaskId.current = task.id;
    setBusy(true);
    setError("");
    try {
      const updatedTask = await apiRequest(
        `/api/tasks/${encodeURIComponent(task.id)}`,
        auth.token,
        {
          method: "PUT",
          body: JSON.stringify({
            title: task.title,
            description: task.description || "",
            status,
            priority: task.priority,
            dueDate: task.dueDate || null,
            projectId: task.projectId || null,
          }),
        },
      );
      dispatch({ type: "TASK_SAVED", userId: auth.userId, task: updatedTask });
      const statusTitle =
        TASK_COLUMNS.find((column) => column.id === status)?.title || status;
      setAnnouncement(`Moved ${task.title} to ${statusTitle}.`);
    } catch (requestError) {
      if (requestError.status === 401) {
        onUnauthorized();
        return;
      }
      setError(requestError.message || "Could not move this task.");
    } finally {
      setBusy(false);
      setDraggedTaskId("");
    }
  }

  async function saveProject(event) {
    event.preventDefault();
    if (!projectDraft.name.trim() || busy) return;
    setBusy(true);
    setProjectFormError("");
    try {
      const project = await apiRequest(
        editingProjectId
          ? `/api/projects/${encodeURIComponent(editingProjectId)}`
          : "/api/projects",
        auth.token,
        {
          method: editingProjectId ? "PUT" : "POST",
          body: JSON.stringify({
            name: projectDraft.name.trim(),
            description: projectDraft.description.trim(),
          }),
        },
      );
      dispatch({ type: "PROJECT_SAVED", userId: auth.userId, project });
      resetProjectForm();
    } catch (requestError) {
      if (requestError.status === 401) {
        onUnauthorized();
        return;
      }
      setProjectFormError(requestError.message || "Could not save this project.");
    } finally {
      setBusy(false);
    }
  }

  async function deleteProject(project) {
    if (
      busy ||
      !window.confirm(
        `Delete “${project.name}”? Its tasks will remain on your board as unassigned.`,
      )
    ) {
      return;
    }
    setBusy(true);
    setProjectFormError("");
    try {
      await apiRequest(`/api/projects/${encodeURIComponent(project.id)}`, auth.token, {
        method: "DELETE",
      });
      dispatch({
        type: "PROJECT_REMOVED",
        userId: auth.userId,
        projectId: project.id,
      });
      setDraft((current) =>
        current.projectId === project.id ? { ...current, projectId: "" } : current,
      );
      if (editingProjectId === project.id) resetProjectForm();
    } catch (requestError) {
      if (requestError.status === 401) {
        onUnauthorized();
        return;
      }
      setProjectFormError(requestError.message || "Could not delete this project.");
    } finally {
      setBusy(false);
    }
  }

  async function deleteTask(task) {
    if (busy || !window.confirm(`Delete “${task.title}”? This cannot be undone.`)) {
      return;
    }
    setBusy(true);
    setError("");
    try {
      await apiRequest(`/api/tasks/${encodeURIComponent(task.id)}`, auth.token, {
        method: "DELETE",
      });
      dispatch({ type: "TASK_REMOVED", userId: auth.userId, taskId: task.id });
      if (editingId === task.id) resetForm();
      if (activeTaskId === task.id) onCloseTask();
    } catch (requestError) {
      if (requestError.status === 401) {
        onUnauthorized();
        return;
      }
      setError(requestError.message || "Could not delete this task.");
    } finally {
      setBusy(false);
    }
  }

  const taskCounts = Object.fromEntries(
    TASK_COLUMNS.map(({ id }) => [
      id,
      tasks.filter((task) => task.status === id).length,
    ]),
  );
  const completedCount = taskCounts.DONE;
  const completion = tasks.length
    ? Math.round((completedCount / tasks.length) * 100)
    : 0;
  const now = new Date();
  const today = [
    now.getFullYear(),
    String(now.getMonth() + 1).padStart(2, "0"),
    String(now.getDate()).padStart(2, "0"),
  ].join("-");
  const projectNames = new Map(projects.map((project) => [project.id, project.name]));
  const activeTask = tasks.find((task) => task.id === activeTaskId);

  if (activeTaskId) {
    if (!tasksLoaded) {
      return (
        <main className="chat-scroll min-h-0 flex-1 overflow-y-auto">
          <div className="mx-auto w-full max-w-[960px] px-5 py-10 sm:px-8" role="status">
            Loading task details…
          </div>
        </main>
      );
    }

    return (
      <TaskDetailsPage
        task={activeTask}
        project={activeTask ? projects.find((project) => project.id === activeTask.projectId) : null}
        projectsLoaded={projectsLoaded}
        notes={notes}
        notesLoaded={notesLoaded}
        notesError={notesError}
        tasksError={tasksError}
        error={error}
        busy={busy}
        onBack={onCloseTask}
        onEdit={() => {
          onCloseTask();
          editTask(activeTask);
        }}
        onDelete={() => deleteTask(activeTask)}
      />
    );
  }

  return (
    <div className="chat-scroll min-h-0 flex-1 overflow-y-auto">
      <div className="mx-auto w-full max-w-[1240px] px-5 py-7 sm:px-8 sm:py-9">
        <div className="flex flex-col justify-between gap-4 border-b border-[#e2d9cb] pb-5 sm:flex-row sm:items-end">
          <div>
            <h2 className="font-display text-3xl font-medium tracking-[-0.03em] text-ink">
              Task board
            </h2>
            <p className="mt-2 max-w-[60ch] text-sm leading-6 text-[#6d665c]">
              Move work from the queue to completion. Your tasks stay private to your account.
            </p>
          </div>
          <button
            type="button"
            onClick={formOpen ? resetForm : startNewTask}
            className="inline-flex h-10 shrink-0 items-center justify-center gap-2 rounded-lg bg-brand-600 px-4 text-sm font-semibold text-white transition hover:bg-brand-700 focus-visible:outline focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-brand-600"
          >
            {formOpen ? <X size={16} /> : <Plus size={16} />}
            {formOpen ? "Close form" : "Add task"}
          </button>
        </div>

        <section aria-labelledby="progress-heading" className="border-b border-[#e2d9cb] py-5">
          <div className="flex flex-wrap items-baseline justify-between gap-x-4 gap-y-1">
            <h3 id="progress-heading" className="text-sm font-semibold text-ink">
              Overall progress
            </h3>
            <p className="text-sm text-[#6d665c]">
              <span className="font-semibold tabular-nums text-ink">
                {completedCount} of {tasks.length}
              </span>{" "}
              tasks complete
              {tasks.length > 0 && (
                <span className="ml-2 font-semibold tabular-nums text-brand-700">
                  {completion}%
                </span>
              )}
            </p>
          </div>
          <div
            className="mt-3 h-2 overflow-hidden rounded-full bg-[#e5ddd1]"
            role="progressbar"
            aria-label="Task completion"
            aria-valuemin={0}
            aria-valuemax={100}
            aria-valuenow={completion}
          >
            <div
              className="h-full rounded-full bg-brand-600 transition-[width] duration-300 ease-out"
              style={{ width: `${completion}%` }}
            />
          </div>
          <div className="mt-2 flex justify-between text-xs text-[#6d665c]">
            <span>{taskCounts.TODO} to do</span>
            <span>{taskCounts.IN_PROGRESS} in progress</span>
            <span>{taskCounts.DONE} done</span>
          </div>
        </section>

        <section aria-labelledby="projects-heading" className="border-b border-[#e2d9cb] py-5">
          <div className="flex flex-wrap items-start justify-between gap-3">
            <div>
              <h3 id="projects-heading" className="text-sm font-semibold text-ink">
                Projects
              </h3>
              <p className="mt-1 text-xs leading-5 text-[#6d665c]">
                Optional groups for related tasks. Unassigned tasks still count toward overall progress.
              </p>
            </div>
            <button
              type="button"
              onClick={projectFormOpen ? resetProjectForm : startNewProject}
              disabled={busy}
              className="inline-flex h-9 items-center justify-center gap-1.5 rounded-lg border border-[#d9cdbd] bg-white px-3 text-xs font-semibold text-ink transition hover:bg-[#f7f3ed] disabled:opacity-50"
            >
              {projectFormOpen ? <X size={14} /> : <Plus size={14} />}
              {projectFormOpen ? "Close form" : "Add project"}
            </button>
          </div>

          {(projectsError || projectFormError) && (
            <p role="alert" className="mt-3 rounded-lg border border-rose-200 bg-rose-50 px-3 py-2 text-sm leading-5 text-rose-700">
              {projectFormError || projectsError}
            </p>
          )}

          {projectFormOpen && (
            <form
              onSubmit={saveProject}
              className="mt-4 grid gap-3 rounded-lg border border-[#e2d9cb] bg-white p-4 sm:grid-cols-[minmax(0,1fr)_minmax(0,1.4fr)_auto] sm:items-end"
            >
              <label className="block">
                <span className="mb-1.5 block text-xs font-semibold text-[#4d473f]">Project name</span>
                <input
                  required
                  autoFocus
                  maxLength={120}
                  value={projectDraft.name}
                  onChange={(event) => setProjectDraft({ ...projectDraft, name: event.target.value })}
                  placeholder="e.g. Website refresh"
                  className="h-10 w-full rounded-lg border border-[#e2d9cb] bg-white px-3 text-sm text-ink placeholder:text-[#867e71] focus:border-brand-500 focus:outline-none focus:ring-4 focus:ring-brand-500/10"
                />
              </label>
              <label className="block">
                <span className="mb-1.5 block text-xs font-semibold text-[#4d473f]">Description <span className="font-normal text-[#867e71]">· optional</span></span>
                <input
                  maxLength={2000}
                  value={projectDraft.description}
                  onChange={(event) => setProjectDraft({ ...projectDraft, description: event.target.value })}
                  placeholder="What is this project about?"
                  className="h-10 w-full rounded-lg border border-[#e2d9cb] bg-white px-3 text-sm text-ink placeholder:text-[#867e71] focus:border-brand-500 focus:outline-none focus:ring-4 focus:ring-brand-500/10"
                />
              </label>
              <div className="flex gap-2">
                <button
                  type="submit"
                  disabled={busy || !projectDraft.name.trim()}
                  className="inline-flex h-10 items-center justify-center gap-2 rounded-lg bg-brand-600 px-4 text-sm font-semibold text-white transition hover:bg-brand-700 disabled:cursor-not-allowed disabled:opacity-50"
                >
                  {busy ? "Saving…" : editingProjectId ? "Save project" : "Create project"}
                </button>
                {editingProjectId && (
                  <button
                    type="button"
                    onClick={resetProjectForm}
                    className="h-10 rounded-lg border border-[#e2d9cb] px-3 text-sm font-semibold text-[#655d52] transition hover:bg-[#f7f3ed]"
                  >
                    Cancel
                  </button>
                )}
              </div>
            </form>
          )}

          {!projectsLoaded ? (
            <p className="mt-4 text-sm text-[#6d665c]" role="status">Loading projects…</p>
          ) : projects.length === 0 ? (
            <p className="mt-4 rounded-lg border border-dashed border-[#d6cbbb] px-4 py-4 text-sm text-[#6d665c]">
              No projects yet. You can keep tasks unassigned or create a project to track them together.
            </p>
          ) : (
            <div className="mt-4 grid gap-3 sm:grid-cols-2 xl:grid-cols-3">
              {projects.map((project) => {
                const projectTasks = tasks.filter((task) => task.projectId === project.id);
                const projectCompleted = projectTasks.filter((task) => task.status === "DONE").length;
                const projectProgress = projectTasks.length
                  ? Math.round((projectCompleted / projectTasks.length) * 100)
                  : 0;
                return (
                  <article
                    key={project.id}
                    className="rounded-lg border border-[#e2d9cb] bg-white p-4"
                  >
                    <div className="flex items-start justify-between gap-3">
                      <div className="min-w-0">
                        <h4 className="break-words text-sm font-semibold text-ink">{project.name}</h4>
                        {project.description && (
                          <p className="mt-1 break-words text-xs leading-5 text-[#6d665c]">
                            {project.description}
                          </p>
                        )}
                      </div>
                      <div className="flex shrink-0 items-center gap-0.5">
                        <button
                          type="button"
                          onClick={() => editProject(project)}
                          disabled={busy}
                          aria-label={`Edit ${project.name}`}
                          className="rounded p-1.5 text-[#6d665c] transition hover:bg-brand-50 hover:text-brand-700 disabled:opacity-50"
                        >
                          <Pencil size={14} />
                        </button>
                        <button
                          type="button"
                          onClick={() => deleteProject(project)}
                          disabled={busy}
                          aria-label={`Delete ${project.name}`}
                          className="rounded p-1.5 text-[#6d665c] transition hover:bg-rose-50 hover:text-rose-700 disabled:opacity-50"
                        >
                          <Trash2 size={14} />
                        </button>
                      </div>
                    </div>
                    <div className="mt-4 flex items-baseline justify-between gap-2 text-xs">
                      <span className="text-[#6d665c]">
                        {projectCompleted} of {projectTasks.length} tasks complete
                      </span>
                      <span className="font-semibold tabular-nums text-ink">{projectProgress}%</span>
                    </div>
                    <div
                      className="mt-2 h-1.5 overflow-hidden rounded-full bg-[#e5ddd1]"
                      role="progressbar"
                      aria-label={`${project.name} completion`}
                      aria-valuemin={0}
                      aria-valuemax={100}
                      aria-valuenow={projectProgress}
                    >
                      <div
                        className="h-full rounded-full bg-brand-600 transition-[width] duration-300 ease-out"
                        style={{ width: `${projectProgress}%` }}
                      />
                    </div>
                  </article>
                );
              })}
            </div>
          )}
        </section>

        {formOpen && (
          <section
            aria-labelledby="task-form-heading"
            className="my-6 rounded-xl border border-[#d9cdbd] bg-white p-5 sm:p-6"
          >
            <div className="flex items-start justify-between gap-4">
              <div>
                <h3 id="task-form-heading" className="text-base font-semibold text-ink">
                  {editingId ? "Edit task" : "Add a task"}
                </h3>
                <p className="mt-1 text-sm text-[#6d665c]">
                  Keep the title clear; details and a due date are optional.
                </p>
              </div>
              <button
                type="button"
                onClick={resetForm}
                className="rounded-md p-2 text-[#6d665c] transition hover:bg-brand-50 hover:text-brand-700"
                aria-label="Close task form"
              >
                <X size={17} />
              </button>
            </div>
            <form onSubmit={saveTask} className="mt-5">
              <div className="grid gap-4 sm:grid-cols-2 xl:grid-cols-5">
                <label className="block xl:col-span-1">
                  <span className="mb-1.5 block text-xs font-semibold text-[#4d473f]">Title</span>
                  <input
                    required
                    autoFocus
                    maxLength={255}
                    value={draft.title}
                    onChange={(event) => setDraft({ ...draft, title: event.target.value })}
                    placeholder="What needs to get done?"
                    className="h-10 w-full rounded-lg border border-[#e2d9cb] bg-white px-3 text-sm text-ink placeholder:text-[#867e71] focus:border-brand-500 focus:outline-none focus:ring-4 focus:ring-brand-500/10"
                  />
                </label>
                <label className="block xl:col-span-1">
                  <span className="mb-1.5 block text-xs font-semibold text-[#4d473f]">Details</span>
                  <textarea
                    rows={2}
                    maxLength={5000}
                    value={draft.description}
                    onChange={(event) => setDraft({ ...draft, description: event.target.value })}
                    placeholder="Notes or context"
                    className="w-full resize-y rounded-lg border border-[#e2d9cb] bg-white px-3 py-2 text-sm leading-5 text-ink placeholder:text-[#867e71] focus:border-brand-500 focus:outline-none focus:ring-4 focus:ring-brand-500/10"
                  />
                </label>
                <label className="block">
                  <span className="mb-1.5 block text-xs font-semibold text-[#4d473f]">
                    Project <span className="font-normal text-[#867e71]">· optional</span>
                  </span>
                  <select
                    value={draft.projectId}
                    onChange={(event) => setDraft({ ...draft, projectId: event.target.value })}
                    className="h-10 w-full rounded-lg border border-[#e2d9cb] bg-white px-2 text-sm text-ink focus:border-brand-500 focus:outline-none"
                  >
                    {draft.projectId && !projects.some((project) => project.id === draft.projectId) && (
                      <option value={draft.projectId}>
                        {projectsLoaded ? "Project unavailable" : "Loading project…"}
                      </option>
                    )}
                    <option value="">No project</option>
                    {projects.map((project) => (
                      <option key={project.id} value={project.id}>{project.name}</option>
                    ))}
                  </select>
                </label>
                <label className="block">
                  <span className="mb-1.5 block text-xs font-semibold text-[#4d473f]">Status</span>
                  <select
                    value={draft.status}
                    onChange={(event) => setDraft({ ...draft, status: event.target.value })}
                    className="h-10 w-full rounded-lg border border-[#e2d9cb] bg-white px-2 text-sm text-ink focus:border-brand-500 focus:outline-none"
                  >
                    {TASK_COLUMNS.map((column) => (
                      <option key={column.id} value={column.id}>{column.title}</option>
                    ))}
                  </select>
                </label>
                <label className="block">
                  <span className="mb-1.5 block text-xs font-semibold text-[#4d473f]">Priority</span>
                  <select
                    value={draft.priority}
                    onChange={(event) => setDraft({ ...draft, priority: event.target.value })}
                    className="h-10 w-full rounded-lg border border-[#e2d9cb] bg-white px-2 text-sm text-ink focus:border-brand-500 focus:outline-none"
                  >
                    <option value="LOW">Low</option>
                    <option value="MEDIUM">Medium</option>
                    <option value="HIGH">High</option>
                  </select>
                </label>
                <label className="block">
                  <span className="mb-1.5 block text-xs font-semibold text-[#4d473f]">Due date</span>
                  <input
                    type="date"
                    value={draft.dueDate}
                    onChange={(event) => setDraft({ ...draft, dueDate: event.target.value })}
                    className="h-10 w-full rounded-lg border border-[#e2d9cb] bg-white px-3 text-sm text-ink focus:border-brand-500 focus:outline-none"
                  />
                </label>
              </div>
              {(error || tasksError) && (
                <p role="alert" className="mt-4 rounded-lg border border-rose-200 bg-rose-50 px-3 py-2 text-sm leading-5 text-rose-700">
                  {error || tasksError}
                </p>
              )}
              <div className="mt-5 flex flex-wrap gap-2">
                <button
                  type="submit"
                  disabled={busy || !draft.title.trim()}
                  className="inline-flex h-10 items-center justify-center gap-2 rounded-lg bg-brand-600 px-4 text-sm font-semibold text-white transition hover:bg-brand-700 disabled:cursor-not-allowed disabled:opacity-50"
                >
                  {editingId ? <Check size={15} /> : <Plus size={15} />}
                  {busy ? "Saving…" : editingId ? "Save changes" : "Save task"}
                </button>
                {editingId && (
                  <button
                    type="button"
                    onClick={resetForm}
                    className="h-10 rounded-lg border border-[#e2d9cb] px-4 text-sm font-semibold text-[#655d52] transition hover:bg-[#f7f3ed]"
                  >
                    Cancel
                  </button>
                )}
              </div>
            </form>
          </section>
        )}

        <section aria-labelledby="workflow-heading" className="pt-6">
          <p className="sr-only" role="status" aria-live="polite">{announcement}</p>
          <div className="mb-4 flex flex-wrap items-baseline justify-between gap-2">
            <h3 id="workflow-heading" className="text-sm font-semibold text-ink">
              Your workflow
            </h3>
            <p className="text-xs text-[#6d665c]">
              Drag a card to move it, or use its status menu.
            </p>
          </div>
          {(error || tasksError) && !formOpen && (
            <p role="alert" className="mb-4 rounded-lg border border-rose-200 bg-rose-50 px-3 py-2 text-sm leading-5 text-rose-700">
              {error || tasksError}
            </p>
          )}

          {!tasksLoaded ? (
            <p className="py-10 text-sm text-[#6d665c]" role="status">
              Loading your task board…
            </p>
          ) : (
            <div className="grid grid-cols-1 items-start gap-4 lg:grid-cols-3">
              {TASK_COLUMNS.map((column) => {
                const columnTasks = tasks.filter((task) => task.status === column.id);
                return (
                  <section
                    key={column.id}
                    aria-labelledby={`column-${column.id}`}
                    onDragOver={(event) => {
                      event.preventDefault();
                      event.dataTransfer.dropEffect = "move";
                    }}
                    onDrop={(event) => {
                      event.preventDefault();
                      const taskId = event.dataTransfer.getData("text/plain");
                      const task = tasks.find((item) => item.id === taskId);
                      if (task) moveTask(task, column.id);
                      setDraggedTaskId("");
                    }}
                    className={`min-w-0 rounded-lg border p-3 transition-colors ${
                      draggedTaskId
                        ? "border-dashed border-[#c7a86c] bg-[#eee8dc]"
                        : "border-[#e5ddd1] bg-[#eee8dc]"
                    }`}
                  >
                    <div className="mb-3 flex items-center justify-between px-1 py-1">
                      <h4 id={`column-${column.id}`} className="flex items-center gap-2 text-sm font-semibold text-ink">
                        <span className={`h-2.5 w-2.5 rounded-full ${column.dot}`} aria-hidden="true" />
                        {column.title}
                      </h4>
                      <span className="rounded-md bg-white/70 px-2 py-0.5 text-xs font-semibold tabular-nums text-[#625b50]">
                        {columnTasks.length}
                      </span>
                    </div>
                    <div role="list" className="space-y-3">
                      {columnTasks.map((task) => {
                        const overdue = task.dueDate && task.dueDate < today && task.status !== "DONE";
                        return (
                          <article
                            key={task.id}
                            role="listitem"
                            tabIndex={0}
                            aria-label={`Open task details: ${task.title}`}
                            draggable={!busy}
                            onClick={(event) => {
                              if (event.target.closest("button, select, input, textarea, a, label")) return;
                              onOpenTask(task.id);
                            }}
                            onKeyDown={(event) => {
                              if (
                                event.target !== event.currentTarget ||
                                (event.key !== "Enter" && event.key !== " ")
                              ) {
                                return;
                              }
                              event.preventDefault();
                              onOpenTask(task.id);
                            }}
                            onDragStart={(event) => {
                              event.dataTransfer.setData("text/plain", task.id);
                              event.dataTransfer.effectAllowed = "move";
                              setDraggedTaskId(task.id);
                            }}
                            onDragEnd={() => setDraggedTaskId("")}
                            className={`rounded-md border border-[#e2d9cb] bg-[#fbfaf7] p-3.5 shadow-sm transition focus-visible:outline focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-brand-600 ${
                              busy ? "cursor-not-allowed opacity-70" : "cursor-pointer hover:border-[#cfc2b0] active:cursor-grabbing"
                            } ${draggedTaskId === task.id ? "opacity-45" : ""}`}
                          >
                            <div className="flex items-start justify-between gap-2">
                              <span className={`rounded px-2 py-1 text-[10px] font-bold uppercase tracking-[0.08em] ${PRIORITY_STYLES[task.priority] || PRIORITY_STYLES.MEDIUM}`}>
                                {task.priority || "MEDIUM"}
                              </span>
                              <div className="flex shrink-0 items-center gap-0.5">
                                <button
                                  type="button"
                                  onClick={() => editTask(task)}
                                  disabled={busy}
                                  aria-label={`Edit ${task.title}`}
                                  className="rounded p-1.5 text-[#6d665c] transition hover:bg-brand-50 hover:text-brand-700 disabled:opacity-50"
                                >
                                  <Pencil size={14} />
                                </button>
                                <button
                                  type="button"
                                  onClick={() => deleteTask(task)}
                                  disabled={busy}
                                  aria-label={`Delete ${task.title}`}
                                  className="rounded p-1.5 text-[#6d665c] transition hover:bg-rose-50 hover:text-rose-700 disabled:opacity-50"
                                >
                                  <Trash2 size={14} />
                                </button>
                              </div>
                            </div>
                            <h5 className="mt-2 break-words text-sm font-semibold leading-5">
                              <button
                                type="button"
                                onClick={() => onOpenTask(task.id)}
                                aria-label={`Open task: ${task.title}`}
                                className={`text-left underline-offset-2 hover:underline focus-visible:outline focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-brand-600 ${
                                  task.status === "DONE" ? "text-[#867e71] line-through" : "text-ink"
                                }`}
                              >
                                {task.title}
                              </button>
                            </h5>
                            {task.projectId && projectNames.has(task.projectId) && (
                              <span className="mt-2 inline-flex max-w-full truncate rounded bg-[#eee8dc] px-2 py-1 text-[10px] font-semibold text-[#625b50]">
                                {projectNames.get(task.projectId)}
                              </span>
                            )}
                            {task.description && (
                              <p className="mt-1.5 whitespace-pre-wrap break-words text-xs leading-5 text-[#6d665c]">
                                {task.description}
                              </p>
                            )}
                            <div className="mt-3 flex flex-wrap items-center justify-between gap-2 border-t border-[#eee8de] pt-2.5">
                              {task.dueDate ? (
                                <span className={`text-xs font-medium ${overdue ? "text-rose-700" : "text-[#6d665c]"}`}>
                                  {overdue ? "Overdue · " : "Due "}
                                  {formatTaskDate(task.dueDate)}
                                </span>
                              ) : (
                                <span className="text-xs text-[#867e71]">No due date</span>
                              )}
                              <label className="sr-only" htmlFor={`move-${task.id}`}>
                                Move {task.title} to
                              </label>
                              <select
                                id={`move-${task.id}`}
                                value={task.status}
                                disabled={busy}
                                onChange={(event) => moveTask(task, event.target.value, true)}
                                className="max-w-[130px] rounded border border-[#e2d9cb] bg-transparent px-1.5 py-1 text-[11px] font-semibold text-[#625b50] focus:border-brand-500 focus:outline-none disabled:opacity-50"
                              >
                                {TASK_COLUMNS.map((option) => (
                                  <option key={option.id} value={option.id}>{option.title}</option>
                                ))}
                              </select>
                            </div>
                          </article>
                        );
                      })}
                      {columnTasks.length === 0 && (
                        <p className="rounded-md border border-dashed border-[#d6cbbb] px-3 py-5 text-center text-xs text-[#6d665c]">
                          {tasks.length === 0 ? "Your tasks will appear here." : "No tasks in this stage."}
                        </p>
                      )}
                    </div>
                  </section>
                );
              })}
            </div>
          )}
        </section>
      </div>
    </div>
  );
}

function Sidebar({
  email,
  activeView,
  tasksCount,
  onShowTasks,
  onShowNotes,
  onShowAssistant,
  sessions,
  activeSessionId,
  sessionsLoading,
  onSelectSession,
  onNewChat,
  onLogout,
  disabled,
  open,
  onClose,
}) {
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
        className={`fixed inset-y-0 left-0 z-40 flex w-[264px] shrink-0 flex-col bg-sidebar px-5 py-5 text-sidebar-text shadow-2xl shadow-[#292620]/25 transition-transform duration-200 lg:static lg:z-auto lg:h-dvh lg:translate-x-0 ${
          open ? "translate-x-0" : "-translate-x-full"
        }`}
      >
        <div className="flex items-center justify-between">
          <BrandMark />
          <button
            type="button"
            onClick={onClose}
            className="rounded-lg p-2 text-sidebar-muted hover:bg-white/10 hover:text-white lg:hidden"
            aria-label="Close menu"
          >
            <X size={18} />
          </button>
        </div>

        <button
          type="button"
          onClick={onNewChat}
          disabled={disabled}
          className="mt-10 flex h-11 items-center justify-center gap-2 rounded-xl bg-accent text-sm font-bold text-ink shadow-md shadow-black/10 transition hover:bg-[#dfbd7e] disabled:cursor-not-allowed disabled:opacity-50"
        >
          <Plus size={17} />
          New plan
        </button>

        <div className="mt-9">
          <p className="mb-3 px-2 text-[10px] font-bold uppercase tracking-[0.16em] text-sidebar-faint">
            Your desk
          </p>
          <div className="space-y-1">
            <button
              type="button"
              onClick={() => {
                onShowAssistant();
                onClose();
              }}
              className={`flex w-full items-center gap-3 rounded-xl px-3 py-3 text-left text-sm font-semibold transition ${
                activeView === "assistant"
                  ? "border border-white/[0.08] bg-sidebar-elevated text-white shadow-inner"
                  : "text-sidebar-muted hover:bg-white/[0.06] hover:text-white"
              }`}
            >
              <ListTodo size={17} className="text-accent" />
              Task advisor
            </button>
            <button
              type="button"
              onClick={() => {
                onShowTasks();
                onClose();
              }}
              className={`flex w-full items-center gap-3 rounded-xl px-3 py-3 text-left text-sm font-semibold transition ${
                activeView === "tasks"
                  ? "border border-white/[0.08] bg-sidebar-elevated text-white shadow-inner"
                  : "text-sidebar-muted hover:bg-white/[0.06] hover:text-white"
              }`}
            >
              <Check size={17} className="text-accent" />
              Task board
              <span className="ml-auto rounded-full bg-white/10 px-2 py-0.5 text-[10px]">{tasksCount}</span>
            </button>
            <button
              type="button"
              onClick={() => {
                onShowNotes();
                onClose();
              }}
              className={`flex w-full items-center gap-3 rounded-xl px-3 py-3 text-left text-sm font-semibold transition ${
                activeView === "notes"
                  ? "border border-white/[0.08] bg-sidebar-elevated text-white shadow-inner"
                  : "text-sidebar-muted hover:bg-white/[0.06] hover:text-white"
              }`}
            >
              <NotebookPen size={17} className="text-accent" />
              Notes
            </button>
          </div>
        </div>

        <div className="mt-8 flex min-h-0 flex-1 flex-col">
          <div className="mb-3 flex items-center justify-between px-2">
            <p className="text-[10px] font-bold uppercase tracking-[0.16em] text-sidebar-faint">
              Recent conversations
            </p>
            {sessionsLoading && (
              <span className="text-[10px] text-sidebar-muted" role="status">
                Loading
              </span>
            )}
          </div>
          <div className="min-h-0 flex-1 space-y-1 overflow-y-auto">
            {sessions.map((session) => (
              <button
                key={session.sessionId}
                type="button"
                disabled={disabled}
                onClick={() => {
                  onSelectSession(session.sessionId);
                  onClose();
                }}
                aria-current={activeSessionId === session.sessionId ? "page" : undefined}
                className={`w-full truncate rounded-lg px-3 py-2.5 text-left text-xs transition disabled:cursor-not-allowed disabled:opacity-50 ${
                  activeSessionId === session.sessionId
                    ? "bg-white/10 font-semibold text-white"
                    : "text-sidebar-muted hover:bg-white/[0.06] hover:text-white"
                }`}
              >
                {session.title}
              </button>
            ))}
            {!sessionsLoading && sessions.length === 0 && (
              <p className="px-3 py-2 text-xs leading-5 text-sidebar-muted">
                Conversations you start will appear here.
              </p>
            )}
          </div>
        </div>

        <div className="mt-auto">
          <div className="mb-4 flex items-center gap-3 border-t border-white/10 pt-4">
            <div className="grid h-9 w-9 place-items-center rounded-xl bg-brand-700 text-xs font-bold text-white ring-1 ring-white/10">
              U
            </div>
            <div className="min-w-0 flex-1">
              <p className="truncate text-sm font-semibold text-white">
                {email}
              </p>
              <p className="mt-0.5 text-[10px] text-sidebar-faint">
                Signed in
              </p>
            </div>
            <button
              type="button"
              onClick={onLogout}
              aria-label="Sign out"
              title="Sign out"
              className="rounded-lg p-2 text-sidebar-muted transition hover:bg-white/10 hover:text-white"
            >
              <LogOut size={16} />
            </button>
          </div>
          <div className="flex items-center gap-2 px-2 text-[9px] font-semibold uppercase tracking-[0.14em] text-sidebar-faint">
            <span className="h-px w-4 bg-accent" />
            Private account
          </div>
        </div>
      </aside>
    </>
  );
}

function WelcomePanel({ onSuggestion, taskCount, onShowTasks }) {
  return (
    <div className="mx-auto w-full max-w-[1050px] px-6 py-10 md:px-10 md:py-12">
      <div className="grid gap-10 lg:grid-cols-[minmax(0,1fr)_300px] lg:gap-16">
        <section className="min-w-0">
          <h1 className="max-w-2xl font-display text-[40px] font-medium leading-[1.06] tracking-[-0.035em] text-ink sm:text-[52px]">
            Let’s get the work
            <span className="block italic text-brand-600">in order.</span>
          </h1>
          <p className="mt-4 max-w-[54ch] text-sm leading-6 text-[#655d52] sm:text-[15px]">
            {taskCount > 0
              ? `Your ${taskCount} saved ${taskCount === 1 ? "task is" : "tasks are"} available as context. Ask about priorities, deadlines, or blockers.`
              : "Add tasks to your workspace and I’ll use them to answer questions about your priorities and deadlines."}
          </p>

          <div className="mt-9">
            <h2 className="mb-2 px-3 text-sm font-semibold text-ink">
              Start with a question
            </h2>
            <div className="space-y-1">
              {suggestions.map((item) => {
                const Icon = item.icon;
                return (
                  <button
                    key={item.label}
                    type="button"
                    onClick={() => onSuggestion(item.prompt)}
                    className="group flex w-full items-center gap-3 rounded-xl px-3 py-3 text-left transition hover:bg-white hover:shadow-sm focus-visible:outline-brand-500"
                  >
                    <span className="grid h-10 w-10 shrink-0 place-items-center rounded-xl bg-brand-50 text-brand-600 transition group-hover:bg-brand-100">
                      <Icon size={18} strokeWidth={1.8} />
                    </span>
                    <span className="min-w-0 flex-1">
                      <span className="block text-sm font-semibold text-ink">
                        {item.label}
                      </span>
                      <span className="mt-1 block text-xs text-[#776f63]">
                        {item.description}
                      </span>
                    </span>
                    <ArrowRight
                      size={15}
                      className="shrink-0 text-[#6d665c] transition group-hover:translate-x-0.5 group-hover:text-brand-600"
                    />
                  </button>
                );
              })}
            </div>
          </div>
        </section>

        <aside className="self-start rounded-2xl border border-[#e2d9cb] bg-white p-5 shadow-panel sm:p-6 lg:mt-8">
          <span className="inline-flex items-center gap-2 rounded-full bg-brand-50 px-3 py-1.5 text-xs font-semibold text-brand-700">
            <span className="h-1.5 w-1.5 rounded-full bg-brand-500" />
            Workspace status
          </span>
          <h2 className="mt-5 text-lg font-semibold leading-6 text-ink">
            {taskCount > 0
              ? `${taskCount} saved ${taskCount === 1 ? "task" : "tasks"}`
              : "Your task list starts here"}
          </h2>
          <p className="mt-2 text-sm leading-6 text-[#6d665c]">
            {taskCount > 0
              ? "The assistant can now use your saved tasks to give more relevant answers."
              : "Create tasks with priorities and due dates. The assistant will be able to reference them."}
          </p>
          <button
            type="button"
            onClick={onShowTasks}
            className="mt-5 inline-flex items-center gap-2 border-t border-[#e8dfd3] pt-4 text-sm font-semibold text-brand-700 transition hover:text-brand-600"
          >
            {taskCount > 0 ? "Review my tasks" : "Add your first task"}
            <ArrowRight size={15} />
          </button>
        </aside>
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
        className={`mt-0.5 grid h-8 w-8 shrink-0 place-items-center rounded-md ${
          isUser
            ? "bg-[#eee7dc] text-[#625b50]"
            : "bg-brand-600 text-white shadow-sm shadow-black/20"
        }`}
      >
        {isUser ? <span className="text-[10px] font-bold">U</span> : <ListTodo size={16} />}
      </div>
      <div className={`max-w-[min(82%,720px)] ${isUser ? "text-right" : ""}`}>
        <div
          className={`mb-1.5 flex items-center gap-2 text-[10px] font-bold uppercase tracking-[0.12em] text-[#6d665c] ${
            isUser ? "justify-end" : ""
          }`}
        >
          {isUser ? "You" : "Taskflow / Plan note"}
          <span className="font-normal tracking-normal text-[#6d665c]">{message.time}</span>
        </div>
        <div
          className={`inline-block px-4 py-3 text-left text-sm leading-6 sm:px-5 sm:py-4 ${
            isUser
              ? "rounded-2xl rounded-tr-md bg-brand-600 text-white shadow-md shadow-black/15"
              : "rounded-2xl border border-[#e2d9cb] bg-white text-[#3a352e] shadow-soft"
          }`}
        >
          {isUser ? (
            <p className="whitespace-pre-wrap">{message.content}</p>
          ) : (
            <div className="markdown-content">
              <ReactMarkdown remarkPlugins={[remarkGfm]}>
                {message.content}
              </ReactMarkdown>
            </div>
          )}
          {!isUser && message.citations?.length > 0 && (
            <div className="mt-4 border-t border-[#e8dfd3] pt-3">
              <p className="mb-2 flex items-center gap-1.5 text-[9px] font-bold uppercase tracking-[0.16em] text-[#6d665c]">
                <FileText size={12} />
                Sources
              </p>
              <div className="space-y-2">
                {message.citations.map((citation, index) => (
                  <div
                    key={`${citation.source}-${index}`}
                    className="rounded-lg border border-brand-100 bg-brand-50 px-3 py-2"
                  >
                    <p className="text-[10px] font-bold text-brand-700">
                      {citation.source}
                    </p>
                    <p className="mt-0.5 text-[11px] leading-5 text-[#776f63]">
                      {citation.snippet}
                    </p>
                  </div>
                ))}
              </div>
            </div>
          )}
          {!isUser && Number.isInteger(message.tokensUsed) && (
            <p className="mt-3 text-[9px] font-semibold uppercase tracking-[0.12em] text-[#6d665c]">
              {message.tokensUsed} tokens used
            </p>
          )}
        </div>
      </div>
    </article>
  );
}

function ToastNotice({ message, onDismiss }) {
  useEffect(() => {
    if (!message) return undefined;
    const timeoutId = window.setTimeout(onDismiss, 6000);
    return () => window.clearTimeout(timeoutId);
  }, [message, onDismiss]);

  if (!message) return null;

  return (
    <div
      role="alert"
      aria-live="assertive"
      className="fixed bottom-5 left-1/2 z-50 flex w-[calc(100vw-2rem)] max-w-[560px] -translate-x-1/2 items-start gap-3 rounded-xl border border-[#cf8f73]/50 bg-[#292620] p-4 text-sm leading-5 text-[#f3eee4] shadow-xl animate-rise-in sm:bottom-7 sm:left-auto sm:right-7 sm:translate-x-0"
    >
      <CircleAlert size={18} className="mt-0.5 shrink-0 text-accent" aria-hidden="true" />
      <p className="min-w-0 flex-1 break-words">{message}</p>
      <button
        type="button"
        onClick={onDismiss}
        aria-label="Dismiss notification"
        className="shrink-0 rounded-md p-1 text-sidebar-muted transition hover:bg-white/10 hover:text-white"
      >
        <X size={16} />
      </button>
    </div>
  );
}

function PendingActionCard({ action, busy, onResolve }) {
  const isDelete = action.operation === "DELETE";
  const isProjectDelete = action.operation === "DELETE_PROJECT";
  const isProjectCreation = action.operation === "CREATE_PROJECT";
  const isProjectAssignment = action.operation === "ASSIGN_PROJECT";
  const subject =
    action.operation === "CREATE" || isProjectCreation
      ? action.title
      : action.taskTitle;
  const changes = [];

  if (action.operation === "UPDATE" && action.title) {
    changes.push(`Rename to ${action.title}`);
  }
  if (action.description) {
    changes.push(`${isProjectCreation ? "Project details" : "Details"}: ${action.description}`);
  }
  if (action.clearDescription) changes.push("Clear task details");
  if (action.status) changes.push(`Status: ${action.status.replaceAll("_", " ")}`);
  if (action.priority) changes.push(`Priority: ${action.priority}`);
  if (action.dueDate) changes.push(`Due: ${action.dueDate}`);
  if (action.clearDueDate) changes.push("Clear due date");

  return (
    <section
      aria-label="Task or project change awaiting confirmation"
      className="max-w-[640px] rounded-2xl border border-success-100 bg-success-50 p-4 shadow-soft sm:p-5"
    >
      <div className="flex items-start gap-3">
        <span className="mt-0.5 grid h-8 w-8 shrink-0 place-items-center rounded-xl bg-white text-success-700">
          {isDelete || isProjectDelete ? <Trash2 size={16} /> : <Check size={16} />}
        </span>
        <div className="min-w-0 flex-1">
          <h3 className="text-sm font-semibold text-ink">
            {isDelete
              ? "Confirm task deletion"
              : isProjectDelete
                ? "Confirm project deletion"
              : isProjectCreation
                ? "Review project creation"
                : isProjectAssignment
                  ? "Review project assignment"
                  : `Review ${action.operation.toLowerCase()} proposal`}
          </h3>
          <p className="mt-1 text-sm leading-5 text-success-700">
            {isDelete
              ? `Delete “${subject}”? This cannot be undone.`
              : isProjectDelete
                ? `Delete project “${action.title}” and all tasks assigned to it? This cannot be undone.`
              : isProjectCreation && action.taskTitle
                ? `Create project “${action.title}” and assign task “${action.taskTitle}” to it?`
                : isProjectCreation
                  ? `Create project “${action.title}”?`
                  : isProjectAssignment
                    ? `Assign task “${action.taskTitle}” to project “${action.title}”?`
                    : action.operation === "CREATE"
                      ? `Create “${subject}” in your saved tasks?`
                      : `Apply these changes to “${subject}”?`}
          </p>
          {changes.length > 0 && (
            <ul className="mt-3 max-h-40 space-y-1 overflow-y-auto break-words text-xs leading-5 text-success-700">
              {changes.map((change) => (
                <li key={change}>{change}</li>
              ))}
            </ul>
          )}
          <p className="mt-3 text-[10px] font-medium text-success-700">
            Expires {new Date(action.expiresAt).toLocaleTimeString([], {
              hour: "numeric",
              minute: "2-digit",
            })}
          </p>
          <div className="mt-4 flex flex-wrap gap-2">
            <button
              type="button"
              onClick={() => onResolve(action.id, "confirm")}
              disabled={busy}
              className={`inline-flex min-h-9 items-center gap-2 rounded-xl px-3.5 text-xs font-semibold text-white transition disabled:cursor-wait disabled:opacity-60 ${
                isDelete || isProjectDelete
                  ? "bg-rose-700 hover:bg-rose-800"
                  : "bg-brand-600 hover:bg-brand-700"
              }`}
            >
              <Check size={14} />
              {isDelete
                ? "Confirm delete"
                : isProjectDelete
                  ? "Delete project"
                : isProjectCreation
                  ? "Create project"
                  : isProjectAssignment
                    ? "Assign task"
                    : "Confirm change"}
            </button>
            <button
              type="button"
              onClick={() => onResolve(action.id, "cancel")}
              disabled={busy}
              className="inline-flex min-h-9 items-center gap-2 rounded-xl border border-success-100 bg-white px-3.5 text-xs font-semibold text-success-700 transition hover:bg-success-100 disabled:cursor-wait disabled:opacity-60"
            >
              <X size={14} />
              Cancel
            </button>
          </div>
        </div>
      </div>
    </section>
  );
}

function ChatPanel({
  onLogout,
  onTasksChanged,
  onProjectsChanged,
  onSelectSession,
  onOpenTask,
  onCloseTask,
  onNewChat,
  onSessionCreated,
  onSetView,
  historyError,
  tasksError,
  projectsError,
  notesError,
}) {
  const { state, dispatch } = useAppState();
  const {
    auth,
    sessions,
    sessionsLoaded,
    activeSessionId,
    activeView,
    activeTaskId,
    messages,
    messagesLoading,
    pendingActions,
    tasks,
    notes,
    notesLoaded,
  } = state;
  const sessionId = activeSessionId;
  const [query, setQuery] = useState("");
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState("");
  const [toastMessage, setToastMessage] = useState("");
  const [menuOpen, setMenuOpen] = useState(false);
  const [showScrollButton, setShowScrollButton] = useState(false);
  const listRef = useRef(null);
  const bottomRef = useRef(null);
  const textareaRef = useRef(null);
  const dismissToast = useCallback(() => setToastMessage(""), []);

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
    if (busy || messagesLoading) return;
    onNewChat();
    onSetView("assistant");
    dispatch({ type: "NEW_CHAT", userId: auth.userId });
    setQuery("");
    setError("");
    setMenuOpen(false);
    textareaRef.current?.focus();
  }

  async function sendMessage(value = query) {
    const trimmed = value.trim();
    if (!trimmed || busy || messagesLoading) return;

    const userMessage = {
      id: `${Date.now()}-user`,
      role: "user",
      content: trimmed,
      time: formatTime(new Date()),
    };
    dispatch({ type: "MESSAGE_ADDED", userId: auth.userId, message: userMessage });
    setQuery("");
    setError("");
    setToastMessage("");
    setBusy(true);

    try {
      const response = await fetch(`${API_BASE_URL}/api/ai/chat`, {
        method: "POST",
        headers: {
          Authorization: `Bearer ${auth.token}`,
          "Content-Type": "application/json",
        },
        body: JSON.stringify({
          sessionId: sessionId || null,
          query: trimmed,
        }),
      });

      if (!response.ok) {
        const requestError = new Error(await readError(response));
        requestError.status = response.status;
        throw requestError;
      }

      const data = await response.json();
      onSessionCreated(data.sessionId);
      dispatch({
        type: "CHAT_SUCCEEDED",
        userId: auth.userId,
        sessionId: data.sessionId,
        pendingAction: data.pendingAction,
        message: {
          id: `${Date.now()}-assistant`,
          role: "assistant",
          content: data.answer,
          citations: data.citations || [],
          tokensUsed: data.tokensUsed,
          time: formatTime(new Date()),
        },
      });
      if (data.tasksChanged) onTasksChanged();
    } catch (requestError) {
      if (requestError.status === 401) {
        onLogout();
        return;
      }
      if (requestError.status === 422) {
        dispatch({
          type: "MESSAGE_REMOVED",
          userId: auth.userId,
          messageId: userMessage.id,
        });
        setQuery(trimmed);
        setToastMessage(
          requestError.message ||
            "I can only help with tasks and project planning. Try asking about a task, deadline, priority, or project.",
        );
        return;
      }
      setError(
        requestError.message ||
          "Could not reach the assistant. Check that the backend and GenAI service are running.",
      );
    } finally {
      setBusy(false);
      textareaRef.current?.focus();
    }
  }

  async function resolveTaskAction(actionId, resolution) {
    if (busy || messagesLoading) return;
    setBusy(true);
    setError("");

    try {
      const response = await fetch(
        `${API_BASE_URL}/api/ai/actions/${encodeURIComponent(actionId)}/${resolution}`,
        {
          method: "POST",
          headers: { Authorization: `Bearer ${auth.token}` },
        },
      );
      if (!response.ok) {
        const requestError = new Error(await readError(response));
        requestError.status = response.status;
        throw requestError;
      }

      const data = await response.json();
      dispatch({
        type: "TASK_ACTION_RESOLVED",
        userId: auth.userId,
        sessionId,
        actionId,
        message: {
          id: `${Date.now()}-assistant`,
          role: "assistant",
          content: data.answer,
          citations: [],
          time: formatTime(new Date()),
        },
      });
      if (data.tasksChanged) onTasksChanged();
      if (data.projectsChanged) onProjectsChanged();
    } catch (requestError) {
      if (requestError.status === 401) {
        onLogout();
        return;
      }
      if (requestError.status === 409 || requestError.status === 410) {
        dispatch({
          type: "TASK_ACTION_DISMISSED",
          userId: auth.userId,
          sessionId,
          actionId,
        });
      }
      setError(requestError.message || "Could not resolve this task proposal.");
    } finally {
      setBusy(false);
    }
  }

  function onComposerKeyDown(event) {
    if (event.key === "Enter" && !event.shiftKey) {
      event.preventDefault();
      sendMessage();
    }
  }

  return (
    <div className="flex h-full min-h-0 min-w-0 flex-1 overflow-hidden">
      <Sidebar
        email={auth.email}
        activeView={activeView}
        tasksCount={tasks.length}
        onShowTasks={() => onSetView("tasks")}
        onShowNotes={() => onSetView("notes")}
        onShowAssistant={() => onSetView("assistant")}
        sessions={state.sessions}
        activeSessionId={sessionId}
        sessionsLoading={!sessionsLoaded}
        onSelectSession={onSelectSession}
        onNewChat={newChat}
        onLogout={onLogout}
        disabled={busy || messagesLoading}
        open={menuOpen}
        onClose={() => setMenuOpen(false)}
      />
      <div className="flex min-h-0 min-w-0 flex-1 flex-col overflow-hidden">
        <header className="flex h-[72px] shrink-0 items-center justify-between border-b border-[#e2d9cb] bg-white px-4 sm:px-7">
        <div className="flex items-center gap-3">
          <button
            type="button"
            onClick={() => setMenuOpen(true)}
            className="rounded-lg p-2 text-[#6d665c] hover:bg-brand-50 lg:hidden"
            aria-label="Open navigation"
          >
            <Menu size={19} />
          </button>
          <div>
            <div className="flex items-center gap-2">
              <h1 className="max-w-[52vw] truncate font-sans text-base font-semibold tracking-tight text-ink sm:max-w-[42vw] sm:text-lg">
                {activeView === "tasks"
                  ? activeTaskId
                    ? "Task details"
                    : "Task board"
                  : activeView === "notes"
                    ? "Notes"
                    : "Task planner"}
              </h1>
              {sessionId && (
                <span className="hidden rounded-md bg-brand-50 px-2 py-1 font-mono text-[9px] text-brand-700 sm:inline">
                  {sessionId.slice(0, 8)}
                </span>
              )}
            </div>
            <p className="mt-1 hidden text-[9px] font-bold uppercase tracking-[0.16em] text-[#6d665c] sm:block">
              {activeView === "tasks"
                ? activeTaskId
                  ? "Task details and notes"
                  : "Progress and workflow"
                : activeView === "notes"
                  ? "Rich Markdown workspace"
                  : "Saved conversations"}
            </p>
          </div>
        </div>

        <div className="flex items-center gap-2 sm:gap-4">
          <div className="hidden items-center gap-2 rounded-full border border-brand-100 bg-brand-50 px-3 py-1.5 text-[9px] font-bold uppercase tracking-[0.12em] text-brand-700 sm:flex">
            <span className="h-1.5 w-1.5 rounded-full bg-aqua" />
            {tasks.length} {tasks.length === 1 ? "saved task" : "saved tasks"}
          </div>
          <button
            type="button"
            onClick={onLogout}
            className="flex items-center gap-2 border-l border-[#e2d9cb] pl-3 text-xs font-semibold text-[#6d665c] transition hover:text-ink sm:pl-4"
          >
            <span className="grid h-7 w-7 place-items-center rounded-lg bg-brand-100 text-[10px] font-bold text-brand-700">
              U
            </span>
            <span className="hidden sm:inline">{auth.email}</span>
            <LogOut size={15} />
          </button>
        </div>
        </header>

        <div
          className="planner-canvas relative flex min-h-0 flex-1 flex-col"
        >
        {activeView === "tasks" ? (
          <TaskBoard
            onUnauthorized={onLogout}
            tasksError={tasksError}
            projectsError={projectsError}
            activeTaskId={activeTaskId}
            onOpenTask={onOpenTask}
            onCloseTask={onCloseTask}
            notes={notes}
            notesLoaded={notesLoaded}
            notesError={notesError}
          />
        ) : activeView === "notes" ? (
          <NotesBoard
            onUnauthorized={onLogout}
            notesError={notesError}
            tasksError={tasksError}
            projectsError={projectsError}
          />
        ) : (
          <>
        <div
          ref={listRef}
          className="chat-scroll min-h-0 flex-1 overflow-y-auto"
          aria-live="polite"
          aria-relevant="additions text"
        >
          {messagesLoading ? (
            <div className="mx-auto max-w-[800px] px-5 py-10 text-sm text-[#6d665c]" role="status">
              Loading conversation…
            </div>
          ) : messages.length === 0 ? (
            <WelcomePanel
              taskCount={tasks.length}
              onShowTasks={() => onSetView("tasks")}
              onSuggestion={(prompt) => sendMessage(prompt)}
            />
          ) : (
            <div className="mx-auto flex w-full max-w-[800px] flex-col gap-7 px-5 py-8 sm:px-8 sm:py-10">
              {messages.map((message) => (
                <MessageBubble key={message.id} message={message} />
              ))}
              {pendingActions.map((action) => (
                <PendingActionCard
                  key={action.id}
                  action={action}
                  busy={busy}
                  onResolve={resolveTaskAction}
                />
              ))}
              {busy && (
                <div className="flex items-start gap-3 sm:gap-4 animate-rise-in">
                  <div                   className="grid h-8 w-8 shrink-0 place-items-center rounded-xl bg-brand-600 text-white shadow-sm shadow-black/20">
                    <ListTodo size={16} />
                  </div>
                  <div>
                    <p className="mb-2 text-[10px] font-bold uppercase tracking-[0.12em] text-[#6d665c]">
                      Preparing a response
                    </p>
                    <div className="flex h-10 items-center gap-1.5 rounded-xl border border-[#e2d9cb] bg-white px-4 shadow-sm">
                      <span className="h-1.5 w-1.5 animate-pulse rounded-full bg-brand-500 [animation-delay:-0.2s]" />
                      <span className="h-1.5 w-1.5 animate-pulse rounded-full bg-brand-500 [animation-delay:-0.1s]" />
                      <span className="h-1.5 w-1.5 animate-pulse rounded-full bg-brand-500" />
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
              {historyError && (
                <div
                  role="alert"
                  className="ml-12 max-w-[640px] rounded-xl border border-rose-200 bg-rose-50 px-4 py-3 text-sm leading-5 text-rose-700"
                >
                  {historyError}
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
            className="absolute bottom-28 left-1/2 z-10 grid h-9 w-9 -translate-x-1/2 place-items-center rounded-full border border-[#e2d9cb] bg-white text-[#6d665c] shadow-soft hover:text-brand-600"
            aria-label="Scroll to latest message"
          >
            <ArrowDown size={16} />
          </button>
        )}

        <div className="shrink-0 border-t border-[#e2d9cb] bg-white px-4 pb-4 pt-4 sm:px-7 sm:pb-5">
          <div className="mx-auto max-w-[800px]">
            {error && messages.length === 0 && (
              <div
                role="alert"
                className="mb-3 rounded-xl border border-rose-200 bg-rose-50 px-4 py-3 text-sm text-rose-700"
              >
                {error}
              </div>
            )}
            {historyError && messages.length === 0 && (
              <div
                role="alert"
                className="mb-3 rounded-xl border border-rose-200 bg-rose-50 px-4 py-3 text-sm text-rose-700"
              >
                {historyError}
              </div>
            )}
            <form
              onSubmit={(event) => {
                event.preventDefault();
                sendMessage();
              }}
              className="rounded-2xl border border-[#e2d9cb] bg-[#fdfbf7] p-2 shadow-sm transition focus-within:border-brand-400 focus-within:ring-4 focus-within:ring-brand-500/10"
            >
              <textarea
                ref={textareaRef}
                value={query}
                onChange={(event) => setQuery(event.target.value)}
                onKeyDown={onComposerKeyDown}
                rows={1}
                maxLength={4000}
                disabled={busy || messagesLoading}
                placeholder="Ask a planning question..."
                aria-label="Message the AI assistant"
                className="max-h-36 min-h-[48px] w-full resize-y bg-transparent px-3 py-3 text-sm leading-6 text-ink placeholder:text-[#6d665c] focus:outline-none disabled:opacity-60"
              />
              <div className="flex items-center justify-between px-2 pb-1">
                <p className="flex items-center gap-1.5 text-[9px] font-semibold uppercase tracking-[0.1em] text-[#6d665c]">
                  <span className="hidden sm:inline">Shift + Enter for a new line</span>
                  <span className="sm:hidden">Saved tasks: {tasks.length}</span>
                </p>
                <button
                  type="submit"
                  disabled={!query.trim() || busy || messagesLoading}
                  className="grid h-10 w-10 place-items-center rounded-xl bg-brand-600 text-white shadow-sm shadow-black/20 transition hover:bg-brand-700 disabled:cursor-not-allowed disabled:bg-[#e8dfd3] disabled:text-[#958a7a] disabled:shadow-none"
                  aria-label="Send message"
                >
                  <Send size={16} />
                </button>
              </div>
            </form>
            <p className="mt-2.5 text-center text-[9px] uppercase tracking-[0.1em] text-[#6d665c]">
              Task changes require your confirmation. Avoid sharing sensitive details.
            </p>
          </div>
        </div>
          </>
        )}
        </div>
      </div>
      <ToastNotice message={toastMessage} onDismiss={dismissToast} />
    </div>
  );
}

export default function App() {
  const { state, dispatch } = useAppState();
  const { auth, authStatus } = state;
  const sessionListRequestId = useRef(0);
  const historyRequestId = useRef(0);
  const taskListRequestId = useRef(0);
  const projectListRequestId = useRef(0);
  const noteListRequestId = useRef(0);
  const [authBusy, setAuthBusy] = useState(false);
  const [authError, setAuthError] = useState("");
  const [historyError, setHistoryError] = useState("");
  const [tasksError, setTasksError] = useState("");
  const [projectsError, setProjectsError] = useState("");
  const [notesError, setNotesError] = useState("");

  const updateSessionUrl = useCallback((sessionId, replace = false) => {
    const url = new URL(window.location.href);
    const currentSessionId = url.searchParams.get("session") || "";
    const nextSessionId = sessionId || "";
    if (currentSessionId === nextSessionId) return;

    if (nextSessionId) {
      url.searchParams.set("session", nextSessionId);
    } else {
      url.searchParams.delete("session");
    }

    const method = replace ? "replaceState" : "pushState";
    window.history[method](
      { sessionId: nextSessionId || null },
      "",
      `${url.pathname}${url.search}${url.hash}`,
    );
  }, []);

  const updateViewUrl = useCallback((view, replace = false) => {
    const url = new URL(window.location.href);
    const storedView = url.searchParams.get("view");
    const currentView =
      storedView === "tasks" || storedView === "notes" ? storedView : "assistant";
    const hasSelectedTask = Boolean(url.searchParams.get("task"));
    if (currentView === view && !hasSelectedTask) {
      dispatch({ type: "VIEW_CHANGED", view });
      return;
    }
    if (view === "tasks" || view === "notes") {
      url.searchParams.set("view", view);
    } else {
      url.searchParams.delete("view");
    }
    url.searchParams.delete("task");
    const method = replace ? "replaceState" : "pushState";
    const historyState = { ...window.history.state, view };
    delete historyState.taskId;
    delete historyState.fromTaskBoard;
    window.history[method](
      historyState,
      "",
      `${url.pathname}${url.search}${url.hash}`,
    );
    dispatch({ type: "VIEW_CHANGED", view });
  }, [dispatch]);

  const updateTaskUrl = useCallback((taskId) => {
    const url = new URL(window.location.href);
    const currentTaskId = url.searchParams.get("task") || "";
    const storedView = url.searchParams.get("view");
    const currentView =
      storedView === "tasks" || storedView === "notes" ? storedView : "assistant";

    if (currentTaskId === (taskId || "") && currentView === "tasks") {
      dispatch({ type: "TASK_SELECTED", taskId });
      return;
    }

    url.searchParams.set("view", "tasks");
    if (taskId) {
      url.searchParams.set("task", taskId);
    } else {
      url.searchParams.delete("task");
    }
    window.history.pushState(
      {
        ...window.history.state,
        view: "tasks",
        taskId: taskId || null,
        fromTaskBoard: Boolean(taskId) && currentView === "tasks" && !currentTaskId,
      },
      "",
      `${url.pathname}${url.search}${url.hash}`,
    );
    dispatch({ type: "TASK_SELECTED", taskId });
  }, [dispatch]);

  const closeTask = useCallback(() => {
    if (
      window.history.state?.fromTaskBoard &&
      window.history.state.taskId === state.activeTaskId
    ) {
      window.history.back();
      return;
    }
    updateTaskUrl("");
  }, [state.activeTaskId, updateTaskUrl]);

  const logout = useCallback(() => {
    sessionListRequestId.current += 1;
    historyRequestId.current += 1;
    taskListRequestId.current += 1;
    projectListRequestId.current += 1;
    noteListRequestId.current += 1;
    noteListRequestId.current += 1;
    updateSessionUrl("", true);
    updateViewUrl("assistant", true);
    dispatch({ type: "SIGNED_OUT" });
    setAuthError("");
    setHistoryError("");
    setTasksError("");
    setProjectsError("");
    setNotesError("");
  }, [dispatch, updateSessionUrl, updateViewUrl]);

  useEffect(() => {
    if (authStatus !== "checking" || !auth?.token) return;

    let active = true;
    apiRequest("/api/auth/me", auth.token)
      .then((profile) => {
        if (active) dispatch({ type: "AUTH_VALIDATED", profile });
      })
      .catch((requestError) => {
        if (!active) return;
        if (requestError.status === 401) {
          logout();
          setAuthError("Your saved sign-in has expired. Please sign in again.");
          return;
        }
        dispatch({ type: "AUTH_RESTORE_FAILED" });
        setAuthError("Could not verify your saved sign-in. Check the backend and try signing in again.");
      });
    return () => {
      active = false;
    };
  }, [auth?.token, authStatus, dispatch, logout]);

  const refreshSessions = useCallback(async () => {
    if (!auth?.token) return;
    const requestId = ++sessionListRequestId.current;
    const userId = auth.userId;
    dispatch({ type: "SESSIONS_LOADING", userId });
    try {
      const sessions = await apiRequest("/api/ai/sessions", auth.token);
      if (requestId !== sessionListRequestId.current) return;
      dispatch({ type: "SESSIONS_LOADED", userId, sessions });
      setHistoryError("");
    } catch (requestError) {
      if (requestId !== sessionListRequestId.current) return;
      if (requestError.status === 401) {
        logout();
        return;
      }
      dispatch({ type: "SESSIONS_LOADED", userId, sessions: [] });
      setHistoryError(requestError.message || "Could not load saved conversations.");
    }
  }, [auth?.token, dispatch, logout]);

  const refreshTasks = useCallback(async () => {
    if (!auth?.token) return;
    const requestId = ++taskListRequestId.current;
    const userId = auth.userId;
    dispatch({ type: "TASKS_LOADING", userId });
    try {
      const tasks = await apiRequest("/api/tasks", auth.token);
      if (requestId !== taskListRequestId.current) return;
      dispatch({ type: "TASKS_LOADED", userId, tasks });
      setTasksError("");
    } catch (requestError) {
      if (requestId !== taskListRequestId.current) return;
      if (requestError.status === 401) {
        logout();
        return;
      }
      dispatch({ type: "TASKS_LOADED", userId, tasks: [] });
      setTasksError(requestError.message || "Could not load your tasks.");
    }
  }, [auth?.token, dispatch, logout]);

  const refreshProjects = useCallback(async () => {
    if (!auth?.token) return;
    const requestId = ++projectListRequestId.current;
    const userId = auth.userId;
    dispatch({ type: "PROJECTS_LOADING", userId });
    try {
      const projects = await apiRequest("/api/projects", auth.token);
      if (requestId !== projectListRequestId.current) return;
      dispatch({ type: "PROJECTS_LOADED", userId, projects });
      setProjectsError("");
    } catch (requestError) {
      if (requestId !== projectListRequestId.current) return;
      if (requestError.status === 401) {
        logout();
        return;
      }
      dispatch({ type: "PROJECTS_LOADED", userId, projects: [] });
      setProjectsError(requestError.message || "Could not load your projects.");
    }
  }, [auth?.token, dispatch, logout]);

  const refreshNotes = useCallback(async () => {
    if (!auth?.token) return;
    const requestId = ++noteListRequestId.current;
    const userId = auth.userId;
    dispatch({ type: "NOTES_LOADING", userId });
    try {
      const notes = await apiRequest("/api/notes", auth.token);
      if (requestId !== noteListRequestId.current) return;
      dispatch({ type: "NOTES_LOADED", userId, notes });
      setNotesError("");
    } catch (requestError) {
      if (requestId !== noteListRequestId.current) return;
      if (requestError.status === 401) {
        logout();
        return;
      }
      dispatch({ type: "NOTES_LOADED", userId, notes: [] });
      setNotesError(requestError.message || "Could not load your notes.");
    }
  }, [auth?.token, dispatch, logout]);

  const openSession = useCallback(async (sessionId) => {
    if (!auth?.token) return;
    updateSessionUrl(sessionId);
    const requestId = ++historyRequestId.current;
    const userId = auth.userId;
    dispatch({ type: "SESSION_LOADING", userId, sessionId });
    setHistoryError("");
    try {
      const history = await apiRequest(
        `/api/ai/sessions/${encodeURIComponent(sessionId)}`,
        auth.token,
      );
      if (requestId !== historyRequestId.current) return;
      dispatch({
        type: "MESSAGES_LOADED",
        userId,
        sessionId,
        messages: history.messages.map((message) => ({
          id: message.id,
          role: message.role === "USER" ? "user" : "assistant",
          content: message.content,
          citations: message.citations || [],
          tokensUsed: message.tokensUsed,
          time: formatTime(new Date(message.createdAt)),
        })),
        pendingActions: history.pendingActions || [],
      });
    } catch (requestError) {
      if (requestId !== historyRequestId.current) return;
      if (requestError.status === 401) {
        logout();
        return;
      }
      if (requestError.status === 404) {
        updateSessionUrl("", true);
        dispatch({ type: "NEW_CHAT", userId });
      }
      dispatch({ type: "MESSAGES_LOADED", userId, sessionId, messages: [] });
      setHistoryError(requestError.message || "Could not load this conversation.");
    }
  }, [auth?.token, dispatch, logout, updateSessionUrl]);

  const selectSession = useCallback((sessionId) => {
    updateViewUrl("assistant");
    openSession(sessionId);
  }, [openSession, updateViewUrl]);

  useEffect(() => {
    if (authStatus !== "authenticated" || !auth?.userId) return undefined;

    function restoreBrowserHistory() {
      const params = new URLSearchParams(window.location.search);
      const taskId = params.get("task") || "";
      const viewParam = params.get("view");
      const view =
        taskId ? "tasks" : viewParam === "tasks" || viewParam === "notes" ? viewParam : "assistant";
      dispatch({ type: "VIEW_CHANGED", view });
      if (taskId) dispatch({ type: "TASK_SELECTED", taskId });
      const sessionId = params.get("session");
      if (sessionId) {
        openSession(sessionId);
      } else {
        historyRequestId.current += 1;
        dispatch({ type: "NEW_CHAT", userId: auth.userId });
        setHistoryError("");
      }
    }

    window.addEventListener("popstate", restoreBrowserHistory);
    return () => window.removeEventListener("popstate", restoreBrowserHistory);
  }, [auth?.userId, authStatus, dispatch, openSession]);

  useEffect(() => {
    if (authStatus === "authenticated") {
      refreshSessions();
    }
  }, [authStatus, refreshSessions, state.sessionsRefreshVersion]);

  useEffect(() => {
    if (authStatus === "authenticated") {
      refreshTasks();
    }
  }, [authStatus, refreshTasks, state.tasksRefreshVersion]);

  useEffect(() => {
    if (authStatus === "authenticated") {
      refreshProjects();
    }
  }, [authStatus, refreshProjects, state.projectsRefreshVersion]);

  useEffect(() => {
    if (authStatus === "authenticated") {
      refreshNotes();
    }
  }, [authStatus, refreshNotes, state.notesRefreshVersion]);

  useEffect(() => {
    if (
      !state.sessionsLoaded ||
      state.messagesLoading ||
      !state.activeSessionId ||
      state.loadedSessionId === state.activeSessionId
    ) {
      return;
    }
    openSession(state.activeSessionId);
  }, [
    openSession,
    state.activeSessionId,
    state.messagesLoading,
    state.loadedSessionId,
    state.sessionsLoaded,
  ]);

  const cancelHistoryRequest = useCallback(() => {
    historyRequestId.current += 1;
    setHistoryError("");
    updateSessionUrl("");
  }, [updateSessionUrl]);

  const setSessionInUrl = useCallback((sessionId) => {
    updateSessionUrl(sessionId);
  }, [updateSessionUrl]);

  async function login(credentials, mode) {
    setAuthBusy(true);
    setAuthError("");
    try {
      const data = await apiRequest(`/api/auth/${mode}`, null, {
        method: "POST",
        body: JSON.stringify({ ...credentials, email: credentials.email.trim() }),
      });
      sessionListRequestId.current += 1;
      historyRequestId.current += 1;
      taskListRequestId.current += 1;
      projectListRequestId.current += 1;
      dispatch({
        type: "AUTHENTICATED",
        auth: {
          token: data.accessToken,
          userId: data.userId,
          email: data.email,
        },
      });
    } catch (requestError) {
      setAuthError(
        requestError.message ||
          "Could not sign in. Check your details and try again.",
      );
    } finally {
      setAuthBusy(false);
    }
  }

  if (authStatus === "checking") {
    return (
      <main className="grid min-h-screen place-items-center bg-paper px-6">
        <p className="text-sm font-medium text-[#6d665c]" role="status">
          Restoring your secure session…
        </p>
      </main>
    );
  }

  if (authStatus !== "authenticated" || !auth) {
    return <LoginScreen onLogin={login} busy={authBusy} error={authError} />;
  }

  return (
    <div className="flex h-dvh overflow-hidden bg-paper">
      <ChatPanel
        key={auth.userId}
        onLogout={logout}
        onTasksChanged={refreshTasks}
        onProjectsChanged={refreshProjects}
        onSelectSession={selectSession}
        onOpenTask={updateTaskUrl}
        onCloseTask={closeTask}
        onNewChat={cancelHistoryRequest}
        onSessionCreated={setSessionInUrl}
        onSetView={updateViewUrl}
        historyError={historyError}
        tasksError={tasksError}
        projectsError={projectsError}
        notesError={notesError}
      />
    </div>
  );
}
