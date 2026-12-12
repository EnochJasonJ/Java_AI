import { createContext, useContext, useEffect, useMemo, useReducer } from "react";

const AppStateContext = createContext(null);
const AUTH_STORAGE_KEY = "taskflow.auth.v1";

function readAuth() {
  try {
    const stored = localStorage.getItem(AUTH_STORAGE_KEY);
    if (!stored) return null;
    const auth = JSON.parse(stored);
    if (
      typeof auth.token !== "string" ||
      typeof auth.userId !== "number" ||
      typeof auth.email !== "string"
    ) {
      localStorage.removeItem(AUTH_STORAGE_KEY);
      return null;
    }
    return auth;
  } catch (error) {
    console.error("Could not restore the saved sign-in.", error);
    return null;
  }
}

function readActiveSession(userId) {
  const sessionFromUrl = new URLSearchParams(window.location.search).get("session");
  if (sessionFromUrl) return sessionFromUrl;
  if (!userId) return "";
  try {
    return localStorage.getItem(`taskflow.active-session.${userId}`) || "";
  } catch (error) {
    console.error("Could not restore the selected chat.", error);
    return "";
  }
}

function readActiveTaskId() {
  return new URLSearchParams(window.location.search).get("task") || "";
}

function readActiveView() {
  const params = new URLSearchParams(window.location.search);
  if (params.get("task")) return "tasks";
  const view = params.get("view");
  return view === "tasks" || view === "notes" ? view : "assistant";
}

function createInitialState() {
  const auth = readAuth();
  return {
    auth,
    authStatus: auth ? "checking" : "anonymous",
    sessions: [],
    sessionsLoaded: false,
    activeSessionId: readActiveSession(auth?.userId),
    activeView: readActiveView(),
    activeTaskId: readActiveTaskId(),
    messages: [],
    messagesLoading: false,
    loadedSessionId: "",
    pendingActions: [],
    sessionsRefreshVersion: 0,
    tasks: [],
    tasksLoaded: false,
    tasksRefreshVersion: 0,
    projects: [],
    projectsLoaded: false,
    projectsRefreshVersion: 0,
    notes: [],
    notesLoaded: false,
    notesRefreshVersion: 0,
  };
}

function reducer(state, action) {
  switch (action.type) {
    case "AUTHENTICATED":
      return {
        auth: action.auth,
        authStatus: "authenticated",
        sessions: [],
        sessionsLoaded: false,
        activeSessionId: readActiveSession(action.auth.userId),
        activeView: readActiveView(),
        activeTaskId: readActiveTaskId(),
        messages: [],
        messagesLoading: false,
        loadedSessionId: "",
        pendingActions: [],
        sessionsRefreshVersion: 0,
        tasks: [],
        tasksLoaded: false,
        tasksRefreshVersion: 0,
        projects: [],
        projectsLoaded: false,
        projectsRefreshVersion: 0,
        notes: [],
        notesLoaded: false,
        notesRefreshVersion: 0,
      };
    case "AUTH_VALIDATED":
      return {
        ...state,
        auth: { ...state.auth, ...action.profile },
        authStatus: "authenticated",
      };
    case "AUTH_RESTORE_FAILED":
      return { ...state, authStatus: "unavailable" };
    case "SIGNED_OUT":
      return {
        auth: null,
        authStatus: "anonymous",
        sessions: [],
        sessionsLoaded: false,
        activeSessionId: "",
        activeView: "assistant",
        activeTaskId: "",
        messages: [],
        messagesLoading: false,
        loadedSessionId: "",
        pendingActions: [],
        sessionsRefreshVersion: 0,
        tasks: [],
        tasksLoaded: false,
        tasksRefreshVersion: 0,
        projects: [],
        projectsLoaded: false,
        projectsRefreshVersion: 0,
        notes: [],
        notesLoaded: false,
        notesRefreshVersion: 0,
      };
    case "VIEW_CHANGED":
      return { ...state, activeView: action.view, activeTaskId: "" };
    case "TASK_SELECTED":
      return {
        ...state,
        activeView: "tasks",
        activeTaskId: action.taskId || "",
      };
    case "SESSIONS_LOADING":
      if (state.auth?.userId !== action.userId) return state;
      return { ...state, sessionsLoaded: false };
    case "SESSIONS_LOADED":
      if (state.auth?.userId !== action.userId) return state;
      return {
        ...state,
        sessions: action.sessions,
        sessionsLoaded: true,
      };
    case "SESSION_LOADING":
      if (state.auth?.userId !== action.userId) return state;
      return {
        ...state,
        activeSessionId: action.sessionId,
        messages: [],
        messagesLoading: true,
        loadedSessionId: "",
        pendingActions: [],
      };
    case "MESSAGES_LOADED":
      if (
        state.auth?.userId !== action.userId ||
        state.activeSessionId !== action.sessionId
      ) {
        return state;
      }
      return {
        ...state,
        messages: action.messages,
        pendingActions: action.pendingActions || [],
        messagesLoading: false,
        loadedSessionId: state.activeSessionId,
      };
    case "MESSAGE_ADDED":
      if (state.auth?.userId !== action.userId) return state;
      return { ...state, messages: [...state.messages, action.message] };
    case "MESSAGE_REMOVED":
      if (state.auth?.userId !== action.userId) return state;
      return {
        ...state,
        messages: state.messages.filter((message) => message.id !== action.messageId),
      };
    case "CHAT_SUCCEEDED":
      if (state.auth?.userId !== action.userId) return state;
      return {
        ...state,
        activeSessionId: action.sessionId,
        messages: [...state.messages, action.message],
        pendingActions: action.pendingAction
          ? [
              ...state.pendingActions.filter(
                (pendingAction) => pendingAction.id !== action.pendingAction.id,
              ),
              action.pendingAction,
            ]
          : state.pendingActions,
        messagesLoading: false,
        loadedSessionId: action.sessionId,
        sessionsRefreshVersion: state.sessionsRefreshVersion + 1,
      };
    case "NEW_CHAT":
      if (action.userId && state.auth?.userId !== action.userId) return state;
      return {
        ...state,
        activeSessionId: "",
        messages: [],
        messagesLoading: false,
        loadedSessionId: "",
        pendingActions: [],
      };
    case "TASK_ACTION_RESOLVED":
      if (
        state.auth?.userId !== action.userId ||
        state.activeSessionId !== action.sessionId
      ) {
        return state;
      }
      return {
        ...state,
        pendingActions: state.pendingActions.filter(
          (pendingAction) => pendingAction.id !== action.actionId,
        ),
        messages: [...state.messages, action.message],
        sessionsRefreshVersion: state.sessionsRefreshVersion + 1,
      };
    case "TASK_ACTION_DISMISSED":
      if (
        state.auth?.userId !== action.userId ||
        state.activeSessionId !== action.sessionId
      ) {
        return state;
      }
      return {
        ...state,
        pendingActions: state.pendingActions.filter(
          (pendingAction) => pendingAction.id !== action.actionId,
        ),
      };
    case "TASKS_LOADING":
      if (state.auth?.userId !== action.userId) return state;
      return { ...state, tasksLoaded: false };
    case "TASKS_LOADED":
      if (state.auth?.userId !== action.userId) return state;
      return { ...state, tasks: action.tasks, tasksLoaded: true };
    case "TASK_SAVED":
      if (state.auth?.userId !== action.userId) return state;
      return {
        ...state,
        tasks: [
          action.task,
          ...state.tasks.filter((task) => task.id !== action.task.id),
        ],
        tasksRefreshVersion: state.tasksRefreshVersion + 1,
      };
    case "TASK_REMOVED":
      if (state.auth?.userId !== action.userId) return state;
      return {
        ...state,
        tasks: state.tasks.filter((task) => task.id !== action.taskId),
        tasksRefreshVersion: state.tasksRefreshVersion + 1,
      };
    case "PROJECTS_LOADING":
      if (state.auth?.userId !== action.userId) return state;
      return { ...state, projectsLoaded: false };
    case "PROJECTS_LOADED":
      if (state.auth?.userId !== action.userId) return state;
      return { ...state, projects: action.projects, projectsLoaded: true };
    case "PROJECT_SAVED":
      if (state.auth?.userId !== action.userId) return state;
      return {
        ...state,
        projects: [
          action.project,
          ...state.projects.filter((project) => project.id !== action.project.id),
        ],
        projectsRefreshVersion: state.projectsRefreshVersion + 1,
      };
    case "PROJECT_REMOVED":
      if (state.auth?.userId !== action.userId) return state;
      return {
        ...state,
        projects: state.projects.filter((project) => project.id !== action.projectId),
        tasks: state.tasks.map((task) =>
          task.projectId === action.projectId ? { ...task, projectId: null } : task,
        ),
        projectsRefreshVersion: state.projectsRefreshVersion + 1,
        tasksRefreshVersion: state.tasksRefreshVersion + 1,
      };
    case "NOTES_LOADING":
      if (state.auth?.userId !== action.userId) return state;
      return { ...state, notesLoaded: false };
    case "NOTES_LOADED":
      if (state.auth?.userId !== action.userId) return state;
      return { ...state, notes: action.notes, notesLoaded: true };
    case "NOTE_SAVED":
      if (state.auth?.userId !== action.userId) return state;
      return {
        ...state,
        notes: [
          action.note,
          ...state.notes.filter((note) => note.id !== action.note.id),
        ],
        notesRefreshVersion: state.notesRefreshVersion + 1,
      };
    case "NOTE_REMOVED":
      if (state.auth?.userId !== action.userId) return state;
      return {
        ...state,
        notes: state.notes.filter((note) => note.id !== action.noteId),
        notesRefreshVersion: state.notesRefreshVersion + 1,
      };
    default:
      return state;
  }
}

export function AppStateProvider({ children }) {
  const [state, dispatch] = useReducer(reducer, undefined, createInitialState);

  useEffect(() => {
    try {
      if (state.auth) {
        localStorage.setItem(AUTH_STORAGE_KEY, JSON.stringify(state.auth));
      } else {
        localStorage.removeItem(AUTH_STORAGE_KEY);
      }
    } catch (error) {
      console.error("Could not save the sign-in state.", error);
    }
  }, [state.auth]);

  useEffect(() => {
    if (!state.auth?.userId) return;
    const key = `taskflow.active-session.${state.auth.userId}`;
    try {
      if (state.activeSessionId) {
        localStorage.setItem(key, state.activeSessionId);
      } else {
        localStorage.removeItem(key);
      }
    } catch (error) {
      console.error("Could not save the selected chat.", error);
    }
  }, [state.auth?.userId, state.activeSessionId]);

  useEffect(() => {
    function syncAuth(event) {
      if (event.key === AUTH_STORAGE_KEY && !event.newValue) {
        dispatch({ type: "SIGNED_OUT" });
      }
    }
    window.addEventListener("storage", syncAuth);
    return () => window.removeEventListener("storage", syncAuth);
  }, []);

  const value = useMemo(() => ({ state, dispatch }), [state]);
  return <AppStateContext.Provider value={value}>{children}</AppStateContext.Provider>;
}

export function useAppState() {
  const context = useContext(AppStateContext);
  if (!context) {
    throw new Error("useAppState must be used within AppStateProvider.");
  }
  return context;
}
